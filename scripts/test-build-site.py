import importlib.util
import tempfile
import unittest
from pathlib import Path
spec=importlib.util.spec_from_file_location("build_site",Path(__file__).with_name("build-site.py"))
module=importlib.util.module_from_spec(spec);spec.loader.exec_module(module)
class SiteTest(unittest.TestCase):
    def test_exact_allowlist(self):
        with tempfile.TemporaryDirectory() as tmp:
            dest=module.build(output=Path(tmp)/"site")
            self.assertEqual(set(p.name for p in dest.iterdir()),set(module.FILES)|{".nojekyll"})
            with self.assertRaises(ValueError):module.build(output=dest)
    def test_no_active_content_or_unknown_local_anchor(self):
        with tempfile.TemporaryDirectory() as tmp:
            root=Path(tmp);(root/"docs").mkdir()
            for name in module.FILES:(root/"docs"/name).write_text("test")
            (root/"docs"/"index.html").write_text('<a href="#missing">Missing</a>')
            with self.assertRaises(ValueError):module.build(root,root/"out")
            (root/"docs"/"index.html").write_text('<script>alert(1)</script>')
            with self.assertRaises(ValueError):module.build(root,root/"out")
if __name__=="__main__":unittest.main()
