#!/usr/bin/env python3
"""Collect device versions or verify a signed Spotify APK on one explicit ADB target."""

import argparse
import hashlib
import json
from pathlib import Path
import re
import shutil
import subprocess
import tempfile
import time
import xml.etree.ElementTree as ET


PACKAGE = "com.spotify.music"
WEBVIEW_PREFIX = "Current WebView package (name, version):"
VERSION_NUMBER = r"[0-9]{1,4}(?:\.[0-9]{1,8}){0,4}"


def run(command, timeout=60):
    result = subprocess.run(command, capture_output=True, text=True, timeout=timeout)
    if result.returncode:
        # Tool output can contain device/account information. Keep it out of reports.
        raise RuntimeError(f"{Path(command[0]).name} failed with exit {result.returncode}")
    return result.stdout


def digest(path):
    checksum = hashlib.sha256()
    with path.open("rb") as source:
        for block in iter(lambda: source.read(1024 * 1024), b""):
            checksum.update(block)
    return checksum.hexdigest()


def certificate(apksigner, apk):
    output = run([apksigner, "verify", "--print-certs", str(apk)])
    values = re.findall(r"^Signer #\d+ certificate SHA-256 digest: ([a-fA-F0-9]{64})$", output, re.M)
    if len(values) != 1:
        raise RuntimeError("Expected one verified APK signer")
    return values[0].lower()


def require_match(actual, expected, label):
    if actual != expected:
        raise RuntimeError(f"{label} mismatch; stopping without clearing app data")


def album_state(xml):
    nodes = [node for node in ET.fromstring(xml).iter("node")
             if node.get("package") == PACKAGE]
    labels = {node.get("text", "") for node in nodes}
    if "The tracks on this release are not available." in labels:
        return "tracks-unavailable"
    if "Something went wrong" in labels:
        return "loading-error"
    return "spotify-visible-unconfirmed" if nodes else "spotify-not-visible"


def parse_android_sdk(output):
    value = output.strip(" \t\r\n")
    return int(value) if re.fullmatch(r"[1-9][0-9]{0,2}", value) else None


def parse_android_release(output):
    value = output.strip(" \t\r\n")
    return value if re.fullmatch(VERSION_NUMBER, value) else None


def parse_webview_version(output):
    # Only the selected provider is authoritative. Preferred/installed providers can differ.
    lines = [line.strip(" \t") for line in output.splitlines()]
    current = [line for line in lines if line.startswith("Current WebView package ")]
    if len(current) != 1:
        return None
    version = r"[0-9]{1,4}(?:\.[0-9]{1,8}){1,4}"
    package = r"[A-Za-z][A-Za-z0-9_]*(?:\.[A-Za-z][A-Za-z0-9_]*)+"
    match = re.fullmatch(re.escape(WEBVIEW_PREFIX) + rf"[ \t]+\({package},[ \t]+({version})\)", current[0])
    return match[1] if match else None


def capture_device_versions(adb, report):
    """Only allowlisted version scalars leave this function; unavailable outputs stay null."""
    def read(action, parse):
        try:
            return parse(run(adb + ["shell", *action], timeout=10))
        except (RuntimeError, OSError, subprocess.SubprocessError, UnicodeError):
            return None

    report["androidVersion"] = read(["getprop", "ro.build.version.release"], parse_android_release)
    report["androidSdk"] = read(["getprop", "ro.build.version.sdk"], parse_android_sdk)
    report["webViewVersion"] = read(["dumpsys", "webviewupdate"], parse_webview_version)
    present = (report["androidSdk"] is not None, report["webViewVersion"] is not None)
    report["deviceMetadata"] = "available" if all(present) else "partial" if any(present) else "unavailable"


def metadata_only(args, report):
    adb = [args.adb, "-s", args.serial]
    require_match(run(adb + ["get-state"], timeout=10).strip(), "device", "Device state")
    capture_device_versions(adb, report)
    return "collected" if report["deviceMetadata"] == "available" else report["deviceMetadata"]


def check(args, report):
    adb = [args.adb, "-s", args.serial]
    require_match(run(adb + ["get-state"]).strip(), "device", "Device state")
    report["playbackVerified"] = False
    capture_device_versions(adb, report)
    with tempfile.TemporaryDirectory(prefix="morphe-device-check-") as folder:
        candidate = Path(folder) / "candidate.apk"
        # Use the checked copy for installation, even if the supplied file changes.
        with args.apk.open("rb") as source, candidate.open("wb") as target:
            shutil.copyfileobj(source, target)
        report["candidateSha256"] = digest(candidate)
        require_match(report["candidateSha256"], args.sha256.lower(), "Candidate SHA-256")
        badging = run([args.aapt2, "dump", "badging", str(candidate)])
        match = re.search(r"^package: name='([^']+)' versionCode='(\d+)' versionName='([^']+)'", badging, re.M)
        if not match:
            raise RuntimeError("Cannot identify candidate package")
        require_match(match[1], PACKAGE, "Package")
        require_match(match[3], args.version, "Spotify version")
        report["version"] = match[3]
        report["versionCode"] = match[2]
        report["signerSha256"] = certificate(args.apksigner, candidate)
        paths = run(adb + ["shell", "pm", "path", PACKAGE]).splitlines()
        if len(paths) != 1 or not re.fullmatch(r"package:/data/app/[A-Za-z0-9_=/+.~\-]+/base\.apk", paths[0]):
            raise RuntimeError("Expected an existing single-APK Spotify install; split or absent installs need Manager")
        installed = Path(folder) / "installed.apk"
        run(adb + ["pull", paths[0][8:], str(installed)])
        report["previousSha256"] = digest(installed)
        require_match(certificate(args.apksigner, installed), report["signerSha256"], "Signing certificate")
        report["preflight"] = "passed"
        if args.install and report["previousSha256"] != report["candidateSha256"]:
            started = time.monotonic()
            result = run(adb + ["install", "-r", str(candidate)], timeout=180)
            if "Success" not in result.splitlines():
                raise RuntimeError("Android did not confirm installation")
            report["installSeconds"] = round(time.monotonic() - started, 2)
        paths = run(adb + ["shell", "pm", "path", PACKAGE]).splitlines()
        if len(paths) != 1 or not re.fullmatch(r"package:/data/app/[A-Za-z0-9_=/+.~\-]+/base\.apk", paths[0]):
            raise RuntimeError("Installed APK path changed unexpectedly")
        checksum = run(adb + ["shell", "sha256sum", paths[0][8:]]).split()[0]
        report["installedSha256"] = checksum
        report["candidateInstalled"] = checksum == report["candidateSha256"]
        if args.install or args.album_id:
            require_match(checksum, report["candidateSha256"], "Installed SHA-256")
        if args.album_id:
            run(adb + ["shell", "am", "start", "-W", "-a", "android.intent.action.VIEW",
                       "-d", "https://open.spotify.com/album/" + args.album_id, "-p", PACKAGE])
            time.sleep(3)
            remote_xml = "/data/local/tmp/morphe-device-check.xml"
            try:
                run(adb + ["shell", "rm", "-f", remote_xml])
                dumped = run(adb + ["shell", "uiautomator", "dump", remote_xml])
                if "UI hierchary dumped to:" not in dumped:
                    raise RuntimeError("Android did not produce a fresh UI snapshot")
                xml = run(adb + ["shell", "cat", remote_xml])
                report["albumObservation"] = album_state(xml)
            finally:
                run(adb + ["shell", "rm", "-f", remote_xml])


def main(argv=None):
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--serial", required=True, help="Explicit ADB target; never auto-selected")
    parser.add_argument("--metadata-only", action="store_true", help="Read Android/WebView versions without patching, installing or opening Spotify")
    parser.add_argument("--apk", type=Path)
    parser.add_argument("--sha256", help="Expected digest from artifact verification")
    parser.add_argument("--apksigner")
    parser.add_argument("--aapt2")
    parser.add_argument("--adb", default="adb")
    parser.add_argument("--version", help="Expected Spotify version (default: 9.2.4.2644)")
    parser.add_argument("--report", required=True, type=Path)
    parser.add_argument("--install", action="store_true", help="Update with install -r, preserving data")
    parser.add_argument("--album-id", help="Open a public album and report its visible error state")
    args = parser.parse_args(argv)
    artifact_args = ("apk", "sha256", "apksigner", "aapt2")
    if args.metadata_only:
        if any(getattr(args, key) is not None for key in (*artifact_args, "version", "album_id")) or args.install:
            parser.error("--metadata-only cannot be combined with artifact options, --install or --album-id")
    else:
        missing = ["--" + key for key in artifact_args if getattr(args, key) is None]
        if missing:
            parser.error("artifact verification requires " + ", ".join(missing))
        if not re.fullmatch(r"[0-9a-fA-F]{64}", args.sha256):
            parser.error("--sha256 must have 64 hexadecimal characters")
        if args.album_id and not re.fullmatch(r"[A-Za-z0-9]{22}", args.album_id):
            parser.error("--album-id must be a 22-character Spotify ID")
        if args.report.resolve() == args.apk.resolve():
            parser.error("--report must differ from --apk")
        if args.version is None:
            args.version = "9.2.4.2644"
    report = {"status": "failed", "installRequested": args.install, "playbackVerified": False}
    started = time.monotonic()
    try:
        if args.metadata_only:
            report["status"] = metadata_only(args, report)
        else:
            check(args, report)
            report["status"] = "passed"
    except (RuntimeError, OSError, subprocess.SubprocessError, ET.ParseError, UnicodeError) as error:
        report["error"] = str(error) if isinstance(error, RuntimeError) else type(error).__name__
    report["totalSeconds"] = round(time.monotonic() - started, 2)
    args.report.write_text(json.dumps(report, indent=2) + "\n")
    print(json.dumps(report, indent=2))
    return 0 if report["status"] in ("passed", "collected") else 1


if __name__ == "__main__":
    raise SystemExit(main())
