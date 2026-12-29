"""UnBBayes#4453: on made-up databases (G-main, size 200), how many REAL groups that are still too large could a summary
node answer? A real group: the rows that one node of the planted model reads over one link to several rows. One group per reader
column and link: the row with the most linked rows among 40. The reader is the asked
node and is unknown; every other value is known with chance K. A table counts, not a question.
usage: count_groups.py SRC FIRST COUNT OUT"""
import sys,hashlib,random,math,time,json
sys.path.insert(0,sys.argv[1]); FIRST=int(sys.argv[2]); N=int(sys.argv[3]); OUT=sys.argv[4]
import numpy as np
from closed_group import closed
from mebn_learning.near import Near
from mebn_learning.configs import preset
from mebn_learning.core import Step
from mebn_learning.generate import generate_config
LIM=2**20
def near_of(tr):
    n=Near.__new__(Near); n.schema,n.skel=tr.schema,tr.skeleton
    n.type_of={a.name:a.etype for a in tr.schema.attrs}; n.states={a.name:a.r for a in tr.schema.attrs}; n._fk={f.name:f for f in tr.schema.fks}
    n.features={a:list(f.features) for a,f in tr.theory.families.items()}; n.gates={a:f.gate for a,f in tr.theory.families.items()}; n.mode_as=None
    for a in n.type_of: n.features.setdefault(a,[]); n.gates.setdefault(a,None)
    n._readers={}
    for attr,feats in n.features.items():
        for path in dict.fromkeys((f.slot.attr,f.slot.path) for f in feats):
            n._readers.setdefault(path[0],[]).append((attr,tuple(Step(s.fk,not s.fwd) for s in reversed(path[1]))))
    n._pointing={}
    for f in tr.schema.fks:
        o=np.argsort(tr.skeleton.fk[f.name],kind="stable"); n._pointing[f.name]=(o,np.searchsorted(tr.skeleton.fk[f.name][o],np.arange(tr.skeleton.n[f.dst]+1)))
    return n
b=int(hashlib.sha256(b"2585:P1/G-main/200").hexdigest()[:8],16); rec=[]; t0=time.time()
for i in range(FIRST,FIRST+N):
    R=random.Random(4453*1000+i)
    try: gs=generate_config(b+i,preset("G-main",root_entities=200,test_root_entities=200,test_fan_ins=(3,),max_parents=2))
    except ValueError: continue
    tr=gs.train; n=near_of(tr); pc,cc={},{}
    par=lambda x: pc.setdefault(x,n.parents(x)); chi=lambda x: cc.setdefault(x,n.children(x)); ns=lambda x:n.states[x[0]]
    nodes=[(a.name,r) for a in tr.schema.attrs for r in range(tr.skeleton.n[a.etype])]
    kn={K:{x for x in nodes if R.random()<K} for K in (0.0,0.5,0.95)}
    for c in n.features:
        nr=tr.skeleton.n[n.type_of[c]]; rows=R.sample(range(nr),min(nr,40))
        for p,a in dict.fromkeys((f.slot.path,f.slot.attr) for f in n.features[c]):
            best=max((len(n._walk((n.type_of[c],r),p)[-1]),r) for r in rows)
            if best[0]<2 or not n._in_gate((c,best[1])): continue
            node=(c,best[1]); mem=[(a,j) for _,j in n._walk(n.row(node),p)[-1]]; ms=set(mem); k=n.states[a]
            others=list(dict.fromkeys(x for q,at,reached in n.reads(node) if (q,at)!=(p,a) for x in reached))
            for K,known0 in kn.items():
                known=known0-{node}; u=sum(m not in known for m in mem)
                if any(o in ms for o in others): kind,lg="the reader reads the group twice",None
                else:
                    kind,S,U,_=closed(mem,known,par,chi,ns,node,node)
                    lg=None if S is None else round(sum(math.log10(ns(z)) for z in S),3)
                rec.append(dict(db=i,K=K,k=k,u=u,rows=len(mem),fit=(k+1)*k**u<=LIM,fit_all=(k+1)*k**len(mem)<=LIM,kind=kind,lg=lg,
                                kept=math.comb(u+k-1,k-1) if u<10**6 else 10**9,oth=len(others)))
json.dump(rec,open(OUT,'w')); print(len({r['db'] for r in rec}),'databases,',round(time.time()-t0),'s')
