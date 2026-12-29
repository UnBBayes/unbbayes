"""UnBBayes#4453: is the summary right, and does the test for 'closed' refuse what it must?
The answer comes from the SMALL NETWORK an engine would build: the unknown rows and their private parts are gone; in their place are
a summary node N (what the reader's table asks for) with the shared unknowns S as parents, and one finding about S. N's table and the
finding are calculated from the rows' private parts and S only. Truth: the sum over all worlds of the full network.
usage: small_networks.py SEED N_EACH [off]    off: none | each other | reader side | asked"""
import sys, random, itertools, collections
from closed_group import closed, needed
def brute(vs, known, factors, asked):
    names=list(vs); out=[0.0]*vs[asked]
    for vals in itertools.product(*[range(vs[x]) for x in names]):
        w=dict(known); w.update(zip(names,vals)); p=1.0
        for f in factors: p*=f(w)
        out[w[asked]]+=p
    z=sum(out); return [o/z for o in out]
def fac(nodes,x):
    st,ps,tab=nodes[x]; return lambda w: tab[tuple(w[p] for p in ps)][w[x]]
def answer(net, off=()):
    nodes,order,mem,oth,known,asked,summ,nsum,rt=net; rd='R'
    chi={x:[] for x in order}
    for x in order:
        for p in nodes[x][1]: chi[p].append(x)
    ns=lambda x:nodes[x][0]
    rfull=lambda w: rt[(summ([w[m] for m in mem]),tuple(w[o] for o in oth))][w[rd]]
    full=[fac(nodes,x) for x in order if x!=rd]+[rfull]
    truth=brute({x:ns(x) for x in order if x not in known},known,full,asked)
    kind,S,U,(inc,adj)=closed(mem,known,lambda x:nodes[x][1],lambda x:chi[x],ns,rd,asked,off=off)
    if S is None: return kind,truth,None
    Sl=sorted(S); stop=set(U)|{rd,asked}|set(oth); X=[x for x in order if x in inc and x!=rd]
    us={x:{v for v in nodes[x][1]+[x] if v not in known} for x in X}
    comp={}; q={}; lam={}; absorbed=set(); svals=list(itertools.product(*[range(ns(a)) for a in Sl]))
    for m in U:                                      # the row's private part: what is tied to it without passing S, the reader's side or the asked node
        c={m}; st=[m]
        while st:
            y=st.pop()
            for z in adj(y):
                if z in S or z in c or z in stop: continue
                c.add(z); st.append(z)
        cl=sorted(c); comp[m]=cl; mine=[x for x in X if us[x]&c and us[x]<=c|S]; absorbed|=set(mine); fs=[fac(nodes,x) for x in mine]
        q[m]={}; lam[m]={}
        for s in svals:                              # one pass for each combination of the shared unknowns
            d={}
            for a in itertools.product(*[range(ns(y)) for y in cl]):
                w=dict(known); w.update(zip(Sl,s)); w.update(zip(cl,a)); p=1.0
                for f in fs: p*=f(w)
                d[a]=p
            z=sum(d.values()); lam[m][s]=z; q[m][s]={a:p/z for a,p in d.items()}
    removed=set().union(*comp.values()) if comp else set()
    PN={}
    for s in svals:                                  # the summary's distribution: the rows are independent given s
        dist={():1.0}
        for m in mem:
            if m in known: dist={t+(known[m],):p for t,p in dist.items()}; continue
            pm=collections.defaultdict(float); i=comp[m].index(m)
            for a,p in q[m][s].items(): pm[a[i]]+=p
            nd=collections.defaultdict(float)
            for t,p in dist.items():
                for v,pv in pm.items(): nd[t+(v,)]+=p*pv
            dist=nd
        o=[0.0]*nsum
        for t,p in dist.items(): o[summ(list(t))]+=p
        PN[s]=o
    key=lambda w: tuple(w[a] for a in Sl)
    small=[lambda w: PN[key(w)][w['N']], lambda w: rt[(w['N'],tuple(w[o] for o in oth))][w[rd]]]
    for m in U: small.append(lambda w,m=m: lam[m][key(w)])
    for x in X:
        if x in absorbed: continue
        f=fac(nodes,x); inv=[m for m in U if us[x]&set(comp[m])]
        if not inv: small.append(f); continue
        def g(w,f=f,inv=inv):                        # a table left outside that reads a removed node: only its marginal given S is there
            tot=0.0
            for combo in itertools.product(*[q[m][key(w)].items() for m in inv]):
                w2=dict(w); pr=1.0
                for m,(a,p) in zip(inv,combo): w2.update(zip(comp[m],a)); pr*=p
                tot+=pr*f(w2)
            return tot
        small.append(g)
    vs={x:ns(x) for x in order if x in inc and x not in known and x not in removed}; vs['N']=nsum
    return kind,truth,brute(vs,known,small,asked)
def table(R,st,ps,nodes):
    tab={}
    for cfg in itertools.product(*[range(nodes[p][0]) for p in ps]):
        w=[R.random()**2+0.03 for _ in range(st)]; z=sum(w); tab[cfg]=[x/z for x in w]
    return tab
def make(R,trouble):
    nodes={}; order=[]; kn=set()
    def add(name,st,ps,pk=0.0):
        nodes[name]=(st,list(ps),table(R,st,ps,nodes)); order.append(name)
        if R.random()<pk: kn.add(name)
        return name
    cnt=itertools.count(); new=lambda c: f"{c}{next(cnt)}"
    tops=[]
    for _ in range(R.randint(0,2)): tops.append(add(new('T'),2,[t for t in tops if R.random()<.3],.25))
    k=R.choice((2,2,3)); mem=[]; priv=[]
    for _ in range(R.randint(3,5)):
        ps=[t for t in tops if R.random()<.5]
        if R.random()<.35: h=add(new('H'),2,[t for t in tops if R.random()<.3],.25); priv.append(h); ps.append(h)
        mem.append(add(new('M'),k,ps,.35))
    for h in priv:
        if R.random()<.5: add(new('K'),2,[h],.8)
    for t in tops:
        if R.random()<.4: add(new('K'),2,[t],.8)
    for m in mem:
        if R.random()<.25: add(new('K'),2,[m]+[x for x in tops+priv if x in kn and R.random()<.5],1.0)
    oth=[t for t in tops if R.random()<.3]
    if R.random()<.4: oth.append(add(new('Q'),2,[R.choice(tops)] if tops and R.random()<.6 else [],.2))
    pref=None
    for _ in range({'none':0,'one':1}.get(trouble,R.choice((0,0,1,1,2)))):
        c=R.randint(0,5); a,b=R.sample(mem,2)
        if c==0: oth.append(add(new('Q'),2,[R.choice(priv)] if priv else [add(new('X'),2,[]),],.1)); (add(new('K'),2,[a,nodes[oth[-1]][1][0]],1.0) if not priv else None)
        elif c==1: oth.append(add(new('Z'),2,[a],.1))
        elif c==2: x=add(new('J'),2,[a,b],.7); add(new('K'),2,[x],.9)
        elif c==3: x=add(new('X'),2,[]); add(new('K'),2,[a,x],1.0); add(new('K'),2,[b,x],1.0)
        elif c==4: x=add(new('X'),2,[]); add(new('K'),2,[a,x],1.0); oth.append(add(new('Q'),2,[x],.1))
        else: pref=R.choice(priv) if priv and R.random()<.5 else add(new('Y'),2,[a])
    oth=list(dict.fromkeys(oth))[:3]
    agg=R.choice(('mode','count')); thr=R.randint(1,len(mem)-1)
    if agg=='count': summ=lambda v: int(sum(1 for x in v if x==1)>=thr); nsum=2
    else: summ=lambda v: max(range(k),key=lambda j:(v.count(j),-j)); nsum=k
    nodes['R']=(2,mem+oth,None); order.append('R')
    if R.random()<.4: kn.add('R')
    rt={}
    for sv in range(nsum):
        for cfg in itertools.product(*[range(nodes[o][0]) for o in oth]):
            p=R.random()*.9+.05; rt[(sv,cfg)]=[1-p,p]
    if R.random()<.5: add(new('C'),2,['R'],.6)
    w={}
    for x in order:
        st,ps,tab=nodes[x]
        pr=rt[(summ([w[m] for m in mem]),tuple(w[o] for o in oth))] if x=='R' else tab[tuple(w[p] for p in ps)]
        w[x]=R.choices(range(st),weights=pr)[0]
    known={x:w[x] for x in kn}
    cand=[x for x in ['R','R','R']+tops+oth+([pref,pref] if pref else []) if x not in known]
    if not cand: return None
    asked=R.choice(cand); chi={x:[] for x in order}
    for x in order:
        for p in nodes[x][1]: chi[p].append(x)
    if 'R' not in needed(asked,known,lambda x:nodes[x][1],lambda x:chi[x]): return None
    n=1
    for x in order:
        if x not in known: n*=nodes[x][0]
    if n>1500: return None
    return nodes,order,mem,oth,known,asked,summ,nsum,rt
def fixed():
    B=lambda p:[1-p,p]; at2=lambda v:int(sum(v)>=2); M=['m1','m2','m3']; out=[]
    def net(spec,oth,known,asked,rtf):
        nodes={}; order=[]
        for x,ps,f in spec: nodes[x]=(2,ps,{c:B(f(*c)) for c in itertools.product((0,1),repeat=len(ps))}); order.append(x)
        nodes['R']=(2,M+oth,None); order.append('R')
        rt={(sv,c):B(rtf(sv,*c)) for sv in (0,1) for c in itertools.product((0,1),repeat=len(oth))}
        return nodes,order,M,oth,known,asked,at2,2,rt
    hl=lambda t:.95 if t else .05; h=lambda:.5
    out.append(('A',net([('T',[],h),('m1',['T'],hl),('m2',[],h),('m3',[],h),('Q',['T'],hl)],['Q'],{},'R',lambda n,q:.9 if n and q else .1),'reader side'))
    out.append(('B',net([('T',[],h),('m1',['T'],hl),('m2',[],h),('m3',[],h)],[],{'R':1},'T',lambda n:.9 if n else .1),'asked'))
    out.append(('C',net([('m1',[],h),('m2',[],h),('m3',[],h),('Z',['m1'],hl)],['Z'],{},'R',lambda n,z:.9 if n and z else .1),'reader side'))
    return out
if __name__=='__main__':
    SEED=int(sys.argv[1]); NE=int(sys.argv[2]); OFF=() if len(sys.argv)<4 or sys.argv[3]=='none' else (sys.argv[3],)
    print(f"seed {SEED}, switched off: {OFF or 'nothing'}")
    for name,net,part in fixed():
        k0,t,e0=answer(net); part='reader side and asked'; k1,t,e1=answer(net,('reader side','asked'))
        print(f"  case {name}: the test says '{k0}'"+(f" (small network {e0[1]:.4f})" if e0 else "")+f"; with '{part}' off: '{k1}', right {t[1]:.4f}, small network {e1[1]:.4f}")
    R=random.Random(SEED)
    for trouble,n in (('none',NE),('one',NE),('random',2*NE)):
        o=[0,0,0.0,0]; kinds=collections.Counter(); done=0; worst=[]
        while done<n:
            net=make(R,trouble)
            if net is None: continue
            done+=1; kind,t,e=answer(net,OFF); kinds[kind]+=1
            if e is None: o[0]+=1; continue
            d=max(abs(a-b) for a,b in zip(t,e)); o[1]+=1; o[2]=max(o[2],d)
            if d>1e-6: o[3]+=1
        print(f"  trouble {trouble:6s}: {n} groups, refused {o[0]}, accepted {o[1]}, largest difference {o[2]:.1e}, accepted with a wrong answer {o[3]} | {dict(kinds)}")
