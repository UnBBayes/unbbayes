package unbbayes.gui.mebn.extension.prowl2;

import unbbayes.gui.mebn.plugin.ontology.ImportsTab;
import unbbayes.gui.mebn.plugin.ontology.ModelOntology;
import unbbayes.gui.mebn.plugin.ontology.OwlPropertiesTab;
import unbbayes.gui.mebn.plugin.ontology.OwlPropertyNodePanel;
import unbbayes.gui.mebn.plugin.ontology.PropertiesToNodesTab;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;

/** This plug-in's tabs in the MEBN 2.0 editor, as <code>plugin.xml</code> names them. */
public final class Prowl2Tabs {

	private Prowl2Tabs() {
	}

	/** <i>Imports</i>, above the editor. */
	public static class Imports extends ImportsTab {

		@Override
		protected ModelOntology ontologyOf(MultiEntityBayesianNetwork model) {
			return Prowl2Ontology.of(model);
		}
	}

	/** <i>Properties to nodes</i>, above the editor. */
	public static class PropertiesToNodes extends PropertiesToNodesTab {

		@Override
		protected ModelOntology ontologyOf(MultiEntityBayesianNetwork model) {
			return Prowl2Ontology.of(model);
		}
	}

	/** The OWL property in a resident node's panel. */
	public static class NodeProperty extends OwlPropertyNodePanel {

		@Override
		protected ModelOntology ontologyOf(MultiEntityBayesianNetwork model) {
			return Prowl2Ontology.of(model);
		}
	}

	/** <i>OWL properties</i>, in the side bar. */
	public static class OwlProperties extends OwlPropertiesTab {

		@Override
		protected ModelOntology ontologyOf(MultiEntityBayesianNetwork model) {
			return Prowl2Ontology.of(model);
		}
	}
}
