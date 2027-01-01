package unbbayes.gui.mebn.plugin.ontology;

import unbbayes.prs.mebn.Argument;
import java.util.stream.Collectors;
import java.util.List;
import java.util.Collection;
import java.util.ArrayList;
import java.awt.BorderLayout;
import java.awt.FlowLayout;

import java.util.Objects;
import java.util.concurrent.atomic.AtomicBoolean;

import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;

import unbbayes.gui.mebn.plugin.EditorContext;
import unbbayes.gui.mebn.plugin.EditorContextListener;
import unbbayes.gui.mebn.plugin.InspectorPanel;
import unbbayes.prs.Node;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.ResidentNode;

/**
 * The part of a resident node's panel that shows the OWL property with its facts, with <i>Change&#8230;</i> and <i>Remove the
 * link</i> (#5023). A plug-in registers a subclass for its ontology (extension point <code>EditorInspectorPanel</code>).
 * <p>
 * <b>Not yet public API:</b> nothing in MEBN 1.x uses it, and it may change until MEBN 2.0 ships.
 */
public abstract class OwlPropertyNodePanel implements InspectorPanel {

	/** @return the model's ontology, or null if it has none */
	protected abstract ModelOntology ontologyOf(MultiEntityBayesianNetwork model);

	@Override
	public final JComponent create(EditorContext context, Node node) {
		ModelOntology ontology = node instanceof ResidentNode ? ontologyOf(context.getModel()) : null;
		return ontology == null ? null : new View(context, ontology, (ResidentNode) node);
	}

	static class View extends JPanel {

		private static final long serialVersionUID = 1L;

		private final transient EditorContext context;
		private final transient ModelOntology ontology;
		private final transient ResidentNode node;
		/** Told of each change of the ontology, on any thread. */
		final transient Runnable ontologyListener = this::fillLater;
		private final transient AtomicBoolean fillWaiting = new AtomicBoolean();
		final JLabel value = new JLabel();
		/** What each argument is in a fact of the property. */
		final JLabel arguments = new JLabel();
		/** Takes the suggestion for the only argument; shown only with one. */
		final JButton use = new JButton(Texts.get("useSuggestion"));
		final JButton match = new JButton(Texts.get("matchArguments"));
		final JButton change = new JButton(Texts.get("change"));
		final JButton remove = new JButton(Texts.get("removeLink"));
		private transient String shown; // the address the label names
		private final transient EditorContextListener listener = new EditorContextListener() {
			@Override
			public void modelChanged() {
				fill();
			}

			@Override
			public void editingPausedChanged() {
				fill();
			}
		};

		View(EditorContext context, ModelOntology ontology, ResidentNode node) {
			super(new BorderLayout(0, 4));
			this.context = context;
			this.ontology = ontology;
			this.node = node;
			setOpaque(false);
			JLabel heading = new JLabel(Texts.get("owlProperty"));
			heading.setLabelFor(value);
			add(heading, BorderLayout.NORTH);
			JPanel link = new JPanel(new BorderLayout(0, 4));
			link.setOpaque(false);
			link.add(value, BorderLayout.NORTH);
			link.add(arguments, BorderLayout.CENTER);
			JPanel argumentButtons = new JPanel(new FlowLayout(FlowLayout.LEADING, 0, 0));
			argumentButtons.setOpaque(false);
			argumentButtons.add(use);
			argumentButtons.add(match);
			link.add(argumentButtons, BorderLayout.SOUTH);
			add(link, BorderLayout.CENTER);
			use.addActionListener(e -> useSuggestion());
			match.addActionListener(e -> match());
			JPanel buttons = new JPanel(new FlowLayout(FlowLayout.LEADING, 0, 0));
			buttons.setOpaque(false);
			buttons.add(change);
			buttons.add(remove);
			add(buttons, BorderLayout.SOUTH);
			change.addActionListener(e -> choose());
			remove.addActionListener(e -> unlink());
			fill();
		}

		@Override
		public void addNotify() {
			super.addNotify();
			context.addListener(listener);
			ontology.addListener(ontologyListener);
			fill();
		}

		@Override
		public void removeNotify() {
			context.removeListener(listener);
			ontology.removeListener(ontologyListener);
			super.removeNotify();
		}

		/** Fills the panel on the interface thread, once for the many changes that come before it does. */
		private void fillLater() {
			if (fillWaiting.compareAndSet(false, true)) {
				SwingUtilities.invokeLater(() -> {
					fillWaiting.set(false);
					fill();
				});
			}
		}

		void fill() {
			String address = ontology.getProperty(node);
			// the name is looked up only when the link changes: a save changes the ontology hundreds of times
			if (value.getText().isEmpty() || !Objects.equals(address, shown)) {
				shown = address;
				value.setText(address == null ? Texts.get("noProperty") : nameOf(address));
				value.setToolTipText(address);
			}
			change.setEnabled(!context.isEditingPaused()); // context.edit refuses then
			remove.setEnabled(address != null && !context.isEditingPaused());
			fillArguments(address);
		}

		private void fillArguments(String address) {
			List<Argument> all = node.getArgumentList();
			boolean shows = address != null && !all.isEmpty();
			boolean suggests = shows && all.size() == 1 && isEmpty(ontology.getSubjectOf(all.get(0)))
					&& isEmpty(ontology.getObjectOf(all.get(0)));
			List<String> lines = new ArrayList<String>();
			if (suggests) {
				lines.add(Texts.get("suggestion", name(all.get(0))));
				ExampleFact example = ontology.getExample(address);
				if (example != null) {
					lines.add(Texts.get("suggestionExample", OwlProperty.nameOf(example.getSubject()),
							OwlProperty.nameOf(example.getValue())));
				}
			} else if (shows) {
				for (Argument argument : all) {
					lines.add(words(argument, address));
				}
				// a fact of its own, with no argument as its subject, isn't read from the ontology (#250)
				if (all.size() > 1 && all.stream().allMatch(one -> isEmpty(ontology.getSubjectOf(one))
						&& !isEmpty(ontology.getObjectOf(one)))) {
					lines.add(Texts.get("factsNotRead"));
				}
			}
			arguments.setText(lines.isEmpty() ? "" : "<html><body style='width:220px'>" + lines.stream()
					.map(line -> line.replace("&", "&amp;").replace("<", "&lt;")).collect(Collectors.joining("<br>")));
			use.setVisible(suggests);
			use.setEnabled(!context.isEditingPaused());
			match.setVisible(shows);
			match.setEnabled(!context.isEditingPaused());
		}
		private String words(Argument argument, String address) {
			Collection<String> subject = ontology.getSubjectOf(argument);
			Collection<String> object = ontology.getObjectOf(argument);
			if (subject != null && subject.contains(address)) {
				return Texts.get("isSubject", name(argument));
			}
			if (object != null && object.contains(address)) {
				return Texts.get("isObject", name(argument));
			}
			// a relation of more than two things has a property for each
			Collection<String> other = isEmpty(subject) ? object : subject;
			return Texts.get("argumentProperty", name(argument),
					isEmpty(other) ? Texts.get("notSaid") : OwlProperty.nameOf(other.iterator().next()));
		}
		private static boolean isEmpty(Collection<String> some) {
			return some == null || some.isEmpty();
		}
		private static String name(Argument argument) {
			return argument.getOVariable() == null ? argument.getName() : argument.getOVariable().getName();
		}
		private void useSuggestion() {
			String address = ontology.getProperty(node);
			if (address != null && node.getArgumentList().size() == 1) {
				context.edit(() -> ontology.setSubjectOf(node.getArgumentList().get(0), address));
				fill();
			}
		}
		private void match() {
			String before = matching();
			askArguments();
			// the window writes to the model itself; a cancel changes nothing, and then the model must not count as changed
			if (!matching().equals(before)) {
				context.edit(() -> { });
			}
			fill();
		}

		/** What is said of each argument, to tell whether it changed. */
		private String matching() {
			return node.getArgumentList().stream()
					.map(argument -> ontology.getSubjectOf(argument) + " " + ontology.getObjectOf(argument))
					.collect(Collectors.joining(";"));
		}

		void askArguments() {
			ontology.askArguments(this, node);
		}
		private String nameOf(String address) {
			return ontology.getProperties().stream().filter(property -> property.getAddress().equals(address))
					.map(OwlProperty::getName).findFirst().orElse(address);
		}

		private void choose() {
			String chosen = askProperty();
			if (chosen != null && !chosen.equals(ontology.getProperty(node))) {
				context.edit(() -> OntologyTab.link(ontology, node, chosen));
				fill();
			}
		}

		private void unlink() {
			String address = ontology.getProperty(node);
			if (address != null && confirms(Texts.get("removeLinkQuestion", node.getName(), nameOf(address)))) {
				context.edit(() -> OntologyTab.unlink(ontology, node));
				fill();
			}
		}

		/** Asks with a window. A test answers in its place, as for the one below. */
		String askProperty() {
			return ontology.askProperty(this);
		}

		boolean confirms(String question) {
			return OntologyTab.confirms(this, question, Texts.get("removeLink"));
		}
	}
}
