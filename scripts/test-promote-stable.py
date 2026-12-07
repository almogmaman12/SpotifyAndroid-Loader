import unittest
import importlib.util
from pathlib import Path
spec=importlib.util.spec_from_file_location("promotion",Path(__file__).with_name("promote-stable.py"))
m=importlib.util.module_from_spec(spec);spec.loader.exec_module(m)
class PromotionTest(unittest.TestCase):
    def setUp(self):
        self.repo="owner/repo";self.version="1.9.2"
        self.beta={"version":self.version,"created_at":"2026-12-07T00:00:00","download_url":f"https://github.com/{self.repo}/releases/download/v{self.version}-loader/patches-{self.version}.mpp","signature_download_url":""}
    def promote(self,current=None,version=None,evidence="Device matrix reported PASS"):
        return m.promote(self.beta,current,version or self.version,self.repo,evidence,"a"*64)
    def test_same_artifact_only_and_stable_monotonic(self):
        manifest,record=self.promote()
        self.assertEqual(manifest["download_url"],self.beta["download_url"])
        self.assertEqual(record["artifact_sha256"],"a"*64)
        for current in [{"version":"1.9.2"},{"version":"2.0.0"}]:
            with self.assertRaises(ValueError):self.promote(current)
        with self.assertRaises(ValueError):self.promote(version="1.9.1")
        with self.assertRaises(ValueError):self.promote(evidence="")
    def test_no_developer_artifact_promotion(self):
        self.beta["download_url"]=self.beta["download_url"].replace("-loader/","-loader-dev/")
        with self.assertRaises(ValueError):self.promote()
if __name__=="__main__":unittest.main()
