PR-OWL 2 plug-in examples

Each folder holds one model. To try one, open its .ubf file in UnBBayes
(File > Open). The .ubf file holds the MEBN diagram and reads its PR-OWL 2
ontology from the .owl file named in its README.

Other files in a folder:
- extra .owl files are ontologies the main one imports;
- catalog-v001.xml tells Protégé where to find those imports. Leave it in
  the folder; you do not open it.

Folders:
- VehicleIdentification: the model of the PR-OWL 2 tutorial (start here).
- Procurement Fraud Detection: fraud in public procurement (CGU, Brazil).
- SPL: feature recommendation for a software product line.
- requirements: feature recommendation with requirements and constraints.
- scicast: a small MTheory over DBpedia classes.
- MDA: a PR-OWL ontology for maritime domain awareness (no .ubf).
