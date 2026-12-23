# MEBN examples

PR-OWL 1 models (`.ubf` with its `.owl`) and PowerLoom situation files (`.plm`) for the MEBN plug-in. Open a model with
**File > Open** in UnBBayes, or query it from code with `unbbayes.prs.mebn.ssbn.HeadlessMebn`
([headless MEBN API](../../docs/tutorials/mebn-api.md)). Every model here is tested on each build: the golden tests ask
it a set of questions and compare the answers with committed files
([MEBN golden tests](../../docs/developer/mebn-golden-tests.md)).

## Examples that do not answer queries

Some files are drafts or older versions kept for their history. They open in the editor, but neither the GUI nor the
headless API can answer a query on them. In UnBBayes's SSBN generator, one resident node with no states stops every query on its
model, whatever the query asks. The golden tests pin the error each one gives, so a fix shows up as a changed expected file.

### Unfinished models: resident nodes that declare no states

The nodes below have no states and an empty probability table in the `.owl` file: they were added but never filled in.
The headless API names them in its error ("the model is unfinished, ... declare no states").

| Model | Nodes with no states | A finished version |
|---|---|---|
| `LahoreBombing/LahoreBombing30.ubf` | 9, among them `ExplosiveResidueReport`, `AgentAt`, `LocationConstraint` | `LahoreBombing32.ubf` and later |
| `LahoreBombing/LahoreBombing31.ubf` | the same 9 | `LahoreBombing32.ubf` and later |
| `PROGNOS/prognos.ubf` (also with `prognos.plm`) | 18, among them `IsWithinRadarRange`, `DeployedECM` | `prognos-v02.ubf` |
| `PROGNOS/prognos2.ubf` | 18, among them `IsWithinRadarRange` | `prognos2-v02.ubf` |
| `WineAndPizza/ModeloArtigo_plusWineExtra_plusWineSubstitute.ubf` | `WineSubstitute` | `ModeloArtigo_plusWineExtra.ubf` (without the substitute) |
| `MSO/MSO.ubf` | 18, among them `HeadingOf`, `SpeedOf`, `WorksFor` | none |
| `LSERA/lsera.ubf` | `Behavior` | none |
| `Names/HubOnto.ubf` | 8, among them `CountryOfBirth`, `NameMapping` | none |
| `modules/unbbayes.prs.mebn/examples/mebn/StarTrek/StarTrek_Simple_TwoSTs.ubf` (with either situation file) | `SRDistance_1` to `SRDistance_8` | `StarTrek/StarTrek.ubf` |

With a situation file, these models used to fail with PowerLoom's "Can't evaluate the term null": a node's states
become a PowerLoom concept, and a node with none gives an empty set. The headless API now reports the nodes before
PowerLoom is reached (#2480).

### Models with a fault in a table

- `CGU/versao 2/Licitacao05.ubf`: one row of the `SocioLaranja` table reads `true = 0.20, false = 0.30`, which sums to
  0.5, so the questions on `SocioLaranja` fail with "The probability distribution is invalid (the sum must be 1)". The
  other questions answer once a query gives it a person. The model has no person (`Pessoa`) of its own, so without one
  every question fails ("no possible states"); its golden case pins that error.

### Situation files the engine cannot answer yet

- `StarTrek/StarTrek_Laxmi.ubf` with `KB_Laxmi.plm`: PowerLoom fails while reading the file's facts when a starship's
  `OperatorSpecies` is `Cardassian` or `Klingon`
  ([#2517](https://github.com/UnBBayes/unbbayes/issues/2517)). The model answers without the situation file.
- `CGU/Licitacao.ubf` with `kb.plm`: the situation leaves a context node unknown (no finding says it is true or false)
  while the engine looks for an ordinary variable's entities. Every query stops with an error that names the context
  node, its MFrag and the entities; before, it was a NullPointerException (#2480). An unknown context is not read as
  false. Taking the context-uncertainty path instead is
  [#2549](https://github.com/UnBBayes/unbbayes/issues/2549). The model answers without the situation file.
