import argparse
from contextlib import redirect_stderr, redirect_stdout
import hashlib
import importlib.util
from io import StringIO
import json
from pathlib import Path
import subprocess
import tempfile
import unittest
from unittest.mock import patch

spec = importlib.util.spec_from_file_location("device_check", Path(__file__).with_name("device-check.py"))
device = importlib.util.module_from_spec(spec)
spec.loader.exec_module(device)


class DeviceCheckTest(unittest.TestCase):
    def setUp(self):
        self.folder = tempfile.TemporaryDirectory()
        self.addCleanup(self.folder.cleanup)
        self.apk = Path(self.folder.name) / "candidate.apk"
        self.apk.write_bytes(b"new apk")
        self.args = argparse.Namespace(adb="adb", serial="chosen-device", apk=self.apk,
            sha256=device.digest(self.apk), aapt2="aapt2", apksigner="apksigner",
            version="9.2.4.2644", install=True, album_id=None)
        self.commands = []
        self.installed = b"old apk"
        self.split = False

    def fake_run(self, command, timeout=60):
        self.commands.append(command)
        if command[0] == "aapt2":
            return "package: name='com.spotify.music' versionCode='148916300' versionName='9.2.4.2644'"
        self.assertEqual(command[:3], ["adb", "-s", "chosen-device"])
        action = command[3:]
        if action == ["get-state"]:
            return "device\n"
        if action == ["shell", "getprop", "ro.build.version.release"]:
            return "16\n"
        if action == ["shell", "getprop", "ro.build.version.sdk"]:
            return "36\n"
        if action == ["shell", "dumpsys", "webviewupdate"]:
            return " Current WebView package (name, version): (com.example.webview, 134.0.7777.12)\n"
        if action[:3] == ["shell", "pm", "path"]:
            return "package:/data/app/~~abc/base.apk\n" + (
                "package:/data/app/~~abc/split.apk\n" if self.split else "")
        if action[0] == "pull":
            Path(action[2]).write_bytes(self.installed)
            return ""
        if action[:2] == ["install", "-r"]:
            self.installed = Path(action[2]).read_bytes()
            return "Success\n"
        if action[:2] == ["shell", "sha256sum"]:
            return hashlib.sha256(self.installed).hexdigest() + "  /data/app/abc/base.apk\n"
        self.fail(f"Unexpected command: {action}")

    def check(self, signers=("same", "same")):
        report = {}
        with patch.object(device, "run", side_effect=self.fake_run), patch.object(device, "certificate", side_effect=signers):
            device.check(self.args, report)
        return report

    def test_update_verifies_installed_bytes(self):
        report = self.check()
        self.assertTrue(report["candidateInstalled"])
        self.assertFalse(report["playbackVerified"])
        self.assertEqual(report["androidSdk"], 36)
        self.assertEqual(report["webViewVersion"], "134.0.7777.12")
        self.assertEqual(sum("install" in c for c in self.commands), 1)

    def test_identical_apk_skips_install(self):
        self.installed = self.apk.read_bytes()
        self.assertTrue(self.check()["candidateInstalled"])
        self.assertFalse(any("install" in c for c in self.commands))

    def test_wrong_signer_never_installs(self):
        with self.assertRaisesRegex(RuntimeError, "Signing certificate mismatch"):
            self.check(("new", "old"))
        self.assertFalse(any("install" in c for c in self.commands))

    def test_wrong_hash_never_installs(self):
        self.args.sha256 = "0" * 64
        with self.assertRaisesRegex(RuntimeError, "Candidate SHA-256 mismatch"):
            self.check()
        self.assertFalse(any("install" in c for c in self.commands))

    def test_split_install_is_refused(self):
        self.split = True
        with self.assertRaisesRegex(RuntimeError, "single-APK"):
            self.check()
        self.assertFalse(any("install" in c for c in self.commands))

    def test_preflight_alone_does_not_install(self):
        self.args.install = False
        self.assertFalse(self.check()["candidateInstalled"])
        self.assertFalse(any("install" in c for c in self.commands))

    def test_android_success_without_replacement_is_detected(self):
        def no_replacement(command, timeout=60):
            if command[3:5] == ["install", "-r"]:
                return "Success\n"
            return self.fake_run(command, timeout)
        with patch.object(device, "run", side_effect=no_replacement), patch.object(device, "certificate", return_value="same"):
            with self.assertRaisesRegex(RuntimeError, "Installed SHA-256 mismatch"):
                device.check(self.args, {})

    def test_invalid_signature_never_installs(self):
        with patch.object(device, "run", side_effect=self.fake_run), patch.object(device, "certificate", side_effect=RuntimeError("invalid signature")):
            with self.assertRaisesRegex(RuntimeError, "invalid signature"):
                device.check(self.args, {})
        self.assertFalse(any("install" in c for c in self.commands))

    def test_certificate_requires_exactly_one_signer(self):
        cert = "a" * 64
        with patch.object(device, "run", return_value=f"Signer #1 certificate SHA-256 digest: {cert}\n"):
            self.assertEqual(device.certificate("apksigner", self.apk), cert)
        with patch.object(device, "run", return_value=""):
            with self.assertRaisesRegex(RuntimeError, "one verified APK signer"):
                device.certificate("apksigner", self.apk)

    def test_version_parsers_only_accept_bounded_numeric_values(self):
        self.assertEqual(device.parse_android_sdk("\r\n36 \r\n"), 36)
        self.assertEqual(device.parse_android_release("16.0.1\n"), "16.0.1")
        for output in ("", "0", "000", "65535", "36\nprivate-account", "３６", "SDK: 36"):
            with self.subTest(output=output):
                self.assertIsNone(device.parse_android_sdk(output))
        self.assertIsNone(device.parse_android_release("16-private-build"))
        self.assertIsNone(device.parse_android_release("16\nprivate-path"))

    def test_webview_parser_only_uses_the_current_provider_and_returns_only_version(self):
        current = " Current WebView package (name, version): (com.example.custom_webview, 134.0.7777.12)"
        preferred = " Preferred WebView package (name, version): (com.example.preferred, 135.0.7777.13)"
        self.assertEqual(device.parse_webview_version(preferred + "\r\n" + current), "134.0.7777.12")
        invalid = (
            preferred,
            "Current WebView package is null",
            current + "\n" + current,
            current + "\nCurrent WebView package is null",
            current.replace("134.0.7777.12", "134.0.7777.12-private"),
            current.replace("134.0.7777.12", "134"),
            current.replace("134.0.7777.12", "134.0.123456789.1"),
            current.replace("134.0.7777.12", "134.0.7777.12.1.2"),
            current + " private-profile",
        )
        for output in invalid:
            with self.subTest(output=output):
                self.assertIsNone(device.parse_webview_version(output))

    def test_metadata_only_uses_exact_read_only_commands_and_never_reports_identity(self):
        report_path = Path(self.folder.name) / "versions.json"
        stdout = StringIO()
        with patch.object(device, "run", side_effect=self.fake_run), redirect_stdout(stdout):
            result = device.main(["--metadata-only", "--serial", "chosen-device", "--report", str(report_path)])
        self.assertEqual(result, 0)
        content = report_path.read_text()
        self.assertEqual(json.loads(content), json.loads(stdout.getvalue()))
        self.assertEqual(json.loads(content), {
            "status": "collected", "installRequested": False, "playbackVerified": False,
            "androidVersion": "16", "androidSdk": 36, "webViewVersion": "134.0.7777.12",
            "deviceMetadata": "available", "totalSeconds": json.loads(content)["totalSeconds"],
        })
        self.assertNotIn("chosen-device", content)
        self.assertNotIn("com.example.webview", content)
        self.assertEqual([c[3:] for c in self.commands], [
            ["get-state"], ["shell", "getprop", "ro.build.version.release"],
            ["shell", "getprop", "ro.build.version.sdk"], ["shell", "dumpsys", "webviewupdate"],
        ])

    def test_unavailable_metadata_is_not_pass_and_does_not_reveal_output(self):
        report_path = Path(self.folder.name) / "partial.json"

        def timeout_webview(command, timeout=60):
            if command[3:] == ["shell", "dumpsys", "webviewupdate"]:
                raise subprocess.TimeoutExpired(command, timeout, output="private-profile")
            return self.fake_run(command, timeout)
        with patch.object(device, "run", side_effect=timeout_webview), redirect_stdout(StringIO()):
            result = device.main(["--metadata-only", "--serial", "chosen-device", "--report", str(report_path)])
        content = report_path.read_text()
        report = json.loads(content)
        self.assertEqual(result, 1)
        self.assertEqual(report["status"], "partial")
        self.assertIsNone(report["webViewVersion"])
        self.assertFalse(report["playbackVerified"])
        self.assertNotIn("private-profile", content)
        self.assertNotIn("chosen-device", content)

    def test_missing_metadata_does_not_weaken_or_block_signed_artifact_verification(self):
        def no_versions(command, timeout=60):
            if command[3:5] in (["shell", "getprop"], ["shell", "dumpsys"]):
                return "private-account-output"
            return self.fake_run(command, timeout)
        report = {}
        with patch.object(device, "run", side_effect=no_versions), patch.object(device, "certificate", return_value="same"):
            device.check(self.args, report)
        self.assertEqual(report["deviceMetadata"], "unavailable")
        self.assertIsNone(report["androidSdk"])
        self.assertIsNone(report["webViewVersion"])
        self.assertIsNone(report["androidVersion"])
        self.assertTrue(report["candidateInstalled"])
        self.assertNotIn("private-account-output", json.dumps(report))

    def test_metadata_only_rejects_any_install_or_artifact_options(self):
        args = ["--metadata-only", "--serial", "chosen-device", "--report", str(Path(self.folder.name) / "report.json")]
        for incompatible in (["--install"], ["--album-id", "A" * 22], ["--apk", str(self.apk)], ["--version", "9.2.4.2644"]):
            with self.subTest(incompatible=incompatible), patch.object(device, "run") as run, redirect_stderr(StringIO()):
                with self.assertRaises(SystemExit) as error:
                    device.main(args + incompatible)
                self.assertEqual(error.exception.code, 2)
                run.assert_not_called()

    def test_artifact_mode_keeps_existing_required_options(self):
        args = ["--serial", "chosen-device", "--report", str(Path(self.folder.name) / "report.json")]
        with patch.object(device, "run") as run, redirect_stderr(StringIO()) as output:
            with self.assertRaises(SystemExit) as error:
                device.main(args)
            self.assertEqual(error.exception.code, 2)
            self.assertIn("artifact verification requires --apk, --sha256, --apksigner, --aapt2", output.getvalue())
            run.assert_not_called()

    def test_ui_observation_does_not_claim_playback(self):
        self.assertEqual(device.album_state('<hierarchy><node package="com.spotify.music" text="Play"/></hierarchy>'),
                         "spotify-visible-unconfirmed")
        self.assertEqual(device.album_state('<hierarchy><node package="com.spotify.music" text="The tracks on this release are not available."/></hierarchy>'),
                         "tracks-unavailable")


if __name__ == "__main__":
    unittest.main()
