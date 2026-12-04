"""Mirror the SourceForge files area to GitHub Releases (#190).

Run from the repository root, with SFFILES_DIR set to a work folder outside the repository:
  python3 -I tools/sourceforge-files/inventory.py "$SFFILES_DIR/inventory.json"  # crawl SourceForge
  python3 -I tools/sourceforge-files/plan.py      # plan.json: file -> release, tag target (needs origin/main, svn/tags/*)
  python3 -I tools/sourceforge-files/download.py  # download and check MD5/SHA-1/SHA-256 into $SFFILES_DIR/dl/<tag>/
  python3 -I tools/sourceforge-files/mirror.py [--dry-run] [tag ...]  # create releases, upload assets (gh, needs release rights)
Every step can be re-run: verified downloads, existing releases and existing assets are skipped.
Downloaded files are data only: nothing here opens or runs them.
"""
import json, re, sys, time, urllib.parse, subprocess
import xml.etree.ElementTree as ET
BASE = "https://sourceforge.net/projects/unbbayes/files/"
def get(url):
    for i in range(5):
        r = subprocess.run(["curl","-sfL","--max-time","60",url],capture_output=True)
        if r.returncode==0: return r.stdout.decode("utf-8","replace")
        time.sleep(3)
    raise SystemExit("fail "+url)
def q(p): return urllib.parse.quote(p)
files=[]; folders=[]
def walk(path):
    folders.append(path)
    html=get(BASE+q(path)+("/" if path else ""))
    m=re.search(r"net\.sf\.files = (\{.*?\});\s*\n",html)
    data=json.loads(m.group(1)) if m else {}
    dates={}
    for name,abbr in re.findall(r'<tr title="([^"]*)" class="file[^"]*">.*?<abbr title="([^"]+)">',html,re.S):
        dates[name]=abbr
    # RSS for exact size and date
    rss={}
    if any(v["type"]=="f" for v in data.values()):
        x=get("https://sourceforge.net/projects/unbbayes/rss?path=/"+q(path))
        root=ET.fromstring(x.encode())
        ns={"media":"http://video.search.yahoo.com/mrss/"}
        for it in root.iter("item"):
            t=it.findtext("title"); mc=it.find("media:content",ns)
            rss[t]={"size":int(mc.get("filesize")) if mc is not None and mc.get("filesize") else None,"pubDate":it.findtext("pubDate")}
    for name,v in data.items():
        full=v["full_path"]
        if v["type"]=="d": walk(full)
        else:
            r=rss.get("/"+full)
            if r is None:
                x=get("https://sourceforge.net/projects/unbbayes/rss?path=/"+q(full))
                rt=ET.fromstring(x.encode()); r={}
                for it in rt.iter("item"):
                    if it.findtext("title")=="/"+full:
                        mc=it.find("{http://video.search.yahoo.com/mrss/}content")
                        r={"size":int(mc.get("filesize")) if mc is not None and mc.get("filesize") else None,"pubDate":it.findtext("pubDate")}
            files.append({"path":"/"+full,"name":name,"folder":"/"+path,"size":r.get("size"),
              "date":dates.get(name) or r.get("pubDate"),"rss_date":r.get("pubDate"),
              "md5":v["md5"],"sha1":v["sha1"],"sha256":v["sha256"],"downloads":v["downloads"],
              "download_url":v["download_url"]})
walk("")
tot=sum(f["size"] or 0 for f in files)
out={"generated":time.strftime("%Y-%m-%dT%H:%M:%SZ",time.gmtime()),"source":BASE,"folders":["/"+f for f in folders],
     "file_count":len(files),"total_bytes":tot,"missing_size":[f["path"] for f in files if f["size"] is None],"files":files}
json.dump(out,open(sys.argv[1],"w"),indent=1)
print(len(files),tot,len(out["missing_size"]))
