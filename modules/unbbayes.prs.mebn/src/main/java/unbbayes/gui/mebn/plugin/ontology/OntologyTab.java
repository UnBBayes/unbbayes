package unbbayes.gui.mebn.plugin.ontology;

import java.util.Collection;
import java.awt.Component;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import javax.swing.JComponent;
import javax.swing.JOptionPane;
import javax.swing.UIManager;

import unbbayes.prs.mebn.Argument;
import unbbayes.gui.mebn.plugin.EditorContext;
import unbbayes.gui.mebn.plugin.EditorPanel;
import unbbayes.prs.mebn.MFrag;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.ResidentNode;

/**
 * A tab about the ontology that a model is stored in; a model that is in none doesn't have it. A plug-in makes a class of its own from
 * one of the subclasses, with {@link #ontologyOf(MultiEntityBayesianNetwork)}, and names it in its <code>plugin.xml</code>.
 * <p>
 * <b>Not yet public API:</b> nothing in MEBN 1.x uses it, and it may change until MEBN 2.0 ships.
 */
public abstract class OntologyTab implements EditorPanel {

	/** @return the ontology that a model is stored in, or null if it is in none, or in another plug-in's */
	protected abstract ModelOntology ontologyOf(MultiEntityBayesianNetwork model);

	/** Makes the content for a model that is in an ontology. */
	abstract JComponent create(EditorContext context, ModelOntology ontology);

	@Override
	public final boolean isFor(MultiEntityBayesianNetwork model) {
		return model != null && ontologyOf(model) != null;
	}

	@Override
	public final JComponent create(EditorContext context) {
		return create(context, ontologyOf(context.getModel()));
	}

	/** @return the model's properties by name, without the words of OWL itself */
	static List<OwlProperty> properties(ModelOntology ontology) {
		List<OwlProperty> found = new ArrayList<OwlProperty>(ontology.getProperties());
		found.removeIf(OwlProperty::isOwlItself);
		found.sort(Comparator.comparing(OwlProperty::getName, String.CASE_INSENSITIVE_ORDER).thenComparing(OwlProperty::getAddress));
		return found;
	}

	/** @return the model's resident nodes, by name */
	static List<ResidentNode> nodes(MultiEntityBayesianNetwork model) {
		List<ResidentNode> nodes = new ArrayList<ResidentNode>();
		for (MFrag mfrag : model.getDomainMFragList()) {
			nodes.addAll(mfrag.getResidentNodeList());
		}
		nodes.sort(Comparator.comparing(ResidentNode::getName, String.CASE_INSENSITIVE_ORDER));
		return nodes;
	}

	/** @return the properties that have a node in the model */
	static Set<String> linked(MultiEntityBayesianNetwork model, ModelOntology ontology) {
		Set<String> linked = new HashSet<String>();
		for (ResidentNode node : nodes(model)) {
			linked.add(ontology.getProperty(node));
		}
		linked.remove(null);
		return linked;
	}

	/** Asks before something is removed. @param remove the name of the button that does it, and the window's title */
	/** Links a node to another property. How an argument fitted the old one is forgotten: it is to be said again. */
	static void link(ModelOntology ontology, ResidentNode node, String property) {
		String old = ontology.getProperty(node);
		for (Argument argument : node.getArgumentList()) {
			Collection<String> subjects = ontology.getSubjectOf(argument);
			Collection<String> objects = ontology.getObjectOf(argument);
			if (old != null && (subjects != null && subjects.contains(old) || objects != null && objects.contains(old))) {
				ontology.clear(argument);
			}
		}
		ontology.setProperty(node, property);
	}

	/** Takes a node's link away, with how its arguments fit. */
	static void unlink(ModelOntology ontology, ResidentNode node) {
		ontology.setProperty(node, null);
		node.getArgumentList().forEach(ontology::clear);
	}

	static boolean confirms(Component parent, String question, String remove) {
		Object[] answers = {remove, Texts.get("cancel")};
		Muted words = Muted.wrapped(question);
		words.setForeground(UIManager.getColor("Label.foreground"));
		words.setColumns(36);
		words.setSize(words.getPreferredSize()); // so that it knows how many lines it has
		return JOptionPane.showOptionDialog(parent, words, remove, JOptionPane.DEFAULT_OPTION, JOptionPane.QUESTION_MESSAGE, null,
				answers, answers[1]) == 0;
	}
}
