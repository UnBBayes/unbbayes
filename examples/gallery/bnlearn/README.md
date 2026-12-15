# Gallery networks from the bnlearn repository

These five networks are bundled for the UnBBayes gallery (issue #1894). They are bnlearn's Hugin
`.net` files, converted by `tools/gallery/import_bnlearn.py`, which adds each table's provenance
(`<id>.net.provenance.json`). `gallery.yaml` gives, for each one, the file's SHA-256, the pinned
download, the citation and the attribution. Don't edit these files by hand: re-run the importer.

**Permission:** Prof. Marco Scutari, the author of bnlearn, permitted their redistribution
(permission from M. Scutari by email, 14 Dec 2026). The bnlearn pages themselves are under
CC BY-SA 3.0.

| File | Network | Where its parameters come from | Paper |
|---|---|---|---|
| `sachs.net` | Sachs protein signalling | re-learned by bnlearn from the paper's data | K. Sachs, O. Perez, D. Pe'er, D. A. Lauffenburger, G. P. Nolan. Causal protein-signaling networks derived from multiparameter single-cell data. *Science* 308:523–529, 2005. doi:10.1126/science.1105809 |
| `child.net` | CHILD | the paper, via bnlearn (not in the HUJI repository) | D. J. Spiegelhalter, R. G. Cowell. Learning in probabilistic expert systems. *Bayesian Statistics 4*, Clarendon Press, 1992 |
| `insurance.net` | Insurance | [HUJI repository](https://www.cs.huji.ac.il/w~galel/Repository/Datasets/insurance/insurance.htm) (developed by Doug Edwards; contributed by John Binder) | J. Binder, D. Koller, S. Russell, K. Kanazawa. Adaptive probabilistic networks with hidden variables. *Machine Learning* 29, 1997. doi:10.1023/A:1007421730016 |
| `hailfinder.net` | Hailfinder | [HUJI repository](https://www.cs.huji.ac.il/w~galel/Repository/Datasets/hailfinder/hailfinder.htm) | B. Abramson, J. Brown, W. Edwards, A. Murphy, R. L. Winkler. Hailfinder: a Bayesian system for forecasting severe weather. *Int. J. Forecasting* 12(1), 1996. doi:10.1016/0169-2070(95)00664-8 |
| `win95pts.net` | Win95pts (printer troubleshooting) | [HUJI repository](https://www.cs.huji.ac.il/w~galel/Repository/Datasets/win95pts/win95pts.htm) (contributed by Jack Breese) | none cited: an expert system for printer troubleshooting in Windows 95, Microsoft Research |

Sources: the bnlearn Bayesian network repository (<https://www.bnlearn.com/bnrepository/>) and
the HUJI Bayesian network repository (Gal Elidan, <https://www.cs.huji.ac.il/w~galel/Repository/>).

**Checked:**

- **Beliefs:** with and without evidence, they match reference marginals computed with pgmpy 1.1.2 on bnlearn's BIF copies, within 1e-5 (`tools/gallery/tests`).
- **Cross-check against HUJI** (`tools/gallery/crosscheck_huji.py`):
  - Hailfinder is identical.
  - Insurance differs in one renormalised row, by up to 3.4e-5.
  - Win95pts differs from HUJI's original in 269 of its 574 table rows: bnlearn's copy has uniform rows where the original has values (238 rows), and 31 rows lack the original's leak factor. HUJI's original states no licence, so the gallery ships bnlearn's copy, with a note in every table's provenance and in `gallery.yaml` (#1976). See [docs/gallery/list.md](../../../docs/gallery/list.md).
