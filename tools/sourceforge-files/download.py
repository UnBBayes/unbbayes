"""Part of the SourceForge files mirror (#190); see inventory.py for the steps."""
import os
import json, hashlib, os, subprocess, sys, time
S=os.path.join(os.environ.get("SFFILES_DIR","sourceforge-files"),"")  # work folder, outside the repository
plan=json.load(open(S+"plan.json"))
res={}
if os.path.exists(S+"verify.json"): res=json.load(open(S+"verify.json"))
def hashes(p):
    h={"md5":hashlib.md5(),"sha1":hashlib.sha1(),"sha256":hashlib.sha256()}
    with open(p,"rb") as f:
        for b in iter(lambda:f.read(1<<20),b""):
            for x in h.values(): x.update(b)
    return {k:v.hexdigest() for k,v in h.items()}
import threading
from concurrent.futures import ThreadPoolExecutor
lock=threading.Lock()
def one(r,x):
        d=S+"dl/"+r["tag"]; os.makedirs(d,exist_ok=True)
        p=os.path.join(d,x["asset"]); h={}
        ok=False
        for attempt in range(4):
            if not (os.path.exists(p) and os.path.getsize(p)==x["size"]):
                subprocess.run(["curl","-sfL","--retry","3","--max-time","1200","-o",p+".part",x["download_url"]])
                if os.path.exists(p+".part"): os.replace(p+".part",p)
            if os.path.exists(p):
                h=hashes(p); sz=os.path.getsize(p)
                ok= sz==x["size"] and h["md5"]==x["md5"] and h["sha1"]==x["sha1"] and (not x["sha256"] or h["sha256"]==x["sha256"])
                if ok: break
                os.remove(p)
            time.sleep(5)
        with lock:
            res[x["path"]]={"tag":r["tag"],"asset":x["asset"],"ok":ok,"local":p,**(h if ok else {})}
            print(r["tag"],x["asset"],"OK" if ok else "MISMATCH",flush=True)
            json.dump(res,open(S+"verify.json","w"),indent=1)
def safe(r,x):
    try: one(r,x)
    except Exception as e: print("ERROR",r["tag"],x["asset"],repr(e),flush=True)
with ThreadPoolExecutor(8) as ex:
    for r in plan:
        for x in r["files"]:
            if res.get(x["path"],{}).get("ok") and os.path.exists(res[x["path"]]["local"]): continue
            ex.submit(safe,r,x)
print("DONE",sum(v["ok"] for v in res.values()),len(res))
