import csv, sys, itertools, collections
# Writes detector correlation tables (the format CSVTableMarginalConsistencyChecker reads) from an
# alert-days csv written by PCA_DownSelect_Driver.r: for every pair of the 24 detectors, the count of
# users per pair of alert-day values.
src, out = sys.argv[1], sys.argv[2]
rows = list(csv.DictReader(open(src)))
dets = ['ADD%d' % i for i in range(1, 25)]
vals = {d: [int(float(r[d])) for r in rows] for d in dets}
mx = {d: max(vals[d]) for d in dets}
with open(out, 'w', newline='') as f:
    w = csv.writer(f, lineterminator='\r\n')
    for a, b in itertools.combinations(range(1, 25), 2):
        da, db = 'ADD%d' % a, 'ADD%d' % b
        c = collections.Counter(zip(vals[da], vals[db]))
        w.writerow([])
        w.writerow(['Alert Days Detector %d' % a, 'Alert Days Detector %d' % b, 'Count'])
        for x in range(mx[da] + 1):
            for y in range(mx[db] + 1):
                w.writerow([x, y, c[(x, y)]])
