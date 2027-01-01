package unbbayes.gui.mebn.extension.protege;

import javax.swing.JComponent;

import unbbayes.gui.mebn.extension.Protege41EntityPanelBuilder;
import unbbayes.gui.mebn.plugin.EditorContext;
import unbbayes.gui.mebn.plugin.EditorPanel;
import unbbayes.gui.mebn.plugin.ontology.ImportsTab;
import unbbayes.gui.mebn.plugin.ontology.ModelOntology;
import unbbayes.gui.mebn.plugin.ontology.OwlPropertiesTab;
import unbbayes.gui.mebn.plugin.ontology.OwlPropertyNodePanel;
import unbbayes.gui.mebn.plugin.ontology.PropertiesToNodesTab;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;

/** This plug-in's tabs in the MEBN 2.0 editor, as <code>plugin.xml</code> names them. PR-OWL 2 RL has them too, because it needs this plug-in. */
public final class ProtegeTabs {

	private ProtegeTabs() {
	}

	/** <i>Imports</i>, above the editor. */
	public static class Imports extends ImportsTab {

		@Override
		protected ModelOntology ontologyOf(MultiEntityBayesianNetwork model) {
			return ProtegeOntology.of(model);
		}
	}

	/** <i>Properties to nodes</i>, above the editor. */
	public static class PropertiesToNodes extends PropertiesToNodesTab {

		@Override
		protected ModelOntology ontologyOf(MultiEntityBayesianNetwork model) {
			return ProtegeOntology.of(model);
		}
	}

	/** The OWL property in a resident node's panel. */
	public static class NodeProperty extends OwlPropertyNodePanel {

		@Override
		protected ModelOntology ontologyOf(MultiEntityBayesianNetwork model) {
			return ProtegeOntology.of(model);
		}
	}

	/** <i>OWL properties</i>, in the side bar. */
	public static class OwlProperties extends OwlPropertiesTab {

		@Override
		protected ModelOntology ontologyOf(MultiEntityBayesianNetwork model) {
			return ProtegeOntology.of(model);
		}
	}

	/** <i>OWL 2 entities</i>, above the editor: Protégé's own window, as in the classic editor. Protégé starts when the user chooses it. */
	public static class Entities implements EditorPanel {

		@Override
		public boolean isFor(MultiEntityBayesianNetwork model) {
			return model != null && ProtegeOntology.of(model) != null;
		}

		@Override
		public JComponent create(EditorContext context) {
			JComponent content = new Protege41EntityPanelBuilder().buildPanel(context.getModel(), null); // it doesn't use the mediator
			if (content == null) {
				throw new IllegalStateException("Prot\u00e9g\u00e9 didn't start"); // the editor says so in the tab
			}
			return content;
		}
	}
}
