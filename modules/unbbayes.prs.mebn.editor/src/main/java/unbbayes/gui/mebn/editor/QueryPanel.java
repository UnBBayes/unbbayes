package unbbayes.gui.mebn.editor;

import unbbayes.prs.mebn.ContextNode;
import unbbayes.prs.mebn.kb.ExplainedProblem;
import java.io.File;
import javax.swing.text.View;
import javax.swing.plaf.basic.BasicHTML;
import java.awt.Insets;
import javax.swing.SwingConstants;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Font;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.BooleanSupplier;
import java.util.Set;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.DefaultComboBoxModel;
import javax.swing.DefaultListCellRenderer;
import javax.swing.Icon;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JMenuItem;
import javax.swing.JPanel;
import javax.swing.JPopupMenu;
import javax.swing.JProgressBar;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.Timer;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.tree.DefaultMutableTreeNode;
import javax.swing.tree.TreePath;

import com.formdev.flatlaf.icons.FlatSearchIcon;
import com.formdev.flatlaf.util.UIScale;

import unbbayes.draw.CanvasPalette;
import unbbayes.prs.mebn.OrdinaryVariable;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.ssbn.NumberNotAnsweredException;
import unbbayes.prs.mebn.ssbn.UncertainFindingWithNumberException;
import unbbayes.prs.mebn.ssbn.exception.SSBNTableTooLargeException;
import unbbayes.prs.mebn.entity.ObjectEntity;
import unbbayes.prs.mebn.entity.ObjectEntityInstance;

/**
 * The <i>Ask a question</i> panel (#2880): a node, the entities it is about, and <b>Ask</b>. While the question is answered it shows how
 * long it takes and stops it. It keeps what was chosen when it is closed. The page <code>docs/design/mebn-editor-2.md</code>, section
 * "Asking a question", says how it works.
 */
class QueryPanel extends JPanel {

	private static final long serialVersionUID = 1L;

	/** How many nodes show without scrolling. */
	private static final int ROWS = 6;

	/** After so many seconds a line suggests another algorithm. */
	static final int LONG = 60;

	/** How often it looks whether another window still has the engine, in milliseconds. */
	private static final int LOOK_AGAIN = 500;

	/** What the panel asks for. */
	interface Commands {
		/** Shows the options with the keyboard in this field of the knowledge base's settings. */
		default void showOptionsAt(String field) {
			showOptions();
		}

		/** Shows the context node with a condition, in its MFrag. */
		default void showCondition(ContextNode condition) {
		}


		/** @param names an entity for each argument, in their order; one needn't be in the knowledge base */
		void ask(ResidentNode node, List<String> names);

		/** Stops the question, or stops waiting for it. */
		void stop();

		/** @return whether the menu can load evidence */
		boolean loadsEvidence();

		void loadEvidence();

		/** @return the sets of evidence that come with the open example; none for a model of the user's own */
		List<KnowledgeBaseMenu.ExampleSet> exampleSets();

		/** Loads one of them in the place of what is there. */
		void loadExample(KnowledgeBaseMenu.ExampleSet set);

		/** @return the lists of evidence files of a model of the user's own; none for an example */
		List<KnowledgeBaseMenu.Group> ownEvidence();

		/** Adds what one of those files says to what is there. */
		void addEvidence(File file);

		void addResident();

		void showOnCanvas(ResidentNode node);

		/** Opens the node's table under the canvas. This panel stays. */
		void openTable(ResidentNode node);

		/** Changes the steps of the number in the model and asks again. */
		/** Shows an observation on the <i>Evidence</i> tab: that of the node about these entities. */
		void showEvidence(String node, List<String> entities);

		void showOptions();

		void useFewerSteps(ResidentNode node, int steps);

		/** Opens the form of an observation of this node and these entities. */
		void addObservation(ResidentNode node, List<String> entities);

		/** @return who else has the engine, as a sentence; null if it is free, or has this window's question */
		String busy();

		/** Shows the whole error. */
		void showDetails(String log);
	}

	private final Words words;
	private final transient Evidence evidence;
	/** The evidence of the example, offered while there is no observation (#4741). */
	private final JPanel cards = column();
	/** The question that an example comes with, above everything until the first answer; empty without one. */
	private final JPanel suggested = column();
	/** Whether the node and the entities of the suggested question are still in the model. */
	private BooleanSupplier suggestionStands;
	/** What the cards were made of; null if there is none. */
	private String shownCards;
	private final transient Entities entities;
	private final transient Commands commands;

	private final JTextArea nodeTitle = Look.wrapped("");
	private final JTextField filter = new JTextField();
	private final Tree tree = new Tree();
	private final JScrollPane scroll = new JScrollPane(tree);
	private final JTextArea nothing = Look.wrapped("");
	private final JLabel entitiesTitle = new JLabel();
	private final JPanel form = column();
	private final JTextArea uses = Look.wrapped("");
	private final JButton ask;
	private final JTextArea busyLine = Look.wrapped("");
	private final JTextArea progress = Look.wrapped("");
	private final JProgressBar bar = new JProgressBar();
	private final JButton stop;
	private final JTextArea lookAround = Look.wrapped("");
	private final JTextArea slow = Look.wrapped("");
	private final Message message = new Message();
	private final JButton load;
	private final JButton details;
	private final JButton addResident;

	private transient ResidentNode node;
	private final transient List<Argument> arguments = new ArrayList<Argument>();
	/** What was chosen last for the first, second... argument of a type, so that the next node begins with it. */
	private final transient Map<String, String> chosen = new HashMap<String, String>();
	/** On while the panel fills itself, so that it doesn't answer itself. */
	private boolean quiet;
	private boolean running;
	/** The user no longer waits for the answer. */
	private boolean stopped;
	/** What the last question ended with; it goes when another question is made. */
	private String failure, failureText, log;
	/** The node whose table is the reason; null for another reason. */
	private transient ResidentNode failedTable;
	/** what helps a question whose table of numbers is too large; null else */
	private transient Throwable helped; // the problem that the help is about, from QueryProblem.helpFor
	private final JPanel help = column();
	private final JTextArea helpText = Look.wrapped("");
	/** What follows a failure that its knowledge base explains (#5024). */
	private final JPanel explained = new JPanel();
	private final JTextArea conditionTitle = Look.wrapped("");
	private final JTextArea condition = Look.wrapped("");
	private JButton showCondition;
	private final JTextArea helpsTitle = Look.wrapped("");
	private final JTextArea helps = Look.wrapped("");
	private JButton connect;
	private final JButton narrow = Look.button("queryUseSteps", "", null);
	private final JButton observe = Look.link("queryAddObservation", "");
	private final JButton showEvidence = Look.link("queryShowEvidence", "");
	private final JButton options = Look.link("queryOptions", "");
	private final Timer look = new Timer(LOOK_AGAIN, e -> showState());

	QueryPanel(Words words, Evidence evidence, Entities entities, Commands commands) {
		this.words = words;
		this.evidence = evidence;
		this.entities = entities;
		this.commands = commands;
		setLayout(new BoxLayout(this, BoxLayout.Y_AXIS));
		setOpaque(false);
		setName("queryPanel");
		nodeTitle.setText(words.get("askWhat"));
		filter.setName("queryFilter");
		filter.putClientProperty("JTextField.placeholderText", words.get("filterNodes"));
		filter.putClientProperty("JTextField.showClearButton", true);
		filter.putClientProperty("JTextField.leadingIcon", new FlatSearchIcon());
		filter.getAccessibleContext().setAccessibleName(words.get("filterNodes"));
		onChange(filter, this::fillTree);
		tree.setName("queryNodes");
		tree.getAccessibleContext().setAccessibleName(words.get("askWhat"));
		tree.addTreeSelectionListener(e -> {
			if (!quiet && e.getNewLeadSelectionPath() != null) {
				setNode((ResidentNode) RowTree.elementOf(e.getNewLeadSelectionPath()));
			}
		});
		nothing.setName("queryNothing");
		entitiesTitle.setText(words.get("askWho"));
		uses.setName("queryUses");
		ask = Look.button("askNow", words.get("askNow"), null);
		Look.primary(ask);
		ask.addActionListener(e -> askNow());
		busyLine.setName("queryBusy");
		progress.setName("queryProgress");
		bar.setIndeterminate(true);
		bar.setMaximumSize(new Dimension(Integer.MAX_VALUE, bar.getPreferredSize().height));
		stop = Look.button("queryStop", words.get("cancel"), null);
		stop.addActionListener(e -> commands.stop());
		lookAround.setName("queryLookAround");
		slow.setName("querySlow");
		slow.setText(words.get("askSlow"));
		message.setName("queryMessage");
		message.table.setText(words.get("editTable"));
		message.table.addActionListener(e -> commands.openTable(failedTable));
		helpText.setName("queryHelp");
		Look.primary(narrow);
		narrow.setText(words.get("beliefsUseSteps", 2)); // hidden until a table is too large
		narrow.addActionListener(e -> {
			SSBNTableTooLargeException asked = (SSBNTableTooLargeException) helped;
			forgetFailure();
			commands.useFewerSteps(asked.getNodeToNarrow(), asked.getFewerSteps());
		});
		observe.setText(words.get("beliefsAddObservation"));
		observe.addActionListener(e -> commands.addObservation(((SSBNTableTooLargeException) helped).getNodeToObserve(), entitiesToObserve()));
		showEvidence.setText(words.get("askShowEvidence"));
		showEvidence.addActionListener(e -> {
			UncertainFindingWithNumberException finding = (UncertainFindingWithNumberException) helped;
			commands.showEvidence(finding.getNode(), finding.getEntities());
		});
		options.setText(words.get("options"));
		options.addActionListener(e -> commands.showOptions());
		for (JComponent part : new JComponent[] { helpText, (JComponent) Box.createVerticalStrut(UIScale.scale(6)), narrow,
				(JComponent) Box.createVerticalStrut(UIScale.scale(6)), observe, showEvidence, options }) {
			part.setAlignmentX(LEFT_ALIGNMENT);
			help.add(part);
		}
		explained.setName("queryExplained");
		explained.setLayout(new BoxLayout(explained, BoxLayout.Y_AXIS));
		explained.setOpaque(false);
		conditionTitle.setText(words.get("askCondition"));
		condition.setName("queryCondition");
		showCondition = Look.link("queryShowCondition", words.get("askShowCondition"));
		showCondition.addActionListener(e -> commands.showCondition(((ExplainedProblem) helped).getCondition()));
		helpsTitle.setText(words.get("askWhatHelps"));
		helps.setName("queryWhatHelps");
		connect = Look.link("queryConnect", "");
		connect.addActionListener(e -> commands.showOptionsAt(((ExplainedProblem) helped).getOptionsField()));
		for (JComponent part : new JComponent[] { conditionTitle, condition, showCondition, helpsTitle, helps, connect }) {
			part.setAlignmentX(LEFT_ALIGNMENT);
			explained.add(part);
		}
		for (JTextArea heading : new JTextArea[] { conditionTitle, helpsTitle }) { // set apart from what is above it
			heading.setBorder(javax.swing.BorderFactory.createEmptyBorder(UIScale.scale(8), 0, UIScale.scale(2), 0));
		}
		cards.setName("queryExamples");
		load = new Card("queryLoad");
		load.setText(words.get("loadEvidence"));
		load.addActionListener(e -> commands.loadEvidence());
		details = Look.button("queryDetails", words.get("showDetails"), null);
		details.addActionListener(e -> commands.showDetails(log));
		addResident = Look.button("queryAddResident", words.get("menuAddResident"), null);
		addResident.addActionListener(e -> commands.addResident());
		add(0, suggested);
		suggested.setVisible(false);
		add(12, nodeTitle);
		add(6, filter);
		add(6, scroll);
		add(0, nothing);
		add(18, entitiesTitle);
		add(4, form);
		add(6, uses);
		add(0, message);
		add(8, explained);
		add(8, help);
		add(12, cards);
		add(10, load); // Ask is off when it shows
		add(10, ask);
		add(10, details);
		add(10, addResident);
		add(6, busyLine);
		add(0, progress);
		add(6, bar);
		add(10, stop);
		add(8, lookAround);
		add(8, slow);
		applyTheme();
		refresh();
	}

	private static JPanel column() {
		JPanel column = new JPanel();
		column.setLayout(new BoxLayout(column, BoxLayout.Y_AXIS));
		column.setOpaque(false);
		return column;
	}

	/** Adds a part with a space above it, which goes when the part does. */
	private void add(int above, JComponent part) {
		Component space = Box.createVerticalStrut(UIScale.scale(above));
		add(space);
		part.setAlignmentX(LEFT_ALIGNMENT);
		add(part);
		part.addComponentListener(new java.awt.event.ComponentAdapter() {
			@Override
			public void componentShown(java.awt.event.ComponentEvent e) {
				space.setVisible(true);
			}

			@Override
			public void componentHidden(java.awt.event.ComponentEvent e) {
				space.setVisible(false);
			}
		});
	}

	private static void onChange(JTextField field, Runnable action) {
		field.getDocument().addDocumentListener(new DocumentListener() {
			@Override
			public void insertUpdate(DocumentEvent e) {
				action.run();
			}

			@Override
			public void removeUpdate(DocumentEvent e) {
				action.run();
			}

			@Override
			public void changedUpdate(DocumentEvent e) {
				// only styles: there are none
			}
		});
	}

	// ---- the question ----

	/** Reads the model again, and keeps what was chosen. */
	final void refresh() {
		if (node != null && !evidence.has(node)) {
			node = null;
		}
		fillTree();
		fillForm();
	}

	/** The model isn't the one that was asked any more, so why it had no answer may be wrong now. */
	void modelChanged() {
		forgetFailure();
		showState();
	}

	/** Makes the question about this node. */
	void setNode(ResidentNode node) {
		if (running) {
			return;
		}
		showInList(node);
		if (node == this.node) {
			return;
		}
		this.node = node;
		forgetFailure();
		showRow();
		fillForm();
	}

	/** Makes the question about this node and these entities, one for each argument. While a question is answered it stays what was asked. */
	void setQuestion(ResidentNode node, List<String> names) {
		if (running) {
			return;
		}
		Map<String, Integer> seen = new HashMap<String, Integer>();
		for (int i = 0; i < node.getOrdinaryVariableList().size() && i < names.size(); i++) {
			String type = String.valueOf(node.getOrdinaryVariableList().get(i).getValueType());
			chosen.put(type + " " + seen.merge(type, 1, Integer::sum), names.get(i));
		}
		showInList(node);
		this.node = node;
		forgetFailure();
		showRow();
		fillForm();
	}

	/** Empties a filter that would keep the node the question is now about out of the list (#4819). */
	private void showInList(ResidentNode asked) {
		if (asked != null && !matches(asked, filter.getText())) {
			filter.setText("");
		}
	}

	private boolean matches(ResidentNode one, String typed) {
		return Part.label(one, words).toLowerCase(Locale.ROOT).contains(typed.trim().toLowerCase(Locale.ROOT));
	}

	/** @return the node the question is about; null for none */
	ResidentNode getNode() {
		return node;
	}

	private void fillTree() {
		DefaultMutableTreeNode root = new DefaultMutableTreeNode();
		List<ResidentNode> nodes = evidence.nodes();
		for (ResidentNode one : nodes) {
			if (matches(one, filter.getText())) {
				root.add(new DefaultMutableTreeNode(one));
			}
		}
		quiet = true;
		tree.setModel(new RowTree.Rows(root));
		quiet = false;
		showRow();
		int rows = Math.min(ROWS, Math.max(1, nodes.size())); // not of the rows that match: the panel would jump while one types
		int high = rows * tree.getRowHeight();
		scroll.setPreferredSize(new Dimension(UIScale.scale(100), high));
		scroll.setMaximumSize(new Dimension(Integer.MAX_VALUE, high));
		scroll.setMinimumSize(new Dimension(0, high));
		boolean none = root.getChildCount() == 0;
		nothing.setText(words.get("filterNodesNothing", filter.getText().trim()));
		scroll.setVisible(!none);
		nothing.setVisible(none && !nodes.isEmpty());
		showState();
	}

	private void showRow() {
		quiet = true;
		tree.clearSelection();
		DefaultMutableTreeNode root = (DefaultMutableTreeNode) tree.getModel().getRoot();
		for (int i = 0; i < root.getChildCount(); i++) {
			DefaultMutableTreeNode row = (DefaultMutableTreeNode) root.getChildAt(i);
			if (row.getUserObject() == node && node != null) {
				tree.setSelectionPath(new TreePath(row.getPath()));
				tree.scrollPathToVisible(tree.getSelectionPath());
			}
		}
		quiet = false;
	}

	/** Makes a field for each argument, with what was chosen last for its type. */
	private void fillForm() {
		quiet = true;
		form.removeAll();
		arguments.clear();
		if (node != null) {
			Map<String, Integer> seen = new HashMap<String, Integer>();
			for (OrdinaryVariable variable : node.getOrdinaryVariableList()) {
				String type = String.valueOf(variable.getValueType());
				Argument argument = new Argument(variable, type + " " + seen.merge(type, 1, Integer::sum));
				arguments.add(argument);
				argument.addTo(form);
			}
		}
		quiet = false;
		showState();
	}

	private void changed() {
		if (!quiet) {
			for (Argument argument : arguments) {
				chosen.put(argument.key, argument.typed());
			}
			forgetFailure();
			showState();
		}
	}

	/** The condition and what helps, or a link to the options, under a failure that its knowledge base explains (#5024). */
	private void showExplained() {
		ExplainedProblem problem = !running && failure != null && helped instanceof ExplainedProblem ? (ExplainedProblem) helped : null;
		ContextNode context = problem == null ? null : problem.getCondition();
		boolean hasCondition = context != null && context.getFormulaTree() != null;
		conditionTitle.setVisible(hasCondition);
		condition.setVisible(hasCondition);
		condition.setText(hasCondition ? Part.label(context, words) : ""); // as the canvas writes it
		showCondition.setVisible(hasCondition);
		String help = problem == null ? null : problem.getHelp();
		helpsTitle.setVisible(help != null);
		helps.setVisible(help != null);
		helps.setText(help);
		String link = problem == null ? null : problem.getOptionsLink();
		connect.setVisible(link != null);
		connect.setText(link);
		explained.setVisible(problem != null);
	}

	private void forgetFailure() {
		failure = null;
		failureText = null;
		log = null;
		failedTable = null;
		helped = null;
	}

	/** Asks, if everything is there. */
	void askNow() {
		showState(); // another window may have started a question meanwhile
		if (ask.isVisible() && ask.isEnabled()) {
			suggest(null, null, null, null);
			List<String> names = new ArrayList<String>();
			for (Argument argument : arguments) {
				names.add(argument.name());
			}
			forgetFailure();
			showState();
			commands.ask(node, names);
		}
	}

	// ---- the question to try ----

	/**
	 * Offers a question above the form, as one button (#4747).
	 *
	 * @param text  the question; null to take the offer away
	 * @param line  what a click loads; may be empty
	 * @param stands whether it can be taken up now: it is hidden while not
	 * @param use   loads it into the form
	 */
	void suggest(String text, String line, BooleanSupplier stands, Runnable use) {
		suggested.removeAll();
		suggestionStands = text == null ? null : stands;
		if (text != null) {
			JTextArea heading = Look.wrapped(words.get("askTry"));
			Look.theme(heading, Font.BOLD, 0, false);
			heading.setAlignmentX(LEFT_ALIGNMENT);
			JButton card = new Card("queryQuestion");
			card.setText(KnowledgeBaseMenu.twoLines(text, line, true));
			card.getAccessibleContext().setAccessibleName(text);
			card.getAccessibleContext().setAccessibleDescription(line);
			card.setHorizontalAlignment(SwingConstants.LEFT);
			card.setAlignmentX(LEFT_ALIGNMENT);
			card.addActionListener(e -> use.run());
			suggested.add(heading);
			suggested.add(Box.createVerticalStrut(UIScale.scale(6)));
			suggested.add(card);
		}
		showSuggestion();
		revalidate();
		repaint();
	}

	/** Shows the offered question while it can be taken up. */
	private void showSuggestion() {
		boolean shows = suggestionStands != null && suggestionStands.getAsBoolean();
		suggested.setVisible(shows);
		nodeTitle.setText(words.get(shows ? "askOrChoose" : "askWhat"));
	}

	/** @return the button of the suggested question, or null if none shows */
	JButton suggestion() {
		if (!suggested.isVisible()) {
			return null;
		}
		for (Component part : suggested.getComponents()) {
			if (part instanceof JButton) {
				return (JButton) part;
			}
		}
		return null;
	}

	/** Gives the keys to <i>Ask</i>, once the form is filled in. */
	void focusAsk() {
		ask.requestFocusInWindow();
	}

	// ---- what shows ----

	/** Brings every part in line with the question, the run and the engine. */
	final void showState() {
		if (addResident == null) {
			return; // it is being made
		}
		showSuggestion();
		boolean empty = evidence.nodes().isEmpty();
		nodeTitle.setVisible(!empty);
		filter.setVisible(!empty);
		addResident.setVisible(empty);
		entitiesTitle.setVisible(!arguments.isEmpty());
		form.setVisible(!arguments.isEmpty());

		Set<String> missing = new LinkedHashSet<String>();
		boolean canType = true;
		String why = node == null ? words.get("askNoNode") : null;
		for (Argument argument : arguments) {
			String problem = argument.check();
			if (argument.isWithoutEntities()) {
				missing.add(argument.type);
				canType &= !argument.isOrdered();
			}
			why = why == null ? problem : why;
		}
		String title = null, text = "";
		if (empty) {
			title = words.get("askNoNodes");
		} else if (failure != null) {
			title = failure;
			text = failureText;
		} else if (!missing.isEmpty()) {
			title = words.get("askNoEntities", either(missing));
			text = words.get(commands.loadsEvidence() ? "askNoEntitiesDo" : "askNoEntitiesDoNoLoading")
					+ (canType ? " " + words.get("askNoEntitiesType") : "");
		}
		// an example's sets take the note's place while there is no observation; one's own files go under the note
		boolean loads = !running && !empty && failure == null && commands.loadsEvidence();
		boolean ofExample = loads && evidence.count() == 0 && !commands.exampleSets().isEmpty();
		List<KnowledgeBaseMenu.Group> groups = loads && !missing.isEmpty() ? commands.ownEvidence()
				: Collections.<KnowledgeBaseMenu.Group>emptyList();
		boolean ofOwn = !groups.isEmpty();
		boolean offered = (ofExample || ofOwn) && offer(ofExample ? null : groups);
		cards.setVisible(offered);
		// under the cards it is as wide as they are, and its longer words wrap
		load.setText(offered ? "<html>" + words.get("loadFromFile") : words.get("loadEvidence"));
		load.getAccessibleContext().setAccessibleName(words.get(offered ? "loadFromFile" : "loadEvidence"));
		message.show(running || offered && ofExample ? null : title, text);
		message.table.setVisible(failure != null && failedTable != null && evidence.has(failedTable)); // or it was deleted
		load.setVisible(offered || !running && !empty && failure == null && !missing.isEmpty() && commands.loadsEvidence());
		details.setVisible(!running && log != null);
		showHelp();
		showExplained();

		int known = evidence.count();
		uses.setText(known == 0 ? words.get("askUsesZero") : words.count("askUses", known));
		uses.setVisible(!running && !empty && missing.isEmpty() && failure == null);

		String busy = running ? null : commands.busy();
		busyLine.setText(busy);
		busyLine.setVisible(busy != null && !empty);
		ask.setVisible(!running && !empty && !(help.isVisible() && narrow.isVisible())); // it would only stop at the same table
		ask.setEnabled(why == null && busy == null);
		ask.setToolTipText(busy != null ? busy : why);
		ask.getAccessibleContext().setAccessibleDescription(ask.getToolTipText());

		progress.setVisible(running && !stopped);
		bar.setVisible(running);
		if (!running) {
			stop.setVisible(false);
			lookAround.setVisible(false);
			slow.setVisible(false);
		}
		for (Argument argument : arguments) {
			argument.choice.setEnabled(!running && !argument.isFixedEmpty());
			argument.choice.setToolTipText(running ? words.get("whenReady") : null);
		}
		filter.setEnabled(!running);
		filter.setToolTipText(running ? words.get("whenReady") : null);
		tree.setEnabled(!running);
		revalidate();
		repaint();
	}

	/**
	 * Makes the cards: of the sets that come with the open example, or of the files of a model of the user's own, at most
	 * three.
	 *
	 * @param own the lists of the user's own files; null for the example's sets
	 * @return true
	 */
	private boolean offer(List<KnowledgeBaseMenu.Group> own) {
		List<List<KnowledgeBaseMenu.ExampleSet>> lists = new ArrayList<List<KnowledgeBaseMenu.ExampleSet>>();
		List<String> lines = new ArrayList<String>(); // the heading and the line of each list; no line for one's own files
		if (own == null) {
			lists.add(commands.exampleSets());
			lines.add(words.get("askExampleEvidence"));
			lines.add(words.get("askOneAtATime"));
		} else {
			int left = 3;
			for (KnowledgeBaseMenu.Group group : own) {
				if (left > 0) {
					lists.add(group.sets.subList(0, Math.min(left, group.sets.size())));
					left -= lists.get(lists.size() - 1).size();
					lines.add(group.heading);
					lines.add(""); // the menu says what a click does: here it would be said twice
				}
			}
		}
		List<JTextArea> texts = new ArrayList<JTextArea>();
		StringBuilder shown = new StringBuilder();
		for (int i = 0; i < lines.size(); i++) {
			JTextArea text = Look.wrapped(lines.get(i));
			Look.theme(text, i % 2 == 0 ? Font.BOLD : Font.PLAIN, i % 2 == 0 ? 0 : -1, i % 2 != 0);
			text.setAlignmentX(LEFT_ALIGNMENT);
			text.setVisible(!lines.get(i).isEmpty());
			texts.add(text);
			shown.append(lines.get(i)).append(text.getForeground()).append(text.getFont().getSize());
		}
		for (List<KnowledgeBaseMenu.ExampleSet> list : lists) {
			for (KnowledgeBaseMenu.ExampleSet set : list) {
				shown.append(set.file()).append(KnowledgeBaseMenu.twoLines(set, true));
			}
		}
		if (shown.toString().equals(shownCards)) {
			return true; // the same buttons stay, so the one that was pressed keeps the focus
		}
		shownCards = shown.toString();
		cards.removeAll();
		for (int i = 0; i < lists.size(); i++) {
			if (i > 0) {
				cards.add(Box.createVerticalStrut(UIScale.scale(12)));
			}
			cards.add(texts.get(2 * i));
			cards.add(texts.get(2 * i + 1));
			for (KnowledgeBaseMenu.ExampleSet set : lists.get(i)) {
				cards.add(Box.createVerticalStrut(UIScale.scale(6)));
				cards.add(card(set, own != null));
			}
		}
		return true;
	}

	private JButton card(KnowledgeBaseMenu.ExampleSet set, boolean own) {
		JButton card = new Card("queryExample");
		card.setText(KnowledgeBaseMenu.twoLines(set, true));
		card.getAccessibleContext().setAccessibleName(set.name());
		card.getAccessibleContext().setAccessibleDescription(!set.isLoaded() ? set.description()
				: (set.description() + " " + words.get("fileLoaded")).trim());
		card.putClientProperty(Card.FILE, set.file());
		card.setToolTipText(own ? set.file().getPath() : null);
		card.setHorizontalAlignment(SwingConstants.LEFT);
		card.setAlignmentX(LEFT_ALIGNMENT);
		card.addActionListener(e -> {
			if (own) {
				commands.addEvidence(set.file());
			} else {
				commands.loadExample(set);
			}
			focusAfter(card);
		});
		return card;
	}

	/** After a card was pressed: the first entity field if the set was loaded, or else the card again. */
	private void focusAfter(JButton card) {
		if (cards.isVisible()) {
			// cancelled, or the file couldn't be read, or it didn't bring what is missing: then a new card has its tick
			for (Component part : cards.getComponents()) {
				if (part instanceof Card && card.getClientProperty(Card.FILE).equals(((Card) part).getClientProperty(Card.FILE))) {
					part.requestFocusInWindow();
				}
			}
		} else if (!arguments.isEmpty()) {
			arguments.get(0).choice.requestFocusInWindow();
		} else if (node == null || !ask.requestFocusInWindow()) {
			tree.requestFocusInWindow();
		}
	}

	/** @return "Starship or TimeStep" */
	private String either(Set<String> names) {
		List<String> all = new ArrayList<String>(names);
		String last = all.remove(all.size() - 1);
		return all.isEmpty() ? last : String.join(", ", all) + " " + words.get("or") + " " + last;
	}

	// ---- while it runs ----

	/**
	 * The question is being answered.
	 *
	 * @param cancellable whether the algorithm can be stopped
	 * @param saves       whether the model can be saved meanwhile
	 */
	void showRunning(boolean cancellable, boolean saves) {
		running = true;
		stopped = false;
		showSeconds(0);
		stop.setText(words.get(cancellable ? "cancel" : "stopWaiting"));
		stop.setEnabled(true);
		stop.setVisible(true);
		lookAround.setText(words.get(saves ? "askLookAround" : "askLookAroundNoSaving"));
		lookAround.setVisible(true);
		slow.setVisible(false);
		showState();
	}

	void showSeconds(long seconds) {
		progress.setText(words.get("askBuilding", seconds));
		if (running && seconds >= LONG && !slow.isVisible()) {
			slow.setVisible(true);
			revalidate();
		}
	}

	/** The user has stopped it, or no longer waits for it. The engine hasn't ended yet. */
	void showStopping(boolean cancellable) {
		slow.setVisible(false);
		if (cancellable) {
			progress.setText(words.get("askStopping"));
			stop.setEnabled(false);
		} else {
			stopped = true;
			progress.setVisible(false);
			stop.setVisible(false);
			lookAround.setText(words.get("askFinishing"));
		}
		revalidate();
	}

	/** The engine has ended. */
	void showEnded() {
		running = false;
		refresh();
	}

	/**
	 * Says why there is no answer. The question stays as it was asked.
	 *
	 * @param log   everything about it, for <i>Show details</i>; null for none
	 * @param table the node whose table must be corrected first, for the link to it; null if that isn't the reason
	 */
	void showFailure(String title, String text, String log, ResidentNode table) {
		showFailure(title, text, log, table, null);
	}

	/** @param helped the problem that the panel can help with, from {@link QueryProblem#helpFor}, or null */
	void showFailure(String title, String text, String log, ResidentNode table, Throwable helped) {
		this.helped = helped;
		failure = title;
		failureText = text;
		this.log = log;
		failedTable = table;
		showState();
	}

	private List<String> entitiesToObserve() {
		List<String> names = new ArrayList<String>();
		for (String name : ((SSBNTableTooLargeException) helped).getEntitiesToObserve()) {
			names.add(entities.asEntered(name));
		}
		return names;
	}

	/** What to do about a table of numbers that is too large, an uncertain finding or an algorithm that doesn't know numbers. */
	private void showHelp() {
		Throwable why = running || failure == null ? null : helped;
		SSBNTableTooLargeException large = why instanceof SSBNTableTooLargeException ? (SSBNTableTooLargeException) why : null;
		boolean uncertain = why instanceof UncertainFindingWithNumberException;
		boolean algorithm = why instanceof NumberNotAnsweredException;
		boolean numbers = large != null && !large.getUnobserved().isEmpty();
		ResidentNode node = large == null ? null : large.getNodeToNarrow();
		boolean fewer = large != null && QueryProblem.canNarrow(large);
		help.setVisible(numbers || fewer || uncertain || algorithm);
		showEvidence.setVisible(uncertain);
		options.setVisible(algorithm);
		helpText.setVisible(!algorithm); // the engine's message says enough; the link is what helps
		narrow.setVisible(fewer);
		observe.setVisible(numbers);
		if (uncertain) {
			helpText.setText(words.get("askHelpUncertain"));
		}
		if (!numbers && !fewer) {
			return;
		}
		boolean one = numbers && large.getUnobserved().size() == 1;
		if (fewer) {
			int now = node.getNumber().getWantedBins();
			helpText.setText(words.get(!numbers ? "askHelpSteps" : one ? "askHelpObserveItOrSteps" : "askHelpObserveOrSteps", node.getName(), large.getFewerSteps(), now));
			narrow.setText(words.get("beliefsUseSteps", large.getFewerSteps()));
		} else {
			helpText.setText(words.get(one ? "askHelpObserveIt" : "askHelpObserve"));
		}
	}

	/** @return what gets the focus when the panel opens: the first thing that is still to choose, or <i>Ask</i> */
	Component firstToChoose() {
		if (node == null && suggestion() != null) {
			return suggestion();
		}
		if (node == null) {
			return addResident.isVisible() ? addResident : filter;
		}
		for (Argument argument : arguments) {
			if (argument.choice.isEnabled() && (argument.typed().isEmpty() || arguments.get(0) == argument)) {
				return argument.focus();
			}
		}
		return ask.isEnabled() ? ask : filter;
	}

	/** Another window can take the engine or give it back while this panel shows. */
	@Override
	public void addNotify() {
		super.addNotify();
		look.start();
	}

	@Override
	public void removeNotify() {
		look.stop();
		super.removeNotify();
	}

	@Override
	public void updateUI() {
		super.updateUI();
		if (addResident != null) { // null while JPanel's constructor calls this
			applyTheme();
			fillForm(); // the captions have the theme's colours
		}
	}

	private void applyTheme() {
		CanvasPalette palette = CanvasPalette.current();
		Look.theme(nodeTitle, Font.BOLD, 0, false);
		Look.theme(entitiesTitle, Font.BOLD, 0, false);
		Look.theme(nothing, Font.PLAIN, 0, true);
		Look.theme(uses, Font.PLAIN, -1, true);
		Look.theme(busyLine, Font.PLAIN, -1, true);
		Look.theme(progress, Font.PLAIN, 0, false);
		Look.theme(lookAround, Font.PLAIN, -1, true);
		Look.theme(slow, Font.PLAIN, -1, false);
		Look.theme(conditionTitle, Font.PLAIN, -1, true);
		Look.theme(helpsTitle, Font.PLAIN, -1, true);
		filter.setMargin(new java.awt.Insets(2, 4, 2, 4));
		filter.setMaximumSize(new Dimension(Integer.MAX_VALUE, filter.getPreferredSize().height));
		scroll.setBorder(BorderFactory.createEmptyBorder());
		scroll.getViewport().setBackground(palette.nodeFill());
		tree.applyTheme(palette);
		tree.setBorder(BorderFactory.createEmptyBorder());
		message.applyTheme();
		if (shownCards != null) {
			showState(); // the cards' text has its colour written in it
		}
	}

	/** A button as wide as the panel, as high as its text needs at that width. */
	private static class Card extends JButton {

		/** The key of the property with the card's file. */
		static final String FILE = "file";

		private int width;

		Card(String name) {
			setName(name);
		}

		@Override
		public Dimension getPreferredSize() {
			Dimension size = super.getPreferredSize();
			View html = (View) getClientProperty(BasicHTML.propertyKey);
			if (html == null || width <= 0) {
				return size;
			}
			Insets around = getInsets();
			html.setSize(width - around.left - around.right, 0);
			return new Dimension(UIScale.scale(100), (int) Math.ceil(html.getPreferredSpan(View.Y_AXIS)) + around.top + around.bottom);
		}

		@Override
		public Dimension getMaximumSize() {
			Dimension size = getPreferredSize();
			// with plain words, as any button
			return getClientProperty(BasicHTML.propertyKey) == null ? size : new Dimension(Integer.MAX_VALUE, size.height);
		}

		@Override
		public void setBounds(int x, int y, int newWidth, int height) {
			super.setBounds(x, y, newWidth, height);
			if (newWidth != width) {
				width = newWidth;
				revalidate(); // the height goes with the width
			}
		}
	}

	/** An argument of the node: its name and type, a field with the entities, and a line about what was typed. */
	private class Argument {

		private final String type;
		private final String key;
		private final OrdinaryVariable variable;
		private final List<ObjectEntityInstance> found;
		private final JComboBox<String> choice;
		private final JTextArea note = Look.wrapped("");

		Argument(OrdinaryVariable variable, String key) {
			this.variable = variable;
			this.key = key;
			type = String.valueOf(variable.getValueType());
			ObjectEntity of = entities.typeFor(variable);
			found = of == null ? Collections.<ObjectEntityInstance>emptyList() : entities.entitiesWithin(of);
			choice = new JComboBox<String>() {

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
			choice.setName("argument");
			choice.setRenderer(new DefaultListCellRenderer() {

				private static final long serialVersionUID = 1L;

				{
					putClientProperty("html.disable", Boolean.TRUE); // a name is text
				}

				@Override
				public Component getListCellRendererComponent(JList<?> of, Object value, int index, boolean selected, boolean focus) {
					String text = value != null ? (String) value : isWithoutEntities() ? words.get("askNoEntitiesHere") : " ";
					return super.getListCellRendererComponent(of, text, index, selected, focus);
				}
			});
			DefaultComboBoxModel<String> names = new DefaultComboBoxModel<String>();
			for (ObjectEntityInstance entity : found) {
				names.addElement(entity.getName());
			}
			choice.setModel(names);
			choice.setEditable(!isOrdered());
			String before = chosen.get(key);
			if (choice.isEditable()) {
				JTextField field = (JTextField) choice.getEditor().getEditorComponent();
				field.setName("argumentField");
				if (isWithoutEntities()) {
					field.putClientProperty("JTextField.placeholderText", words.get("askNoEntitiesHere"));
				}
				choice.setSelectedItem(before != null && !before.isEmpty() ? before : found.isEmpty() ? "" : found.get(0).getName());
				onChange(field, QueryPanel.this::changed);
			} else if (before != null && names.getIndexOf(before) >= 0) {
				choice.setSelectedItem(before);
			}
			choice.addActionListener(e -> changed());
			note.setName("argumentNote");
			note.setAlignmentX(LEFT_ALIGNMENT);
		}

		void addTo(JPanel form) {
			JLabel caption = Look.plain(variable.getName() + " \u00b7 " + type); // a type's text is its name without the _label it has inside
			Look.theme(caption, Font.PLAIN, -1, true);
			caption.setAlignmentX(LEFT_ALIGNMENT);
			caption.setLabelFor(focus());
			((JComponent) focus()).getAccessibleContext().setAccessibleName(caption.getText());
			choice.setAlignmentX(LEFT_ALIGNMENT);
			form.add(caption);
			form.add(Box.createVerticalStrut(UIScale.scale(3)));
			form.add(choice);
			form.add(note);
			form.add(Box.createVerticalStrut(UIScale.scale(8)));
		}

		/** @return what takes the keys */
		Component focus() {
			return choice.isEditable() ? choice.getEditor().getEditorComponent() : choice;
		}

		/** Only the entities of an ordered type can be asked about: a name that isn't in the order has no place in it. */
		boolean isOrdered() {
			ObjectEntity of = entities.typeFor(variable);
			return of != null && of.isOrdereable();
		}

		boolean isWithoutEntities() {
			return found.isEmpty();
		}

		boolean isFixedEmpty() {
			return isOrdered() && isWithoutEntities();
		}

		String typed() {
			Object shown = choice.isEditable() ? ((JTextField) choice.getEditor().getEditorComponent()).getText() : choice.getSelectedItem();
			return shown == null ? "" : shown.toString().trim();
		}

		/** @return the name to ask about: the entity's own when only capitals differ, which the engine doesn't tell apart */
		String name() {
			String typed = typed();
			String other = null;
			for (ObjectEntityInstance entity : found) {
				if (entity.getName().equals(typed)) {
					return typed;
				}
				if (entity.getName().equalsIgnoreCase(typed)) {
					other = entity.getName();
				}
			}
			return other == null ? typed : other;
		}

		/** Says under the field what there is to say about the name. @return why it can't be asked about; null if it can */
		String check() {
			String name = name(), problem = null, line = null;
			ObjectEntityInstance known = entities.find(name);
			if (name.isEmpty()) {
				problem = words.get("askNoName", type);
			} else if (found.stream().noneMatch(entity -> entity.getName().equals(name))) {
				problem = known != null ? words.get("askOtherType", known.getName(), known.getInstanceOf().getName(), type)
						: Names.problem(name, words);
				line = problem != null ? problem : words.get("askUnknown", name);
			}
			if (!String.valueOf(line).equals(String.valueOf(note.getText()))) {
				note.setText(line);
			}
			note.setVisible(line != null);
			Look.theme(note, Font.PLAIN, -1, problem == null);
			if (problem != null) {
				note.setForeground(CanvasPalette.current().warning());
			}
			((JComponent) focus()).getAccessibleContext().setAccessibleDescription(line);
			return problem;
		}
	}

	/** What stands in the way of an answer: a title in bold and a text, in a box, and a link to the table if that is the reason. */
	private static class Message extends JPanel {

		private static final long serialVersionUID = 1L;

		private final JTextArea title = Look.wrapped("");
		private final JTextArea text = Look.wrapped("");
		private final JButton table = Look.link("queryEditTable", "");

		Message() {
			super(new BorderLayout(0, UIScale.scale(2)));
			title.setName("queryMessageTitle");
			text.setName("queryMessageText");
			add(title, BorderLayout.NORTH);
			add(text, BorderLayout.CENTER);
			JPanel links = new JPanel(new BorderLayout()); // so that only the words can be clicked, not the whole line
			links.setOpaque(false);
			links.add(table, BorderLayout.LINE_START);
			add(links, BorderLayout.SOUTH);
		}

		void show(String title, String text) {
			setVisible(title != null);
			this.title.setText(title);
			this.text.setText(text);
			this.text.setVisible(text != null && !text.isEmpty());
			table.getAccessibleContext().setAccessibleDescription(text); // it names the node
			getAccessibleContext().setAccessibleName(title == null ? null : title + " " + text);
		}

		void applyTheme() {
			CanvasPalette palette = CanvasPalette.current();
			setBackground(palette.warningFill());
			setBorder(BorderFactory.createCompoundBorder(
					new com.formdev.flatlaf.ui.FlatLineBorder(new java.awt.Insets(1, 1, 1, 1), palette.warning(), 1, 8),
					BorderFactory.createEmptyBorder(UIScale.scale(8), UIScale.scale(9), UIScale.scale(8), UIScale.scale(9))));
			Look.theme(title, Font.BOLD, 0, false);
			Look.theme(text, Font.PLAIN, 0, false);
		}
	}

	/** The rows: a node with its arguments. */
	private class Tree extends RowTree {

		private static final long serialVersionUID = 1L;

		Tree() {
			setRootVisible(false);
			setShowsRootHandles(false);
		}

		@Override
		String label(Object element) {
			return Part.label((ResidentNode) element, words);
		}

		@Override
		Icon icon(Object element) {
			return PartIcon.of(element);
		}

		@Override
		String count(Object element) {
			return "";
		}

		@Override
		String spoken(Object element) {
			return label(element);
		}

		@Override
		boolean canRename(Object element) {
			return false; // a node is renamed in the Model tab
		}

		@Override
		void rename(Object element) {
			// see canRename
		}

		/** Enter goes on to the entities. */
		@Override
		void inspect() {
			firstToChoose().requestFocusInWindow();
		}

		@Override
		JPopupMenu menuOf(Object element) {
			JPopupMenu menu = new JPopupMenu();
			menu.setName("queryMenu");
			JMenuItem show = new JMenuItem(words.get("showOnCanvas"));
			show.setName("showOnCanvas");
			show.addActionListener(e -> commands.showOnCanvas((ResidentNode) element));
			menu.add(show);
			return menu;
		}
	}

	/** @return the names in the fields, for tests */
	List<String> getNames() {
		List<String> names = new ArrayList<String>();
		arguments.forEach(argument -> names.add(argument.typed()));
		return Collections.unmodifiableList(names);
	}
}
