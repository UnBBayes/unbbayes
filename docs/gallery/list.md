# Gallery models: the first twenty

This page lists the first twenty models for the UnBBayes gallery (issue #1316, release `docs-gallery-1`). For each model it gives:

- where the model comes from and how to cite it;
- what we know about its licence, and the evidence;
- whether we **ship** a copy or only **link** to the source. **No model is shipped yet:** every entry is `ship: false`, because no licence clearly allows redistribution (Rommel, 2026-12-13).

**The rule from the issue:** a model without a clear licence to redistribute is linked, not shipped.

Licences were checked on **2026-12-13**. The sources were:

- the bnlearn repository's pages, <https://www.bnlearn.com/bnrepository/> and its four `discrete-*.html` pages;
- the bnRep package on CRAN, <https://cran.r-project.org/package=bnRep>, and its GitHub repository, <https://github.com/manueleleonelli/bnRep>;
- Crossref's record for each DOI, at `api.crossref.org/works/<doi>`.

Every DOI on this page resolves at doi.org, and Crossref shows the title we cite for it. A DOI is given only where one exists.

## What the two sources say about licences

**bnlearn Bayesian network repository** (Marco Scutari)

- Every page has the same footer: "The contents of this page are licensed under the Creative Commons Attribution-Share Alike License", linking to CC BY-SA 3.0.
- The pages say nothing about the downloadable network files. Those files encode models from the cited papers.
- **Our reading:** the licence of the *files* is not clearly stated, so under the issue's rule they are **linked**.
- **Rommel's answer (2026-12-13): ship only what a licence clearly allows**, so the bnlearn files stay link only (open question 1 below). If CC BY-SA 3.0 is taken to cover the files, it binds both of its terms: **attribution** (each file's citation and its bnlearn source go with it) and **share-alike** (the converted `.net` files and their provenance stay under CC BY-SA 3.0).

**bnRep** (Manuele Leonelli)

- The R package is MIT: the `DESCRIPTION` says "MIT + file LICENSE", and the LICENSE stub names "bnRep authors", 2024.
- It doesn't say what licence the networks carry. Each network comes from a published paper ("Probabilities were given within the referenced paper").
- The MIT licence covers the package code. It doesn't settle the rights to each paper's numbers.
- So bnRep networks are **linked** in this release (PM decision, 2026-12-13), unless the source paper itself is open access under CC BY. Importing them is a follow-up.
- Cite bnRep itself as: M. Leonelli, "bnRep: A repository of Bayesian networks from the academic literature", *Neurocomputing* 624 (2025) 129502, doi:[10.1016/j.neucom.2025.129502](https://doi.org/10.1016/j.neucom.2025.129502).

**Textbooks** (Darwiche; Korb & Nicholson)

- Their examples are **cited and linked only** (PM decision, 2026-12-13). We never ship them on our own fair-use judgment.

## Can UnBBayes open them today?

We checked this on 2026-12-13 with UnBBayes MCP 1.0.0, using `open_network`, then `query` with no evidence. The files were the bnlearn `.net.gz` downloads; their SHA-256 values are in `tools/gallery/catalogue.py`.

- **14 of the 16 bnlearn networks** we checked open and give exact marginals. (The 16 are the 15 on this list plus Win95pts, which was dropped for lack of a citation.)
- **Pathfinder doesn't open.** The core's NET reader rejects numbers written in scientific notation (`0.000e+00`, line 462). This is a core bug, for core-robust-edges.
- **Barley opens, but `query` refuses it.** Its junction tree has 25,948,259 clique-table entries, and the MCP server's limit is 20,000,000. The limit stays (TL ruling, 2026-12-13), so Barley is listed as **desktop only: too large for the web query limit**.

## The list

Each row gives the network's size as nodes / arcs, with the parameter count where the source page states it.

**Ship / link** means:

- **ship** would mean the gallery redistributes a copy. No entry is marked ship: no licence clearly allows it;
- **link** means a link to the source; nothing is redistributed;
- **link → import** means linked now, and imported by `tools/gallery/import_bnlearn.py` (#1317) if a licence ever clearly allows shipping; until then, only into a local folder.

### Classic

| # | Id | Model | Domain | Size | Source and citation | Licence (evidence) | Ship / link |
|---|---|---|---|---|---|---|---|
| 1 | `asia` | Asia (chest clinic) | Medicine (teaching) | 8 / 8, 18 parameters | bnlearn `asia`. S. L. Lauritzen, D. J. Spiegelhalter, "Local computations with probabilities on graphical structures and their application to expert systems", *JRSS B* 50(2), 1988. doi:[10.1111/j.2517-6161.1988.tb01721.x](https://doi.org/10.1111/j.2517-6161.1988.tb01721.x) | bnlearn files: not stated | link → import (`ship: false`; UnBBayes already has an older copy in `examples/bn/net/asia.net`) |
| 2 | `alarm` | ALARM | Medicine (patient monitoring) | 37 / 46, 509 parameters | bnlearn `alarm`. I. A. Beinlich, H. J. Suermondt, R. M. Chavez, G. F. Cooper, "The ALARM monitoring system…", AIME 1989, Springer. doi:[10.1007/978-3-642-93437-7_28](https://doi.org/10.1007/978-3-642-93437-7_28) | bnlearn files: not stated | link → import (`ship: false`; UnBBayes already has an older copy in `examples/bn/net/alarm.net`) |
| 3 | `sachs` | Sachs protein signalling | Biology | 11 / 17, 178 parameters | bnlearn `sachs`. K. Sachs, O. Perez, D. Pe'er, D. A. Lauffenburger, G. P. Nolan, "Causal protein-signaling networks derived from multiparameter single-cell data", *Science* 308, 2005. doi:[10.1126/science.1105809](https://doi.org/10.1126/science.1105809) | bnlearn files: not stated | link → import |
| 4 | `child` | CHILD | Medicine (neonatal diagnosis) | 20 / 25, 230 parameters | bnlearn `child`. D. J. Spiegelhalter, R. G. Cowell, "Learning in probabilistic expert systems", *Bayesian Statistics 4*, Clarendon Press, 1992 (no DOI) | bnlearn files: not stated | link → import |

1. **Asia.** It's the classic first network: a visit to Asia, smoking, and three lung diseases behind one X-ray and one symptom. It's small enough to read every table, and it shows explaining away (a positive X-ray raises both tuberculosis and cancer). It's the natural first stop in the gallery.
2. **ALARM.** It's an anaesthesia monitoring model, and the standard medium-sized benchmark for inference and structure learning. In the gallery it shows a realistic diagnostic network with many observable alarms and a few hidden causes.
3. **Sachs.** Its structure was learned from flow-cytometry data on 11 proteins and checked against known signalling pathways. It's the usual example of a network learned from data and compared with domain knowledge, so it bridges to the Learning module.
4. **CHILD.** It diagnoses congenital heart disease in newborns ("blue babies") from clinical findings. At 20 nodes, with up to 6 states per node, it's a good middle step between Asia and ALARM.

### Textbook examples (cite and link only)

| # | Id | Model | Domain | Size | Source and citation | Licence (evidence) | Ship / link |
|---|---|---|---|---|---|---|---|
| 5 | `darwiche-exam-grade` | Exam grade ("Did I earn an A?") | Teaching | 8 nodes | A. Darwiche, *Modeling and Reasoning with Bayesian Networks*, Cambridge University Press, 2009, Figure 1.3. doi:[10.1017/CBO9780511811357](https://doi.org/10.1017/CBO9780511811357). **Checked** on 2026-12-13 against the publisher's free excerpt ([PDF](https://assets.cambridge.org/97805218/84389/excerpt/9780521884389_excerpt.pdf), pages 8–9). | Book: © Cambridge University Press (publisher's terms) | link only |
| 6 | `darwiche-pregnancy` | Pregnancy tests | Teaching (medical modelling) | small | Darwiche 2009, same DOI. Cited **without a chapter**: nobody here has the book, and no readable source confirms where the example appears or its numbers. | Book: © Cambridge University Press | link only |
| 7 | `kn-cancer` | Cancer | Teaching | 5 / 4, 10 parameters | K. B. Korb, A. E. Nicholson, *Bayesian Artificial Intelligence*, 2nd ed., CRC Press, 2010, §2.2.2. doi:[10.1201/b10391](https://doi.org/10.1201/b10391). Also bnlearn `cancer` | Book: © CRC Press; bnlearn file: not stated | link only |
| 8 | `kn-earthquake` | Earthquake | Teaching | 5 / 4, 10 parameters | Korb & Nicholson 2010, §2.5.1, same DOI. Also bnlearn `earthquake` | Book: © CRC Press; bnlearn file: not stated | link only |

5. **Exam grade.** This is the book's opening example. A student expects an A but sees a B, and weighs the possible causes: a question left ungraded, a wrong answer, a clerical error, a misreading. A friend's answer is the evidence. It shows several competing explanations and how evidence settles them. All 8 nodes are binary. The figure shows only three of its tables, so the entry links the book and doesn't rebuild the model. It replaces the burglary example we had picked from memory, which we couldn't check against the book.
6. **Pregnancy tests.** Three imperfect tests (urine, blood and scan) of one hidden state, linked through the progesterone level. It shows how test sensitivity and specificity become tables, and how tests that share a cause aren't independent. The entry cites the book without a chapter and links it only. If no one can confirm the example from a readable source before publication, it is dropped.
7. **Cancer.** Pollution and smoking cause cancer, and cancer causes an X-ray result and dyspnoea. It's the book's running example for predictive, diagnostic and intercausal reasoning.
8. **Earthquake.** Korb & Nicholson's version of the burglary story, with two neighbours who call. Linked with its section number, so a reader can follow the book's worked queries.

### Engineering risk (bnRep: link only)

| # | Id | Model | Domain | Size | Source and citation | Licence (evidence) | Ship / link |
|---|---|---|---|---|---|---|---|
| 9 | `bnrep-earthquake` | Coastal maritime delays after an earthquake | Transport risk | 40 nodes | bnRep `earthquake`. F. Goerlandt, S. Islam, "A Bayesian network risk model for estimating coastal maritime transportation delays following an earthquake in British Columbia", *Reliability Engineering & System Safety* 214, 2021, 107708. doi:[10.1016/j.ress.2021.107708](https://doi.org/10.1016/j.ress.2021.107708) | bnRep: MIT (package code); network: not stated; paper: Elsevier TDM user licence (Crossref) | link only |
| 10 | `bnrep-accidents` | Maritime transport accidents | Transport risk | 17 nodes | bnRep `accidents`. S. Fan, Z. Yang, E. Blanco-Davis, J. Zhang, X. Yan, "Analysis of maritime transport accidents using Bayesian networks", *Proc. IMechE Part O: J. Risk and Reliability* 234(3), 2020. *DOI not found on Crossref; to confirm.* | bnRep: MIT (package code); network: not stated | link only |

9. **Coastal maritime delays after an earthquake.** It estimates the delays to coastal shipping after a major earthquake, from port damage, the state of the routes and the emergency response. It's a modern risk model of moderate size, and it shows Bayesian networks in infrastructure resilience.
10. **Maritime transport accidents.** It links human, ship, environment and management factors to the type of accident. It's a typical risk-factor model of the kind safety engineers build from accident records.

### Medicine

| # | Id | Model | Domain | Size | Source and citation | Licence (evidence) | Ship / link |
|---|---|---|---|---|---|---|---|
| 11 | `hepar2` | HEPAR II | Medicine (liver disorders) | 70 / 123, 1,453 parameters | bnlearn `hepar2`. A. Oniśko, *Probabilistic Causal Models in Medicine: Application to Diagnosis of Liver Disorders*, PhD thesis, Polish Academy of Sciences, 2003 (no DOI) | bnlearn files: not stated | link → import |
| 12 | `pathfinder` | Pathfinder | Medicine (lymph-node pathology) | 109 / 195, 72,079 parameters | bnlearn `pathfinder`. D. Heckerman, E. Horvitz, B. Nathwani, "Toward normative expert systems: Part I. The Pathfinder project", *Methods of Information in Medicine* 31, 1992. doi:[10.1055/s-0038-1634867](https://doi.org/10.1055/s-0038-1634867) | bnlearn files: not stated | link only: **the core can't read the bnlearn file yet** (scientific notation) |

11. **HEPAR II.** It diagnoses liver disorders from risk factors, symptoms and lab tests, and its numbers were learned from a clinical database. It's a real-sized diagnostic model that still runs instantly.
12. **Pathfinder.** It was one of the first expert systems to use a Bayesian network, for diagnosing lymph-node diseases. It's historically important. UnBBayes already ships its own copy (`examples/bn/net/Pathfinder.net`), but that copy's provenance is not recorded, so this entry links the bnlearn source until the reader bug is fixed.

### Environment

| # | Id | Model | Domain | Size | Source and citation | Licence (evidence) | Ship / link |
|---|---|---|---|---|---|---|---|
| 13 | `mildew` | Mildew (MIDAS) | Agriculture | 35 / 46, 540,150 parameters | bnlearn `mildew`. A. L. Jensen, F. V. Jensen, "MIDAS: an influence diagram for management of mildew in winter wheat", UAI 1996 (no DOI found) | bnlearn files: not stated | link → import |
| 14 | `hailfinder` | Hailfinder | Weather forecasting | 56 / 66, 2,656 parameters | bnlearn `hailfinder`. B. Abramson, J. Brown, W. Edwards, A. Murphy, R. L. Winkler, "Hailfinder: a Bayesian system for forecasting severe weather", *Int. J. Forecasting* 12(1), 1996. doi:[10.1016/0169-2070(95)00664-8](https://doi.org/10.1016/0169-2070(95)00664-8) | bnlearn files: not stated | link → import |

13. **Mildew.** It's the chance part of MIDAS, which advises on fungicide for winter wheat from the weather, the crop and mildew. Its tables are large (over half a million parameters) but its structure is easy to read, so it shows how big a CPT can get.
14. **Hailfinder.** It forecasts severe summer hail in north-eastern Colorado by combining meteorological observations with expert judgement. It's a classic example of a model elicited from experts.

### Four more classics, and two to round out the set

| # | Id | Model | Domain | Size | Source and citation | Licence (evidence) | Ship / link |
|---|---|---|---|---|---|---|---|
| 15 | `survey` | Survey (transport use) | Social science (teaching) | 6 / 6, 21 parameters | bnlearn `survey`. M. Scutari, J.-B. Denis, *Bayesian Networks with Examples in R*, 2nd ed., Chapman & Hall, 2021. doi:[10.1201/9780429347436](https://doi.org/10.1201/9780429347436) | Book example: link only (textbook rule) | link only |
| 16 | `insurance` | Insurance | Car-insurance risk | 27 / 52, 1,008 parameters | bnlearn `insurance`. J. Binder, D. Koller, S. Russell, K. Kanazawa, "Adaptive probabilistic networks with hidden variables", *Machine Learning* 29, 1997. doi:[10.1023/A:1007421730016](https://doi.org/10.1023/A:1007421730016) | bnlearn files: not stated | link → import |
| 17 | `water` | Water (wastewater treatment) | Engineering (process control) | 32 / 66, 10,083 parameters | bnlearn `water`. F. V. Jensen, U. Kjærulff, K. G. Olesen, J. Pedersen, technical report (in Danish), Judex Datasystemer, Aalborg, 1989 (no DOI) | bnlearn files: not stated | link → import |
| 18 | `andes` | ANDES (physics tutoring) | Education (student modelling) | 223 / 338, 1,157 parameters | bnlearn `andes`. C. Conati, A. S. Gertner, K. VanLehn, M. J. Druzdzel, "On-line student modeling for coached problem solving using Bayesian networks", *User Modeling (UM97)*, Springer, 1997. doi:[10.1007/978-3-7091-2670-7_24](https://doi.org/10.1007/978-3-7091-2670-7_24) | bnlearn files: not stated | link → import |
| 19 | `barley` | Barley | Agriculture | 48 / 84, 114,005 parameters | bnlearn `barley`: a preliminary model from the Danish project on malting barley grown without pesticides (K. Kristensen, I. A. Rasmussen and others; no year or venue on the page) | bnlearn files: not stated | link only; **desktop only: too large for the web query limit** |
| 20 | `bnrep-estuary` | Estuary ecological health | Environment | 30 nodes | bnRep `estuary`. J. R. Zeldis, D. R. Plew, "Predicting and scoring estuary ecological health using a Bayesian belief network", *Frontiers in Marine Science* 9, 2022, 898992. doi:[10.3389/fmars.2022.898992](https://doi.org/10.3389/fmars.2022.898992) | **Paper: CC BY 4.0** (Crossref licence record). bnRep: MIT; network: not stated | link now; a **ship** candidate, because the paper is CC BY |

15. **Survey.** A six-node model of how age, sex, education, job and residence relate to the choice of transport. It's the first worked example in the bnlearn book, so it suits readers who come to UnBBayes from R.
16. **Insurance.** It estimates the expected claim costs of a car-insurance policyholder, and it has hidden variables. It's a standard benchmark with many parents per node.
17. **Water.** It models the biological processes in a wastewater treatment plant over time slices. It's a time-sliced network with large tables, and a good engineering contrast to the medical models.
18. **ANDES.** It's the student model of the Andes physics tutor: it tracks which physics rules a student knows from the steps they take while solving problems. At 223 nodes it's the largest model the web gallery can run, and it shows Bayesian networks outside medicine and engineering. It replaces Win95pts, which we dropped because neither bnlearn nor any source we found gives a primary citation for that network (TL ruling, 2026-12-13).
19. **Barley.** It supports decisions on growing malting barley without pesticides. It has the largest junction tree on the list, and it shows when exact inference gets expensive. It runs in UnBBayes Desktop but is over the web query limit, so the gallery lists it as desktop only.
20. **Estuary ecological health.** It scores an estuary's ecological health from nutrient loads, flushing and other stressors. The source paper is open access under CC BY 4.0, which makes it the best candidate for the first shipped bnRep import (follow-up).

## Totals

- **Shipped:** none. Every entry is `ship: false` until a written yes arrives (open question 1).
- **Link → import (locally; shipped only if a licence clearly allows it):** 10. Asia, ALARM, Sachs, CHILD, HEPAR II, Mildew, Hailfinder, ANDES, Insurance and Water. `tools/gallery/catalogue.py` lists exactly these, and the importer converts all ten today into a local, uncommitted folder.
- **Link only:** 10. That's the textbook examples (both Darwiche, both Korb & Nicholson, and Survey), the bnRep models (the two engineering-risk ones and Estuary), Pathfinder (blocked by the core bug #1684) and Barley (desktop only).

## Open questions

1. **bnlearn files: with Rommel.** We ship only what a licence clearly allows (Rommel, 2026-12-13). The licence of the files is not stated, so every model stays link only (`ship: false`) until a written yes from the bnlearn maintainer arrives; asking is Rommel's call. The importer still converts the files, into a local folder that is not committed.
2. **Pathfinder.** The core's NET reader rejects scientific notation (`0.000e+00`). This is filed as #1684, in core-robust-edges. Once it's fixed, Pathfinder moves to "link → import".
3. **Darwiche entry 6.** Rommel doesn't have the book (2026-12-13), so we don't guess chapters. Entry 5 now uses the example from the publisher's free excerpt, which we checked. Entry 6 is cited without a chapter; if nobody confirms it from a readable source before publication, it is dropped.

Settled by the TL on 2026-12-13:

- **The reference.** The tests use reference marginals computed with pgmpy, and each fixture records pgmpy's version and the BIF file's SHA-256. Asia and Cancer are checked against a hand calculation as well.
- **Barley.** It's desktop only; the 20M limit stays.
- **Win95pts.** It's dropped for lack of a primary citation and replaced by ANDES.
