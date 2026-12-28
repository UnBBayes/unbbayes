package unbbayes.gui.mebn.editor;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Font;
import java.util.ArrayList;
import java.util.List;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.DefaultComboBoxModel;
import javax.swing.DefaultListCellRenderer;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JTextArea;

import com.formdev.flatlaf.util.UIScale;

import unbbayes.draw.CanvasPalette;
import unbbayes.prs.mebn.OrdinaryVariable;
import unbbayes.prs.mebn.RandomVariableFinding;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.entity.Entity;
import unbbayes.prs.mebn.entity.ObjectEntityInstance;
import unbbayes.prs.mebn.entity.TypeContainer;

/** What the inspector shows about a node's observations (#2879): the list, which can be made shorter, and a form that adds one. */
class EvidencePanel extends TabPanel {

	private static final long serialVersionUID = 1L;

	/** How many observations show before <i>Show all</i>. */
	private static final int SHOWN = 30;

	/** The last line of the list <i>Value</i>, which isn't a value: it opens the part for uncertain evidence. */
	private static final Entity UNCERTAIN = new Entity("uncertain", TypeContainer.typeCategoryLabel) { };

	/** What the panel asks for. */
	interface Commands {

		/** Adds an observation. @return why not, in words; null if it was added */
		String add(ResidentNode node, List<ObjectEntityInstance> arguments, Entity value);

		void remove(RandomVariableFinding observation);

		/** @return whether the menu can load evidence, so that the form may advise it */
		boolean loadsEvidence();

		/** @return whether the options allow uncertain evidence (#3319) */
		boolean allowsUncertain();
	}

	private final transient ResidentNode node;
	private final Words words;
	private final transient Evidence evidence;
	private final transient Commands commands;
	private final JLabel title = new JLabel();
	private final JTextArea none = Look.wrapped("");
	private final JPanel list = column();
	private final JLabel addTitle = new JLabel();
	private final JPanel form = column();
	private final transient UncertainForm uncertain;
	private final JTextArea problem = Look.wrapped("");
	private final JButton add;
	private final transient List<Object> arguments = new ArrayList<Object>();
	private final transient List<JComboBox<Entity>> choices = new ArrayList<JComboBox<Entity>>();
	private boolean all;
	/** Whether there is something to choose in each list. */
	private boolean complete;

	EvidencePanel(ResidentNode node, Words words, Evidence evidence, Commands commands) {
		this.node = node;
		this.words = words;
		this.evidence = evidence;
		this.commands = commands;
		setLayout(new BoxLayout(this, BoxLayout.Y_AXIS));
		setOpaque(false);
		setName("evidencePanel");
		title.setText(words.get("tabEvidence"));
		title.setToolTipText(words.get("findingHint"));
		none.setText(words.get("evidenceNone"));
		none.setName("evidenceNone");
		addTitle.setText(words.get("addObservation"));
		problem.setName("evidenceProblem");
		problem.setVisible(false);
		add = Look.button("addObservation", words.get("add"), null);
		Look.primary(add);
		add.addActionListener(e -> addOne());
		uncertain = new UncertainForm(words, this::numbersChanged);
		uncertain.setVisible(false);
		add(0, title);
		add(4, none);
		add(2, list);
		add(18, addTitle);
		add(4, form);
		add(2, uncertain);
		add(4, problem);
		add(8, add);
		applyTheme();
		refresh();
	}

	private static JPanel column() {
		JPanel column = new JPanel();
		column.setLayout(new BoxLayout(column, BoxLayout.Y_AXIS));
		column.setOpaque(false);
		return column;
	}

	private void add(int above, JComponent part) {
		add(Box.createVerticalStrut(UIScale.scale(above)));
		part.setAlignmentX(LEFT_ALIGNMENT);
		add(part);
	}

	@Override
	ResidentNode getElement() {
		return node;
	}

	@Override
	final void refresh() {
		List<RandomVariableFinding> known = evidence.of(node);
		none.setVisible(known.isEmpty());
		list.removeAll();
		int shown = all || known.size() <= SHOWN + 1 ? known.size() : SHOWN;
		for (RandomVariableFinding observation : known.subList(0, shown)) {
			list.add(new Row(observation));
			list.add(Box.createVerticalStrut(UIScale.scale(4)));
		}
		if (shown < known.size()) {
			JButton rest = Pause.stays(Look.link("allObservations", words.get("showAll", known.size())));
			rest.addActionListener(e -> {
				all = true;
				refresh();
			});
			list.add(rest);
		}
		refreshForm();
		tellRefreshed();
		revalidate();
		repaint();
	}

	/** Makes the form again only when the node's arguments have changed; otherwise it keeps what was chosen. */
	private void refreshForm() {
		List<Object> now = new ArrayList<Object>();
		for (OrdinaryVariable argument : node.getOrdinaryVariableList()) { // a type's text is its name without the _label it has inside
			now.add(argument.getName() + " \u00b7 " + argument.getValueType());
		}
		if (choices.isEmpty() || !now.equals(arguments)) {
			arguments.clear();
			arguments.addAll(now);
			choices.clear();
			form.removeAll();
			for (Object argument : now) {
				addChoice("argument", argument.toString());
			}
			addChoice("value", words.get("value"));
		}
		String missing = null;
		int i = 0;
		for (OrdinaryVariable argument : node.getOrdinaryVariableList()) {
			List<ObjectEntityInstance> found = evidence.entitiesFor(argument);
			fill(choices.get(i++), found);
			if (found.isEmpty() && missing == null) {
				missing = words.get(commands.loadsEvidence() ? "noEntitiesYet" : "noEntitiesYetNoLoading",
						argument.getValueType().toString());
			}
		}
		List<Entity> values = evidence.valuesOf(node);
		uncertain.setValues(values);
		List<Entity> offered = new ArrayList<Entity>(values);
		if (!values.isEmpty() && commands.allowsUncertain()) {
			offered.add(UNCERTAIN);
		}
		fill(choices.get(i), offered);
		if (values.isEmpty() && missing == null) {
			missing = words.get("noValuesYet", node.getName());
		}
		complete = missing == null;
		showUncertain();
		say(missing);
	}

	private boolean isUncertain() {
		return !choices.isEmpty() && choices.get(choices.size() - 1).getSelectedItem() == UNCERTAIN;
	}

	/** Shows the part for uncertain evidence while its line is chosen. */
	private void showUncertain() {
		uncertain.setVisible(isUncertain());
		add.setEnabled(complete && (!isUncertain() || uncertain.isReady()));
		revalidate();
	}

	private void numbersChanged() {
		if (uncertain != null && isUncertain()) { // null while it is being made
			showUncertain();
			if (complete) {
				say(null); // the reason was about other numbers
			}
		}
	}

	private void addChoice(String name, String label) {
		JLabel caption = Look.plain(label);
		Look.theme(caption, Font.PLAIN, -1, true);
		caption.setAlignmentX(LEFT_ALIGNMENT);
		JComboBox<Entity> choice = new JComboBox<Entity>() {

			private static final long serialVersionUID = 1L;

			@Override
			public Dimension getMaximumSize() {
				return new Dimension(Integer.MAX_VALUE, getPreferredSize().height);
			}

			/** A long name is cut; it doesn't make the inspector wider. */
			@Override
			public Dimension getMinimumSize() {
				return new Dimension(UIScale.scale(60), super.getMinimumSize().height);
			}
		};
		choice.setName(name);
		choice.setRenderer(new DefaultListCellRenderer() {

			private static final long serialVersionUID = 1L;

			{
				putClientProperty("html.disable", Boolean.TRUE); // a name is text
			}

			@Override
			public Component getListCellRendererComponent(JList<?> of, Object value, int index, boolean selected, boolean focus) {
				String text = value == null ? " " : value == UNCERTAIN ? words.get("uncertainEvidence") : ((Entity) value).getName();
				super.getListCellRendererComponent(of, text, index, selected, focus);
				if (value == UNCERTAIN && index >= 0) { // a line above it, but not in the closed list
					setBorder(BorderFactory.createCompoundBorder(
							BorderFactory.createMatteBorder(1, 0, 0, 0, CanvasPalette.current().divider()), getBorder()));
				}
				return this;
			}
		});
		caption.setLabelFor(choice);
		choice.setAlignmentX(LEFT_ALIGNMENT);
		choice.addActionListener(e -> {
			if (complete) {
				showUncertain();
				say(null); // the reason was about another choice
			}
		});
		choices.add(choice);
		form.add(caption);
		form.add(Box.createVerticalStrut(UIScale.scale(3)));
		form.add(choice);
		form.add(Box.createVerticalStrut(UIScale.scale(8)));
	}

	/** Gives a choice its entities, and keeps the chosen one if it is still there. */
	private static void fill(JComboBox<Entity> choice, List<? extends Entity> entities) {
		Object chosen = choice.getSelectedItem();
		DefaultComboBoxModel<Entity> model = new DefaultComboBoxModel<Entity>();
		for (Entity entity : entities) {
			model.addElement(entity);
			if (entity == chosen) {
				model.setSelectedItem(entity);
			}
		}
		choice.setModel(model);
	}

	private void addOne() {
		List<ObjectEntityInstance> chosen = new ArrayList<ObjectEntityInstance>();
		for (JComboBox<Entity> choice : choices.subList(0, choices.size() - 1)) {
			chosen.add((ObjectEntityInstance) choice.getSelectedItem());
		}
		say(commands.add(node, chosen, isUncertain() ? uncertain.getEvidence(node)
				: (Entity) choices.get(choices.size() - 1).getSelectedItem()));
	}

	private void say(String reason) {
		problem.setText(reason);
		problem.setVisible(reason != null);
		add.getAccessibleContext().setAccessibleDescription(reason);
		revalidate();
	}

	/** An observation: its entities, its value and <i>Remove</i>. */
	private class Row extends JPanel {

		private static final long serialVersionUID = 1L;

		Row(RandomVariableFinding observation) {
			super(new BorderLayout(UIScale.scale(6), 0));
			setName("observation");
			setAlignmentX(LEFT_ALIGNMENT);
			CanvasPalette palette = CanvasPalette.current();
			setBackground(palette.canvas());
			setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(palette.divider()),
					BorderFactory.createEmptyBorder(UIScale.scale(2), UIScale.scale(8), UIScale.scale(2), UIScale.scale(2))));
			String about = Evidence.about(observation), value = evidence.valueOf(observation);
			boolean numbers = Evidence.isUncertain(observation);
			JLabel entities = Look.plain(about.isEmpty() ? "" : about + (numbers ? ":" : " ="));
			Look.theme(entities, Font.PLAIN, 0, false);
			JLabel state = Look.plain(value);
			Look.theme(state, Font.BOLD, 0, false);
			state.setToolTipText(numbers ? evidence.numbersOf(observation) : value);
			JButton remove = Look.link("removeObservation", words.get("remove"));
			remove.getAccessibleContext().setAccessibleName(
					words.get("removeSpoken", about.isEmpty() ? value : about + (numbers ? ": " : " = ") + value));
			if (numbers) { // a tooltip only helps with a mouse
				remove.getAccessibleContext().setAccessibleDescription(state.getToolTipText());
			}
			remove.addActionListener(e -> commands.remove(observation));
			if (!about.isEmpty()) {
				add(entities, BorderLayout.WEST);
			}
			add(state, BorderLayout.CENTER);
			add(remove, BorderLayout.EAST);
		}

		@Override
		public Dimension getMaximumSize() {
			return new Dimension(Integer.MAX_VALUE, getPreferredSize().height);
		}
	}

	@Override
	public void updateUI() {
		super.updateUI();
		if (add != null) { // null while JPanel's constructor calls this
			applyTheme();
			uncertain.applyTheme();
			choices.clear(); // the captions and the rows have the theme's colours
			refresh();
		}
	}

	private void applyTheme() {
		Look.theme(title, Font.BOLD, 0, false);
		Look.theme(none, Font.PLAIN, 0, true);
		Look.theme(addTitle, Font.BOLD, 0, false);
		Look.theme(problem, Font.PLAIN, -1, false);
		problem.setForeground(CanvasPalette.current().warning());
	}
}
