import random, csv, sys
# Reconstructed raw user activity in the long format PCA_DownSelect.r's ReadRawScores reads:
# grpid,userid,dayid,timeid,type,det1..det12 (type 1 = training day, 2 = test day)
seed, ngrp, upg, ntrn, ntst, out = int(sys.argv[1]), int(sys.argv[2]), int(sys.argv[3]), int(sys.argv[4]), int(sys.argv[5]), sys.argv[6]
r = random.Random(seed)
with open(out, 'w', newline='') as f:
    w = csv.writer(f)
    w.writerow(['grpid','userid','dayid','timeid','type'] + ['det%d' % i for i in range(1, 13)])
    uid = 0
    for g in range(1, ngrp + 1):
        for u in range(upg):
            uid += 1
            base = [r.uniform(2, 20) for _ in range(12)]
            bad = r.random() < 0.2
            for day in range(1, ntrn + ntst + 1):
                typ = 1 if day <= ntrn else 2
                for t in range(1, 7):
                    row = []
                    for d in range(12):
                        lam = base[d] * (1 + 0.3 * (t % 3))
                        if bad and typ == 2: lam *= 4
                        row.append(max(0, int(r.gauss(lam, lam ** 0.5 + 1))))
                    w.writerow([g, uid, day, t, typ] + row)
