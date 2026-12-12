"""Brute-force enumeration of the Asia network (examples/bn/net/asia.net).

Sums the full joint distribution (2^8 = 256 rows) in double precision, so it checks the junction
tree's numbers without using any of its code. Written for the algorithm note
docs/research/algorithms/junction-tree.md (issue #805).

    python3 docs/research/algorithms/junction-tree/asia_enumeration.py
"""
import itertools

YES, NO = 0, 1

# P(node = state | parents), with the numbers of asia.net.
CPT = {
    'A': lambda v: [0.01, 0.99][v['A']],
    'S': lambda v: [0.5, 0.5][v['S']],
    'T': lambda v: [[0.05, 0.95], [0.01, 0.99]][v['A']][v['T']],
    'L': lambda v: [[0.1, 0.9], [0.01, 0.99]][v['S']][v['L']],
    'B': lambda v: [[0.6, 0.4], [0.3, 0.7]][v['S']][v['B']],
    # E = T or L (a deterministic node)
    'E': lambda v: float(v['E'] == (YES if YES in (v['T'], v['L']) else NO)),
    'X': lambda v: [[0.98, 0.02], [0.05, 0.95]][v['E']][v['X']],
    'D': lambda v: [[[0.9, 0.1], [0.8, 0.2]], [[0.7, 0.3], [0.1, 0.9]]][v['B']][v['E']][v['D']],
}
NAMES = list('ASTLBEXD')


def posterior(hard=None, soft=None):
    """Returns (P(e), {node: P(node = yes | e)}) for hard findings and likelihood vectors."""
    hard, soft = hard or {}, soft or {}
    yes = dict.fromkeys(NAMES, 0.0)
    total = 0.0
    for values in itertools.product([YES, NO], repeat=len(NAMES)):
        v = dict(zip(NAMES, values))
        if any(v[k] != s for k, s in hard.items()):
            continue
        p = 1.0
        for n in NAMES:
            p *= CPT[n](v)
        for k, likelihood in soft.items():
            p *= likelihood[v[k]]
        total += p
        for n in NAMES:
            if v[n] == YES:
                yes[n] += p
    return total, {n: yes[n] / total for n in NAMES}


CASES = [
    ('no evidence', {}, {}),
    ('X=yes', {'X': YES}, {}),
    ('E=yes', {'E': YES}, {}),
    ('B=yes, T=yes', {'B': YES, 'T': YES}, {}),
    ('X=yes, D=no', {'X': YES, 'D': NO}, {}),
    ('likelihood X (0.8, 0.2)', {}, {'X': (0.8, 0.2)}),
    ('likelihood X (4, 1)', {}, {'X': (4.0, 1.0)}),
]

if __name__ == '__main__':
    for label, hard, soft in CASES:
        pe, p = posterior(hard, soft)
        print(f'{label:24} P(e)={pe:.8f}  ' + ' '.join(f'{n}={p[n]:.7f}' for n in 'XBDASLTE'))
