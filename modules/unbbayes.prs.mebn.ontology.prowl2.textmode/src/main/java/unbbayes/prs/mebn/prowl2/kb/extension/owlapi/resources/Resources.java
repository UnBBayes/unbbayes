package unbbayes.prs.mebn.prowl2.kb.extension.owlapi.resources;

import java.util.ListResourceBundle;

/** The words of the options of PR-OWL 2's knowledge base (#2217). */
public class Resources extends ListResourceBundle {

	@Override
	protected Object[][] getContents() {
		return new Object[][] {
			{"separateFile", "Keep the facts in a separate ontology file"},
			{"separateFileTip", "Loading and saving the facts asks for a file. Otherwise they are in the model's own ontology."},
			{"rdfType", "Let nodes use rdf:type, the type of an individual"},
			{"rdfTypeTip", "rdf:type is then in the list of OWL properties, and a node linked to it has the types of the individuals as facts."},
			{"reasoner", "The program that reasons about the ontology is HermiT, which comes with this plug-in."},
			{"noKnowledgeBase", "The OWL 2 knowledge base couldn't be created."},
		};
	}
}
