"""UnBBayes#4453: the test for a closed group. Used by count_groups.py and small_networks.py.

closed(members, known, par, chi, nstates, reader, asked, off=()) -> (kind, S, unknown members, graph)
  The condition: without the arcs from the rows to their reader, and given the shared
  unknowns S, no unknown row is connected to another one, to the reader or its other parents, or to the asked node.
  S is None when the group is refused. A target that is itself in S is fine.
  off: parts switched off for the check that the test can fail: 'each other', 'reader side', 'asked'.
  graph: (needed nodes, adj) for the caller that builds the small network."""
import collections, math
def needed(asked, known, par, chi):
    """Bayes-ball from the asked node: the unknown nodes whose tables the answer needs, and the known ones that are used."""
    up,down,used=set(),set(),set(); todo=[(asked,True)]
    while todo:
        x,fr=todo.pop()
        if x in known:
            gu,gd=(not fr),False
            if not fr: used.add(x)                                   # a known parent is only a value in its child's table
        else: gu,gd=fr,True
        if gu and x not in up: up.add(x); todo+=[(p,True) for p in par(x)]
        if gd and x not in down: down.add(x); todo+=[(c,False) for c in chi(x)]
    return up|used
def closed(members, known, par, chi, nstates, reader, asked, off=()):
    mem=set(members); U=[m for m in members if m not in known]; Us=set(U)
    inc=needed(asked,known,par,chi)|{reader}
    U=[m for m in U if m in inc]; Us=set(U)
    fam=lambda x:[p for p in par(x) if not (x==reader and p in mem)]      # the reader's table without the rows
    nb={}
    def adj(y):                                                           # moral graph of the needed nodes, known ones removed
        if y not in nb:
            o=set()
            for x in [y]+[c for c in chi(y) if c in inc]:
                if x not in inc: continue
                f=fam(x)
                if x!=y and y not in f: continue
                o.update(p for p in f if p not in known)
                if x not in known: o.add(x)
            o.discard(y); nb[y]=o
        return nb[y]
    side=set()
    if 'reader side' not in off:
        side={p for p in fam(reader) if p not in known}|({reader} if reader not in known else set())
    goal=(set() if 'asked' in off or asked in known else {asked})|side
    def coupled(S):
        seen=set()
        for m in U:
            st=[m]; mine={m}
            while st:
                y=st.pop()
                for z in adj(y):
                    if z in S or z in mine: continue
                    if z in goal: return True
                    if 'each other' not in off and (z in Us or z in seen): return True
                    if z in Us: continue
                    mine.add(z); st.append(z)
            seen|=mine
        return False
    if len(U)==0: return ("no unknown row",set(),U,(inc,adj))
    if not coupled(set()): return ("apart as they are",set(),U,(inc,adj))
    anc=collections.Counter(); depth={}
    for m in U:
        st=[(m,0)]; mine=set()
        while st:
            y,d=st.pop()
            for p in par(y):
                if p in known or p in mine: continue
                mine.add(p); depth[p]=min(depth.get(p,99),d+1); st.append((p,d+1))
        anc.update(mine)
    lg=lambda S: sum(math.log10(nstates(a)) for a in S)
    def thin(S):
        if len(S)<=200:
            for s in sorted(S,key=lambda a:(-depth.get(a,0),-nstates(a),a)):
                if not coupled(S-{s}): S=S-{s}
        return S
    best=None
    cand=sorted((a for a in anc if a not in Us),key=lambda a:depth[a]); S=set(); d=0   # way 1: the rows' nearest unknown ancestors; a row can't be removed and kept too
    while cand and coupled(S) and d<12:
        d+=1; S|={a for a in cand if depth[a]<=d}
    if not coupled(S): best=thin(S)
    B={z for m in U for z in adj(m)}-Us                                     # way 2: the rows' neighbours
    if not coupled(B):
        B=thin(B)
        if best is None or lg(B)<lg(best): best=B
    if best is None or best&Us: return ("tied directly",None,U,(inc,adj))
    return ("apart given shared unknowns",best,U,(inc,adj))
