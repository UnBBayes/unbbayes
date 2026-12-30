package unbbayes.gui.mebn.editor;

import javax.swing.SwingUtilities;
import java.awt.Rectangle;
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
import unbbayes.prs.bn.numeric.NumericType;
import unbbayes.prs.mebn.OrdinaryVariable;
import unbbayes.prs.mebn.RandomVariableFinding;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.entity.Entity;
import unbbayes.prs.mebn.entity.NumberEntity;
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
	private final transient NumberEdits numbers;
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
	/** Where a number is typed; null for a node with states. */
	private NameField number;
	private JLabel unit;
	private JTextArea limits;
	/** What to know before adding: how to say that a reading of a number can be wrong, or what uncertain evidence stops. */
	private final JTextArea hint = Look.wrapped("");
	private boolean all;
	/** Whether there is something to choose in each list. */
	private boolean complete;

	EvidencePanel(ResidentNode node, Words words, Evidence evidence, Commands commands) {
		this.node = node;
		this.words = words;
		this.evidence = evidence;
		this.commands = commands;
		this.numbers = evidence.getNumbers();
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
		hint.setName("evidenceHint");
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
		add(4, hint);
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

	/** Chooses the entities of an observation to add and goes on to the field for its number. */
	void choose(List<String> entities) {
		for (int i = 0; i < node.getOrdinaryVariableList().size() && i < choices.size(); i++) { // not the box of the value
			JComboBox<Entity> choice = choices.get(i);
			if (i >= entities.size()) {
				choice.setSelectedIndex(-1); // the node got this argument since the question: the user chooses it
				continue;
			}
			for (int item = 0; item < choice.getItemCount(); item++) {
				if (choice.getItemAt(item).getName().equalsIgnoreCase(entities.get(i))) {
					choice.setSelectedIndex(item);
				}
			}
		}
		if (number != null) {
			number.getField().requestFocusInWindow();
		}
	}

	/**
	 * Shows the row of the uncertain observation about these entities, also one past the rows that show at first.
	 *
	 * @return the <i>Remove</i> of the row; null if there is no such observation any more
	 */
	JComponent removerOf(List<String> entities) {
		List<RandomVariableFinding> known = evidence.of(node);
		for (int i = 0; i < known.size(); i++) {
			ObjectEntityInstance[] about = known.get(i).getArguments();
			boolean same = Evidence.isUncertain(known.get(i)) && about.length == entities.size();
			for (int argument = 0; same && argument < about.length; argument++) {
				same = about[argument].getName().equalsIgnoreCase(entities.get(argument));
			}
			if (same) {
				if (i >= SHOWN && !all) {
					all = true;
					refresh();
				}
				Row row = (Row) list.getComponent(2 * i); // a gap follows each row
				SwingUtilities.invokeLater(() -> row.scrollRectToVisible(new Rectangle(row.getSize()))); // once it has a place
				return row.remove;
			}
		}
		return null;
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
		boolean isNumber = NodeEdits.isNumber(node);
		List<Object> now = new ArrayList<Object>();
		for (OrdinaryVariable argument : node.getOrdinaryVariableList()) { // a type's text is its name without the _label it has inside
			now.add(argument.getName() + " \u00b7 " + argument.getValueType());
		}
		if (choices.isEmpty() && number == null || isNumber != (number != null) || !now.equals(arguments)) {
			arguments.clear();
			arguments.addAll(now);
			choices.clear();
			form.removeAll();
			for (Object argument : now) {
				addChoice("argument", argument.toString());
			}
			number = null;
			if (isNumber) {
				addNumber();
			} else {
				addChoice("value", words.get("value"));
			}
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
		if (isNumber) {
			complete = missing == null;
			showLimits();
			showUncertain();
			say(missing);
			return;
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
		return number == null && !choices.isEmpty() && choices.get(choices.size() - 1).getSelectedItem() == UNCERTAIN;
	}

	/** Shows the part for uncertain evidence while its line is chosen. */
	private void showUncertain() {
		uncertain.setVisible(isUncertain());
		add.setEnabled(complete && (!isUncertain() || uncertain.isReady()));
		String text = number != null ? commands.allowsUncertain() ? evidence.adviceForReadings(node) : null
				: isUncertain() && evidence.hasNumber() ? words.get("uncertainStops") : null;
		hint.setText(text);
		hint.setVisible(text != null);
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

	/** The field for a number, with the unit beside it and the limits below it. */
	private void addNumber() {
		JLabel caption = Look.plain(words.get("value"));
		Look.theme(caption, Font.PLAIN, -1, true);
		caption.setAlignmentX(LEFT_ALIGNMENT);
		number = new NameField("number", words.get("value"), this::addNumber);
		caption.setLabelFor(number.getField());
		number.getField().setColumns(8);
		unit = Look.plain("");
		unit.setName("numberUnit");
		Look.theme(unit, Font.PLAIN, 0, false);
		limits = Look.wrapped("");
		limits.setName("numberLimits");
		Look.theme(limits, Font.PLAIN, -1, true);
		JTextArea reason = Look.wrapped("");
		reason.setName("numberReason");
		reason.setVisible(false);
		Look.theme(reason, Font.PLAIN, -1, false);
		reason.setForeground(CanvasPalette.current().warning());
		reason.setAlignmentX(LEFT_ALIGNMENT);
		number.tellTo(text -> {
			reason.setText(text);
			reason.setVisible(text != null);
			revalidate();
		});
		JPanel beside = new JPanel(new BorderLayout(UIScale.scale(8), 0)) {

			private static final long serialVersionUID = 1L;

			@Override
			public Dimension getMaximumSize() {
				return new Dimension(Integer.MAX_VALUE, getPreferredSize().height);
			}
		};
		beside.setOpaque(false);
		beside.setAlignmentX(LEFT_ALIGNMENT);
		beside.add(number, BorderLayout.WEST);
		beside.add(unit, BorderLayout.CENTER);
		limits.setAlignmentX(LEFT_ALIGNMENT);
		form.add(caption);
		form.add(Box.createVerticalStrut(UIScale.scale(3)));
		form.add(beside);
		form.add(Box.createVerticalStrut(UIScale.scale(4)));
		form.add(reason);
		form.add(limits);
		form.add(Box.createVerticalStrut(UIScale.scale(4)));
	}

	private void showLimits() {
		NumericType type = node.getNumber() == null ? null : node.getNumber().getType();
		number.getField().setEnabled(complete);
		unit.setText(type == null || type.getUnit() == null ? "" : type.getUnit());
		boolean closed = type != null && !Double.isInfinite(type.getLow()) && !Double.isInfinite(type.getHigh());
		boolean open = type != null && Double.isInfinite(type.getLow()) && Double.isInfinite(type.getHigh());
		limits.setVisible(type != null && !open);
		limits.setText(closed ? words.get("numberLimits", words.decimal(type.getLow()), NumberEdits.withUnit(type.getHigh(), type, words))
				: type == null ? "" : NumberEdits.rangeOf(type, words) + ".");
	}

	/** @return why a number can't be added, in words; null if it was, and the field is empty for the next one */
	private String addNumber(String typed) {
		if (!complete) {
			return null; // what is missing is said already
		}
		if (isUnchosen()) {
			return words.get("chooseEntities");
		}
		NumericType type = node.getNumber() == null ? NumericType.REAL : node.getNumber().getType();
		String reason = numbers.problemOf(typed, type.isWhole());
		if (reason != null) {
			return reason;
		}
		double value = numbers.read(typed);
		if (value < type.getLow()) {
			return words.get("noValueBelow", node.getName(), NumberEdits.withUnit(type.getLow(), type, words));
		}
		if (value > type.getHigh()) {
			return words.get("noValueAbove", node.getName(), NumberEdits.withUnit(type.getHigh(), type, words));
		}
		if (!type.contains(value)) { // a whole number that is too large to be counted
			return words.get("typeWhole");
		}
		reason = commands.add(node, chosen(choices), NumberEntity.of(value));
		if (reason == null) {
			number.setShown("");
		}
		return reason;
	}

	private static List<ObjectEntityInstance> chosen(List<JComboBox<Entity>> choices) {
		List<ObjectEntityInstance> chosen = new ArrayList<ObjectEntityInstance>();
		for (JComboBox<Entity> choice : choices) {
			chosen.add((ObjectEntityInstance) choice.getSelectedItem());
		}
		return chosen;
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
		boolean unchosen = chosen == null && choice.getItemCount() > 0;
		DefaultComboBoxModel<Entity> model = new DefaultComboBoxModel<Entity>();
		for (Entity entity : entities) {
			model.addElement(entity);
			if (entity == chosen) {
				model.setSelectedItem(entity);
			}
		}
		if (unchosen) {
			model.setSelectedItem(null); // left so on purpose
		}
		choice.setModel(model);
	}

	/** @return whether an argument is left for the user to choose */
	private boolean isUnchosen() {
		return choices.stream().anyMatch(choice -> choice.getSelectedItem() == null);
	}

	private void addOne() {
		if (number != null) {
			if (number.getField().getText().trim().isEmpty()) {
				number.refuse(words.get("typeNumber"));
			} else {
				number.commit();
			}
			if (number.isRefused()) {
				number.getField().requestFocusInWindow();
			}
			return;
		}
		if (isUnchosen()) {
			say(words.get("chooseEntities"));
			return;
		}
		say(commands.add(node, chosen(choices.subList(0, choices.size() - 1)), isUncertain() ? uncertain.getEvidence(node)
				: (Entity) choices.get(choices.size() - 1).getSelectedItem()));
	}

	private void say(String reason) {
		if (number != null) {
			number.refuse(null); // the reason under the field was about another choice or other observations; what was typed stays
		}
		problem.setText(reason);
		problem.setVisible(reason != null);
		add.getAccessibleContext().setAccessibleDescription(reason);
		revalidate();
	}

	/** An observation: its entities, its value and <i>Remove</i>. */
	private class Row extends JPanel {

		private static final long serialVersionUID = 1L;

		private final JButton remove = Look.link("removeObservation", words.get("remove"));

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
			number = null;
			choices.clear(); // the captions and the rows have the theme's colours
			refresh();
		}
	}

	private void applyTheme() {
		Look.theme(title, Font.BOLD, 0, false);
		Look.theme(none, Font.PLAIN, 0, true);
		Look.theme(addTitle, Font.BOLD, 0, false);
		Look.theme(hint, Font.PLAIN, -1, true);
		Look.theme(problem, Font.PLAIN, -1, false);
		problem.setForeground(CanvasPalette.current().warning());
	}
}
