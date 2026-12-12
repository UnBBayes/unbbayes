"""Part of the SourceForge files mirror (#190); see inventory.py for the steps."""
import os
import json, sys, re, subprocess, datetime as dt
S=os.path.join(os.environ.get("SFFILES_DIR","sourceforge-files"),"")  # work folder, outside the repository
inv=json.load(open(S+"inventory.json"))
PF="/UnBBayes Plugin Framework"
PN=PF+"/Plugins/Probabilistic Networks"
# (tag, title, kind) by explicit path -> tag
R={}
def add(tag,title,*paths,asset_names=None,svn_tag=None):
    R.setdefault(tag,{"tag":tag,"title":title,"files":[],"svn_tag":svn_tag})
    for p in paths:
        R[tag]["files"].append({"path":p,"asset":(asset_names or {}).get(p)})
C=PF+"/Core"
add("core-4.22.18","UnBBayes core 4.22.18",C+"/4.22.X/unbbayes-4.22.18-dist.zip",C+"/4.22.X/README.txt")
add("core-4.22.19-snapshot-20230607","UnBBayes core 4.22.19-SNAPSHOT 2023-06-07",C+"/SNAPSHOTS/unbbayes-4.22.19-SNAPSHOT-20230607-dist.zip",C+"/SNAPSHOTS/README.txt")
add("core-4.22.19-snapshot-20230206","UnBBayes core 4.22.19-SNAPSHOT 2023-02-06",C+"/SNAPSHOTS/unbbayes-4.22.19-SNAPSHOT-20230206-dist.zip")
add("core-4.21.18","UnBBayes core 4.21.18",C+"/4.21.X/unbbayes-4.21.18-dist.zip",C+"/4.21.X/README.txt")
add("core-4.21.15","UnBBayes core 4.21.15",C+"/4.21.X/unbbayes-4.21.15-dist.zip")
add("core-4.18.10","UnBBayes core 4.18.10",C+"/4.18.X/unbbayes-4.18.10-dist.zip",C+"/4.18.X/README.txt")
add("core-4.17.8","UnBBayes core 4.17.8",C+"/4.17.X/unbbayes-4.17.8-dist.zip",C+"/4.17.X/README.txt")
add("core-4.11.4","UnBBayes core 4.11.4",C+"/4.11.4/unbbayes-4.11.4-dist.zip",C+"/4.11.4/README.txt")
add("core-4.10.5","UnBBayes core 4.10.5",C+"/4.10.X/unbbayes-4.10.5.zip",C+"/4.10.X/README.txt")
add("core-4.10.4","UnBBayes core 4.10.4",C+"/4.10.X/unbbayes-4.10.4.zip")
add("core-4.9.3","UnBBayes core 4.9.3",C+"/4.9.3/unbbayes-4.9.3.zip",C+"/4.9.3/README.txt")
add("core-4.0.0","UnBBayes core 4.0.0",C+"/4.0.0/unbbayes-4.0.0.zip",C+"/4.0.0/RELEASE.txt")
M=PF+"/misc"
add("misc-jpf-1.5","JPF 1.5 (Java Plug-in Framework) jar used by UnBBayes",M+"/jpf-1.5.jar",M+"/README.txt",M+"/older/jpf-1.5.jar",
    asset_names={M+"/older/jpf-1.5.jar":"jpf-1.5-older-20210409.jar"})
SB=PN+"/SBN/unofficial versions/0.1.1-SNAPSHOT-20230828"
add("plugin-sbn-0.1.1-snapshot-20230828","SBN plug-in 0.1.1-SNAPSHOT 2023-08-28 (unofficial)",SB+"/plugin/unbbayes.prs.sbn.plugin-0.1.1-SNAPSHOT-dist.zip",
    SB+"/CLI/unbbayes.prs.sbn.cli-0.1.1-SNAPSHOT-jar-with-dependencies.jar",SB+"/README.txt",SB+"/CLI/README.TXT",asset_names={SB+"/CLI/README.TXT":"CLI-README.TXT"})
add("plugin-medg-0.0.1","MEDG plug-in 0.0.1",PN+"/MEDG/0.X.X/unbbayes.prs.medg-0.0.1-dist.zip",PN+"/MEDG/0.X.X/README.txt")
add("plugin-mln-1.0.0","MLN plug-in 1.0.0",PN+"/MLN/1.0.0/unbbayes.prs.mln-1.0.0-dist.zip",PN+"/MLN/1.0.0/README.txt",PN+"/MLN/README.txt",
    asset_names={PN+"/MLN/README.txt":"MLN-README.txt"})
P2=PN+"/MEBN/PR-OWL2"
add("plugin-prowl2-1.2.7","PR-OWL 2 plug-in 1.2.7 (unofficial)",P2+"/1.2.X/unofficial_versions/unbbayes.gui.mebn.ontology.protege-1.2.7-dist.zip",P2+"/1.2.X/unofficial_versions/README.txt")
add("plugin-prowl2-1.2.5","PR-OWL 2 plug-in 1.2.5",P2+"/1.2.X/unbbayes.gui.mebn.ontology.protege-1.2.5-dist.zip",P2+"/1.2.X/README.txt")
add("plugin-prowl2-1.1.4-alpha","PR-OWL 2 plug-in 1.1.4-ALPHA",P2+"/1.1.X/unbbayes.gui.mebn.ontology.protege-1.1.4-ALPHA.zip",P2+"/1.1.X/README.txt")
add("plugin-prowl2-1.1.3-alpha","PR-OWL 2 plug-in 1.1.3-ALPHA",P2+"/1.1.X/unbbayes.gui.mebn.ontology.protege-1.1.3-ALPHA.zip")
add("plugin-prowl2-1.1.1-alpha","PR-OWL 2 plug-in 1.1.1-ALPHA",P2+"/1.1.X/unbbayes.gui.mebn.ontology.protege-1.1.1-ALPHA.zip")
ME=PN+"/MEBN"
add("plugin-mebn-1.18.14","MEBN plug-in 1.18.14",ME+"/1.18.X/unbbayes.prs.mebn-1.18.14-dist.zip",ME+"/1.18.X/README.txt",ME+"/1.18.X/simpleSoftEvidence.doc",svn_tag="unbbayes.prs.mebn-1.18.14")
add("plugin-mebn-1.14.13","MEBN plug-in 1.14.13",ME+"/1.14.X/unbbayes.prs.mebn-1.14.13-dist.zip",ME+"/1.14.X/README.txt",ME+"/1.14.X/Tutorial_MEBN_SimpleVehicleID.pdf")
add("plugin-mebn-1.13.11","MEBN plug-in 1.13.11",ME+"/1.13.X/unbbayes.prs.mebn-1.13.11-dist.zip",ME+"/1.13.X/README.txt")
add("plugin-mebn-1.13.10","MEBN plug-in 1.13.10",ME+"/1.13.X/unbbayes.prs.mebn-1.13.10-dist.zip")
add("plugin-mebn-1.11.9","MEBN plug-in 1.11.9",ME+"/1.11.9/unbbayes.prs.mebn-1.11.9.zip",ME+"/1.11.9/README.txt")
add("plugin-prm-0.1.1-alpha","PRM plug-in 0.1.1-ALPHA",PN+"/PRM/0.1.1-ALPHA/unbbayes.prs.prm-0.1.1-ALPHA.zip",PN+"/PRM/0.1.1-ALPHA/README.txt")
add("plugins-2014-09-18","OOBN 1.3.2 and MSBN 1.1.1 plug-ins (2014-09-18)",PN+"/OOBN/1.3.X/unbbayes.prs.oobn-1.3.2-dist.zip",PN+"/MSBN/1.1.X/unbbayes.prs.msbn-1.1.1-dist.zip",PF+"/Plugins/README.txt",
    asset_names={PF+"/Plugins/README.txt":"Plugins-README.txt"})
N=PF+"/Plugins"
add("plugins-2017-08-25","Noisy-MAX plug-ins (2017-08-25)",N+"/ICI/0.1.X/unbbayes.prs.bn.inference.extension.NoisyMax-0.1.1-dist.zip",N+"/ICI/0.0.X/unbbayes.prs.bn.inference.extension.NoisyMax-0.0.1-dist.zip",N+"/Inference/MEBN/unbbayes.prs.mebn.ssbn.noisymax-0.0.1-dist.zip")
add("plugin-learning-1.2.2","Learning plug-in 1.2.2",N+"/Learning/1.2.X/unbbayes.learning-1.2.2-dist.zip",N+"/Learning/1.2.X/README.txt")
add("plugin-learning-1.2.1","Learning plug-in 1.2.1",N+"/Learning/1.2.X/unbbayes.learning-1.2.1-dist.zip")
add("plugin-umpst-1.1.1","UMP-ST plug-in 1.1.1",N+"/Modelling/UMPST/1.1.1/unbbayes.model.umpst-1.1.1-dist.zip")
add("plugin-umpst-1.0.1","UMP-ST plug-in 1.0.1",N+"/Modelling/UMPST/1.0.1/unbbayes.model.umpst-1.0.1-dist.zip")
add("plugin-umpst-1.0.0","UMP-ST plug-in 1.0.0",N+"/Modelling/UMPST/1.0.0/unbbayes.model.umpst-1.0.0-dist.zip",N+"/Modelling/UMPST/1.0.0/README.txt")
add("plugins-2010-03-23","Plug-ins released with core 4.0.0 (2010-03-23)",
    ME+"/1.4.0/unbbayes.prs.mebn-1.4.0.zip",PN+"/OOBN/1.3.X/unbbayes.prs.oobn-1.3.0.zip",PN+"/OOBN/Resources/Japanese/1.1.0/unbbayes.oobn.resources.ja-1.1.0.zip",
    PN+"/MSBN/1.1.X/unbbayes.prs.msbn-1.1.0.zip",N+"/Learning/1.1.1/unbbayes.learning-1.1.1.zip",N+"/Learning/Incremental/1.2.0/unbbayes.learning.incrementalLearning-1.2.0.zip",
    N+"/Simulation/Monte Carlo/1.1.0/unbbayes.simulation.montecarlo.sampling-1.1.0.zip",N+"/Simulation/Likelihood Weighting/1.1.0/unbbayes.simulation.likelihoodweighting.inference-1.1.0.zip",
    N+"/Simulation/Gibbs/1.1.0/unbbayes.simulation.sampling.GibbsSampling-1.1.0.zip",N+"/Metaphor/Medical/1.1.0/unbbayes.metaphor-1.1.0.zip",
    N+"/Metaphor/Afin/1.2.0/unbbayes.metaphor.afin-1.2.0.zip",N+"/Data Mining/1.1.0/unbbayes.datamining-1.1.0.zip")
add("plugins-docs","Plug-in tutorials and notes",P2+"/VehicleIDPO Tutorial_120304_v7.pdf",P2+"/README.txt",P2+"/PR-OWL_2_Tutorial_Patient_Diagnosis.pdf",
    N+"/Simulation/Monte Carlo/UnBBayesMonteCarloSamplingTutorial.pdf",N+"/Simulation/Monte Carlo/UnBBayesMonteCarloSamplingTutorial.odt",
    asset_names={P2+"/README.txt":"PR-OWL2-README.txt"})
F="/UnBBayes Framework"
add("framework-3.52.7-beta","UnBBayes Framework 3.52.7-BETA",F+"/3.52.7-BETA/unbbayes-3.52.7-BETA.zip",F+"/3.52.7-BETA/RELEASE.txt",svn_tag="Release-3-52-7-20090911-01")
add("framework-3.27.9-beta","UnBBayes Framework 3.27.9-BETA",F+"/3.27.9-BETA/unbbayes-3.27.9-BETA.zip")
add("framework-3.8.3-beta","UnBBayes Framework 3.8.3-BETA",F+"/3.8.3-BETA/unbbayes-3.8.3-BETA.zip")
add("framework-3.3.29-beta","UnBBayes Framework 3.3.29-BETA (SourceForge folder 3.4.29-BETA)",F+"/3.4.29-BETA/unbbayes-3.3.29-BETA.zip",F+"/3.4.29-BETA/UnBBayesEvaluationForm.rtf",svn_tag="Release-3-3-29-20080520-01")
add("framework-3.0.1-alpha","UnBBayes Framework 3.0.1-ALPHA",F+"/3.0.1-ALPHA/unbbayes-3.0.1-ALPHA-dist.zip",F+"/3.0.1-ALPHA/UnBBayesEvaluationForm.odt")
add("framework-2.1","UnBBayes Framework 2.1",F+"/2.1/UnBBayes.zip")
add("api-2.2","UnBBayes API 2.2",            "/UnBBayes API/2.2/unbbayes2.jar")
add("api-2.1","UnBBayes API 2.1",            "/UnBBayes API/2.1/unbbayes.jar")
add("api-2002-03-29","UnBBayes API 29-03-2002 (SourceForge folder 290302)","/UnBBayes API/290302/unbbayes.zip")
add("metaphor-1.1","Metaphor 1.1","/Metaphor/1.1/Metaphor.zip")
add("metaphor-1.0","Metaphor 1.0","/Metaphor/1.0/Metafora.zip")
add("unbminer-1.0","UnBMiner 1.0","/UnBMiner/1.0/UnBMiner.exe","/UnBMiner/1.0/UnBMiner.zip")
add("examples-prowl2","PR-OWL 2 example: fraud in public procurement","/examples/PR-OWL2/FraudInPublicProcurement.owl","/examples/PR-OWL2/FraudInPublicProcurement.ubf")
add("sourceforge-oldfiles","SourceForge OldFiles and top-level README","/OldFiles/UnBBayes.jar","/README.txt")
byp={f["path"]:f for f in inv["files"]}
used=[x["path"] for r in R.values() for x in r["files"]]
assert len(used)==len(set(used)), "dup"
missing=set(byp)-set(used); extra=set(used)-set(byp)
assert not missing and not extra,(missing,extra)
# main commits
# main's first-parent history (the core, trunk/UnBBayes) with the SVN revision of each commit
log=subprocess.run(["git","log","--first-parent","--format=%x00%H|%ad|%b","--date=iso-strict",os.environ.get("MAIN_REF","origin/main")],
                   capture_output=True,text=True,check=True).stdout
rows=[]
for c in log.split("\0")[1:]:
    h,d,b=c.split("|",2); m=re.search(r"git-svn-id: \S+@(\d+)",b)
    if m: rows.append((h,dt.datetime.fromisoformat(d),int(m.group(1))))
def pdate(s): return dt.datetime.strptime(s,"%Y-%m-%d %H:%M:%S UTC").replace(tzinfo=dt.timezone.utc)
plan=[]
for r in R.values():
    for x in r["files"]:
        f=byp[x["path"]]; x.update({k:f[k] for k in("size","date","md5","sha1","sha256","download_url","name")})
        x["asset"]=x["asset"] or f["name"].replace(" ","_")
    names=[x["asset"] for x in r["files"]]; assert len(names)==len(set(n.lower() for n in names)),r["tag"]
    newest=pdate(r["files"][0]["date"])  # anchor: the release's main file
    r["release_date"]=newest.strftime("%Y-%m-%d %H:%M:%S UTC")
    if r["svn_tag"]:
        c=subprocess.run(["git","rev-parse","svn/tags/"+r["svn_tag"]+"^{commit}"],capture_output=True,text=True).stdout.strip()
        r["commit"]=c; r["commit_how"]="svn-tag"
    else:
        cand=[x for x in rows if x[1]<=newest]
        if cand: best=max(cand,key=lambda x:x[1]); r["commit_how"]="date"
        else: best=min(rows,key=lambda x:x[1]); r["commit_how"]="earliest"
        r["commit"],r["commit_date"],r["svn_rev"]=best[0],best[1].isoformat(),best[2]
    # #194 review: a legacy release is never "Latest" (the current release keeps that), its title
    # starts with "(legacy)", and its tag sits under legacy/ so it never sorts among vX.Y.Z tags.
    r["latest"]=False
    r["title"]="(legacy) "+r["title"]
    r["tag"]="legacy/"+r["tag"]
    r["total"]=sum(x["size"] for x in r["files"])
    plan.append(r)
json.dump(plan,open(S+"plan.json","w"),indent=1)
for r in plan: print(r["tag"],len(r["files"]),r["total"],r["commit"][:9],r["commit_how"],r.get("svn_rev",""),r.get("commit_date",""),r["release_date"],sep="\t")
print(len(plan))
