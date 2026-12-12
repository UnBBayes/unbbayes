"""Part of the SourceForge files mirror (#190); see inventory.py for the steps."""
import os
# Create GitHub releases from plan.json and upload verified files. Idempotent: existing tags,
# releases and assets are kept. Usage: python3 -I mirror.py [--dry-run] [tag ...]
import json, subprocess, sys, os, urllib.parse
S=os.path.join(os.environ.get("SFFILES_DIR","sourceforge-files"),"")  # work folder, outside the repository
# MIRROR_REPO points the run at a scratch repository first (#194 review, item 5).
REPO=os.environ.get("MIRROR_REPO","UnBBayes/unbbayes"); MIRROR_DATE="2026-12-04"
LOG=S+"mirror-log.tsv"  # one line per release: tag, release URL (the run is resumable; the log is the record)
TAG_MESSAGE=("Legacy SourceForge file, imported 2026-12, nearest SVN commit. The commit is matched by an "
             "imported SVN tag or by the file date, so it approximates the build source; see the release notes.")
plan=json.load(open(S+"plan.json")); ver=json.load(open(S+"verify.json"))
args=[a for a in sys.argv[1:] if not a.startswith("--")]; DRY="--dry-run" in sys.argv
def gh(*a, ok404=False, inp=None):
    r=subprocess.run(["gh","api",*a],capture_output=True,text=True,input=inp)
    if r.returncode!=0:
        if ok404 and ("404" in r.stderr or "Not Found" in r.stdout): return None
        raise SystemExit(f"gh api {a[:3]} failed: {r.stderr}{r.stdout}")
    return json.loads(r.stdout) if r.stdout.strip() else {}
def hsize(n): return f"{n:,} bytes"
# which release holds each folder README, for cross-links
holder={x["path"]:r["tag"] for r in plan for x in r["files"]}
def body(r):
    o=[f"Mirrored from SourceForge on {MIRROR_DATE}.","",
       f"Original location: <https://sourceforge.net/projects/unbbayes/files/{urllib.parse.quote(os.path.dirname(r['files'][0]['path']).lstrip('/'))}/>",""]
    if r["commit_how"]=="svn-tag":
        o.append(f"The tag points at the commit of the imported SVN tag `svn/tags/{r['svn_tag']}` (`{r['commit'][:9]}`), see `docs/project/svn-history.md`.")
    elif r["commit_how"]=="earliest":
        o.append(f"No SVN tag matches this release, and the file ({r['files'][0]['date'][:10]}) is older than the SVN history. "
                 f"The tag is an annotated tag on the first commit of `main` (`{r['commit'][:9]}`, SVN r{r['svn_rev']}, {r['commit_date'][:10]}). It does not mark the source of this build.")
    else:
        o.append(f"No SVN tag matches this release. The tag is an annotated tag on the commit of `main` (core, `trunk/UnBBayes`) whose SVN revision is the latest one "
                 f"at or before the file date {r['files'][0]['date'][:10]}: `{r['commit'][:9]}`, SVN r{r['svn_rev']}, {r['commit_date'][:10]}. "
                 "It is an approximation of the source of this build, not a recorded release point.")
    o+=["","This is a legacy release, kept for reference. For the current version see the [latest release](https://github.com/UnBBayes/unbbayes/releases/latest) or build `main`."]
    o+=["","| File | Original date (UTC) | Size | SHA-256 | SourceForge |","|---|---|---|---|---|"]
    for x in r["files"]:
        v=ver.get(x["path"],{})
        status="" if v.get("ok") else " (not mirrored: checksum mismatch)"
        o.append(f"| `{x['asset']}`{status} | {x['date'].replace(' UTC','')} | {hsize(x['size'])} | `{x['sha256']}` | [{x['path'].lstrip('/')}]({x['download_url']}) |")
    # SourceForge publishes MD5 and SHA-1; list them so people can compare with the old mirror.
    o+=["","SourceForge's own checksums:","","| File | MD5 | SHA-1 |","|---|---|---|"]
    o+=[f"| `{x['asset']}` | `{x['md5']}` | `{x['sha1']}` |" for x in r["files"]]
    o+=["","`SHA256SUMS.txt` lists the SHA-256 of every file (`shasum -a 256 -c SHA256SUMS.txt`)."]
    o+=["","Each file was downloaded from SourceForge and its size, MD5, SHA-1 and SHA-256 were checked against the values SourceForge publishes before upload. "
        "Asset names are the SourceForge file names, with spaces replaced by `_`; names that would clash are prefixed with their folder.",
        "","Part of the SourceForge to GitHub move (#187, #190). SourceForge stays available as a mirror: <https://sourceforge.net/projects/unbbayes/files/>."]
    return "\n".join(o)
def sha256sums(r):
    """The SHA256SUMS.txt asset of a release, in `shasum -a 256` format, sorted by file name."""
    return "".join(f"{x['sha256']}  {x['asset']}\n" for x in sorted(r["files"],key=lambda x:x["asset"]))
def ensure_annotated_tag(tag, commit):
    """Create refs/tags/<tag> as an annotated tag on commit (a tag object with TAG_MESSAGE)."""
    obj=gh(f"repos/{REPO}/git/tags","--input","-",inp=json.dumps(
        {"tag":tag,"message":TAG_MESSAGE,"object":commit,"type":"commit"}))
    gh(f"repos/{REPO}/git/refs","--input","-",inp=json.dumps({"ref":f"refs/tags/{tag}","sha":obj["sha"]}))
def log(tag, url):
    with open(LOG,"a") as f: f.write(f"{tag}\t{url}\n")
done=[]
for r in plan:
    if args and r["tag"] not in args: continue
    tag=r["tag"]
    ver=json.load(open(S+"verify.json"))
    if not all(ver.get(x["path"],{}).get("ok") for x in r["files"]) and "--allow-partial" not in sys.argv:
        print("not all files verified yet, skipping",tag); continue
    ref=gh(f"repos/{REPO}/git/ref/tags/{tag}",ok404=True)
    if ref is None:
        print("create annotated tag",tag,"at",r["commit"][:9])
        if not DRY: ensure_annotated_tag(tag,r["commit"])
    else:
        sha=ref["object"]["sha"]
        if ref["object"]["type"]=="tag": sha=gh(f"repos/{REPO}/git/tags/{sha}")["object"]["sha"]
        if sha!=r["commit"]: print("WARNING tag",tag,"exists at",sha,"not",r["commit"])
    rel=gh(f"repos/{REPO}/releases/tags/{tag}",ok404=True)
    if rel is None:
        print("create release",tag)
        if DRY: continue
        # Pre-release and never latest: the legacy entries stay out of the way of the current release.
        payload={"tag_name":tag,"name":r["title"],"body":body(r),"draft":False,"prerelease":True,"make_latest":"false"}
        rel=gh(f"repos/{REPO}/releases","--input","-",inp=json.dumps(payload))
    else:
        print("release exists",tag)
    have={a["name"]:a for a in rel.get("assets",[])}
    for x in r["files"]:
        v=ver.get(x["path"],{})
        if x["asset"] in have:
            a=have[x["asset"]]
            if a["size"]!=x["size"] or a["state"]!="uploaded": print("WARNING asset",tag,x["asset"],a["size"],a["state"])
            else: print("  asset exists",x["asset"])
            continue
        if not v.get("ok"): print("  SKIP (not verified)",x["asset"]); continue
        print("  upload",x["asset"],x["size"])
        if DRY: continue
        url=f"https://uploads.github.com/repos/{REPO}/releases/{rel['id']}/assets?name={urllib.parse.quote(x['asset'])}"
        a=gh("-X","POST",url,"-H","Content-Type: application/octet-stream","--input",v["local"])
        if a.get("size")!=x["size"]: print("WARNING uploaded size",a.get("size"))
    if "SHA256SUMS.txt" not in have:
        print("  upload SHA256SUMS.txt")
        if not DRY:
            sums=S+"SHA256SUMS-"+tag.replace("/","_")+".txt"
            open(sums,"w").write(sha256sums(r))
            url=f"https://uploads.github.com/repos/{REPO}/releases/{rel['id']}/assets?name=SHA256SUMS.txt"
            gh("-X","POST",url,"-H","Content-Type: text/plain","--input",sums)
    if not DRY: log(tag,rel.get("html_url",""))
    done.append(tag)
print("done",len(done))
