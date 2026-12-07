"""Build a stable manifest from an existing beta manifest; no download/publish here."""
import argparse
import datetime
import json
import re
from pathlib import Path

VERSION = re.compile(r"[0-9]+\.[0-9]+\.[0-9]+")
REPO = re.compile(r"[A-Za-z0-9-]+/[A-Za-z0-9_.-]+")
def ver(value):
    if not isinstance(value, str) or not VERSION.fullmatch(value):
        raise ValueError("Expected an explicit numeric version")
    return tuple(map(int, value.split(".")))

def promote(beta, current, version, repo, evidence, artifact_sha):
    if not REPO.fullmatch(repo) or not re.fullmatch(r"[0-9a-f]{64}", artifact_sha):
        raise ValueError("Invalid repository or artifact digest")
    if not isinstance(evidence, str) or not (10 <= len(evidence.strip()) <= 1000):
        raise ValueError("Record device validation evidence before promotion")
    target = ver(version)
    if ver(beta["version"]) != target:
        raise ValueError("Requested version must match the published beta manifest")
    expected = f"https://github.com/{repo}/releases/download/v{version}-loader/patches-{version}.mpp"
    if beta["download_url"] != expected:
        raise ValueError("Only the matching beta release may be promoted")
    if current is not None and target <= ver(current["version"]):
        raise ValueError("Stable version must increase")
    manifest = dict(beta)
    manifest["created_at"] = datetime.datetime.now(datetime.timezone.utc).strftime("%Y-%m-%dT%H:%M:%S")
    manifest["description"] = "SpotifyAndroid Loader stable " + version
    record = {"version":version,"artifact_sha256":artifact_sha,"device_validation_reported_by_maintainer":evidence.strip(),"promoted_at":manifest["created_at"]}
    return manifest, record

def main():
    parser=argparse.ArgumentParser()
    parser.add_argument("--version",required=True)
    parser.add_argument("--repo",required=True)
    parser.add_argument("--evidence",required=True)
    parser.add_argument("--sha256",required=True)
    parser.add_argument("--validated-report",type=Path,required=True,help="Output of the exact beta validation-report gate")
    args=parser.parse_args()
    beta=json.loads(Path("beta-bundle.json").read_text())
    path=Path("stable-bundle.json")
    current=json.loads(path.read_text()) if path.exists() else None
    manifest,record=promote(beta,current,args.version,args.repo,args.evidence,args.sha256)
    verified=json.loads(args.validated_report.read_text())
    if verified.get("version")!=args.version or verified.get("patchSha256")!=args.sha256 or not re.fullmatch(r"[0-9a-f]{40}",verified.get("sourceCommit","")) or not re.fullmatch(r"[0-9a-f]{64}",verified.get("reportSha256","")) or not re.fullmatch(r"[0-9a-f]{64}",verified.get("manifestSha256","")):
        raise ValueError("Validated report does not match the beta artifact")
    record["validated_device_report"]=verified
    path.write_text(json.dumps(manifest,indent=2)+"\n")
    Path("stable-validation.json").write_text(json.dumps(record,indent=2)+"\n")
if __name__=="__main__":main()
