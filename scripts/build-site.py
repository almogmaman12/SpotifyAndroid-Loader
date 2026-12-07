"""Build only explicitly approved public website files; never copy the repository or APKs."""
import argparse
from pathlib import Path
import shutil
from html.parser import HTMLParser

FILES=("index.html","api.html","site.css")
ROOT=Path(__file__).resolve().parent.parent
class Page(HTMLParser):
    def __init__(self):
        super().__init__();self.ids=set();self.links=[]
    def handle_starttag(self,tag,attrs):
        a=dict(attrs)
        if "id" in a:
            if a["id"] in self.ids:raise ValueError("Duplicate HTML id")
            self.ids.add(a["id"])
        if tag in {"script","iframe","object","embed","form"}:raise ValueError("Unexpected active HTML content")
        if any(k.startswith("on") for k in a):raise ValueError("Unexpected inline event handler")
        for k in ("href","src"):
            if k in a:self.links.append(a[k])

def build(root=ROOT,output=None):
    root=root.resolve()
    output=Path(output or root/"_site").resolve()
    if output.exists():raise ValueError("Output directory must not exist")
    pages={}
    for name in FILES:
        path=root/"docs"/name
        if not path.is_file() or path.is_symlink() or path.resolve()!=path:raise ValueError("Missing or linked website source")
        if name.endswith(".html"):
            page=Page();page.feed(path.read_text(encoding="utf8"));pages[name]=page
    for name,page in pages.items():
        for link in page.links:
            if link.startswith("https://github.com/"):continue
            if link.startswith("#"):
                if link[1:] not in page.ids:raise ValueError("Unknown local anchor: "+link)
            elif link not in FILES:raise ValueError("Unexpected website link: "+link)
    output.mkdir(parents=True)
    for name in FILES:shutil.copyfile(root/"docs"/name,output/name)
    (output/".nojekyll").write_text("")
    return output

if __name__=="__main__":
    parser=argparse.ArgumentParser()
    parser.add_argument("--output",default=str(ROOT/"_site"))
    args=parser.parse_args();print(build(output=args.output))
