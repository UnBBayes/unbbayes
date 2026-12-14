# Reference marginals: where the numbers come from

The four `*.marginals.json` files hold **reference marginals computed with pgmpy 1.1.2** (exact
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
| `cancer.marginals.json` | Cancer | K. B. Korb, A. E. Nicholson, *Bayesian Artificial Intelligence*, 2nd ed., CRC Press, 2010, §2.2.2. doi:10.1201/b10391 |

`../test_hand_calculation.py` checks the Asia and Cancer references by hand, with tables typed in from
the original papers, not from the bnlearn files.

If the bnlearn files' terms turn out not to allow this use, the Asia and ALARM references can be
regenerated from UnBBayes's own `examples/bn/net/asia.net` and `alarm.net`, and the CHILD and Cancer
ones dropped.
