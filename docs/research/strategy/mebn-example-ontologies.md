# Public ontologies for example MEBN and PR-OWL 2 models

**Status:** Draft — **Issue:** [#1517](https://github.com/UnBBayes/unbbayes/issues/1517) (research N3;
part of [#804](https://github.com/UnBBayes/unbbayes/issues/804)) — **Updated:** 2026-12-12 —
**Code:** the [PR-OWL 2 text-mode plug-in](../../../modules/unbbayes.prs.mebn.ontology.prowl2.textmode/),
the [PR-OWL 2 upper ontology](../../../modules/unbbayes.prs.mebn.ontology.prowl2.textmode/pr-owl/pr-owl2.owl),
the [LPD script grammar](../../wiki/unbbayes-mebn-lpd-script.md), the [shipped MEBN examples](../../../examples/mebn/)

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

!!! warning "Illustrative, not learned from data"
    Every probability in this note is **hand-set for illustration**. It is not estimated from data, it
    is not a finding about any real person, company, vessel or procurement, and it must not be used
    to make decisions. Examples 3 and 4 are built on real registries: their output is a demonstration
    of the method, not an assessment of any real organisation. Example 5 is **not medical advice**:
    it is not a diagnostic tool and has not been validated clinically.

!!! info "Facts, sources and recommendations"
    Licences, sizes and release dates were read from each project's pages, OWL files, the GitHub API
    and EBI's OLS4 API on 2026-12-12; public SPARQL endpoints were checked the same day with a
    trivial `ASK` query. Facts about UnBBayes come from `main` on 2026-12-12. Recommendations and
    opinions are marked. Anything not checked is marked *(unverified)*.

## What makes an ontology a good base for MEBN

MEBN needs four things from an ontology *(opinion, from the MEBN definition in Laskey, 2008, and
PR-OWL 2's mapping in Carvalho et al., 2013)*:

1. **Entity types with individuals.** MEBN reasons about named entities. An ontology with classes
   only (the Pizza ontology has none of its own individuals) gives a model nothing to ground.
2. **Relations between entities.** Context nodes and input nodes follow relations (`advisor(s, p)`,
   `parentOf(e1, e2)`). A flat table of attributes is a Bayesian network problem, not a MEBN one.
3. **Attributes that are naturally uncertain.** Missing values, disputed claims, noisy observations,
   risk indicators.
4. **A licence that allows a slice to ship in the repository** under the project's LGPL, with
   attribution.

PR-OWL 2 ties a random variable to an OWL property with `definesUncertaintyOf`, and its arguments to
the property's subject and object with `isSubjectIn` and `isObjectIn`
([`pr-owl2.owl`](../../../modules/unbbayes.prs.mebn.ontology.prowl2.textmode/pr-owl/pr-owl2.owl)). That
mapping is binary. **Random variables with three or more arguments** (a vessel, an area and a time)
have no single OWL property to bind to. How the current reader handles them, through
`MappingArgument` or by leaving them unbound, is *to be checked*. The examples below keep the
bound random variables to one or two arguments where they can.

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
| **Pizza** ([Protégé](https://protege.stanford.edu/ontologies/pizza/pizza.owl)) | CC BY 3.0 (in the file) | No individuals | None | Real OWL DL | TBox teaching only; UnBBayes already ships a Wine and Pizza example |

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
| | **[SAREF4MARI](https://saref.etsi.org/saref4mari/)** (ETSI) | ETSI software licence *(terms not read)* | v1.1.1 (2025-08-27), 66 classes | Turtle, RDF/XML | Vessel, AIS device, anomaly, port |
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
an R6 generator template.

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
is recursion on one random variable over `Person`. UnBBayes's SSBN builder recurses only through
exactly one *orderable* ordinary variable, such as a time step:
[`BuilderStructureImpl.createRecursiveParents`](../../../modules/unbbayes.prs.mebn/src/main/java/unbbayes/prs/mebn/ssbn/BuilderStructureImpl.java)
throws `RV_NOT_RECURSIVE` otherwise, and `Person` is not ordered. Giving the advisor's field its own
random variable keeps the example buildable today, at the cost of modelling one generation only: an
advisor's own advisor is not followed. Recursion over a chain of people is listed under
[Dependencies](#dependencies).

LPD of `FieldOf(x)`, with parents `AdvisorField(a)` for the advisor `a` and `InstitutionStrength(i)`:

```text
if any a have ( AdvisorField = Math ) [ Math = 0.70, Physics = 0.10, CS = 0.12, Biology = 0.02, Other = 0.06 ]
else if any a have ( AdvisorField = Physics ) [ Math = 0.08, Physics = 0.72, CS = 0.10, Biology = 0.04, Other = 0.06 ]
else if any a have ( AdvisorField = CS ) [ Math = 0.08, Physics = 0.04, CS = 0.80, Biology = 0.03, Other = 0.05 ]
else if any a have ( AdvisorField = Biology ) [ Math = 0.02, Physics = 0.03, CS = 0.05, Biology = 0.85, Other = 0.05 ]
else [ Math = 0.15, Physics = 0.15, CS = 0.20, Biology = 0.20, Other = 0.30 ]
```

| Number | Reason (illustrative) |
|---|---|
| P(student's field = advisor's field) between 0.70 and 0.85 | Doctoral students mostly work in their advisor's field; Biology highest because it is the broadest bucket |
| P(Math → CS) = 0.12, P(CS → Math) = 0.08 | Theory students drift between the two more than into the lab sciences |
| No advisor known: wider prior, Other = 0.30 | Without the advisor, the field is weakly informed by the institution only |
| `InstitutionStrength` adds nothing in this script | Kept as a parent so learners (R6) can find it matters; a second version can add it |

**Query it answers.** *What is the field of work of a scholar whose Wikidata item has none, given
their advisor's field and their employer?* `FieldOf(Q_x)` given `Advisor(Q_x) = Q_a`, `AdvisorField(Q_a) = CS`.

**Soft evidence (for #1215).** A field-of-work claim with **deprecated** rank becomes weak evidence
against that value, a **preferred** one strong evidence for it, and a claim with a "disputed by"
qualifier a likelihood finding *(proposed mapping; to be fixed in #1215)*.

### 2. Maritime anomalies (NOAA AIS, SOSA/SSN, OWL-Time)

**Why this one.** It modernises PROGNOS on open data. AIS gaps and close approaches between vessels
are the textbook signals for illicit transshipment, and recursion over time is what MEBN does that
a plate model cannot.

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
must be declared an *ordered* entity: that is the one kind of recursion the SSBN builder supports
(see example 1). `CloseApproach(v, w, t)` has three
arguments and needs the n-ary check above.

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

### 3. Procurement red flags (ePO and TED)

**Why this one.** It is the CGU fraud example on an ontology that a European regulator maintains, with
real notices behind it. The red flags (single bidder, short tender period, related tenderers) are the
ones procurement analysts already use.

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
| `Related_MF` | `RelatedToWinner(o, p)` ∈ {true, false} | `Collusion(p)` | `Tenderer(p) = o`; `o ≠ Winner(p)` |

`SingleBidder` and `ShortTenderPeriod` are computed from ePO properties (count of tenders; publication
and deadline dates); `RelatedToWinner` is a finding from a shared address or a GLEIF ownership link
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
| P(related losing bidder \| collusion) = 0.30, \| clean = 0.03 | Related firms bidding against each other is rare and suspicious |

**Query it answers.** *How likely is collusion in procedure P1, given a single bidder, a short tender
period and a losing tenderer that shares an address with the winner?* `Collusion(P1)` given the three
findings.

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
chain. As in example 1, the SSBN builder recurses only through one orderable ordinary variable, and
`LegalEntity` is not ordered; ownership graphs can also contain cycles (cross-holdings). So the parent
gets its own random variable, `HoldingShell(p)`, and the example follows one level of ownership. The
full chain is listed under [Dependencies](#dependencies).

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
| P(parent not reported \| shell-like) = 0.50, otherwise 0.10 | Non-consolidating or undisclosed parents are common for both, more so for shells |

**Query it answers.** *How likely is entity E1 to be shell-like, given that it does not report its
parent and its direct parent is registered in an opaque jurisdiction?* `ShellLike(E1)` given
`ParentNotReported(E1) = true` and `Opaque(J2) = true` for the parent's jurisdiction.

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
exactly the diseases annotated with it, however many there are. A noisy-OR combines them.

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

A full version gives each disease–phenotype pair its own band and combines parents with a noisy-OR,
which needs a user-defined LPD function or one rule per parent combination *(to design)*.

**Query it answers.** *Given that a synthetic patient shows phenotypes F1 and F2 and not F3, which of
the five diseases is most probable?* `Has(X1, d)` for each `d` given the three findings.

### What about Starship?

The Starship model is fiction and has no public ontology to modernise. Keep it as the classic MEBN
tutorial (Laskey, 2008), and put **Scholars** next to it as the first example on real data
*(recommendation)*.

## How the examples are used

| Use | How | Needs |
|---|---|---|
| **Docs and tutorials** | Scholars as the first PR-OWL 2 tutorial on real data; Maritime as the advanced one (recursion and time); the others as gallery pages, each with its ontology slice, MFrags and query | Today's text-mode plug-in |
| **Test fixtures** | Each example ships a small OWL slice and a fixed query set, with expected posteriors computed **by UnBBayes** and checked by a test; covers SSBN construction with several context searches and reference uncertainty, where users found bugs (#244, #246, #248) | Today's text-mode plug-in |
| **R6 synthetic generator** | The five TBoxes are templates: the generator keeps an example's structure, samples LPD parameters and entity sets (LUBM's generator for Scholars), and writes the true MTheory, giving realistic ground truth for structure learning | R6 stage L1a, after #157 |
| **SPARQL findings (#1215)** | Each example names the SPARQL query that pulls its findings; Scholars tests Wikidata ranks as soft evidence, Maritime tests SOSA observations; acceptance test: the same posteriors from a local SPARQL store as from the built-in knowledge base | #1215 |
| **Entity import (MEBN strategy, layer c)** | The PM's MEBN strategy draft uses the examples' entity types and queries as test cases for importing OWL individuals and SPARQL results | #1215; the strategy |
| **LLM evaluation** | Renamed twins of each example (see the [N1 note](../evaluation/llm-memorization.md)) test whether a model reasons from the MTheory or from memory | The MCP MEBN tools (#358) |

For the PM's entity-import test cases, the short form:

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
| Load an ontology slice with individuals and query it headless | **Yes**: the text-mode reader runs headless (the [PR-OWL 2 API tutorial](../../tutorials/prowl2-api.md) does it for Vehicle Identification) | — | — | — |
| Edit the example in the Protégé-based editor | Through the separate Protégé reader, which fails headless (#650) and diverges from text mode | — | **Same reader everywhere** | — |
| Findings from a live endpoint (Wikidata, TED) | No: extract a slice offline with a SPARQL `CONSTRUCT` and ship it | — | — | **Yes** |
| Soft evidence from ranks or confidence | No | — | — | **Yes** |
| Random variables with three arguments bound to OWL | *To be checked* | Format can state the binding | — | — |
| Recursion along a chain of people or owners (examples 1 and 4) | **No**: the SSBN builder recurses only through one orderable ordinary variable (`createRecursiveParents`, `RV_NOT_RECURSIVE`); the examples use a separate random variable for the advisor or parent | — | — | — (an SSBN builder change: [#1521](https://github.com/UnBBayes/unbbayes/issues/1521)) |

So, *(recommendation)*: build **Scholars and Procurement first**, as offline slices on today's
plug-in, because they need no live endpoint and the fewest three-argument variables; write them in the
#1213 format as soon as it exists; add the live-SPARQL variants with #1215.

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

## References

- Carvalho, R. N., Laskey, K. B., Costa, P. C. G. (2013). PR-OWL 2.0 – bridging the gap to OWL semantics. *URSW 2008–2010, LNCS 7123.* [doi](https://doi.org/10.1007/978-3-642-35975-0_1)
- dos Santos, L., Carvalho, R. N., Ladeira, M., Weigang, L., Mendes, G. (2015). PR-OWL 2 RL: a language for scalable uncertainty reasoning on the Semantic Web. *URSW, CEUR 1479.* [PDF](https://ceur-ws.org/Vol-1479/paper2.pdf)
- Guo, Y., Pan, Z., Heflin, J. (2005). LUBM: a benchmark for OWL knowledge base systems. *Journal of Web Semantics* 3(2–3). [doi](https://doi.org/10.1016/j.websem.2005.06.005)
- Haller, A., Janowicz, K., Cox, S., et al. (2017). Semantic Sensor Network Ontology. *W3C Recommendation.* [w3.org](https://www.w3.org/TR/vocab-ssn/)
- Human Phenotype Ontology Consortium. HPO, licence and annotation files. [HPO licence](https://human-phenotype-ontology.github.io/license.html), [releases](https://github.com/obophenotype/human-phenotype-ontology/releases) (v2026-12-09)
- Laskey, K. B. (2008). MEBN: a language for first-order Bayesian knowledge bases. *Artificial Intelligence* 172(2–3). [doi](https://doi.org/10.1016/j.artint.2007.09.006)
- Publications Office of the EU. eProcurement Ontology (ePO) v5.2.0. [GitHub](https://github.com/OP-TED/ePO)
- Suchanek, F., Alam, M., Bonald, T., Chen, L., Paris, P.-H., Soria, J. (2024). YAGO 4.5: a large and clean knowledge base with a rich taxonomy. *SIGIR.* [arXiv 2308.11884](https://arxiv.org/abs/2308.11884)
- GLEIF. LEI data and the Golden Copy concatenated files. [gleif.org](https://www.gleif.org/en/lei-data/gleif-concatenated-file/download-the-concatenated-file) (counts of 2026-12-12)
- NOAA Office for Coastal Management. MarineCadastre AIS vessel traffic data. [GitHub](https://github.com/ocm-marinecadastre/ais-vessel-traffic)
- Wikimedia. Wikidata data access; RDF dump format; WDQS graph split. [Data access](https://www.wikidata.org/wiki/Wikidata:Data_access)
