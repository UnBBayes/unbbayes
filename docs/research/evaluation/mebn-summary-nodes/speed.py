"""UnBBayes#4453: the time of the summary's own calculation, plain Python. usage: speed.py PASSES_MEDIAN PASSES_90"""
import sys,time,math,random
PM,P9=int(sys.argv[1]),int(sys.argv[2]); R=random.Random(4453)
def T(f):
    t=time.perf_counter(); f(); return time.perf_counter()-t
def say(kind,size,one): print(f"  {kind} {size}: one pass {one:.3f} s; with {PM} passes {one*PM:.1f} s; with {P9} passes {one*P9:.1f} s")
print("C: one unknown with 3 values, N known rows with 4 values (one pass is all it needs)")
for N in (10_000,100_000,1_000_000):
    obs=[R.randrange(4) for _ in range(N)]; Tb=[[R.random()+.1 for _ in range(4)] for _ in range(3)]
    def f():
        n=[0]*4
        for o in obs: n[o]+=1
        ll=[sum(n[j]*math.log(Tb[c][j]/sum(Tb[c])) for j in range(4)) for c in range(3)]
    print(f"  C {N}: {T(f):.3f} s")
print("D: a share of N unknown two-valued rows")
for N in (100,1000,10000):
    p=[R.uniform(.02,.6) for _ in range(N)]
    def f():
        d=[1.0]
        for q in p:
            n=[0.0]*(len(d)+1)
            for i,v in enumerate(d): n[i]+=v*(1-q); n[i+1]+=v*q
            d=n
        s=sum(v for c,v in enumerate(d) if c>=.3*N)
    say("D",N,T(f))
print("E: the most common value of N unknown rows")
for k,N in ((3,30),(3,100),(3,300),(5,20),(5,60)):
    P=[]
    for _ in range(N):
        g=[R.gammavariate(1,1) for _ in range(k)]; z=sum(g); P.append([x/z for x in g])
    def f():
        cur={tuple([0]*k):1.0}
        for row in P:
            nxt={}
            for st,pr in cur.items():
                for j in range(k):
                    s=st[:j]+(st[j]+1,)+st[j+1:]; nxt[s]=nxt.get(s,0.0)+pr*row[j]
            cur=nxt
        out=[0.0]*k
        for st,pr in cur.items(): out[st.index(max(st))]+=pr
    say("E",f"{N} rows, {k} values",T(f))
