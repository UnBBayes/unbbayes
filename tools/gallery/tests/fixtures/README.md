# Reference marginals: where the numbers come from

The eight `*.marginals.json` files hold **reference marginals computed with pgmpy 1.1.2** (exact
variable elimination) by `tools/gallery/make_reference_marginals.py`. They are numbers derived by
running inference, not copies of the networks: no table from a network file is stored here.

**Attribution.** They were computed from the BIF files of the
[bnlearn Bayesian Network Repository](https://www.bnlearn.com/bnrepository/) (Marco Scutari; its pages are
licensed under [CC BY-SA 3.0](https://creativecommons.org/licenses/by-sa/3.0/)). Each file records the
download URL and its SHA-256. The networks themselves come from:

| File | Network | Original source |
|---|---|---|
| `asia.marginals.json` | Asia | S. L. Lauritzen, D. J. Spiegelhalter, "Local computations with probabilities on graphical structures and their application to expert systems", *JRSS B* 50(2), 1988. doi:10.1111/j.2517-6161.1988.tb01721.x |
| `alarm.marginals.json` | ALARM | I. A. Beinlich, H. J. Suermondt, R. M. Chavez, G. F. Cooper, "The ALARM monitoring system…", AIME 1989. doi:10.1007/978-3-642-93437-7_28 |
| `child.marginals.json` | CHILD | D. J. Spiegelhalter, R. G. Cowell, "Learning in probabilistic expert systems", *Bayesian Statistics 4*, Clarendon Press, 1992 (the source bnlearn cites) |
| `sachs.marginals.json` | Sachs | K. Sachs, O. Perez, D. Pe'er, D. A. Lauffenburger, G. P. Nolan, "Causal protein-signaling networks derived from multiparameter single-cell data", *Science* 308, 2005. doi:10.1126/science.1105809 |
| `insurance.marginals.json` | Insurance | J. Binder, D. Koller, S. Russell, K. Kanazawa, "Adaptive probabilistic networks with hidden variables", *Machine Learning* 29, 1997. doi:10.1023/A:1007421730016 (parameters from the HUJI repository) |
| `hailfinder.marginals.json` | Hailfinder | B. Abramson, J. Brown, W. Edwards, A. Murphy, R. L. Winkler, "Hailfinder: a Bayesian system for forecasting severe weather", *Int. J. Forecasting* 12(1), 1996. doi:10.1016/0169-2070(95)00664-8 (parameters from the HUJI repository) |
| `win95pts.marginals.json` | Win95pts | the HUJI Bayesian network repository (Gal Elidan), contributed by Jack Breese; no paper is cited |
| `cancer.marginals.json` | Cancer | K. B. Korb, A. E. Nicholson, *Bayesian Artificial Intelligence*, 2nd ed., CRC Press, 2010, §2.2.2. doi:10.1201/b10391 |

`../test_hand_calculation.py` checks the Asia and Cancer references by hand, with tables typed in from
the original papers, not from the bnlearn files.

bnlearn's author has since permitted redistribution of the network files (permission from M. Scutari
by email, 14 Dec 2026); Sachs, CHILD, Insurance, Hailfinder and Win95pts are bundled in
`examples/gallery/bnlearn/` (#1894), and their references were added then.
