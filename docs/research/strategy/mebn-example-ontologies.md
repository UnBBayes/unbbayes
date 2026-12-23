# Public ontologies for example MEBN and PR-OWL 2 models

**Status:** Reviewed — **Issue:** [#1517](https://github.com/UnBBayes/unbbayes/issues/1517) (research N3;
part of [#804](https://github.com/UnBBayes/unbbayes/issues/804)) — **Updated:** 2026-12-23 —
**Code:** the [PR-OWL 2 text-mode plug-in](../../../modules/unbbayes.prs.mebn.ontology.prowl2.textmode/),
the [PR-OWL 2 upper ontology](../../../modules/unbbayes.prs.mebn.ontology.prowl2.textmode/pr-owl/pr-owl2.owl),
the [LPD script grammar](../../wiki/unbbayes-mebn-lpd-script.md), the [shipped MEBN examples](../../../examples/mebn/),
the first example built from this note, [`ProcurementRedFlags`](../../../examples/mebn/ProcurementRedFlags/) (#1983)

## Summary

**The idea (Rommel, 2026-12-12).** Build example MTheories on public ontologies that people already
use, with their classes *and* their individuals, and with probabilities that are interesting rather
than precise. The examples do not need to be learned from data. They must be useful, testable and
tied to real vocabularies.

**What this note proposes.** Five examples, each on open-licensed sources:

| # | Example | Ontology and data | Licence | Replaces or extends |
|---|---|---|---|---|
| 1 | **Scholars**: missing fields and advisors | Wikidata (people, employers, doctoral advisors), with LUBM as its synthetic twin | CC0 | New; a first tutorial that is not fiction |
| 2 | **Maritime anomalies** | NOAA MarineCadastre AIS tracks, SOSA/SSN observations, OWL-Time; vessel types from Wikidata | CC0; W3C | PROGNOS |
| 3 | **Procurement red flags** | EU eProcurement Ontology (ePO) with TED notices | EUPL-1.2; TED data terms to check | The CGU procurement fraud example |
| 4 | **Ownership chains** | GLEIF LEI Level 1 and 2 data, FIBO classes | CC0; MIT (repository) | New |
| 5 | **Rare-disease phenotypes** | MONDO or the Disease Ontology, HPO phenotypes and annotation frequencies | CC BY 4.0 / CC0; HPO custom terms | HeparII |

Each comes with its ontology slice, MFrags, resident and context nodes, one LPD script, hand-set
probabilities with a one-line reason each, and **one query it answers**. All of them can be built
on today's PR-OWL 2 text-mode plug-in from a small local OWL extract. Live queries against the
public endpoints wait for SPARQL findings (#1215). Authoring and reviewing them in git is much
easier once the text format (#1213) exists.

!!! note "Since this note was drafted (2026-12-12)"
    - **Order:** the maintainer approved building the five as **Procurement, then Maritime, Scholars,
      Ownership and Rare disease**, one issue each (#1909, recorded in #1983).
    - **Role:** the Uber TL ruled that the five are **demonstrations, not study domains** for MEBN
      learning (#1983).
    - **First build:** Procurement was built as [`ProcurementRedFlags`](../../../examples/mebn/ProcurementRedFlags/)
      (#1983, bundled with core 4.50.0). It does **not** bind to ePO or use TED data; see
      [What the first build taught us](#what-the-first-build-taught-us-procurementredflags-1983).
    - **Headless queries and tests:** a headless MEBN query API, `HeadlessMebn`, for UBF and PR-OWL 1
      models is merged for MEBN 1.22.0, not in a plug-in release yet (#358, step 1, PR #2406; PR-OWL 2 is a later
      step). Golden tests pin the PR-OWL 1 examples' posteriors (#1771, merged for MEBN 1.23.0;
      PR-OWL 2 examples in #2476).

!!! warning "Illustrative, not learned from data"
    Every probability in this note is **hand-set for illustration**. It is not estimated from data, it
    is not a finding about any real person, company, vessel or procurement, and it must not be used
    to make decisions. Examples 3 and 4 are built on real registries: their output is a demonstration
    of the method, not an assessment of any real organisation. Example 5 is **not medical advice**:
    it is not a diagnostic tool and has not been validated clinically.

!!! info "Facts, sources and recommendations"
    Licences, sizes and release dates were read from each project's pages, OWL files, the GitHub API
    and EBI's OLS4 API on 2026-12-12; public SPARQL endpoints were checked the same day with a
    trivial `ASK` query. Facts about UnBBayes come from `main` on 2026-12-12, re-checked at
    `b2fc1e9c1` (2026-12-22) for the code, the examples and the issues; the survey's counts and
    licences were not re-fetched. Each example's **expected answer** is the exact posterior of the
    grounded network for its query, computed on 2026-12-23 by UnBBayes's junction tree through the
    UnBBayes MCP server (`create_network` with the numbers in this note, then `query`). The
    networks are the SSBNs written out by hand, not yet built by the SSBN builder from the MTheory.
    Recommendations and opinions are marked. Anything not checked is marked *(unverified)*.

## What makes an ontology a good base for MEBN

MEBN needs four things from an ontology *(opinion, from the MEBN definition in Laskey, 2008, and
PR-OWL 2's mapping in Carvalho et al., 2013)*:

1. **Entity types with individuals.** MEBN reasons about named entities. An ontology with almost no
   individuals (the Pizza ontology has only five, the countries in `Country`) gives a model nothing to
   ground.
2. **Relations between entities.** Context nodes and input nodes follow relations (`advisor(s, p)`,
   `parentOf(e1, e2)`). A flat table of attributes is a Bayesian network problem, not a MEBN one.
3. **Attributes that are naturally uncertain.** Missing values, disputed claims, noisy observations,
   risk indicators.
4. **A licence that allows a slice to ship in the repository** under the project's LGPL, with
   attribution.

PR-OWL 2 ties a random variable to an OWL property with `definesUncertaintyOf`, and binds **each
argument** separately through a `MappingArgument` with `isSubjectIn` or `isObjectIn`
([`pr-owl2.owl`](../../../modules/unbbayes.prs.mebn.ontology.prowl2.textmode/pr-owl/pr-owl2.owl)).
For a Boolean relation of **three or more arguments**, or a functional node of two or more (such as
`MTI(rpt, t)` in the shipped Vehicle Identification model), the text-mode knowledge base reifies the
tuple as an individual with one property per argument (the W3C n-ary relation pattern;
`OWL2KnowledgeBase`). The catch: every argument must be mapped. If one is not, asserting a finding
for that node drops it **without an error**: no exception, only a debug line or, when some arguments are mapped, a message on standard error.

## Survey

### General knowledge graphs and vocabularies

| Source | Licence (data) | Size (date) | SPARQL (probed 2026-12-12) | OWL quality | MEBN fit |
|---|---|---|---|---|---|
| **[Wikidata](https://www.wikidata.org/wiki/Wikidata:Data_access)** | CC0 | 13.83 M instances of human (Q5) on the QLever mirror (2026-12-12); full dump `latest-all.ttl.bz2` about 127 GB (2026-12-09) | `query.wikidata.org` answered; split into main and scholarly graphs since 2025-05-09 ([WDQS graph split](https://www.wikidata.org/wiki/Wikidata:SPARQL_query_service/WDQS_graph_split)); a full mirror at `qlever.dev/api/wikidata` answered | Typed RDF, not an axiomatised ontology | **High.** People, organisations, places; statement **ranks** and qualifiers per claim ([RDF dump format](https://www.mediawiki.org/wiki/Wikibase/Indexing/RDF_Dump_Format)), a natural source of soft evidence |
| **[DBpedia](https://www.dbpedia.org/resources/sparql/)** | CC BY-SA 3.0 and GFDL | 768 classes, about 3,000 properties (ontology page, undated); 5.06 M `dbo:Person` (2026-12-12) | `dbpedia.org/sparql` answered; 10,000-row cap and 120 s timeout per its page | Lightweight OWL with domains and ranges | High; infobox extraction errors are real uncertainty |
| **[YAGO 4.5](https://arxiv.org/abs/2308.11884)** | CC BY-SA *(per a summary of its download page)* | Sizes disagree between the paper and the download page; a "tiny" dump of 201 MB (2024-04-09) | Own endpoint returned HTML; QLever's YAGO 4 index answered | Clean taxonomy with logical constraints | High, but share-alike |
| **[schema.org](https://schema.org/docs/terms.html)** | CC BY-SA 3.0 | Release 30.1 (2026-09-16) | None | Vocabulary (`domainIncludes`, `rangeIncludes`) | Vocabulary only; its instances (Web Data Commons) are "for research purposes only" |
| **FOAF** | No licence in the file *(unverified)* | About a dozen classes | None | RDFS plus some OWL | A vocabulary for people, no instances |
| **[GeoNames](https://download.geonames.org/export/dump/)** | Data CC BY 4.0 (dump readme); ontology file says CC BY 3.0 | About 12 M features *(2020 figure, secondary source)* | No working official endpoint | Small OWL file | Medium: a place hierarchy |
| **OSM-derived RDF** | ODbL | QLever `osm-planet`: 147 B triples (planet of 2026-11-30) | QLever answered; LinkedGeoData timed out | No formal ontology | Low: geometry, share-alike |
| **LUBM** ([SWAT, Lehigh](https://swat.cse.lehigh.edu/projects/lubm/)) | Terms not stated on the project page | 43 classes, 32 properties; data generated at any size | None (generated) | OWL | **High as a synthetic twin**; the PR-OWL 2 RL work was motivated by LUBM-100 not loading in Protégé with HermiT (dos Santos et al., 2015) |
| **Pizza** ([Protégé](https://protege.stanford.edu/ontologies/pizza/pizza.owl)) | CC BY 3.0 (in the file) | Five individuals (the countries) | None | Real OWL DL | TBox teaching only; UnBBayes already ships a Wine and Pizza example |

### Domain ontologies

| Domain | Source | Licence | Size and release (checked 2026-12-12) | Access | MEBN fit |
|---|---|---|---|---|---|
| Medicine | **[Disease Ontology](https://github.com/DiseaseOntology/HumanDiseaseOntology)** (DOID) | CC0 | 19,874 classes; v2026-11-30 | OBO PURL, OLS4 | Disease types |
| | **[MONDO](https://github.com/monarch-initiative/mondo)** | CC BY 4.0 | 63,607 classes; v2026-12-01 | OBO PURL, OLS4 | Disease types, merged across sources |
| | **[HPO](https://human-phenotype-ontology.github.io/license.html)** and `phenotype.hpoa` | **Custom**: cite, show the version, do not alter content or relations | 32,949 classes; 289,954 annotation rows, 226,719 with a frequency (v2026-12-09) | GitHub releases | Phenotypes, and **P(phenotype \| disease) bands** |
| | **[Orphanet ORDO](https://sciences.orphadata.com/ordo/)** | CC BY 4.0 (Orphadata); one HL7 page calls Orphanet "non-commercial" | 16,296 classes; v4.9 (2026-07-01) | OWL download | Rare diseases |
| | Symptom Ontology | CC0 | 1,020 classes | OLS4 | Symptoms |
| | SNOMED CT, UMLS | **Affiliate licence** | — | — | **Avoid** |
| | ICD-11 | CC BY-ND 3.0 IGO (no adaptations) | — | — | **Avoid** for derived models |
| Finance | **[GLEIF LEI](https://www.gleif.org/en/about/open-data)** | CC0 (a separate "LEI Data Terms of Use" page was not read) | 3,526,608 entities; 682,734 relationship records; 6,376,278 reporting exceptions (2026-12-12); daily | Files; an RDF model in Level 1 and Level 2 ontologies | **High**: who owns whom, and who declines to report it |
| | **[FIBO](https://github.com/edmcouncil/fibo)** | Repository MIT; whether it covers the ontologies is not stated | master_2026Q3 (2026-10-20), quarterly | OWL modules | Class vocabulary for legal entities and ownership |
| | OpenCorporates | ODbL share-alike, or a paid licence | — | API | **Avoid** |
| Procurement | **[ePO](https://github.com/OP-TED/ePO)** (EU eProcurement Ontology) | EUPL-1.2 | v5.2.0 (2025-10-21) | GitHub | **High**: procedures, lots, buyers, tenderers, contracts |
| | **TED open data** | Editorial content CC BY 4.0; notice data terms *(unverified)* | About 55,000 notices a week *(2024 slides)* | SPARQL at `data.ted.europa.eu` *(path unverified)* | Real instances on ePO |
| | [OCDS](https://github.com/open-contracting/standard) | Apache-2.0 (standard); data licence varies | 1.1.5 | JSON Schema; unofficial RDF | Same lifecycle as ePO |
| | Compras.gov.br | **No licence found**; Decree 8.777/2016 requires an open one without naming it | REST API (80 paths) | REST | Brazilian procurement; needs a legal check |
| Maritime | **[NOAA MarineCadastre AIS](https://github.com/ocm-marinecadastre/ais-vessel-traffic)** | CC0 (the README's "License" section; the GitHub API shows NOASSERTION because `LICENSE.md` carries the Department of Commerce software notice) | Monthly track files 2024–2025 | Downloads | **High**: real tracks, gaps, rendezvous |
| | **[SAREF4MARI](https://saref.etsi.org/saref4mari/)** (ETSI) | ETSI Forge content is BSD-3-Clause unless a repository says otherwise ([forge.etsi.org](https://forge.etsi.org/legal-matters)); the ontology file's own terms *(unverified)* | v1.1.1 (2025-08-27), 66 classes | Turtle, RDF/XML | Vessel, AIS device, anomaly, port |
| | [AISHIP](https://github.com/BurbachS/AISHIPOntology) | **CC BY-NC-SA 4.0** | 0 named individuals | OWL | Avoid (non-commercial) |
| | UN/LOCODE | Unclear | Twice yearly | CSV | Ports, after a licence check |
| Observation and time | **[SOSA/SSN](https://www.w3.org/TR/vocab-ssn/)** | W3C document licence *(ontology file licence unverified)* | W3C Recommendation (2017-10-19) | OWL | **High**: observations, sensors, results |
| | [OWL-Time](https://www.w3.org/TR/owl-time/) | W3C software and document licence | Candidate Recommendation Draft (2022-11-15) | OWL | Time steps for recursion |
| | [PROV-O](https://www.w3.org/TR/prov-o/) | W3C | Recommendation (2013-04-30) | OWL 2 RL (except five axioms) | Trust in sources |
| Cyber | D3FEND, ATT&CK (STIX), UCO | MIT; MITRE royalty-free; Apache-2.0 | D3FEND 1.6.0; ATT&CK v20.1 (2026-11-05); UCO 1.5.0 | OWL; STIX JSON; OWL/SHACL | A candidate for a sixth example; mappings rather than frequencies |

What the survey says *(recommendation)*:

- **Prefer CC0, CC BY and permissive code licences**, and keep shipped slices small (tens to hundreds
  of individuals), with attribution and the source version in a README next to each example.
- **Wikidata is the best general base**: CC0, live SPARQL, every domain, and statement ranks that
  give a test case for per-triple confidence (#1215).
- **Avoid** SNOMED CT, UMLS, ICD-11 derivatives, OpenCorporates and AISHIP. Treat HPO's "do not
  alter" terms and the TED and Compras.gov.br data licences as **open questions to settle before
  shipping a slice** (see [Questions](#questions-for-discussion)).

## The proposed examples

Notation: random variables in `CamelCase(args)`; ordinary variables in lower case; context nodes as
Boolean conditions. LPD scripts follow the [LPD grammar](../../wiki/unbbayes-mebn-lpd-script.md) but
were **not run through the compiler** for this note. The numbers in each table are the ones in the
script; the reason column says why each is plausible, not where it was measured.

### 1. Scholars: missing fields and doctoral advisors (Wikidata, LUBM twin)

**Why this one.** It is the domain everyone has met, its data is CC0 and live, and Wikidata is
full of scholars with no recorded field of work. It has a synthetic twin with the same shape (LUBM's
university schema, generated at any size), so the same MTheory serves as a tutorial, a fixture and
a demonstration of first-order reasoning on real data.

**Ontology slice.** Wikidata items with occupation researcher (Q1650915) or a doctoral advisor (P184);
properties employer (P108), educated at (P69), doctoral advisor (P184), field of work (P101), and
instance of (P31). Field values are collapsed into five states for the example. The LUBM twin maps
`Professor`, `GraduateStudent`, `advisor`, `worksFor`, `researchInterest`.

**Entities:** `Person`, `Institution`, `Field`.

| MFrag | Resident nodes | Input nodes | Context nodes |
|---|---|---|---|
| `AdvisorField_MF` | `AdvisorField(a)` ∈ {Math, Physics, CS, Biology, Other}; `Eminent(a)` ∈ {true, false} | — | `IsA(a, Person)` |
| `Field_MF` | `FieldOf(x)` ∈ {Math, Physics, CS, Biology, Other} | `AdvisorField(a)`; `InstitutionStrength(i)` | `Advisor(x) = a`; `Employer(x) = i` |
| `Institution_MF` | `InstitutionStrength(i)` ∈ {Math, Physics, CS, Biology, Other} (strongest field) | — | `IsA(i, Institution)` |
| `Productivity_MF` | `HighlyCited(x)` ∈ {true, false} | `FieldOf(x)`; `Eminent(a)` of the advisor | `Advisor(x) = a` |

`Advisor` and `Employer` are context nodes read from P184 and P108; `FieldOf` and `AdvisorField` are both
bound to P101.

**Why the advisor has its own random variables.** A student's field depending on the advisor's field
is recursion on one random variable over `Person`. What the SSBN builder does with it
([`BuilderStructureImpl.evaluateInputNodeParent`](../../../modules/unbbayes.prs.mebn/src/main/java/unbbayes/prs/mebn/ssbn/BuilderStructureImpl.java)):

- **No ordered argument (`Person`):** it treats the self-input like any other parent (the
  `createParents` branch). The code comment says users must keep the network acyclic with context
  nodes and findings. There is no depth bound and no cycle check.
- **An ordered argument (a time step):** it goes through `createRecursiveParents`, which follows the
  order.

So a chain of advisors is not refused (read from the code, not run). Whether it builds and terminates on a tree-shaped slice is
**untested**, and a cycle in the data has nothing to stop it (#1521). Until a test shows the chain
builds, this example gives the advisor's field its own random variable. That costs two things: only
one generation is modelled, and a person who is both a student and an advisor has **two unlinked
field variables** (`FieldOf` and `AdvisorField`, both bound to P101) that can disagree. Queries about
an advisor's own field must use `AdvisorField`. If the chain test passes, one variable, `FieldOf`,
with a self-input and the context `Advisor(x) = a`, replaces both.

LPD of `FieldOf(x)`, with parents `AdvisorField(a)` for the advisor `a` and `InstitutionStrength(i)`:

```text
if any a have ( AdvisorField = Math ) [ Math = 0.70, Physics = 0.10, CS = 0.12, Biology = 0.02, Other = 0.06 ]
else if any a have ( AdvisorField = Physics ) [ Math = 0.08, Physics = 0.72, CS = 0.10, Biology = 0.04, Other = 0.06 ]
else if any a have ( AdvisorField = CS ) [ Math = 0.08, Physics = 0.04, CS = 0.80, Biology = 0.03, Other = 0.05 ]
else if any a have ( AdvisorField = Biology ) [ Math = 0.02, Physics = 0.03, CS = 0.05, Biology = 0.85, Other = 0.05 ]
else if any a have ( AdvisorField = Other ) [ Math = 0.03, Physics = 0.03, CS = 0.04, Biology = 0.05, Other = 0.85 ]
else [ Math = 0.15, Physics = 0.15, CS = 0.20, Biology = 0.20, Other = 0.30 ]
```

The final `else` is reached only when the scholar has no advisor in the slice: the grammar treats a
test on an absent parent as false. `AdvisorField(a)` has the prior Math 0.15, Physics 0.15, CS 0.25,
Biology 0.25, Other 0.20.

| Number | Reason (illustrative) |
|---|---|
| P(student's field = advisor's field) between 0.70 and 0.85 | Doctoral students mostly work in their advisor's field; Biology highest because it is the broadest bucket |
| P(Math → CS) = 0.12, P(CS → Math) = 0.08 | Theory students drift between the two more than into the lab sciences |
| No advisor known: wider prior, Other = 0.30 | Without the advisor, the field is weakly informed by the institution only |
| `InstitutionStrength` adds nothing in this script | Kept as a parent with no effect, as a negative control: a structure learner should drop it; a second version can give it an effect |

**Query it answers.** *Two other students of the same advisor work in CS; scholar Q_x has no field
recorded, and neither has the advisor. What is Q_x's field?* `FieldOf(Q_x)` given
`Advisor(Q_x) = Advisor(Q_s1) = Advisor(Q_s2) = Q_a`, `FieldOf(Q_s1) = CS`, `FieldOf(Q_s2) = CS`, with
`AdvisorField(Q_a)` hidden. The evidence reaches Q_x only through the shared advisor, which is the
first-order step.

**Expected answer:** P(`FieldOf(Q_x)` = CS) = **0.780** (Math 0.088, Physics 0.047, Biology 0.033,
Other 0.052), up from 0.254 with no findings; P(`AdvisorField(Q_a)` = CS) = 0.972.

**Soft evidence (for #1215).** A field-of-work claim with **deprecated** rank becomes weak evidence
against that value, a **preferred** one strong evidence for it, and a claim with a "disputed by"
qualifier a likelihood finding *(proposed mapping; to be fixed in #1215)*.

### 2. Maritime anomalies (NOAA AIS, SOSA/SSN, OWL-Time)

**Why this one.** It modernises PROGNOS on open data. AIS gaps and close approaches between vessels
are the textbook signals for illicit transshipment ([Welch et al., 2022](https://doi.org/10.1126/sciadv.abq2109)
on AIS disabling near transshipment areas). What MEBN adds over a fixed dynamic Bayesian network is
temporal recursion *together with* pairwise relations among a varying set of vessels.

**Ontology slice.** SAREF4MARI `Vessel`, `Port` and `Anomaly` *(once its licence is confirmed;
otherwise a small local vocabulary)*; SOSA `Observation`, `hasSimpleResult`, `resultTime`; OWL-Time
`Instant` with a `before` order for time steps; vessel types from Wikidata ship classes (CC0). Data:
a few dozen tracks cut from one month of NOAA AIS, with MMSI numbers replaced by stable pseudonyms.

**Entities:** `Vessel`, `Area`, `TimeStep`.

| MFrag | Resident nodes | Input nodes | Context nodes |
|---|---|---|---|
| `Activity_MF` | `Activity(v, t)` ∈ {Transit, Fishing, Transshipment, Other} | `Activity(v, tPrev)` | `tPrev = Previous(t)`; `IsA(v, Vessel)` |
| `AISGap_MF` | `AISGap(v, t)` ∈ {true, false} | `Activity(v, t)` | — |
| `Approach_MF` | `CloseApproach(v, w, t)` ∈ {true, false} | `Activity(v, t)`; `Activity(w, t)` | `v ≠ w` |
| `Declared_MF` | `DeclaredType(v)` ∈ {Fishing, Cargo, Tanker, Other} | — | — |

`DeclaredType` binds to the AIS ship-type field; `AISGap` and `CloseApproach` are findings derived from
SOSA observations (a gap is a missing report over a threshold). `Activity(v, t)` recurses over `TimeStep`, which
is declared an *ordered* entity, so the SSBN builder follows the order (see example 1).
`CloseApproach(v, w, t)` has three arguments and binds through the n-ary pattern above. It is one
symmetric event with two nodes, `(v, w, t)` and `(w, v, t)`, so the slice records it once, for
example with an order on vessel identifiers in the context. `Approach_MF` reads `Activity` twice,
the case of engine bug #2086, fixed in MEBN 1.21.0, which this example therefore needs.

The rest of `Activity_MF`'s numbers: at the first step, Transit 0.60, Fishing 0.30, Transshipment 0.05,
Other 0.05; after that, an activity stays with 0.85 and moves to each of the other three with 0.05.
`CloseApproach(v, w, t)` is true with 0.70 if either vessel is transshipping, else 0.05.

LPD of `AISGap(v, t)`, with parent `Activity(v, t)`:

```text
if any v.t have ( Activity = Transshipment ) [ true = 0.60, false = 0.40 ]
else if any v.t have ( Activity = Fishing ) [ true = 0.15, false = 0.85 ]
else [ true = 0.05, false = 0.95 ]
```

| Number | Reason (illustrative) |
|---|---|
| P(gap \| transshipment) = 0.60 | Vessels meeting covertly often switch transponders off, but not always |
| P(gap \| fishing) = 0.15 | Coverage gaps far from shore and deliberate gaps in protected areas |
| P(gap \| transit) = 0.05 | Ordinary reception loss |
| P(Activity(v, t) = Activity(v, tPrev)) = 0.85 *(in `Activity_MF`)* | Activities last several time steps |

**Query it answers.** *How likely is it that vessel V1 was transshipping at T3, given an AIS gap at T2
and a close approach to V2 at T3?* `Activity(V1, T3)` given `AISGap(V1, T2) = true`,
`CloseApproach(V1, V2, T3) = true`.

**Expected answer:** *not yet computed*; it needs the SSBN over both vessels' histories, which is the
first test case when the example is built.

### 3. Procurement red flags (ePO and TED)

**Why this one.** It is the CGU fraud example on an ontology that a European regulator maintains, with
real notices behind it. The red flags (single bidder, short tender period, related tenderers) are the
ones procurement analysts already use ([Fazekas & Kocsis, 2020](https://doi.org/10.1017/S0007123417000461)
validate single bidding and related flags as corruption-risk indicators).

**Ontology slice.** ePO `Procedure`, `Lot`, `Buyer`, `Tenderer`, `Organisation`, `Contract`; properties
for the procedure's buyer, its lots, received tenders, the winner, and an organisation's address.
Data: a few dozen TED notices *(after the data licence is confirmed)*, or a synthetic slice in ePO
form until then.

**Entities:** `Procedure`, `Organisation`.

| MFrag | Resident nodes | Input nodes | Context nodes |
|---|---|---|---|
| `Rigging_MF` | `Collusion(p)` ∈ {true, false} | — | `IsA(p, Procedure)` |
| `Bidders_MF` | `SingleBidder(p)` ∈ {true, false} | `Collusion(p)` | — |
| `Period_MF` | `ShortTenderPeriod(p)` ∈ {true, false} | `Collusion(p)` | — |
| `Related_MF` | `RelatedToWinner(o, p)` ∈ {true, false} | `Collusion(p)` | `TenderedIn(o, p)`; `o ≠ Winner(p)` |

`TenderedIn(o, p)` is a Boolean context node, because a procedure has many tenderers (the built
model binds through a tender entity instead; pairing two such variables used to hit engine bug
#2192). `SingleBidder` and `ShortTenderPeriod` are computed from ePO properties (count of tenders;
publication and deadline dates); `RelatedToWinner` is a finding from a shared address or a GLEIF ownership link
(example 4).

LPD of `SingleBidder(p)`, with parent `Collusion(p)`:

```text
if any p have ( Collusion = true ) [ true = 0.55, false = 0.45 ]
else [ true = 0.20, false = 0.80 ]
```

| Number | Reason (illustrative) |
|---|---|
| P(Collusion) = 0.05 prior | Most procedures are clean; the prior keeps a single flag from convicting anyone |
| P(single bidder \| collusion) = 0.55 | Cover bidding or market sharing often leaves one real bid |
| P(single bidder \| clean) = 0.20 | Many honest procedures in niche markets get one bid |
| P(short tender period \| collusion) = 0.60, \| clean = 0.15 | A short deadline keeps outsiders from bidding (the values in `ProcurementRedFlags`) |
| P(related losing bidder \| collusion) = 0.30, \| clean = 0.03 | Related firms bidding against each other is rare and suspicious |

**Query it answers.** *How likely is collusion in procedure P1, given a single bidder, a short tender
period and a losing tenderer that shares an address with the winner?* `Collusion(P1)` given the three
findings.

**Expected answer:** P(`Collusion(P1)`) = **0.853**, from a prior of 0.05.

### 4. Ownership chains (GLEIF Level 1 and 2, FIBO)

**Why this one.** GLEIF publishes who owns whom for 3.5 million legal entities under CC0, and also
**reporting exceptions**: entities that decline to name their parent, with a reason. Risk that
propagates up and down an ownership chain needs a recursive, first-order model, which is MEBN's
strength.

**Ontology slice.** GLEIF Level 1 (`LegalEntity`, jurisdiction, legal form, status) and Level 2
(direct and ultimate parent relationships, reporting exceptions) in GLEIF's RDF model; FIBO's
legal-entity and control classes as the vocabulary *(after FIBO's ontology licence is confirmed)*.

**Entities:** `LegalEntity`, `Jurisdiction`.

| MFrag | Resident nodes | Input nodes | Context nodes |
|---|---|---|---|
| `Opacity_MF` | `Opaque(j)` ∈ {true, false} | — | `IsA(j, Jurisdiction)` |
| `Holding_MF` | `HoldingShell(p)` ∈ {true, false} | `Opaque(k)` | `Jurisdiction(p) = k` |
| `Shell_MF` | `ShellLike(e)` ∈ {true, false} | `Opaque(j)`; `HoldingShell(p)` of the direct parent | `Jurisdiction(e) = j`; `DirectParent(e) = p` |
| `Exception_MF` | `ParentNotReported(e)` ∈ {true, false} | `ShellLike(e)` | — |

`ParentNotReported` binds to Level 2 reporting exceptions; `DirectParent` is a context node from Level 2
relationships.

**One level, not the whole chain.** The natural model makes `ShellLike` recursive up the ownership
chain. As in example 1, the SSBN builder would treat that self-input as an ordinary parent, with no
depth bound or cycle check, and ownership graphs do contain cycles (cross-holdings). So until #1521
adds a bound, the parent gets its own random variable, `HoldingShell(p)`, and the example follows one
level of ownership. The cost is the same as in example 1: the parent's own `ParentNotReported(p)`
depends on `ShellLike(p)`, not on `HoldingShell(p)`, so evidence about the parent's reporting does
not reach the variable that informs the child.

LPD of `ShellLike(e)`, with parents `Opaque(j)` and `HoldingShell(p)` of the direct parent `p`:

```text
if any p have ( HoldingShell = true ) [ true = 0.40, false = 0.60 ]
else if any j have ( Opaque = true ) [ true = 0.15, false = 0.85 ]
else [ true = 0.02, false = 0.98 ]
```

| Number | Reason (illustrative) |
|---|---|
| P(shell-like \| shell-like parent) = 0.40 | Layered structures stack holding vehicles |
| P(parent is a holding shell \| opaque jurisdiction) = 0.25, otherwise 0.03 *(in `Holding_MF`)* | Holding vehicles cluster in secrecy jurisdictions |
| P(shell-like \| opaque jurisdiction) = 0.15 | Secrecy jurisdictions attract holding companies, most of them legitimate |
| P(shell-like) otherwise = 0.02 | Most registered entities trade |
| P(Opaque(j)) = 0.10 prior | A minority of jurisdictions are secrecy jurisdictions |
| P(parent not reported \| shell-like) = 0.50, otherwise 0.10 | Non-consolidating or undisclosed parents are common for both, more so for shells |

**Query it answers.** *How likely is entity E1 to be shell-like, given that it does not report its
parent and its direct parent is registered in an opaque jurisdiction?* `ShellLike(E1)` given
`ParentNotReported(E1) = true` and `Opaque(J2) = true` for the parent's jurisdiction.

**Expected answer:** P(`ShellLike(E1)`) = **0.416**, with E1's own jurisdiction unobserved at its
prior.

### 5. Rare-disease phenotypes (MONDO or DOID, HPO)

!!! danger "Not medical advice"
    This example demonstrates a modelling technique. It is not a diagnostic tool, has not been
    validated clinically, uses a handful of diseases chosen for illustration, and must not be used to
    make or suggest a diagnosis.

**Why this one.** HPO's annotation file is the rare case of a public ontology that ships
**probability-like numbers**: for 226,719 disease–phenotype pairs it gives a frequency, as a ratio or
as a band (obligate 100 %, very frequent 80–99 %, frequent 30–79 %, occasional 5–29 %, very rare
1–4 %; labels read from OLS4). Those bands are natural inputs for an LPD, and the disease and
phenotype hierarchies give the context.

**Ontology slice.** Five rare diseases from MONDO (CC BY 4.0) or DOID (CC0); the ten or so HPO
phenotypes annotated to them; the band of each annotation. Patients are synthetic.

**Entities:** `Patient`, `Disease`, `Phenotype`.

| MFrag | Resident nodes | Input nodes | Context nodes |
|---|---|---|---|
| `Disease_MF` | `Has(x, d)` ∈ {true, false} | — | `IsA(x, Patient)`; `IsA(d, Disease)` |
| `Phenotype_MF` | `Shows(x, f)` ∈ {true, false} | `Has(x, d)` for each disease `d` annotated with `f` | `AnnotatedWith(d, f)` (from HPO) |

`AnnotatedWith` is the context node that makes the network first-order: a phenotype's parents are
exactly the diseases annotated with it, however many there are. In the script below the parents
are combined by a deterministic OR with one band; the noisy-OR with a band per pair is the full
version further down.

LPD of `Shows(x, f)`, with parents `Has(x, d)` for every `d` with `AnnotatedWith(d, f)`; one band for
brevity ("frequent", 30–79 %, midpoint 0.55) and a leak of 0.02:

```text
if any d have ( Has = true ) [ true = 0.55, false = 0.45 ]
else [ true = 0.02, false = 0.98 ]
```

| Number | Reason (illustrative) |
|---|---|
| Band midpoints: 1.0, 0.9, 0.55, 0.17, 0.025 | The midpoint of each HPO band |
| Leak 0.02 | Phenotypes also occur without any of the modelled diseases |
| Prior P(Has) = 0.001 per disease | Rare by definition; makes the base rate visible in every query |

**The full version.** An LPD script cannot name the entities `d` or `f`, so a band per pair cannot
live in `Shows`'s script. The MEBN way is to make the band a random variable, `Band(d, f)` ∈
{obligate, very frequent, frequent, occasional, very rare, excluded}, with findings read from
`phenotype.hpoa`, as a parent of `Shows(x, f)`; the script then tests `Has = true & Band = …`. One
limit: `Shows(x, f)` with k disease parents grows as 3^k cells (each Boolean parent also has the
`absurd` state). A headless query with a cell cap refuses such a node (#2477, merged for MEBN 1.23.0,
not in a plug-in release), and without one a phenotype annotated to dozens of diseases cannot be grounded in one
node in practice.

**Query it answers.** *Given that a synthetic patient shows phenotypes F1 and F2 and not F3, which of
the five diseases is most probable?* `Has(X1, d)` for each `d` given the three findings.

**Expected answer**, for a disease annotated with all three phenotypes (and the only parent of each):
P(`Has(X1, D1)`) = **0.258**, from a prior of 0.001. The five-disease answer depends on the slice's
annotations and is *not yet computed*.

### What about Starship?

The Starship model is fiction and has no public ontology to modernise. Keep it as the classic MEBN
tutorial (Laskey, 2008), and put **Scholars** next to it as the first example on real data
*(recommendation)*.

## What the first build taught us (ProcurementRedFlags, #1983)

[`ProcurementRedFlags`](../../../examples/mebn/ProcurementRedFlags/) is example 3 grown from 4 to
29 resident nodes (relations included) in 20 MFrags, with a time step, hidden variables and noisy-or tables, a query
in the [PR-OWL 2 tutorial](../../tutorials/prowl2.md) and a test (`ProcurementRedFlagsTest`, which
compares two posteriors with hand calculations). What it
kept, what it dropped, and why:

- **Kept:** the red flags, collusion as a hidden cause, illustrative numbers stated in the file's
  description.
- **Dropped the public vocabulary.** It imports the PR-OWL 2 upper ontology, but has no
  `definesUncertaintyOf` binding, no ePO namespace and no TED data: its classes and individuals are
  local. This note's central idea, "tied to real vocabularies", did not survive the first build.
- **Dropped reference uncertainty.** The build uses `Awarded(k)` ∈ {true, false} per tender, so
  "exactly one winner per lot" is not enforced (RELEASE.txt, #1983). The builder's notes on #1983
  give the reason: an entity-valued `WinnerOf(l)` built and ran, but its LPD script could not choose
  among a varying set of tenders by their states.
- **Spelled out the noisy-or.** Collusion's noisy-or is written out as a table, not computed by a
  function.
- **Needed engine workarounds.** The file's description lists two workaround nodes, `RivalPair` and
  `InLot` (#1983). The patterns behind them match engine bugs found around the same time: #2192
  (two same-type variables bound by separate context nodes; fixed for MEBN 1.22.0, not in a plug-in
  release) and #2086 (two inputs reading the same node; fixed in MEBN 1.21.0).

**Binding to the public vocabulary** *(decided by the research lead, 2026-12-23, on #2557)*: the four
remaining builds bind every random variable that has a public property (for example P101 for
`FieldOf`) with `definesUncertaintyOf`. Where a binding cannot be made, the build lists the variable
and the reason. Restoring `ProcurementRedFlags`' ePO binding is a follow-up under the same rule.

## How the examples are used

| Use | How | Needs |
|---|---|---|
| **Docs and tutorials** | Scholars as the first PR-OWL 2 tutorial on real data; Maritime as the advanced one (recursion and time); the others as gallery pages, each with its ontology slice, MFrags and query | Today's text-mode plug-in |
| **Test fixtures** | Each example ships a small OWL slice and a fixed query set, with expected posteriors computed **by UnBBayes**, in the golden-test form ([MEBN golden tests](../../developer/mebn-golden-tests.md), #1771; PR-OWL 2 examples in #2476); covers SSBN construction with several context searches. None of the five uses reference uncertainty, where users found bugs (#244, #246, #248); a sixth variable with it would have to be added on purpose | Today's text-mode plug-in |
| **Flagship case study and web view** | Procurement or Maritime is the domain choice for the open-data case study and benchmark (#1214); Scholars is a candidate for the first non-fiction demo of the web MEBN view (#1216) | #1214, #1216 |
| **MEBN learning** | Not as study domains: the five are demonstrations, and the learner's authors do not write the domains it is studied on (#1983). They can serve as worked examples of the shapes the learner targets ([`mebn-learning`](../../../python/mebn-learning/README.md)) | — |
| **SPARQL findings (#1215)** | Each example names the SPARQL query that pulls its findings; Scholars tests Wikidata ranks as soft evidence, Maritime tests SOSA observations; acceptance test: the same posteriors from a local SPARQL store as from the built-in knowledge base | #1215 |
| **Entity import** | The examples' entity types and queries are test cases for importing OWL individuals and SPARQL results | #1215 |
| **LLM evaluation** | Renamed twins of each example (see the [N1 note](../evaluation/llm-memorization.md)) test whether a model reasons from the MTheory or from memory | The MCP MEBN tools (#358) |

For the entity-import test cases, the short form:

| Example | Ontology | Entity types | Random variables | One query |
|---|---|---|---|---|
| Scholars | Wikidata (P108, P69, P184, P101); LUBM | Person, Institution, Field | `FieldOf`, `AdvisorField`, `Eminent`, `InstitutionStrength`, `HighlyCited` | `FieldOf(x)` given the advisor's field |
| Maritime | NOAA AIS, SOSA/SSN, OWL-Time, SAREF4MARI | Vessel, Area, TimeStep | `Activity`, `AISGap`, `CloseApproach`, `DeclaredType` | `Activity(V1, T3)` given a gap and an approach |
| Procurement | ePO, TED | Procedure, Organisation | `Collusion`, `SingleBidder`, `ShortTenderPeriod`, `RelatedToWinner` | `Collusion(P1)` given three red flags |
| Ownership | GLEIF L1/L2, FIBO | LegalEntity, Jurisdiction | `Opaque`, `HoldingShell`, `ShellLike`, `ParentNotReported` | `ShellLike(E1)` given an unreported parent |
| Rare disease | MONDO/DOID, HPO | Patient, Disease, Phenotype | `Has`, `Shows` | `Has(X1, d)` given three phenotype findings |

## Dependencies

| What | Today (PR-OWL 2 text-mode plug-in) | After #1213 (text format) | After #344 (one PR-OWL 2 reader) | After #1215 (SPARQL findings) |
|---|---|---|---|---|
| Author an example | In the MEBN editor, saved as OWL; hard to review in a diff | **Written and reviewed as text**, converted to PR-OWL 2 | — | — |
| Load an ontology slice with individuals and query it headless | **Yes**: the text-mode reader runs headless (the [PR-OWL 2 API tutorial](../../tutorials/prowl2-api.md) does it for Vehicle Identification); `HeadlessMebn` (MEBN 1.22.0, not in a plug-in release) covers UBF and PR-OWL 1, PR-OWL 2 later (#358) | — | — | — |
| Edit the example in the Protégé-based editor | Through the separate Protégé reader, which fails headless (#650) and diverges from text mode | — | **Same reader everywhere** | — |
| Findings from a live endpoint (Wikidata, TED) | No: extract a slice offline with a SPARQL `CONSTRUCT` and ship it | — | — | **Yes** |
| Soft evidence from ranks or confidence | No | — | — | **Yes** |
| Recursion along a chain of people or owners (examples 1 and 4) | **Untested**: a self-input over a non-ordered type goes down the ordinary parent path, with no depth bound or cycle check; the examples use a separate random variable for the advisor or parent until a test shows the chain builds on acyclic data | — | — | — (a depth bound or cycle check: [#1521](https://github.com/UnBBayes/unbbayes/issues/1521)) |

## The examples, ranked

In the approved build order (#1909), with size on the repository's scale (S: days; M: weeks; L: one to
three months) and an adoption metric for each *(sizes and metrics are recommendations)*:

| # | Example | Size | Blockers | Adoption metric | Status |
|---|---|---|---|---|---|
| 1 | Procurement | — | ePO binding and TED licence (dropped in the first build) | Its tutorial query run by readers (page views of the tutorial section; issues filed against it); a golden test; use as #1214's domain | **Built** (#1983), without the vocabulary binding |
| 2 | Maritime | M | SAREF4MARI file licence; MEBN 1.21.0 or later (#2086); the SSBN over many vessels | A golden test; a tutorial with a timed first query; use as #1214's domain | Next |
| 3 | Scholars | S–M | Advisor chain untested (#1521); Wikidata slice size | First non-fiction tutorial with a timed first query; #1216's demo | Planned |
| 4 | Ownership | M | Cycles need #1521's bound for the full chain; FIBO ontology licence | A golden test; a gallery page | Planned |
| 5 | Rare disease | M | HPO's "do not alter" terms; the cell cap on phenotypes with many diseases (#2477) | A golden test; a gallery page with the disclaimer | Planned |

Why this order (the reasons recorded with the approval, restated): Procurement extends a model
UnBBayes already ships (CGU) and is #1214's leading domain; Maritime adds time and pairwise relations
on CC0 data; Scholars and Ownership both wait on the recursion question; Rare disease carries the
most licence and safety caveats. Each is written in the #1213 format once it exists, and gets a
live-SPARQL variant with #1215.

## Questions for discussion

1. Does HPO's "do not alter the content" term allow shipping a ten-phenotype subset with its bands?
   If not, use the Symptom Ontology (CC0) and hand-set bands, and link HPO instead.
2. Which TED notice-data licence applies, and is Compras.gov.br data open enough for a Brazilian
   version of example 3 (the original CGU story)?
3. Should Scholars replace Starship as the first tutorial, or sit next to it?
4. Is a sixth, cyber example (D3FEND and ATT&CK) worth adding, given that it maps techniques rather
   than frequencies?
5. For the ownership and procurement examples, should the shipped slices use real identifiers
   (with the disclaimer) or pseudonyms, as the maritime example does?

## Related work

- **The PR-OWL case studies these examples replace or extend:** Starship (Costa, 2005; Laskey, 2008),
  procurement fraud for Brazil's CGU (Carvalho et al., about 2011–2016), and PROGNOS for maritime
  domain awareness (Costa, Laskey and Chang, 2009). All three ship with UnBBayes; none is tied to a
  public ontology with real individuals.
- **Relational benchmarks:** the UW-CSE data set's `advisedBy` prediction (Richardson & Domingos,
  2006) is Scholars' natural twin and a standard benchmark for Markov logic, ProbLog and PSL, far more
  useful for #1214's comparison than LUBM, which tests OWL reasoning and has no uncertainty.
- **Bayesian diagnosis over HPO:** Phenomizer (Köhler et al., 2009) and BOQA (Bauer et al., 2012),
  which puts the ontology and its annotations into a Bayesian network, already do what example 5
  sketches. What MEBN adds is a patient-and-disease grounding that is reused across queries and
  combined with other MFrags.
- **Building Bayesian networks from ontologies:** BayesOWL (Ding, Peng & Pan, 2006) translates an OWL
  taxonomy into a Bayesian network; PR-OWL instead attaches first-order fragments to the ontology's
  properties.
- **Sources for the illustrative numbers:** single bidding and short tender periods as corruption-risk
  indicators (Fazekas & Kocsis, 2020); AIS disabling near transshipment hot spots (Welch et al., 2022).

## References

- Bauer, S., Köhler, S., Schulz, M. H., Robinson, P. N. (2012). Bayesian ontology querying for accurate and noise-tolerant semantic searches. *Bioinformatics* 28(19), 2502–2508. [doi](https://doi.org/10.1093/bioinformatics/bts471)

- Carvalho, R. N., Laskey, K. B., Costa, P. C. G. (2013). PR-OWL 2.0 – bridging the gap to OWL semantics. *URSW 2008–2010, LNCS 7123.* [doi](https://doi.org/10.1007/978-3-642-35975-0_1)
- Ding, Z., Peng, Y., Pan, R. (2006). BayesOWL: uncertainty modeling in semantic web ontologies. In *Soft Computing in Ontologies and Semantic Web*, Springer, Studies in Fuzziness and Soft Computing *(pages unverified)*. [PDF](https://userpages.cs.umbc.edu/ypeng/Publications/2005/BayesOWL-BookChapter.pdf)
- dos Santos, L., Carvalho, R. N., Ladeira, M., Weigang, L., Mendes, G. (2015). PR-OWL 2 RL: a language for scalable uncertainty reasoning on the Semantic Web. *URSW, CEUR 1479.* [PDF](https://ceur-ws.org/Vol-1479/paper2.pdf)
- Fazekas, M., Kocsis, G. (2020). Uncovering high-level corruption: cross-national objective corruption risk indicators using public procurement data. *British Journal of Political Science* 50(1), 155–164. [doi](https://doi.org/10.1017/S0007123417000461)
- Guo, Y., Pan, Z., Heflin, J. (2005). LUBM: a benchmark for OWL knowledge base systems. *Journal of Web Semantics* 3(2–3). [doi](https://doi.org/10.1016/j.websem.2005.06.005)
- Haller, A., Janowicz, K., Cox, S., et al. (2017). Semantic Sensor Network Ontology. *W3C Recommendation.* [w3.org](https://www.w3.org/TR/vocab-ssn/)
- Human Phenotype Ontology Consortium. HPO, licence and annotation files. [HPO licence](https://human-phenotype-ontology.github.io/license.html), [releases](https://github.com/obophenotype/human-phenotype-ontology/releases) (v2026-12-09)
- Köhler, S., Schulz, M. H., Krawitz, P., et al. (2009). Clinical diagnostics in human genetics with semantic similarity searches in ontologies. *American Journal of Human Genetics* 85(4), 457–464. [doi](https://doi.org/10.1016/j.ajhg.2009.09.003)
- Costa, P. C. G. (2005). *Bayesian semantics for the Semantic Web.* PhD dissertation, George Mason University.
- Costa, P. C. G., Laskey, K. B., Chang, K. C. (2009). PROGNOS: applying probabilistic ontologies to distributed predictive situation assessment in naval operations. *ICCRTS 2009* *(venue unverified)*.
- Laskey, K. B. (2008). MEBN: a language for first-order Bayesian knowledge bases. *Artificial Intelligence* 172(2–3). [doi](https://doi.org/10.1016/j.artint.2007.09.006)
- Publications Office of the EU. eProcurement Ontology (ePO) v5.2.0. [GitHub](https://github.com/OP-TED/ePO)
- Richardson, M., Domingos, P. (2006). Markov logic networks. *Machine Learning* 62(1–2), 107–136. [doi](https://doi.org/10.1007/s10994-006-5833-1)
- Suchanek, F., Alam, M., Bonald, T., Chen, L., Paris, P.-H., Soria, J. (2024). YAGO 4.5: a large and clean knowledge base with a rich taxonomy. *SIGIR.* [arXiv 2308.11884](https://arxiv.org/abs/2308.11884)
- GLEIF. LEI data and the Golden Copy concatenated files. [gleif.org](https://www.gleif.org/en/lei-data/gleif-concatenated-file/download-the-concatenated-file) (counts of 2026-12-12)
- NOAA Office for Coastal Management. MarineCadastre AIS vessel traffic data. [GitHub](https://github.com/ocm-marinecadastre/ais-vessel-traffic)
- Welch, H., Clavelle, T., White, T. D., et al. (2022). Hot spots of unseen fishing vessels. *Science Advances* 8(44). [doi](https://doi.org/10.1126/sciadv.abq2109)
- Wikimedia. Wikidata data access; RDF dump format; WDQS graph split. [Data access](https://www.wikidata.org/wiki/Wikidata:Data_access)

## Change log

- 2026-12-12: first draft (#1517).
- 2026-12-23: first research-scientist review (#2557), findings addressed; still open: a test that
  an advisor chain builds (H1, now in #1521's "Done when"; the examples keep to recursion over ordered
  types until it has run) and an author-level check of the related-work citations (M7). Recursion over non-ordered
  types described from the code (ordinary parent path, no bound; #1521); the first build, the approved
  order and the demonstrations ruling; the n-ary binding from the code; the Scholars LPD's "Other"
  row; deterministic OR vs noisy-OR and `Band(d, f)`; every number each query needs, with expected
  answers from UnBBayes; the ranked table; related work.
