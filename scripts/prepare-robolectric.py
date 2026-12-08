"""Prepare the Android 33 and 35 test runtimes before Gradle starts Robolectric."""

import argparse
import hashlib
import os
from pathlib import Path
import tempfile
import time
from urllib.error import HTTPError, URLError
from urllib.request import urlopen

BASE = "https://repo.maven.apache.org/maven2/"
GROUP = Path("org/robolectric/android-all-instrumented")
# Robolectric 4.17's Android 33 and 35 coordinates, with Maven Central SHA-512 values.
ARTIFACTS = {
    "13-robolectric-9030017-i7": {
        "jar": "0ffcb15c867dcfd87e57b6eef601067de84d23db0e818f8ea8a6035745482a144e91eb65a7f532dd9614ce27eba67204b117b7185058c2aac074dcb26e62acc9",
        "pom": "c9df74b02f9ed13b1797ab0d4e3e8deae2a1d1d40cc4de8f22d318830de438c6bdccf1385b4f76e72585f523af3bfc474de485dd47cd9e3aa4673dc468833a0f",
    },
    "15-robolectric-13954326-i7": {
        "jar": "5fc64ffccf4788154162686b3966ddd63abea8326542c465e2a7f0129fc92770d0e1e8ddcfabd7f1500e491ec02e3b4104b9e51b61fccd9cf08006c9dc02987c",
        "pom": "e16eb42ba12b823ede906bec317f73688c58d05ebc7f6f4c39ff555c08926515aac59dbddddd888b87c85a022d756d6aa1520cc0276e2adee2caf946ad79e659",
    },
}


def digest(file):
    with file.open("rb") as contents:
        return hashlib.file_digest(contents, "sha512").hexdigest()


def stage(repo, relative, expected, check_only):
    file = repo / relative
    if file.is_file() and digest(file) == expected:
        print(f"Verified cached {file.name}", flush=True)
        return
    if check_only:
        raise RuntimeError(f"Missing or unverified cached artifact: {file.name}")
    file.parent.mkdir(parents=True, exist_ok=True)
    url = BASE + relative.as_posix()
    for attempt in range(4):
        tmp = None
        try:
            deadline = time.monotonic() + 70
            with urlopen(url, timeout=20) as response, tempfile.NamedTemporaryFile(
                dir=file.parent, delete=False
            ) as output:
                tmp = Path(output.name)
                total = 0
                while block := response.read1(1024 * 1024):
                    if time.monotonic() >= deadline:
                        raise TimeoutError(f"Maven artifact exceeded its download deadline: {file.name}")
                    total += len(block)
                    if total > 256 * 1024 * 1024:
                        raise RuntimeError(f"Oversized Maven artifact: {file.name}")
                    output.write(block)
            if digest(tmp) != expected:
                raise RuntimeError(f"Maven artifact checksum mismatch: {file.name}")
            os.replace(tmp, file)
            print(f"Prepared {file.name}", flush=True)
            return
        except (URLError, TimeoutError, ConnectionError) as error:
            if attempt == 3 or (
                isinstance(error, HTTPError) and error.code not in {408, 429, 500, 502, 503, 504}
            ):
                raise
            delay = (5, 15, 30)[attempt]
            if isinstance(error, HTTPError) and (retry := error.headers.get("Retry-After")):
                if retry.isdecimal():
                    # Bound the wait even if an upstream service asks for a longer deferral.
                    delay = min(30, max(delay, int(retry[:8])))
            print(f"{file.name}: {error}; retry after {delay}s", flush=True)
            time.sleep(delay)
        finally:
            if tmp is not None:
                tmp.unlink(missing_ok=True)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--check-only", action="store_true")
    args = parser.parse_args()
    repo = Path.home() / ".m2" / "repository"
    for version, files in ARTIFACTS.items():
        for extension, expected in files.items():
            relative = GROUP / version / f"android-all-instrumented-{version}.{extension}"
            stage(repo, relative, expected, args.check_only)


if __name__ == "__main__":
    main()
