"""UnBBayes#4453: closed_group.py on random directed graphs, a second check that shares nothing with small_networks.py. usage: random_graphs.py DIR_OF_CLOSED_GROUP SEED N [off]
For every accepted group, with the tables of the needed nodes only and the reader's table left out: are the unknown rows, given S and what is
known, independent of each other and of (reader, its other parents, asked node)? Then a summary is exact. Also: do the needed nodes give the right answer?"""
import sys,random,itertools,collections
sys.path.insert(0,sys.argv[1]); from closed_group import closed,needed
R=random.Random(int(sys.argv[2])); N=int(sys.argv[3]); OFF=tuple(sys.argv[4:5])
c=collections.Counter(); worst=0.; wn=0.; got=0
while got<N:
    n=R.randint(5,10); V=list(range(n)); dens=R.choice((.2,.3,.4)); par={x:[y for y in V[:x] if R.random()<dens] for x in V}
    rd=R.randrange(n)
    if len(par[rd])<2: continue
    ps=par[rd]; mem=R.sample(ps,R.randint(2,len(ps))); pk=R.choice((.1,.3,.5)); known={x:0 for x in V if R.random()<pk}
    ask=[x for x in V if x not in known and x not in mem]
    if not ask or sum(m not in known for m in mem)<1: continue
    asked=R.choice(ask); chi={x:[y for y in V if x in par[y]] for x in V}
    nd=needed(asked,known,par.get,chi.get)
    if rd not in nd: continue
    got+=1; tab={x:{t:R.uniform(.05,.95) for t in itertools.product((0,1),repeat=len(par[x]))} for x in V}
    f=lambda x,w: tab[x][tuple(w[p] for p in par[x])] if w[x] else 1-tab[x][tuple(w[p] for p in par[x])]
    known={x:R.randint(0,1) for x in known}; un=[x for x in V if x not in known]
    full=[0.,0.]; part=[0.,0.]; J=collections.defaultdict(float)
    kind,S,U,_=closed(mem,known,par.get,chi.get,lambda x:2,rd,asked,off=OFF)
    if S is not None: Sl=sorted(S); T=[x for x in dict.fromkeys([rd,asked]+[p for p in par[rd] if p not in mem]) if x not in known and x not in S]
    inc=nd|{rd}
    for v in itertools.product((0,1),repeat=len(un)):
        w=dict(known); w.update(zip(un,v)); a=b=g=1.
        for x in V:
            q=f(x,w); a*=q
            if x in inc:
                b*=q
                if x!=rd: g*=q
        full[w[asked]]+=a; part[w[asked]]+=b
        if S is not None: J[tuple(w[s] for s in Sl),tuple(w[u] for u in U),tuple(w[t] for t in T)]+=g
    wn=max(wn,abs(full[1]/sum(full)-part[1]/sum(part)))
    if S is None: c['refused']+=1; continue
    if set(S)&set(U): c['a row in S']+=1
    c[kind]+=1; e=0.
    Zs=collections.defaultdict(float); mu=collections.defaultdict(float); mt=collections.defaultdict(float)
    for (s,u,t),p in J.items():
        Zs[s]+=p; mt[s,t]+=p
        for i,x in enumerate(u): mu[s,i,x]+=p
    for (s,u,t),p in J.items():
        q=mt[s,t]/Zs[s]
        for i,x in enumerate(u): q*=mu[s,i,x]/Zs[s]
        e=max(e,abs(p/Zs[s]-q))
    worst=max(worst,e if not OFF else 0.); c['NOT INDEPENDENT']+=e>1e-9
print('off',OFF or 'nothing',dict(c),'largest dependence %.1e'%worst,'| needed nodes against all: %.1e'%wn)
