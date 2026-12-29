# Gallery models: the first twenty

This page lists the first twenty models for the UnBBayes gallery. For each model it gives:

- where the model comes from and how to cite it;
- what we know about its licence, and the evidence;
- whether we **ship** a copy or only **link** to the source. **Five bnlearn networks are shipped** (Sachs, CHILD, Insurance, Hailfinder and Win95pts), in [`examples/gallery/bnlearn/`](https://github.com/UnBBayes/unbbayes/tree/main/examples/gallery/bnlearn): bnlearn's author permitted their redistribution. Every other entry of the twenty links to its source. [16 more models](#models-from-the-bnma-repository) come from the BNMA repository.

**The rule:** a model without a clear licence to redistribute is linked, not shipped.

Licences were checked on **2026-12-13**. The sources were:

- the bnlearn repository's pages, <https://www.bnlearn.com/bnrepository/> and its four `discrete-*.html` pages;
- the bnRep package on CRAN, <https://cran.r-project.org/package=bnRep>, and its GitHub repository, <https://github.com/manueleleonelli/bnRep>;
- Crossref's record for each DOI, at `api.crossref.org/works/<doi>`.

Every DOI on this page resolves at doi.org, and Crossref shows the title we cite for it. A DOI is given only where one exists.

## What the two sources say about licences

**bnlearn Bayesian network repository** (Marco Scutari)

- Every page has the same footer: "The contents of this page are licensed under the Creative Commons Attribution-Share Alike License", linking to CC BY-SA 3.0.
- The pages say nothing about the downloadable network files. Those files encode models from the cited papers.
- **Permission (14 Dec 2026):** Prof. Marco Scutari, bnlearn's author, permitted redistribution of the network files (permission from M. Scutari by email, 14 Dec 2026). The gallery ships five of them; the others stay linked until they're picked for the gallery.
- **Attribution** goes with every shipped file, in its `gallery.yaml` entry: the bnlearn repository, the HUJI Bayesian network repository (Gal Elidan, <https://www.cs.huji.ac.il/w~galel/Repository/>) where the parameters come from, and the original paper. CHILD isn't in HUJI, and Sachs was re-learned by bnlearn from the data of Sachs et al. (2005).
- If the files were ever shipped under CC BY-SA 3.0, both of its terms would apply: **attribution** (each file's citation and its bnlearn source go with it) and **share-alike** (the converted `.net` files and their provenance stay under CC BY-SA 3.0).

**bnRep** (Manuele Leonelli)

- The R package is MIT: the `DESCRIPTION` says "MIT + file LICENSE", and the LICENSE stub names "bnRep authors", 2024.
- It doesn't say what licence the networks carry. Each network comes from a published paper ("Probabilities were given within the referenced paper").
- The MIT licence covers the package code. It doesn't settle the rights to each paper's numbers.
- So bnRep networks are **linked**. A network whose source paper is open access under CC BY is a candidate for shipping later.
- Cite bnRep itself as: M. Leonelli, "bnRep: A repository of Bayesian networks from the academic literature", *Neurocomputing* 624 (2025) 129502, doi:[10.1016/j.neucom.2025.129502](https://doi.org/10.1016/j.neucom.2025.129502).

**Textbooks** (Darwiche; Korb & Nicholson)

- Their examples are **cited and linked only**. One of them, Korb & Nicholson's Cancer, is also in the BNMA repository, on a page that names both authors, under CC BY, and [that file is copied](#models-from-the-bnma-repository).

## Can UnBBayes open them today?

We checked this on 2026-12-13 with UnBBayes MCP 1.0.0, using `open_network`, then `query` with no evidence. The files were the bnlearn `.net.gz` downloads; their SHA-256 values are in `tools/gallery/catalogue.py`.

- **14 of the 16 bnlearn networks** we checked open and give exact marginals. (The 16 are the 15 bnlearn networks on this list before Win95pts was added in #1894, plus Win95pts.)
- **Pathfinder doesn't open.** The core's NET reader rejects numbers written in scientific notation (`0.000e+00`, line 462). This is a known bug ([#1684](https://github.com/UnBBayes/unbbayes/issues/1684)); once it's fixed, Pathfinder can be imported like the others.
- **Barley opens, but `query` refuses it.** Its junction tree has 25,948,259 clique-table entries, and the MCP server's limit is 20,000,000. So Barley is listed as **desktop only: too large for the web query limit**.

## Credits for the test values

The gallery's tests compare UnBBayes with reference marginals computed with pgmpy 1.1.2 from the [bnlearn Bayesian Network Repository](https://www.bnlearn.com/bnrepository/)'s BIF files (pages licensed under CC BY-SA 3.0) for Asia (Lauritzen & Spiegelhalter 1988), ALARM (Beinlich et al. 1989), CHILD (Spiegelhalter & Cowell 1992), Cancer (Korb & Nicholson 2010), and the five shipped networks: Sachs (Sachs et al. 2005), Insurance (Binder et al. 1997), Hailfinder (Abramson et al. 1996) and Win95pts (HUJI repository, contributed by J. Breese). The shipped copies give the same marginals within 1e-5. These are derived numbers, not copies of the networks; details in `tools/gallery/tests/fixtures/README.md`.

## Which models you can download

**Download** says whether the gallery may offer the model's file for download (#1798). It's **yes** only for a file we may redistribute: UnBBayes's own copy, or a bnlearn copy bundled with its author's permission. Every **yes** names its evidence and the file it offers. The Docs reviewer signs off each **yes**. The evidence was checked on **2026-12-15**; `tools/gallery/catalogue.py` (`download()`) holds the same records, and a test checks that both agree. To get a file, see [Download a model from the gallery](index.md).

| # | Id | Download | Evidence |
|---|---|---|---|
| 1 | `asia` | **yes** | UnBBayes's own file of the model by Lauritzen and Spiegelhalter (1988), [`examples/bn/net/asia.net`](https://github.com/UnBBayes/unbbayes/blob/main/examples/bn/net/asia.net), in the repository since 2009 and released with UnBBayes under the GNU LGPL. It's not bnlearn's copy. |
| 2 | `alarm` | **yes** | UnBBayes's own file of the model by Beinlich et al. (1989), [`examples/bn/net/alarm.net`](https://github.com/UnBBayes/unbbayes/blob/main/examples/bn/net/alarm.net), in the repository since 2002 and released with UnBBayes under the GNU LGPL. It's not bnlearn's copy. |
| 3 | `sachs` | **yes** | bnlearn's copy, [`examples/gallery/bnlearn/sachs.net`](https://github.com/UnBBayes/unbbayes/blob/main/examples/gallery/bnlearn/sachs.net), bundled with permission from M. Scutari by email, 14 Dec 2026 (#1894). |
| 4 | `child` | **yes** | bnlearn's copy, [`examples/gallery/bnlearn/child.net`](https://github.com/UnBBayes/unbbayes/blob/main/examples/gallery/bnlearn/child.net), bundled with permission from M. Scutari by email, 14 Dec 2026 (#1894). |
| 5 | `darwiche-exam-grade` | no | Textbook example: cited and linked only (the book's copyright). |
| 6 | `kn-cancer` | no | The book stays linked only. The network is copied from the [BNMA page](https://bnma.co/bn/99), which names both authors, under the licence given there: see [Models from the BNMA repository](#models-from-the-bnma-repository). |
| 7 | `kn-earthquake` | no | Textbook example: cited and linked only (the book's copyright). |
| 8 | `bnrep-earthquake` | no | Linked to bnRep. The package is MIT, but the network's licence isn't stated; its numbers come from the paper. |
| 9 | `bnrep-accidents` | no | Linked to bnRep. The package is MIT, but the network's licence isn't stated; its numbers come from the paper. |
| 10 | `hepar2` | no | Linked to bnlearn; the file isn't bundled. bnlearn states no licence for its files; M. Scutari's permission (#1894) covers it once it's picked for the gallery. |
| 11 | `pathfinder` | no | Linked to bnlearn; the file isn't bundled. bnlearn states no licence for its files; M. Scutari's permission (#1894) covers it once it's picked for the gallery. UnBBayes's own `examples/bn/net/Pathfinder.net` has no recorded provenance. |
| 12 | `mildew` | no | Linked to bnlearn; the file isn't bundled. bnlearn states no licence for its files; M. Scutari's permission (#1894) covers it once it's picked for the gallery. |
| 13 | `hailfinder` | **yes** | bnlearn's copy, [`examples/gallery/bnlearn/hailfinder.net`](https://github.com/UnBBayes/unbbayes/blob/main/examples/gallery/bnlearn/hailfinder.net), bundled with permission from M. Scutari by email, 14 Dec 2026 (#1894). |
| 14 | `survey` | no | Linked to bnlearn; the file isn't bundled. bnlearn states no licence for its files; M. Scutari's permission (#1894) covers it once it's picked for the gallery. |
| 15 | `insurance` | **yes** | bnlearn's copy, [`examples/gallery/bnlearn/insurance.net`](https://github.com/UnBBayes/unbbayes/blob/main/examples/gallery/bnlearn/insurance.net), bundled with permission from M. Scutari by email, 14 Dec 2026 (#1894). |
| 16 | `water` | no | Linked to bnlearn; the file isn't bundled. bnlearn states no licence for its files; M. Scutari's permission (#1894) covers it once it's picked for the gallery. |
| 17 | `andes` | no | Linked to bnlearn; the file isn't bundled. bnlearn states no licence for its files; M. Scutari's permission (#1894) covers it once it's picked for the gallery. |
| 18 | `barley` | no | Linked to bnlearn; the file isn't bundled. bnlearn states no licence for its files; M. Scutari's permission (#1894) covers it once it's picked for the gallery. |
| 19 | `bnrep-estuary` | no | Linked to bnRep. The package is MIT, but the network's licence isn't stated; its numbers come from the paper. The paper is CC BY, so it's a candidate for later. |
| 20 | `win95pts` | **yes** | bnlearn's copy, [`examples/gallery/bnlearn/win95pts.net`](https://github.com/UnBBayes/unbbayes/blob/main/examples/gallery/bnlearn/win95pts.net), bundled with permission from M. Scutari by email, 14 Dec 2026 (#1894). |

## The list

Each row gives the network's size as nodes / arcs, with the parameter count where the source page states it. **Source** opens the page where the model is published: its bnlearn or bnRep entry, or the book for textbook examples.

**Ship / link** means:

- **ship** means the gallery redistributes a copy, in `examples/gallery/bnlearn/`, with its provenance file and its `gallery.yaml` entry (#1894);
- **link** means a link to the source; nothing is redistributed;
- **link → import** means linked now, and imported by `tools/gallery/import_bnlearn.py` (#1317) into a local folder only, until it is picked for the gallery.

### Classic

| # | Id | Model | Domain | Size | Source and citation | Licence (evidence) | Ship / link |
|---|---|---|---|---|---|---|---|
| 1 | `asia` | Asia (chest clinic) | Medicine (teaching) | 8 / 8, 18 parameters | **[Source](https://www.bnlearn.com/bnrepository/discrete-small.html#asia)** · bnlearn `asia`. S. L. Lauritzen, D. J. Spiegelhalter, "Local computations with probabilities on graphical structures and their application to expert systems", *JRSS B* 50(2), 1988. doi:[10.1111/j.2517-6161.1988.tb01721.x](https://doi.org/10.1111/j.2517-6161.1988.tb01721.x) | bnlearn files: redistribution permitted (permission from M. Scutari by email, 14 Dec 2026); not bundled yet | link → import (`ship: false`; UnBBayes already has an older copy in `examples/bn/net/asia.net`) |
| 2 | `alarm` | ALARM | Medicine (patient monitoring) | 37 / 46, 509 parameters | **[Source](https://www.bnlearn.com/bnrepository/discrete-medium.html#alarm)** · bnlearn `alarm`. I. A. Beinlich, H. J. Suermondt, R. M. Chavez, G. F. Cooper, "The ALARM monitoring system…", AIME 1989, Springer. doi:[10.1007/978-3-642-93437-7_28](https://doi.org/10.1007/978-3-642-93437-7_28) | bnlearn files: redistribution permitted (permission from M. Scutari by email, 14 Dec 2026); not bundled yet | link → import (`ship: false`; UnBBayes already has an older copy in `examples/bn/net/alarm.net`) |
| 3 | `sachs` | Sachs protein signalling | Biology | 11 / 17, 178 parameters | **[Source](https://www.bnlearn.com/bnrepository/discrete-small.html#sachs)** · bnlearn `sachs`. K. Sachs, O. Perez, D. Pe'er, D. A. Lauffenburger, G. P. Nolan, "Causal protein-signaling networks derived from multiparameter single-cell data", *Science* 308, 2005. doi:[10.1126/science.1105809](https://doi.org/10.1126/science.1105809) Parameters re-learned by bnlearn from the paper's data. | bnlearn files: **redistribution permitted** (permission from M. Scutari by email, 14 Dec 2026) | **ship** ([`examples/gallery/bnlearn/sachs.net`](https://github.com/UnBBayes/unbbayes/blob/main/examples/gallery/bnlearn/sachs.net)) |
| 4 | `child` | CHILD | Medicine (neonatal diagnosis) | 20 / 25, 230 parameters | **[Source](https://www.bnlearn.com/bnrepository/discrete-medium.html#child)** · bnlearn `child`. D. J. Spiegelhalter, R. G. Cowell, "Learning in probabilistic expert systems", *Bayesian Statistics 4*, Clarendon Press, 1992 (no DOI) Not in the HUJI repository. | bnlearn files: **redistribution permitted** (permission from M. Scutari by email, 14 Dec 2026) | **ship** ([`examples/gallery/bnlearn/child.net`](https://github.com/UnBBayes/unbbayes/blob/main/examples/gallery/bnlearn/child.net)) |

1. **Asia.** It's the classic first network: a visit to Asia, smoking, and three lung diseases behind one X-ray and one symptom. It's small enough to read every table, and it shows explaining away (a positive X-ray raises both tuberculosis and cancer). It's the natural first stop in the gallery.
2. **ALARM.** It's an anaesthesia monitoring model, and the standard medium-sized benchmark for inference and structure learning. In the gallery it shows a realistic diagnostic network with many observable alarms and a few hidden causes.
3. **Sachs.** Its structure was learned from flow-cytometry data on 11 proteins and checked against known signalling pathways. It's the usual example of a network learned from data and compared with domain knowledge, so it bridges to the Learning module.
4. **CHILD.** It diagnoses congenital heart disease in newborns ("blue babies") from clinical findings. At 20 nodes, with up to 6 states per node, it's a good middle step between Asia and ALARM.

### Textbook examples (cite and link only)

| # | Id | Model | Domain | Size | Source and citation | Licence (evidence) | Ship / link |
|---|---|---|---|---|---|---|---|
| 5 | `darwiche-exam-grade` | Exam grade ("Did I earn an A?") | Teaching | 8 nodes | **[Source](https://doi.org/10.1017/CBO9780511811357)** · A. Darwiche, *Modeling and Reasoning with Bayesian Networks*, Cambridge University Press, 2009, Figure 1.3. doi:[10.1017/CBO9780511811357](https://doi.org/10.1017/CBO9780511811357). **Checked** on 2026-12-13 against the publisher's free excerpt ([PDF](https://assets.cambridge.org/97805218/84389/excerpt/9780521884389_excerpt.pdf), pages 8–9). | Book: © Cambridge University Press (publisher's terms) | link only |
| 6 | `kn-cancer` | Cancer | Teaching | 5 / 4, 10 parameters | **[Source](https://doi.org/10.1201/b10391)** · K. B. Korb, A. E. Nicholson, *Bayesian Artificial Intelligence*, 2nd ed., CRC Press, 2010, §2.2.2. doi:[10.1201/b10391](https://doi.org/10.1201/b10391). Also bnlearn `cancer` | Book: © CRC Press; bnlearn file: not stated | link only |
| 7 | `kn-earthquake` | Earthquake | Teaching | 5 / 4, 10 parameters | **[Source](https://doi.org/10.1201/b10391)** · Korb & Nicholson 2010, §2.5.1, same DOI. Also bnlearn `earthquake` | Book: © CRC Press; bnlearn file: not stated | link only |

5. **Exam grade.** This is the book's opening example. A student expects an A but sees a B, and weighs the possible causes: a question left ungraded, a wrong answer, a clerical error, a misreading. A friend's answer is the evidence. It shows several competing explanations and how evidence settles them. All 8 nodes are binary. The figure shows only three of its tables, so the entry links the book and doesn't rebuild the model.
6. **Cancer.** Pollution and smoking cause cancer, and cancer causes an X-ray result and dyspnoea. It's the book's running example for predictive, diagnostic and intercausal reasoning.
7. **Earthquake.** Korb & Nicholson's version of the burglary story, with two neighbours who call. Linked with its section number, so a reader can follow the book's worked queries.

### Engineering risk (bnRep: link only)

| # | Id | Model | Domain | Size | Source and citation | Licence (evidence) | Ship / link |
|---|---|---|---|---|---|---|---|
| 8 | `bnrep-earthquake` | Coastal maritime delays after an earthquake | Transport risk | 40 nodes | **[Source](https://github.com/manueleleonelli/bnRep/blob/master/man/earthquake.Rd)** · bnRep `earthquake`. F. Goerlandt, S. Islam, "A Bayesian network risk model for estimating coastal maritime transportation delays following an earthquake in British Columbia", *Reliability Engineering & System Safety* 214, 2021, 107708. doi:[10.1016/j.ress.2021.107708](https://doi.org/10.1016/j.ress.2021.107708) | bnRep: MIT (package code); network: not stated; paper: Elsevier TDM user licence (Crossref) | link only |
| 9 | `bnrep-accidents` | Maritime transport accidents | Transport risk | 17 nodes | **[Source](https://github.com/manueleleonelli/bnRep/blob/master/man/accidents.Rd)** · bnRep `accidents`. S. Fan, Z. Yang, E. Blanco-Davis, J. Zhang, X. Yan, "Analysis of maritime transport accidents using Bayesian networks", *Proc. IMechE Part O: J. Risk and Reliability* 234(3), 2020. *DOI not found on Crossref; to confirm.* | bnRep: MIT (package code); network: not stated | link only |

8. **Coastal maritime delays after an earthquake.** It estimates the delays to coastal shipping after a major earthquake, from port damage, the state of the routes and the emergency response. It's a modern risk model of moderate size, and it shows Bayesian networks in infrastructure resilience.
9. **Maritime transport accidents.** It links human, ship, environment and management factors to the type of accident. It's a typical risk-factor model of the kind safety engineers build from accident records.

### Medicine

| # | Id | Model | Domain | Size | Source and citation | Licence (evidence) | Ship / link |
|---|---|---|---|---|---|---|---|
| 10 | `hepar2` | HEPAR II | Medicine (liver disorders) | 70 / 123, 1,453 parameters | **[Source](https://www.bnlearn.com/bnrepository/discrete-large.html#hepar2)** · bnlearn `hepar2`. A. Oniśko, *Probabilistic Causal Models in Medicine: Application to Diagnosis of Liver Disorders*, PhD thesis, Polish Academy of Sciences, 2003 (no DOI) | bnlearn files: redistribution permitted (permission from M. Scutari by email, 14 Dec 2026); not bundled yet | link → import |
| 11 | `pathfinder` | Pathfinder | Medicine (lymph-node pathology) | 109 / 195, 72,079 parameters | **[Source](https://www.bnlearn.com/bnrepository/discrete-verylarge.html#pathfinder)** · bnlearn `pathfinder`. D. Heckerman, E. Horvitz, B. Nathwani, "Toward normative expert systems: Part I. The Pathfinder project", *Methods of Information in Medicine* 31, 1992. doi:[10.1055/s-0038-1634867](https://doi.org/10.1055/s-0038-1634867) | bnlearn files: redistribution permitted (permission from M. Scutari by email, 14 Dec 2026); not bundled yet | link only: **the core can't read the bnlearn file yet** (scientific notation) |

10. **HEPAR II.** It diagnoses liver disorders from risk factors, symptoms and lab tests, and its numbers were learned from a clinical database. It's a real-sized diagnostic model that still runs instantly.
11. **Pathfinder.** It was one of the first expert systems to use a Bayesian network, for diagnosing lymph-node diseases. It's historically important. UnBBayes already ships its own copy (`examples/bn/net/Pathfinder.net`), but that copy's provenance is not recorded, so this entry links the bnlearn source until the reader bug is fixed.

### Environment

| # | Id | Model | Domain | Size | Source and citation | Licence (evidence) | Ship / link |
|---|---|---|---|---|---|---|---|
| 12 | `mildew` | Mildew (MIDAS) | Agriculture | 35 / 46, 540,150 parameters | **[Source](https://www.bnlearn.com/bnrepository/discrete-medium.html#mildew)** · bnlearn `mildew`. A. L. Jensen, F. V. Jensen, "MIDAS: an influence diagram for management of mildew in winter wheat", UAI 1996 (no DOI found) | bnlearn files: redistribution permitted (permission from M. Scutari by email, 14 Dec 2026); not bundled yet | link → import |
| 13 | `hailfinder` | Hailfinder | Weather forecasting | 56 / 66, 2,656 parameters | **[Source](https://www.bnlearn.com/bnrepository/discrete-large.html#hailfinder)** · bnlearn `hailfinder`. B. Abramson, J. Brown, W. Edwards, A. Murphy, R. L. Winkler, "Hailfinder: a Bayesian system for forecasting severe weather", *Int. J. Forecasting* 12(1), 1996. doi:[10.1016/0169-2070(95)00664-8](https://doi.org/10.1016/0169-2070(95)00664-8) Parameters from the [HUJI repository](https://www.cs.huji.ac.il/w~galel/Repository/Datasets/hailfinder/hailfinder.htm). | bnlearn files: **redistribution permitted** (permission from M. Scutari by email, 14 Dec 2026) | **ship** ([`examples/gallery/bnlearn/hailfinder.net`](https://github.com/UnBBayes/unbbayes/blob/main/examples/gallery/bnlearn/hailfinder.net)) |

12. **Mildew.** It's the chance part of MIDAS, which advises on fungicide for winter wheat from the weather, the crop and mildew. Its tables are large (over half a million parameters) but its structure is easy to read, so it shows how big a CPT can get.
13. **Hailfinder.** It forecasts severe summer hail in north-eastern Colorado by combining meteorological observations with expert judgement. It's a classic example of a model elicited from experts.

### Four more classics, and two to round out the set

| # | Id | Model | Domain | Size | Source and citation | Licence (evidence) | Ship / link |
|---|---|---|---|---|---|---|---|
| 14 | `survey` | Survey (transport use) | Social science (teaching) | 6 / 6, 21 parameters | **[Source](https://www.bnlearn.com/bnrepository/discrete-small.html#survey)** · bnlearn `survey`. M. Scutari, J.-B. Denis, *Bayesian Networks with Examples in R*, 2nd ed., Chapman & Hall, 2021. doi:[10.1201/9780429347436](https://doi.org/10.1201/9780429347436) | Book example: link only (textbook rule) | link only |
| 15 | `insurance` | Insurance | Car-insurance risk | 27 / 52, 1,008 parameters | **[Source](https://www.bnlearn.com/bnrepository/discrete-medium.html#insurance)** · bnlearn `insurance`. J. Binder, D. Koller, S. Russell, K. Kanazawa, "Adaptive probabilistic networks with hidden variables", *Machine Learning* 29, 1997. doi:[10.1023/A:1007421730016](https://doi.org/10.1023/A:1007421730016) Parameters from the [HUJI repository](https://www.cs.huji.ac.il/w~galel/Repository/Datasets/insurance/insurance.htm) (developed by Doug Edwards; contributed by John Binder). | bnlearn files: **redistribution permitted** (permission from M. Scutari by email, 14 Dec 2026) | **ship** ([`examples/gallery/bnlearn/insurance.net`](https://github.com/UnBBayes/unbbayes/blob/main/examples/gallery/bnlearn/insurance.net)) |
| 16 | `water` | Water (wastewater treatment) | Engineering (process control) | 32 / 66, 10,083 parameters | **[Source](https://www.bnlearn.com/bnrepository/discrete-medium.html#water)** · bnlearn `water`. F. V. Jensen, U. Kjærulff, K. G. Olesen, J. Pedersen, technical report (in Danish), Judex Datasystemer, Aalborg, 1989 (no DOI) | bnlearn files: redistribution permitted (permission from M. Scutari by email, 14 Dec 2026); not bundled yet | link → import |
| 17 | `andes` | ANDES (physics tutoring) | Education (student modelling) | 223 / 338, 1,157 parameters | **[Source](https://www.bnlearn.com/bnrepository/discrete-verylarge.html#andes)** · bnlearn `andes`. C. Conati, A. S. Gertner, K. VanLehn, M. J. Druzdzel, "On-line student modeling for coached problem solving using Bayesian networks", *User Modeling (UM97)*, Springer, 1997. doi:[10.1007/978-3-7091-2670-7_24](https://doi.org/10.1007/978-3-7091-2670-7_24) | bnlearn files: redistribution permitted (permission from M. Scutari by email, 14 Dec 2026); not bundled yet | link → import |
| 18 | `barley` | Barley | Agriculture | 48 / 84, 114,005 parameters | **[Source](https://www.bnlearn.com/bnrepository/discrete-medium.html#barley)** · bnlearn `barley`: a preliminary model from the Danish project on malting barley grown without pesticides (K. Kristensen, I. A. Rasmussen and others; no year or venue on the page) | bnlearn files: redistribution permitted (permission from M. Scutari by email, 14 Dec 2026); not bundled yet | link only; **desktop only: too large for the web query limit** |
| 19 | `bnrep-estuary` | Estuary ecological health | Environment | 30 nodes | **[Source](https://github.com/manueleleonelli/bnRep/blob/master/man/estuary.Rd)** · bnRep `estuary`. J. R. Zeldis, D. R. Plew, "Predicting and scoring estuary ecological health using a Bayesian belief network", *Frontiers in Marine Science* 9, 2022, 898992. doi:[10.3389/fmars.2022.898992](https://doi.org/10.3389/fmars.2022.898992) | **Paper: CC BY 4.0** (Crossref licence record). bnRep: MIT; network: not stated | link now; a **ship** candidate, because the paper is CC BY |

14. **Survey.** A six-node model of how age, sex, education, job and residence relate to the choice of transport. It's the first worked example in the bnlearn book, so it suits readers who come to UnBBayes from R.
15. **Insurance.** It estimates the expected claim costs of a car-insurance policyholder, and it has hidden variables. It's a standard benchmark with many parents per node.
16. **Water.** It models the biological processes in a wastewater treatment plant over time slices. It's a time-sliced network with large tables, and a good engineering contrast to the medical models.
17. **ANDES.** It's the student model of the Andes physics tutor: it tracks which physics rules a student knows from the steps they take while solving problems. At 223 nodes it's the largest model the web gallery can run, and it shows Bayesian networks outside medicine and engineering.
18. **Barley.** It supports decisions on growing malting barley without pesticides. It has the largest junction tree on the list, and it shows when exact inference gets expensive. It runs in UnBBayes Desktop but is over the web query limit, so the gallery lists it as desktop only.
19. **Estuary ecological health.** It scores an estuary's ecological health from nutrient loads, flushing and other stressors. The source paper is open access under CC BY 4.0, which makes it the best candidate for the first shipped bnRep import (follow-up).

### Added with the bundle (#1894)

| # | Id | Model | Domain | Size | Source and citation | Licence (evidence) | Ship / link |
|---|---|---|---|---|---|---|---|
| 20 | `win95pts` | Win95pts (printer troubleshooting) | Computing (troubleshooting) | 76 / 112, 574 parameters | **[Source](https://www.bnlearn.com/bnrepository/discrete-medium.html#win95pts)** · bnlearn `win95pts`. An expert system for printer troubleshooting in Windows 95 (Microsoft Research); parameters from the [HUJI repository](https://www.cs.huji.ac.il/w~galel/Repository/Datasets/win95pts/win95pts.htm), contributed by Jack Breese. No paper is cited for it (no DOI) | bnlearn files: **redistribution permitted** (permission from M. Scutari by email, 14 Dec 2026) | **ship** ([`examples/gallery/bnlearn/win95pts.net`](https://github.com/UnBBayes/unbbayes/blob/main/examples/gallery/bnlearn/win95pts.net)) |

20. **Win95pts.** It finds why a document didn't print in Windows 95, from the printer, the driver, the network and the application. It's a troubleshooting network, unlike the diagnostic ones above, and a common structure-learning benchmark. Its bnlearn copy differs from the HUJI original (see below).

## Cross-check against the HUJI originals

bnlearn converted most of its networks from the HUJI repository. `tools/gallery/crosscheck_huji.py` compares bnlearn's copy with HUJI's original file, table row by table row (2026-12-15):

- **Hailfinder:** the same structure and tables.
- **Insurance:** the same, except one row of `OtherCarCost`, which differs by at most 3.4e-5: HUJI's row sums to 1.000035, and bnlearn's copy is renormalised to 1.
- **Win95pts:** the same structure, but **269 of its 574 table rows differ**, in 22 variables. 238 rows are uniform (0.5, 0.5) in bnlearn's copy where HUJI's original has values, and 31 rows lack the original's leak factor (for example 0.1 where HUJI has 0.099). The gallery ships bnlearn's copy, the one structure-learning papers and the Learning benchmark use. HUJI's original can't be shipped instead: neither the [repository's index](https://www.cs.huji.ac.il/w~galel/Repository/), nor the [Win95pts page](https://www.cs.huji.ac.il/w~galel/Repository/Datasets/win95pts/win95pts.htm), nor the file itself states a licence, and Prof. Scutari's permission covers bnlearn's files only (checked 2026-12-15, #1976). The difference is noted in every Win95pts table's provenance and in its `gallery.yaml` entry.

## Models from the BNMA repository

The [repository of the Bayesian Network Modelling Association](https://bnma.co/bnrepo/) has models that their authors share, each with a licence that the site shows. Besides the twenty models above, the gallery has (#4141):

- **16 converted copies,** in [`examples/gallery/bnma/`](https://github.com/UnBBayes/unbbayes/tree/main/examples/gallery/bnma). Their licence is CC BY, version 3.0 according to the upload form of the site, read on 28 December 2026. The [folder's page](https://github.com/UnBBayes/unbbayes/blob/main/examples/gallery/bnma/README.md) names each model's authors and what we changed.
- **5 links,** without a copy.

Their answers were checked against a calculation from the original files without UnBBayes. **If you are an author, or hold the rights,** and want your name or your model taken out, open an [issue](https://github.com/UnBBayes/unbbayes/issues), and we take it off this page and stop its download at once. UnBBayes versions that are already out show its name in their list until the next version.

## Totals

Of the twenty models above; the 16 copies and 5 links from the BNMA repository come on top.

- **Shipped:** 5. Sachs, CHILD, Insurance, Hailfinder and Win95pts, in `examples/gallery/bnlearn/` (#1894).
- **Link → import (locally):** 6. Asia, ALARM, HEPAR II, Mildew, ANDES and Water. `tools/gallery/catalogue.py` lists these and the five shipped ones, and the importer converts all eleven.
- **Link only:** 9. That's the textbook examples (Darwiche's exam grade, both Korb & Nicholson, and Survey), the bnRep models (the two engineering-risk ones and Estuary), Pathfinder (until the reader bug #1684 is fixed) and Barley (desktop only).

In Portuguese: [Modelos da galeria](../pt/galeria.md).
