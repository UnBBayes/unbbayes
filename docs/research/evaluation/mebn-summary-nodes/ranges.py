"""UnBBayes#4453: the shares with their ranges, drawing whole databases again (2,000 times, seed 4453). usage: ranges.py FILE.json
Answered: the test accepts, at most 1,000 passes, and neither the summary's table ((k+1) x passes) nor what one pass keeps is over 2^20."""
import json,sys,random
rec=json.load(open(sys.argv[1])); LIM=2**20; R=random.Random(4453)
ans=lambda r: r["lg"] is not None and r["lg"]<=3.0001 and (r["k"]+1)*10**r["lg"]<=LIM and r["kept"]<=LIM
dbs=sorted({r["db"] for r in rec}); print(len(dbs),"databases: numbers",dbs[0]+1,"to",dbs[-1]+1)
def rng(f):
    v=sorted(x for x in (f([R.choice(dbs) for _ in dbs]) for _ in range(2000)) if x==x); return f"[{v[int(.025*len(v))]:.1%}, {v[int(.975*len(v))-1]:.1%}]" if v else "[-]"
for K in (0.0,0.5,0.95):
    big={d:[r for r in rec if r["db"]==d and r["K"]==K and not r["fit_all"]] for d in dbs}; left={d:[r for r in big[d] if not r["fit"]] for d in dbs}
    def share(ds):
        v=[r for d in ds for r in left[d]]; return sum(ans(r) for r in v)/len(v) if v else float('nan')
    def fits(ds):
        v=[r for d in ds for r in big[d]]; return sum(r["fit"] for r in v)/len(v) if v else float('nan')
    L=[r for d in dbs for r in left[d]]; B=[r for d in dbs for r in big[d]]; a=[r for r in L if ans(r)]
    print(f"known {K:.0%}: real groups {sum(1 for r in rec if r['K']==K)}; too large today {len(B)}; fit with known rows left out {fits(dbs):.1%} {rng(fits)}; still too large {len(L)}")
    if not L: continue
    print(f"   a summary node answers {len(a)} of {len(L)} = {share(dbs):.1%} {rng(share)}")
    if a:
        ps=sorted(round(10**r["lg"]) for r in a); us=sorted(r["u"] for r in a)
        print(f"   of those: passes median {ps[len(ps)//2]}, 90% value {ps[int(.9*(len(ps)-1))]}, most {ps[-1]}; unknown rows median {us[len(us)//2]}, 90% value {us[int(.9*(len(us)-1))]}; values {sorted({r['k'] for r in a})}")
    kinds={}
    for r in L:
        key=r["kind"] if r["lg"] is None else ("accepted" if ans(r) else "apart, but more than 1,000 passes or too much to keep")
        kinds[key]=kinds.get(key,0)+1
    print("   ",{k:v for k,v in sorted(kinds.items(),key=lambda x:-x[1])})
