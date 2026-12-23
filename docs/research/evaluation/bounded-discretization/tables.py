"""Write the note's tables from results.json. Run: python3 -I tables.py results.json > tables.md"""

import json
import sys

R = json.load(open(sys.argv[1]))
L = R["link"]
KS = (4, 8, 16, 32, 64, 128)


def link_table(link, scheme, aligned=True):
    print(f"\n### {link}, {scheme} bins, t on an edge\n")
    print("Widest interval over b in {0, 1}. Columns: P(Y=1), the worst bin of P(X in bin | Y=1), P(X <= t | Y=1),")
    print("E[X | Y=1, X in range] with the within-bin extremes carried; last column, the error of the bin-mean point")
    print("estimate of P(Y=1) (no bound).\n")
    print("| a | K | P(Y=1) | worst bin | P(X <= t) | mean | point estimate error |")
    print("|---|---|---|---|---|---|---|")
    for a in (0.5, 2.0, 8.0):
        for k in KS:
            rr = [r for r in L if r["link"] == link and r["scheme"] == scheme and r["t_aligned"] == aligned
                  and r["a"] == a and r["K"] == k]
            m = lambda g: max(g(r) for r in rr)  # noqa: E731
            print(f"| {a:g} | {k} | {m(lambda r: r['pY']['width']):.4f} | {m(lambda r: r['bin_given_Y']['worst_width']):.4f}"
                  f" | {m(lambda r: r['cdf_t_given_Y']['width']):.4f} | {m(lambda r: r['mean_given_Y_in_range']['width']):.3f}"
                  f" | {m(lambda r: r['pY']['rep_estimate_err']):.1e} |")


def usable():
    print("\n### The decision rule: smallest K with every width <= 0.01 (t on an edge, both b)\n")
    print("| link | scheme | a = 0.5 | a = 2 | a = 8 |")
    print("|---|---|---|---|---|")
    for link in ("probit", "logistic"):
        for scheme in ("equal-width", "equal-prob"):
            cells = []
            for a in (0.5, 2.0, 8.0):
                need = "over 128"
                for k in KS:
                    rr = [r for r in L if r["link"] == link and r["scheme"] == scheme and r["t_aligned"] and r["a"] == a
                          and r["K"] == k]
                    w = max(max(r["pY"]["width"], r["bin_given_Y"]["worst_width"], r["cdf_t_given_Y"]["width"]) for r in rr)
                    if w <= 0.01:
                        need = str(k)
                        break
                cells.append(need)
            print(f"| {link} | {scheme} | " + " | ".join(cells) + " |")


def h1():
    print("\n### H1, threshold child Y = 1{X > t}: width of P(Y=1)\n")
    print("| K | t on an edge | t inside a bin |")
    print("|---|---|---|")
    for k in KS:
        a = [r for r in R["h1"] if r["scheme"] == "equal-width" and r["K"] == k]
        on = next(r for r in a if r["t_aligned"])["width"]
        off = next(r for r in a if not r["t_aligned"])["width"]
        print(f"| {k} | {on:.4f} | {off:.4f} |")
    print("\n(Equal-width bins: from K = 16 on, 0.5 is already an edge, so both columns agree.)")


def h2():
    print("\n### H2, numeric evidence rounded to its bin: P(D=1 | X = x0), equal-width bins, t on an edge\n")
    print("| K | x0 | interval width | error of the bin answer |")
    print("|---|---|---|---|")
    for r in R["h2"]:
        if r["scheme"] == "equal-width" and r["t_aligned"]:
            for x0, v in r["x0"].items():
                print(f"| {r['K']} | {x0} | {v['width']:.4f} | {v['bin_answer_err']:.4f} |")


def h3():
    print("\n### H3, linear-Gaussian child Z | X ~ N(cX, 1): the scout's |c|·w/2\n")
    print("| c | K | w | \\|c\\|·w/2 | largest error of the child's mean (interior bins) | error of P(Z > 1) | error of P(Z > 3) |")
    print("|---|---|---|---|---|---|---|")
    for r in R["h3"]:
        print(f"| {r['c']:g} | {r['K']} | {r['w']:g} | {r['scout_bound']:.4f} | {r['worst_child_mean_err']:.4f} |"
              f" {r['prob']['1.0']['err']:.1e} | {r['prob']['3.0']['err']:.1e} |")


print("<!-- written by tables.py from results.json; do not edit by hand -->")
usable()
link_table("probit", "equal-width")
link_table("probit", "equal-prob")
link_table("logistic", "equal-width")
link_table("logistic", "equal-prob")
h1()
h2()
h3()
