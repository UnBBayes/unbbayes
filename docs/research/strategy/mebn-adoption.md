# What would make MEBN and PR-OWL 2 widely used, and what UnBBayes should build first

**Status:** Reviewed — **Issue:** [#1184](https://github.com/UnBBayes/unbbayes/issues/1184) (part of
[#804](https://github.com/UnBBayes/unbbayes/issues/804)) — **Updated:** 2026-12-22 (freshness pass) —
**Code:** [`MEBNQueryService`](../../../modules/unbbayes.prs.mebn/src/main/java/unbbayes/prs/mebn/ssbn/MEBNQueryService.java),
[`TextModeRunner`](../../../modules/unbbayes.prs.mebn/src/main/java/unbbayes/TextModeRunner.java),
[LPD `Compiler`](../../../modules/unbbayes.prs.mebn/src/main/java/unbbayes/prs/mebn/compiler/Compiler.java),
the two PR-OWL 2 readers ([text mode](../../../modules/unbbayes.prs.mebn.ontology.prowl2.textmode/src/main/java/unbbayes/io/mebn/prowl2/owlapi/OWLAPICompatiblePROWL2IO.java),
[Protégé](../../../modules/unbbayes.gui.mebn.ontology.protege/src/main/java/unbbayes/io/mebn/owlapi/OWLAPICompatiblePROWL2IO.java)),
[`unbbayesplugin.hmlp`](../../../modules/unbbayesplugin.hmlp/lib/README.md), the [MCP server](../../../mcp/README.md)

## Summary

**MEBN** (Multi-Entity Bayesian Networks, Laskey 2008) writes a Bayesian model as reusable
fragments over typed entities; a query grounds the fragments into an ordinary network for the
entities at hand (a *situation-specific Bayesian network*, SSBN). **PR-OWL 2** stores such a model
in an OWL ontology. Both are well cited and rarely used: the MEBN paper has about 300 citations, but
outside the groups that created it, use is one paper per group, usually with UnBBayes where the
paper says, and UnBBayes is the only implementation with recent maintenance (since its move to
GitHub in December 2026; its SourceForge files were last updated in 2019).

The formalisms that did win users (Stan, PyMC, Pyro, NumPyro, pgmpy; and, among first-order ones,
ProbLog, as far as its unexplained download count shows) share most of four traits: a **Python front door**, **learning from data built in**, **worked
examples and notebooks**, and a **backer with a use case**. The first-order languages that lacked
them (BLOG, Figaro, Alchemy for Markov logic) went dormant, even Markov logic with ten times MEBN's
citations. MEBN lacked all four when this note was written (2026-12-09). Since then a research
learner (`mebn-learning` 0.1.0, #1721) and a headless Java query API (in `main`, unreleased, #358)
exist; neither is yet a released, `pip`-installable path.

**Recommendation.** Build access first, then learning, then the LLM front end:

1. a **headless MEBN query API** exposed as MCP tools and a thin Python client (#358), first for
   models in UBF/PR-OWL 1 with the PowerLoom knowledge base, most of which already run headless
   (11 shipped examples do not yet, #2480, including the procurement models); the Java API and a
   JSON command line are in `main` since 2026-12-22;
2. **one headless PR-OWL 2 reader** (#344, already approved), which extends the API to PR-OWL 2;
3. a **text format for MTheories** that round-trips to PR-OWL 2 (#1213);
4. **learning from relational data**: the project's own learner, `mebn-learning` (0.1.0 released
   2026-12-15; structure within templates, context gates and tables; research code, tested on
   generated data), made to run in UnBBayes (0.2.0, #1761). The HMLP code (#157) stays a
   compatibility path for Park and Laskey's published models; it is public under Apache-2.0 but
   depends on the GPL Tetrad library, so its licence needs work before it ships;
5. **one flagship open-data case study with a benchmark** against ProbLog, PSL and Markov logic (#1214);
6. **LLM-assisted drafting** of MFrags and LPD scripts, checked by the compiler (#357);
7. **knowledge-graph interop** (findings from any SPARQL endpoint, #1215).

Learning matters, but on the evidence it is the second gate, not the first: a user who cannot
install and call MEBN from a script never reaches the learning step. That ordering is a judgement
from comparison with other tools, not a measurement; the cheapest test of it, a timed onboarding
run, has a first baseline (#1212); see below. Search over MFrags and context nodes stays a research track.

!!! info "Facts, sources and recommendations"
    Facts about UnBBayes come from reading `main` at `cc719cc60` (2026-12-09), re-checked at
    `6b5d67b1a` (2026-12-22) for the code, issue and release claims; the outside-world numbers below
    were not re-fetched and stay dated 2026-12-09. Download counts come
    from SourceForge's statistics API and pypistats.org; citation counts from OpenAlex; repository
    data from the GitHub API, all retrieved on 2026-12-09 (commands in
    [Appendix A](#appendix-a-how-the-numbers-were-collected)). OpenAlex counts run below Google Scholar's,
    so use them to compare works with each other, not as absolute numbers. Claims about other tools
    and papers are cited. **Recommendations** and **opinions** are marked as such. Anything not
    checked is marked *(unverified)*.

## The question

Issue #1184 asks: MEBN and PR-OWL 2 are expressive (first-order Bayesian models over ontologies),
and UnBBayes is one of very few implementations, yet they are rarely used outside the groups that
created them. What would make them likely to be used widely, and what should UnBBayes build first?

"Widely used" needs a measure, or the recommendations cannot be checked. This note uses four, from
cheapest to most meaningful:

| Signal | What it measures | Where to read it |
|---|---|---|
| Downloads | Curiosity: someone fetched the plug-in or package | SourceForge and GitHub release statistics, PyPI |
| Time to first query | Whether a newcomer gets an answer | A scripted onboarding test, timed |
| Outside repositories and notebooks | Someone built on it | GitHub code search for the package or format |
| Outside papers that *use* the tool | Research adoption | OpenAlex citing works, read for use rather than mention |

## Background in one page

An **MFrag** is a small Bayesian network over *random variables with arguments*, for example
`HarmPotential(st, t)` for a starship `st` at time `t`. It has three kinds of node: **resident**
nodes, whose distribution the MFrag defines with a local probability distribution (**LPD**, a short
script); **input** nodes, defined in another MFrag; and **context** nodes, logical conditions that
must hold for the fragment to apply (`IsOwnStarship(st)`). A set of MFrags that together define one
joint distribution is an **MTheory** (Laskey, 2008).

Given evidence about named entities in a knowledge base (UnBBayes uses PowerLoom, or OWL through
PR-OWL 2), a query grounds the MFrags for those entities, keeping only what the query needs, and
produces an SSBN, which the junction tree then solves. PR-OWL (Costa, 2005) and PR-OWL 2 (Carvalho
et al., 2013) write the MTheory as an OWL ontology, so random variables can be tied to OWL
properties of a domain ontology. The [MEBN tutorial](../../tutorials/mebn.md) and the
[PR-OWL 2 tutorial](../../tutorials/prowl2.md) walk through the Starship example.

MEBN is one of several **first-order** (relational) probabilistic languages: they all define a
model once for *types* of things, and apply it to any number of individuals. The others are
probabilistic relational models (PRMs), Markov logic, ProbLog, BLOG, probabilistic soft logic (PSL),
and, more loosely, probabilistic programming languages with plates or loops. What MEBN adds over a
BN with plates, or over a PRM, is **context-dependent structure** (context nodes decide which
parents apply), **recursion** over ordered entities (time steps), **reference uncertainty** (which
entity a relation points to is itself uncertain) and an **unbounded number of entities**, with the
network built per query. Its ancestors are Mahoney and Laskey's network fragments (1996) and Koller
and Pfeffer's object-oriented Bayesian networks (1997).

```mermaid
flowchart LR
  subgraph MF["MFrag DangerToSelf(s, t)"]
    c1{{"IsOwnStarship(s)"}}
    i1(["HarmPotential(st, t)"]) --> r1["DangerToSelf(s, t)"]
  end
  MF -- "query DangerToSelf(ST0, T0) for starships ST1, ST2" --> SSBN
  subgraph SSBN["SSBN for the situation"]
    h1["HarmPotential(ST1, T0)"] --> d["DangerToSelf(ST0, T0)"]
    h2["HarmPotential(ST2, T0)"] --> d
  end
```

*One MFrag (simplified from the Starship example; context node as a hexagon, input node rounded,
resident node square) grounded for two starships near our own: the SSBN has one `HarmPotential`
parent per starship, and the LPD script says how to combine any number of them.*

## Landscape

### Who implements MEBN or PR-OWL today

| Tool | What it is | Status (GitHub API or site, 2026-12-09) |
|---|---|---|
| **UnBBayes** MEBN, PR-OWL 2, PR-OWL 2 RL, MEDG plug-ins | Java, LGPL; GUI, SSBN, LPD compiler, text-mode runners | Maintained; moved to GitHub on 2026-12-03 |
| **GMU HMLP** ([pcyoung75/GMU_HMLP](https://github.com/pcyoung75/GMU_HMLP)) | Cheol Young Park's MEBN-RM, MEBN parameter learning (`MEBN_LN`), HML console | Java, **Apache-2.0**, 104 Java files; last code commit 2019-09-16, licence added 2021-11-11 |
| **HML-UnBBayes** ([HML-UnBBayes/hml](https://github.com/HML-UnBBayes/hml)) | Adapter that opens a learned MTheory in UnBBayes | Java, Apache-2.0; last push 2021-11-11 |
| **EM-MEBN-training** ([giannisChnts/EM-MEBN-training](https://github.com/giannisChnts/EM-MEBN-training)) | EM parameter training on top of UnBBayes jars (CERTH, Thessaloniki) | Java, no licence; last push 2019-10-28 |
| **Quiddity\*Suite** (IET) | Commercial toolkit; the PLASMA prototype used MEBN as its logic ([Fung et al., 2005](https://cdn.aaai.org/Symposia/Spring/2005/SS-05-02/SS05-02-008.pdf)) | No public release or documentation found; appears defunct *(unverified)* |
| Python | — | No MEBN or PR-OWL package on PyPI; on GitHub, only UnBBayes's own `mebn-learning` (learning, research code, not on PyPI; added 2026-12-15) |

Two tools are sometimes mentioned with MEBN and are not MEBN: **Pronto** implements a different
probabilistic description logic (P-SROIQ), and SciCast's **MarkovEngine** reused UnBBayes's BN
engine, not its MEBN plug-in.

**Standards.** PR-OWL was never on a standards track. The W3C URW3-XG incubator report (2008)
names it only as an example of a probabilistic extension to OWL, and an incubator report carries no
W3C endorsement ([URW3-XG report](https://www.w3.org/2005/Incubator/URW3/XGR-urw3)). URREF, from the
ISIF working group on uncertainty evaluation, is an ontology for *evaluating* uncertainty handling in
fusion systems, not a reasoning language. The URSW workshop on uncertainty reasoning for the
Semantic Web ran from 2005 to 2016 ([CEUR Vol-1665](https://ceur-ws.org/Vol-1665/)); no later
edition was found *(unverified)*.

**In UnBBayes's own repository** (fact, `main` at `cc719cc60`):

- `unbbayesplugin.hmlp` is a Swing shell of 11 source files over a closed 14 MB jar,
  `HMLP_LN_RN_Mlib_v001.jar` (128 classes, no source, licence unknown). It is not in the aggregator
  build and needs PROGNOS plug-ins that are not in the repository
  ([#157](https://github.com/UnBBayes/unbbayes/issues/157); [`lib/README.md`](../../../modules/unbbayesplugin.hmlp/lib/README.md)).
  The PROGNOS sources were since located on SourceForge, and reviving them is planned for
  plug-ins P4 (#157, 2026-12-09).
  The jar's packages (`mebn_rm`, `mebn_ln`) match the folders of the public GMU_HMLP repository, so
  that repository is very likely its source *(likely, not yet verified class by class)*.
- Two PR-OWL 2 readers have diverged (OWL API 3.1 in the Protégé plug-in, 5.1.11 in text mode), and
  the Protégé one fails headless ([#344](https://github.com/UnBBayes/unbbayes/issues/344),
  [#650](https://github.com/UnBBayes/unbbayes/issues/650)). PR-OWL 1 still loads through Protégé
  3.2 and Jena 2.4 jars from about 2006 ([#345](https://github.com/UnBBayes/unbbayes/issues/345)).
- A GUI-free query service exists: `MEBNQueryService`, shipped in MEBN 1.20.19 (#346), and, in
  `main` since 2026-12-22, `HeadlessMebn` with a JSON command line (`HeadlessMebnCli`; #358 step 1,
  PR #2406; it ships in MEBN 1.22.0, not yet released). No released MCP tool or Python client
  exposes MEBN yet: the MCP server (1.2.3) covers Bayesian networks and influence diagrams only
  ([`mcp/README.md`](../../../mcp/README.md)), and the Python client `unbbayes` 0.1.0 (alpha, over the
  web server's REST API, not on PyPI) covers Bayesian networks.
- `mebn-learning`, the MEBN learning project's own learner (LGPL, Python), released 0.1.0 on
  2026-12-15 (#1721); see [learning](#learning-in-more-detail).

### Which first-order and probabilistic languages won users

Adoption signals retrieved on 2026-12-09. Downloads are pypistats.org's "last month"; citations are
OpenAlex counts for the main paper.

| System | Host | PyPI downloads / month | Latest release | Main paper, citations |
|---|---|---|---|---|
| Stan | C++ with R and Python interfaces | 4.1 M (cmdstanpy) | 2026-09 | 9,466 |
| PyMC | Python | 1.39 M | 2026-11 | 3,032 |
| Pyro | Python, PyTorch | 696 k | 2026-10 | 1,321 |
| NumPyro | Python, JAX | 728 k | 2026-09 | 1,105 |
| pgmpy | Python | 286 k | 2026-04 | 343 |
| **ProbLog** | Python + logic language | 381 k (cause unexplained, see below) | 2026-09 | 553 |
| DeepProbLog | Python, PyTorch | 225 | 2026-09 | 994 |
| pyAgrum (includes O3PRM, a PRM language) | C++ with Python | 14.6 k | 2026-12 | 47 |
| PSL | Java core, Python wrapper | 355 (pslpython) | 2026-10 (PyPI) | 280 |
| BLOG | Java | — | 2017 | 240 |
| Figaro | Scala | — | 2017 | (book, 2016) |
| Markov logic: Alchemy, Tuffy | C++, Java | — | Tuffy last push 2014 | **3,271** |
| **MEBN / PR-OWL** | Java (UnBBayes) | — | 2026-12 | **307** (MEBN), 156 (PR-OWL), 57 (PR-OWL 2.0) |

Sources: [pypistats.org](https://pypistats.org), the GitHub API, [OpenAlex](https://api.openalex.org);
paper links in [References](#references). ProbLog's download count is high for a research language,
and no industrial user was found; it may come from a transitive dependency or CI *(unverified)*.

What the table shows (facts): every system above 100 k downloads a month is Python-first or has a
first-class Python and R interface. Every JVM or Scala language in the table is dormant or slow.
Citations and use come apart: Markov logic has more citations than anything in the table except
Stan, and its tools are dormant. MEBN shows the same pattern at a tenth of the scale.

### Why the winners spread

1. **Software and examples, not just the method.** A review by Štrumbelj, Gelman, Vehtari and
   others ([*Statistical Science*, 2024](https://projecteuclid.org/journals/statistical-science/volume-39/issue-1/Past-Present-and-Future-of-Software-for-Bayesian-Inference/10.1214/23-STS907.pdf))
   names what the popular tools share: documentation and case studies, interfaces in the major
   languages around one core, and an open community from the start. It notes that a new language
   is mostly learned from worked examples with code and data.
2. **Fitting is the main operation.** Stan and PyMC were among the first to ship HMC/NUTS with
   automatic differentiation; Pyro and NumPyro sit on PyTorch and JAX. In these tools, "learning"
   is posterior inference over parameters, the same operation as answering a query, so users fit
   models to data and never type the numbers in. In MEBN, parameter learning is a separate offline
   step that fills LPDs; matching the PPLs' one-operation experience would need LPDs with
   parameters as random variables, which Laskey (2008) allows in principle and no tool implements
   *(opinion on the last point)*.
3. **Books as notebooks.** *Bayesian Methods for Hackers* (28 k GitHub stars, written for PyMC) and
   the PyMC and NumPyro ports of *Statistical Rethinking* act as on-ramps into the libraries.
4. **A backer and a use case.** Uber open-sourced Pyro; Microsoft open-sourced Infer.NET, which runs
   TrueSkill 2; PyMC Labs sells marketing-mix models built on PyMC (pymc-marketing, 150 k downloads a
   month).

### Why the others faded

- **Markov logic**: grounding did not scale. Alchemy spent more than 96% of its time grounding;
  Tuffy cut a 7-hour grounding to under 2 minutes by moving it into a database
  ([Niu et al., VLDB 2011](https://arxiv.org/abs/1104.3216)). The approach
  reached production inside DeepDive, which became Lattice.io (bought by Apple in 2017), not as a
  general language.
- **BLOG and Figaro**: JVM languages without gradient-based learning *(opinion)*; last releases in
  2017. BLOG's best-known descendant, NET-VISA, has produced a seismic bulletin at the CTBTO since 2017,
  used by its analysts since 2018 ([Arora et al., 2020](https://aima.eecs.berkeley.edu/~russell/papers/pageoph20-netvisa.pdf)); whether
  it is written in BLOG is *unverified*.
- **The pattern** *(opinion, from these two cases)*: first-order models succeed inside one
  application more often than first-order languages win a user base. "Ship a compelling MEBN
  application" and "grow MEBN's users" are different goals.

### Related approaches the table leaves out

PR-OWL's closest competitors for "probabilistic ontologies" are **probabilistic description
logics**: DISPONTE semantics with the TRILL and BUNDLE reasoners (Riguzzi et al., 2015; maintained in
cplint), BayesOWL (Ding, Peng and Pan, 2006), and the Bayesian description logic BEL (Ceylan and
Peñaloza, 2014); Lukasiewicz and Straccia (2008) survey the
field. Other relational learners are listed under [learning](#learning-in-more-detail). For scale,
the standard answer to grounding cost is **lifted inference**, which reasons over groups of
interchangeable entities without grounding them (Poole, 2003; de Salvo Braz et al., 2005; Milch et
al., 2008, C-FOVE; Van den Broeck et al., 2011, weighted first-order model counting).

## Adoption evidence for MEBN and PR-OWL

### Citations

| Work | Year | OpenAlex citations |
|---|---|---|
| Laskey, *MEBN: A language for first-order Bayesian knowledge bases*, AIJ | 2008 | 307 |
| Costa et al., *PR-OWL: A Bayesian ontology language for the Semantic Web* | 2008 | 156 |
| Costa, PhD thesis, *Bayesian Semantics for the Semantic Web* | 2005 | 68 |
| Costa et al., *PROGNOS: predictive situational awareness with probabilistic ontologies* | 2010 | 59 |
| Carvalho et al., *PR-OWL 2.0: bridging the gap to OWL semantics* | 2013 | 57 |
| Carvalho et al., UnBBayes-MEBN (FLAIRS) | 2008–10 | 47 |
| Carvalho et al., *Probabilistic ontology and knowledge fusion for procurement fraud detection in Brazil* | 2013 | 42 |
| Carvalho et al., *Uncertainty modeling process for semantic technology* (UMP-ST) | 2016 | 19 |

**Trend.** Citations of Laskey (2008) ran 15–28 a year in 2012–2019 and 4–8 a year in 2020–2025, then
rose to 14 in 2026 so far, from papers on knowledge graphs with LLMs and on "semantic world models".
New papers with MEBN or PR-OWL in the title or abstract peaked in 2013–2019 and have been three or
fewer a year since 2021.

### Downloads

SourceForge counts for the plug-in folders, as SourceForge reports them (no bot filtering applied
by this note), 2008-01-01 to 2026-12-01 (commands in
[Appendix A](#appendix-a-how-the-numbers-were-collected)):

| Folder | Downloads |
|---|---|
| Whole project | 39,763 |
| Core | 21,321 |
| **MEBN plug-in** (includes PR-OWL 2) | **5,505** |
| OOBN, MSBN, PRM, MLN, MEDG, SBN plug-ins (together) | 1,639 |

MEBN downloads by year: 57 (2010), 173 (2012), 431 (2014), 407 (2015), **939 (2016)**, 500 (2018),
488 (2020), 247 (2022), 213 (2023), 140 (2024), 147 (2025).

What this says (opinion): MEBN is by far the most fetched UnBBayes plug-in, which fits the claim
that it is UnBBayes's distinctive feature. The curve follows the citation curve: a peak in the
mid-2010s, when the GMU and UnB groups were publishing and teaching, then a decline when the
software stopped changing (the SourceForge files were last updated in 2019). Downloads are not
users: they include bots and repeat downloads, and GitHub releases since December 2026 are not
counted.

### Who used it, for what

From the papers found (titles and abstracts, not each paper read in full):

| Domain | Groups | Engine |
|---|---|---|
| Situation assessment, defence | GMU (origin); Northwestern Polytechnical University (2010–2026); Bundeswehr University Munich (2026) | UnBBayes, or own code *(unverified per paper)* |
| Maritime domain awareness (PROGNOS) | GMU | UnBBayes |
| Procurement fraud | UnB with the Brazilian Office of the Comptroller General (CGU) | UnBBayes |
| Cyber, critical infrastructure, smart manufacturing | GMU (Park's 2017 dissertation) | HMLP + UnBBayes |
| Vehicular networks (fuzzy MEBN) | University of Waterloo | Own extension |
| Intangible cultural heritage | CERTH / Aristotle University of Thessaloniki | UnBBayes + EM training |
| Underwater robot context reasoning | Universidad Politécnica de Madrid | UnBBayes *(unverified)* |

Outside use exists, is spread over many domains, and is almost always a single paper per group. No
fielded operational MEBN system was found. That is the profile of a tool people try for one study
and do not keep: the barriers below are the candidate reasons.

### What users ran into

UnBBayes's issue tracker holds 59 MEBN-family issues, many imported from SourceForge tickets
(mapping inventory of 2026-12-08). The imported ones, most filed by users, cluster in three places: **SSBN construction
errors** on models that use reference uncertainty or several context searches per variable (#244,
#246, #248); **PR-OWL 2 I/O** (#250, #252, #262, #649); and **embedding UnBBayes** in another program
(#254: the reporter wanted to run it from one JAR). None asks for learning; one asks for
something like an API. That is weak evidence: people who wanted learning or Python may simply not
have filed an issue.

## Barriers: the hypotheses, tested against the evidence

| # | Hypothesis | Evidence for | Evidence against or missing | Verdict |
|---|---|---|---|---|
| H1 | **Access**: no `pip install`, no headless API, Java and Swing only, so MEBN cannot be called from where people work (Python, notebooks, agents) | Every high-download tool above has a Python front door; the JVM languages faded; outside users asked to embed UnBBayes (#254); `MEBNQueryService` and `HeadlessMebn` are GUI-free but reachable only from Java or a JSON command line | No survey of MEBN users; time to first query measured only for a practised user of the desktop GUI (#1212: 2.5–3.2 minutes, keystroke-level model); Python is confounded with domain, community size and funding (the winners are general ML libraries); pyAgrum has a Python door *and* a PRM language (O3PRM), and O3PRM stayed niche (47 citations); the one embedding request (#254) came from a Java user | **Plausible: necessary, not sufficient.** The cheapest barrier to remove; measure it first with a timed onboarding test |
| H2 | **Modelling cost**: MFrags and LPD scripts are written by hand with experts; learning or drafting help would cut it | Park and Laskey (2018) call manual MEBN modelling "labor-intensive"; the UMP-ST paper says the literature gives little guidance on building a probabilistic ontology; the winners learn from data by default | MEBN users are domain experts who often have *no* data (defence, fraud): learning helps only where relational data exists | **Strong**, split in two: learning (where data exists) and drafting (where it does not) |
| H3 | **Robustness and scale**: diverged readers, 2006 jars, OWL 2 DL reasoning that does not scale | Two readers (#344) and headless failures (#650); dos Santos et al. (2015) could not load the LUBM-100 benchmark with HermiT in Protégé, which led to PR-OWL 2 RL; SSBN construction bugs (#244, #246, #248) | Measurements so far are on generated and shipped models, not realistic ones: per-node tables grow as states × r^c in the number c of related instances (#1759: c = 24, 2^25 cells, 117 s), and a shipped example reaches 3.9 × 10^8 cells on one node (#2477; MEBN 1.23.0, unreleased, adds a cell cap); the exact fix filed for the table growth is counting chains for `any`, `all` and cardinality clauses (#2593) behind a size guard (#2592), and the systematic study is #1218. Grounding cost is the problem lifted inference addresses (Poole, 2003; de Salvo Braz et al., 2005; Milch et al., 2008; Van den Broeck et al., 2011), which UnBBayes does not use | **Medium.** Blocks serious use; a first-time user who loads their own data with dozens of related instances can hit it |
| H4 | **No flagship case and no benchmark**: no open-data example a newcomer can reproduce, and no comparison with ProbLog, PSL or Markov logic | The application papers use closed or defence data; the HML evaluation measured modelling time, not accuracy; the winners spread through worked examples | Starship, Vehicle Identification and the procurement example ship with UnBBayes, but are toys or synthetic (and the procurement models fail headless, #2480) | **Medium–strong** |
| H5 | **No standard** | PR-OWL never reached a standards track | ProbLog, PSL and Stan won without one | **Weak.** Not worth effort now |

Two more that the issue listed, folded into the ones above: **LPD scripting effort** (#357) is part
of H2; **inference on large and temporal SSBNs** (#1183) is part of H3. **Interop with knowledge
graphs and LLM tools** is an opportunity rather than a barrier, and appears in the interventions.

### Learning, in more detail

The issue's starting hypothesis was that robust learning is what MEBN most lacks. The evidence agrees
that it is missing, and says what exists:

- **Outside UnBBayes, mostly parameter learning has been built.** Park and Laskey
  ([arXiv 1806.02421](https://arxiv.org/abs/1806.02421), 2018) split MEBN learning into structure
  and parameters and implement parameters: Dirichlet counts for discrete variables and conditional
  linear Gaussian regression for continuous ones, over datasets built by SQL joins on a relational
  database. The structure (random variables, MFrags, parents) comes from a person, helped by a
  reference model and **MEBN-RM**, a *mapping* from a relational schema to MEBN entities, random
  variables and context nodes ([Park and Laskey, 2019](https://doi.org/10.3390/app9091743)).
  Their evaluation measured how fast people built models, not predictive accuracy.
- **In UnBBayes, since 2026-12-15:** `mebn-learning` 0.1.0 learns, per random-variable template, a
  posterior over parent sets (with aggregators such as `ANY` and noisy-or) and over subclass
  *gates*, which are exported as context nodes; its confirmation run supports parent and gate
  recovery on generated data only
  ([release page](../../../python/mebn-learning/docs/release-0.1.0.md)). It does not learn MFrag
  boundaries, nothing yet shows it on real or model-written domains, and running a learned theory
  in UnBBayes is the next release (0.2.0, #1761).
- **EM training** for MEBN parameters exists as an outside code base built on UnBBayes jars
  (CERTH, 2018–2019).
- **Structure learning is partial.** The GMU_HMLP code has an experimental learner for the parents
  inside one MFrag (`BNStructureLearning`, Tetrad's FGES search with a BDe score), switched off at
  its call site (commented out in `MFrag_Learning`). Bouhamed et al. (2011) studied organising data
  before learning MEBN structure. Outside UnBBayes, no learner was found that searches over MFrags
  or context nodes *(absence, unverified)*; `mebn-learning` (above) learns gates, a restricted form
  of context node.
- **The relational learners that did win** all ship learning inside the tool: PRMs (structure and
  parameters; Friedman, Getoor, Koller and Pfeffer, 1999), Markov logic structure learning (Kok and
  Domingos, 2005), ProbLog's learning from interpretations, DeepProbLog's gradient training,
  PSL's weight learning, boosted relational dependency networks (BoostSRL; Natarajan et al., 2012),
  and cplint's EMBLEM and SLIPCOVER for probabilistic logic programs (Bellodi and Riguzzi, 2013, 2015).

What follows (opinion): learning helps where the data is relational, which is exactly MEBN's home
ground. The project took its own route (`mebn-learning`) rather than reviving HMLP first; HMLP's
parameter learning stays **fairly cheap to revive** for compatibility with the published models,
once its Tetrad dependency is dealt with. Structure learning beyond parents and gates within a given
template (search over MFrag boundaries) is a research project, and the go/no-go for 2027 is decided
in [MEBN structure learning](mebn-structure-learning.md) (#1217). And
learning alone would not have saved MEBN: Markov logic shipped structure learning in 2005 and still
faded, for want of scale and a Python front door.

## Interventions, ranked

Ranked by expected effect on the adoption signals per unit of effort, and by dependency. Sizes use
the repository's scale (S: days; M: weeks; L: one to three months).

```mermaid
flowchart LR
  A["1. MEBN API: MCP tools + Python client (#358)"] -. "extended to PR-OWL 2 by" .-> R["2. One headless PR-OWL 2 reader (#344)"]
  T["3. Text format for MTheories (#1213)"] --> L["6. LLM drafting (#357)"]
  A --> F["5. Flagship case study + benchmark (#1214)"]
  H["4. Learning: mebn-learning (#1761); HMLP (#157)"] --> F
  T --> F
  A --> K["7. Knowledge-graph findings (#1215)"]
  A --> W["Web platform MEBN view (#1216)"]
  A --> D["DBN bridge (#1183)"]
  H -.-> S["Research: structure learning"]
```

| Rank | Intervention | Evidence behind it | Size | Adoption metric |
|---|---|---|---|---|
| 1 | **MEBN query API for scripts and agents**: load an MTheory, add findings, query, get marginals and SSBN warnings as JSON; as MCP tools next to the BN ones, and a thin Python client (`pip install`) that starts the server | H1; all high-download tools have a Python door; no MCP server for a first-order language was found; `MEBNQueryService` is already GUI-free, and its tests load the Starship model with PowerLoom and build SSBNs without a display (`MEBNQueryServiceTest`); `HeadlessMebn` and its JSON command line are in `main` (#2406); only PR-OWL 2 needs a display today | Java API and JSON command line for UBF/PR-OWL 1: done in `main` (#2406), to release in MEBN 1.22.0; S for MCP tools on top; S–M to extend the existing `unbbayes` Python client (rather than a new package) and publish it to PyPI; PR-OWL 2 once rank 2 lands | Median time, across 5 testers new to MEBN, to answer a *scripted* query (load a model, add two findings, read a posterior into a variable) from Python or an agent, against the same task through the desktop GUI (baseline, #1212: 2.5–3.2 minutes for a practised user, keystroke-level model; first-time users not yet timed). Target: the scripted path faster than the GUI path, and under 10 minutes; ≥ 3 outside GitHub repositories importing the client by 2027-12; PyPI downloads counted without mirrors, as a secondary signal only |
| 2 | **One headless PR-OWL 2 reader** (#344, with #650, #649) | H3; the readers' divergence causes the headless failures that keep PR-OWL 2 models out of rank 1 on a server | L (already approved as the MEBN family's main project) | Every shipped PR-OWL 2 example loads, saves and reloads headless in CI; zero PR-OWL 2 I/O bugs open for 90 days |
| 3 | **A text format for MTheories** (#1213) that round-trips to PR-OWL 2: entities, random variables, MFrags and LPD scripts in one readable file, starting from Park and Laskey's "script MEBN" | Winners are code-first, and models are learned from examples with code; OWL/XML is unreadable in a diff or a notebook; an LLM writes and a reviewer checks text far better than OWL *(opinion)* | M | Share of shipped examples available in the format (target: all); outside repositories that contain the format; LLM drafts that compile (rank 6) |
| 4 | **Learning from relational data**: run a theory learned by `mebn-learning` in UnBBayes (export and query, 0.2.0, #1761), and expose learning as an action and an MCP tool | H2; `mebn-learning` 0.1.0 learns parent sets, gates and tables, supported on generated data only. HMLP (#157) is the compatibility path for Park and Laskey's models, planned for plug-ins P4: its code is under Apache-2.0, but 14 of its files import Tetrad (GPL), including the LPD learning classes, and two files are marked as decompiled (`BNStructureLearning`, `RDB/Bin`); Tetrad's search can be replaced by UnBBayes's own learners ([MEBN structure learning](mebn-structure-learning.md)), its data set and discretizer still need replacing | M for 0.2.0; HMLP M–L, licence audit first | A notebook that goes from a dataset to a fitted MTheory in one call, by 2027-06; held-out log-likelihood against hand-written LPDs on one example, reported either way |
| 5 | **One flagship case study with open data and a benchmark** (#1214): a notebook series on one domain (candidates: Brazilian procurement open data, which the fraud work used, and which needs #2480 fixed first; or open maritime AIS data; candidate domains are compared in [Public ontologies for example MEBN and PR-OWL 2 models](mebn-example-ontologies.md), #1517), plus a comparison with ProbLog, PSL and Markov logic on a standard relational dataset | H4; the winners spread through worked examples; no MEBN accuracy benchmark exists | M | ≥ 2 outside reproductions (an issue, fork or paper that reruns the notebook) within a year of publication; the benchmark result, reported either way |
| 6 | **LLM-assisted drafting** of MFrags and LPD scripts from a description or an ontology, following UMP-ST steps, each draft checked by the LPD compiler and shown as a diff (#357) | H2 for the many MEBN users without data; LLMs already draft flat BNs (Babakov et al., 2024; Nafar et al., 2025) and first-order or higher-order programs (Wong et al., 2023, into Church; Li, Fox and Goodman, 2024). What none of them does, as far as found, is draft MFrags and LPD scripts over an OWL ontology with a compiler in the loop | L | ≥ 70% of drafts compile on first try; node recall and posterior error against the published models of two shipped examples; time to a reviewed model |
| 7 | **Knowledge-graph findings** (#1215): read findings from any SPARQL endpoint (generalising PR-OWL 2 RL's GraphDB knowledge base), and accept per-triple confidence (RDF-star) as soft evidence | The neuro-symbolic tools (DeepProbLog, Scallop, Logic Tensor Networks) do not target OWL; the maintained probabilistic-OWL reasoners are TRILL and BUNDLE (DISPONTE semantics, in cplint), which attach probabilities to axioms rather than build Bayesian networks over entities; 2026 MEBN citations come from KG and LLM papers | M | Number of public knowledge graphs demonstrated; outside users who connect their own endpoint |
| — | **Already tracked, follow rank 1:** a MEBN view in the web platform (#1216; the platform shipped as Web 1.0.0 on 2026-12-16) and the MEBN–DBN bridge (#1183) | Access for non-programmers; temporal models | L, M | Covered by their own issues |
| — | **Research track, not a build item:** MEBN structure learning (PRM-style search over MFrag parents and context nodes); SSBN scale on realistic models (#1218) | H2, H3 | Research | Decided 2026-12-12: a bounded track for parents inside a given MFrag, no product feature in 2027 ([MEBN structure learning](mebn-structure-learning.md), #1217); SSBN scale is #1218 |

**Considered and not recommended now** (opinion):

- **Rewriting MEBN in Python.** It would give the most natural front door, but it means
  reimplementing the SSBN builder, the LPD compiler and PR-OWL 2 I/O (thousands of lines with
  known edge cases) before any user benefits. A thin client over the Java server gets most of the
  benefit for a fraction of the cost. Revisit if the Python client's users ask for things it cannot
  give (offline use, no JVM).
- **A standards push** (H5): the winners did not need one.
- **A new community venue** to replace URSW: worth doing once there is something new to show
  (ranks 1–5), not before.

## What would change this ranking

- **The onboarding baseline (#1212, 2026-12-22)** gives 2.5–3.2 minutes for a practised user on the
  desktop GUI, and names finding the plug-in and the model file as the slowest steps. If
  stopwatch-timed newcomers are also under about 10 minutes, H1 weakens for *one-off* use and the
  flagship case study (rank 5) should move up; H1 for *scripted* use is unaffected.
- **If `mebn-learning` 0.2.0 cannot run a learned theory in UnBBayes within the SSBN size guard on
  real data** (#1761, #1218), learning moves below rank 6. If the GMU_HMLP source does not build
  without PROGNOS or Tetrad, or is not the same code as the jar, the HMLP path becomes L.
- **If the benchmark shows MEBN far behind** ProbLog or PSL on accuracy or speed, the message should
  shift from "a better relational learner" to "a modelling language for experts without data", and
  rank 6 moves up.
- **If a group with a real use case and data appears** (the NET-VISA and DeepDive pattern), serving
  it beats every general item: one fielded application is worth more than downloads.

## Questions for discussion

1. Is the primary user a **Python data scientist with relational data** (who needs ranks 1, 4, 5)
   or a **domain expert without data** (who needs ranks 3, 6)? The ranking assumes the first; the
   second favours LLM drafting.
2. Should the text format (rank 3) be a new design, or adopt Park's script MEBN as it is, warts and
   all, for continuity with the published work?
3. Is it worth contacting Cheol Young Park and Kathryn Laskey before importing the HMLP code, to
   confirm it is the jar's source and to ask whether they would co-maintain it?
4. Which flagship domain has open data and a story outsiders care about: procurement fraud (Brazil's
   open data), maritime (AIS), or something new? Candidates are compared in
   [Public ontologies for example MEBN and PR-OWL 2 models](mebn-example-ontologies.md) (#1517).

## Appendix A: how the numbers were collected

All on 2026-12-09.

```sh
# SourceForge downloads for a folder (here: the MEBN plug-in), whole period and per year
B="https://sourceforge.net/projects/unbbayes/files/UnBBayes%20Plugin%20Framework/Plugins/Probabilistic%20Networks"
curl -s "$B/MEBN/stats/json?start_date=2008-01-01&end_date=2026-12-01" | python3 -c 'import json,sys; print(json.load(sys.stdin)["total"])'
curl -s "$B/MEBN/stats/json?start_date=2016-01-01&end_date=2016-12-31" | python3 -c 'import json,sys; print(json.load(sys.stdin)["total"])'

# Citations (OpenAlex), for example Laskey 2008
curl -s "https://api.openalex.org/works/doi:10.1016/j.artint.2007.09.006" | python3 -c 'import json,sys; print(json.load(sys.stdin)["cited_by_count"])'

# PyPI downloads in the last month
curl -s "https://pypistats.org/api/packages/pgmpy/recent"

# Repository facts
gh api repos/pcyoung75/GMU_HMLP --jq '{license: .license.spdx_id, pushed: .pushed_at}'
git -C <unbbayes checkout> show origin/main:modules/unbbayesplugin.hmlp/lib/HMLP_LN_RN_Mlib_v001.jar > hmlp.jar && unzip -l hmlp.jar | grep -c '\.class$'
```

Citation counts other than Laskey (2008), Markov logic (2006) and PR-OWL 2.0 (2013), and download
counts other than pgmpy, PyMC and ProbLog, were collected by a research agent with the same APIs and
not re-checked one by one. The per-year citation trend and the list of citing papers come from
OpenAlex's `cites:` filter. Semantic Scholar refused requests (HTTP 429), so it was not used.

## References

- Arora, N. S., Russell, S., et al. (2020). NET-VISA from cradle to adulthood. *Pure and Applied Geophysics.* [PDF](https://aima.eecs.berkeley.edu/~russell/papers/pageoph20-netvisa.pdf)
- Babakov, N., et al. (2024). Scalability of Bayesian network structure elicitation with large language models. [arXiv 2407.09311](https://arxiv.org/abs/2407.09311)
- Bach, S. H., Broecheler, M., Huang, B., Getoor, L. (2017). Hinge-loss Markov random fields and probabilistic soft logic. *JMLR.* [arXiv 1505.04406](https://arxiv.org/abs/1505.04406)
- Bellodi, E., Riguzzi, F. (2013, 2015). EMBLEM and SLIPCOVER: parameter and structure learning for probabilistic logic programs. *Intelligent Data Analysis*; *Theory and Practice of Logic Programming.*
- Bouhamed, H., et al. (2011). Data-organization before learning multi-entity Bayesian networks structure. [Zenodo](https://doi.org/10.5281/zenodo.1333381)
- Carvalho, R. N., et al. (2010). UnBBayes: a first-order Bayesian tool for probabilistic ontologies. *FLAIRS* *(venue and year as indexed by OpenAlex; not re-checked)*.
- Carvalho, R. N., Laskey, K. B., Costa, P. C. G. (2013). PR-OWL 2.0 – bridging the gap to OWL semantics. *URSW 2008–2010, LNCS 7123.* [doi](https://doi.org/10.1007/978-3-642-35975-0_1)
- Carvalho, R. N., et al. (2013). Probabilistic ontology and knowledge fusion for procurement fraud detection in Brazil. *LNCS 7123.* [doi](https://doi.org/10.1007/978-3-642-35975-0_2)
- Carvalho, R. N., Laskey, K. B., Costa, P. C. G. (2016). Uncertainty modeling process for semantic technology. *PeerJ Computer Science.* [doi](https://doi.org/10.7717/peerj-cs.77)
- Ceylan, İ. İ., Peñaloza, R. (2014). The Bayesian description logic BEL. *IJCAR, LNCS 8562.*
- Costa, P. C. G. (2005). *Bayesian Semantics for the Semantic Web.* PhD thesis, George Mason University.
- Costa, P. C. G., Laskey, K. B., Laskey, K. J. (2008). PR-OWL: a Bayesian ontology language for the Semantic Web. *LNCS 5327.* [doi](https://doi.org/10.1007/978-3-540-89765-1_6)
- Costa, P. C. G., et al. (2010). PROGNOS: predictive situational awareness with probabilistic ontologies. *FUSION.* [doi](https://doi.org/10.1109/icif.2010.5711970)
- de Salvo Braz, R., Amir, E., Roth, D. (2005). Lifted first-order probabilistic inference. *IJCAI.*
- De Raedt, L., Kimmig, A., Toivonen, H. (2007). ProbLog: a probabilistic Prolog and its application in link discovery. *IJCAI.*
- Ding, Z., Peng, Y., Pan, R. (2006). BayesOWL: uncertainty modeling in Semantic Web ontologies. In *Soft Computing in Ontologies and Semantic Web*, Springer.
- dos Santos, L., Carvalho, R. N., Ladeira, M., Weigang, L., Mendes, G. (2015). PR-OWL 2 RL: a language for scalable uncertainty reasoning on the Semantic Web. *URSW, CEUR 1479.* [PDF](https://ceur-ws.org/Vol-1479/paper2.pdf)
- Fierens, D., et al. (2015). Inference and learning in probabilistic logic programs using weighted Boolean formulas. *TPLP.* [doi](https://doi.org/10.1017/s1471068414000076)
- Friedman, N., Getoor, L., Koller, D., Pfeffer, A. (1999). Learning probabilistic relational models. *IJCAI.*
- Fung, F., et al. (2005). The Quiddity*Suite / PLASMA. *AAAI Spring Symposium SS-05-02.* [PDF](https://cdn.aaai.org/Symposia/Spring/2005/SS-05-02/SS05-02-008.pdf)
- Koller, D., Pfeffer, A. (1997). Object-oriented Bayesian networks. *UAI.*
- Kok, S., Domingos, P. (2005). Learning the structure of Markov logic networks. *ICML.* [doi](https://doi.org/10.1145/1102351.1102407)
- Laskey, K. B. (2008). MEBN: a language for first-order Bayesian knowledge bases. *Artificial Intelligence* 172(2–3). [doi](https://doi.org/10.1016/j.artint.2007.09.006)
- Mahoney, S. M., Laskey, K. B. (1996). Network engineering for complex belief networks. *UAI.*
- Li, M. Y., Fox, E. B., Goodman, N. D. (2024). Automated statistical model discovery with language models. *ICML.* [PMLR v235](https://proceedings.mlr.press/v235/li24v.html)
- Lukasiewicz, T., Straccia, U. (2008). Managing uncertainty and vagueness in description logics for the Semantic Web. *Journal of Web Semantics.* [doi](https://doi.org/10.1016/j.websem.2008.04.001)
- Manhaeve, R., et al. (2018). DeepProbLog: neural probabilistic logic programming. *NeurIPS.* [arXiv 1805.10872](https://arxiv.org/abs/1805.10872)
- Milch, B., Zettlemoyer, L., Kersting, K., Haimes, M., Kaelbling, L. P. (2008). Lifted probabilistic inference with counting formulas. *AAAI.*
- Milch, B., et al. (2007). BLOG: probabilistic models with unknown objects. In *Introduction to Statistical Relational Learning*, MIT Press.
- Nafar, A., et al. (2025). Extracting probabilistic knowledge from large language models for Bayesian network parameterization. [arXiv 2505.15918](https://arxiv.org/abs/2505.15918)
- Natarajan, S., Khot, T., Kersting, K., Gutmann, B., Shavlik, J. (2012). Gradient-based boosting for statistical relational learning: the relational dependency network case. *Machine Learning* 86.
- Niu, F., Ré, C., Doan, A., Shavlik, J. (2011). Tuffy: scaling up statistical inference in Markov logic networks using an RDBMS. *VLDB.* [arXiv:1104.3216](https://arxiv.org/abs/1104.3216)
- Park, C. Y. (2017). *MEBN Learning for Predictive Situation Awareness.* PhD dissertation, George Mason University. [handle](https://hdl.handle.net/1920/11328)
- Park, C. Y., Laskey, K. B. (2018). Human-aided MEBN learning from relational data. [arXiv 1806.02421](https://arxiv.org/abs/1806.02421)
- Park, C. Y., Laskey, K. B. (2019). MEBN-RM: a mapping between multi-entity Bayesian network and relational model. *Applied Sciences* 9(9):1743. [doi](https://doi.org/10.3390/app9091743)
- Poole, D. (2003). First-order probabilistic inference. *IJCAI.*
- Richardson, M., Domingos, P. (2006). Markov logic networks. *Machine Learning* 62. [doi](https://doi.org/10.1007/s10994-006-5833-1)
- Riguzzi, F., Bellodi, E., Lamma, E., Zese, R. (2015). Probabilistic description logics under the distribution semantics (DISPONTE). *Semantic Web* 6(5).
- Štrumbelj, E., Bouchard-Côté, A., Corander, J., Gelman, A., Rue, H., Murray, L., Pesonen, H., Plummer, M., Vehtari, A. (2024). Past, present and future of software for Bayesian inference. *Statistical Science* 39(1). [PDF](https://projecteuclid.org/journals/statistical-science/volume-39/issue-1/Past-Present-and-Future-of-Software-for-Bayesian-Inference/10.1214/23-STS907.pdf)
- Van den Broeck, G., Taghipour, N., Meert, W., Davis, J., De Raedt, L. (2011). Lifted probabilistic inference by first-order knowledge compilation. *IJCAI.*
- W3C URW3-XG (2008). Uncertainty reasoning for the World Wide Web, final report. [W3C](https://www.w3.org/2005/Incubator/URW3/XGR-urw3)
- Wong, L., et al. (2023). From word models to world models: translating from natural language to the probabilistic language of thought. [arXiv 2306.12672](https://arxiv.org/abs/2306.12672)
