package unbbayes.gui.mebn.editor;

import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.GridBagLayout;
import java.awt.Rectangle;
import java.awt.event.ActionEvent;
import java.awt.event.KeyEvent;
import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Locale;
import java.util.Set;
import java.util.function.BooleanSupplier;
import java.util.prefs.Preferences;

import javax.swing.AbstractAction;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JLayeredPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.KeyStroke;
import javax.swing.Scrollable;
import javax.swing.SwingUtilities;

import com.formdev.flatlaf.util.UIScale;

import java.awt.Container;
import javax.swing.text.JTextComponent;
import unbbayes.gui.NumberTexts;
import unbbayes.gui.NumberAnswerPanel;
import unbbayes.actions.NumberAnswer;
import unbbayes.draw.CanvasPalette;
import unbbayes.draw.NodeBeliefs;
import unbbayes.gui.BeliefCanvas;
import unbbayes.gui.EditorColumns;
import unbbayes.gui.NodeBars;
import unbbayes.gui.NodeListPanel;
import unbbayes.gui.NodeValueList;
import unbbayes.gui.SidePanel;
import unbbayes.gui.SvgIcons;
import unbbayes.gui.ZoomBox;
import unbbayes.prs.Node;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.ssbn.FindingsCheck;
import unbbayes.prs.mebn.ssbn.NewProbabilities;
import unbbayes.prs.mebn.ssbn.SSBNWarning;
import unbbayes.util.PercentText;
import unbbayes.util.Debug;

/**
 * The editor's <i>Beliefs</i> view (#2881): the network that answers a question. The evidence and the nodes are at the left, the network is in the
 * middle, and one node's details are at the right. A click on a state tries a "what if", which {@link Answer} keeps out of the model and the knowledge
 * base. The page <code>docs/design/mebn-editor-2.md</code>, section "Beliefs", says how it works.
 */
class BeliefsView extends JPanel {

	private static final long serialVersionUID = 1L;

	/** What it asks of the editor. */
	interface Host extends AnswerFiles.Host {

		/** Opens the question again, with the same node and entities. */
		void askAgain();

		void openMFrag(ResidentNode node);

		/** Opens the form of an observation of the node, with these entities chosen: what a number needs, which is measured. */
		void addObservation(ResidentNode node, List<String> entities);

		/** Opens the page <i>Accuracy</i> of a number. */
		void openAccuracy(ResidentNode node);

		/** Gives a number another number of steps, as one step of <i>Undo</i>, and asks again with what was added. */
		void useSteps(ResidentNode node, int steps);

		/** The columns have opened or closed. */
		void columnsChanged();
	}

	/** Remembers what <i>Show</i> was set to. Tests use another one, so that they leave the user's alone. */
	static Preferences remembered = Preferences.userNodeForPackage(BeliefsView.class).node("beliefs");
	private static final String SHOW = "show";

	/** Two calculations of the same number can differ by this much. */
	private static final float ROUNDING = 0.00001f;
	private static final String NETWORK = "network", ELSEWHERE = "elsewhere";

	/** How many rows of a list show before <i>Show all</i>. */
	private static final int FIRST_ROWS = 4;

	/** A network that is larger than the window opens smaller, but not so small that its cards can't be read. */
	private static final double SMALLEST_AT_FIRST = 0.75;

	private final Words words;
	private final transient Host host;
	private final transient PercentText percent;
	private final transient AnswerFiles files;
	private final transient NodeBeliefs beliefs = new Shown();

	private transient Answer answer;
	/** How many observations the knowledge base had when the question was asked. */
	private int observations;
	/** The nodes that <i>Show</i> hides and the user chose in the list. */
	private final transient Set<Node> broughtIn = Collections.newSetFromMap(new IdentityHashMap<Node, Boolean>());

	private final CardLayout cards = new CardLayout();
	private final EditorColumns columns;
	private final JPanel evidencePart = column();
	private final JLabel evidenceTitle = new JLabel();
	private final JLabel evidenceCount = new JLabel();
	private final JTextArea evidenceNone;
	private final NodeValueList evidence = new NodeValueList();
	private final JScrollPane evidenceScroll = new JScrollPane(evidencePart, JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED,
			JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
	private final NodeListPanel nodes = new NodeListPanel();
	private final JPanel left = new Left();

	private final JPanel tools = new JPanel(new BorderLayout());
	private final JLabel showLabel = new JLabel();
	private final JComboBox<String> show = new JComboBox<String>();
	private final JLabel count = new JLabel();
	private final JPanel warnings = new JPanel(new BorderLayout());
	private final JTextArea warningsText = Look.wrapped("");
	/** About nodes that aren't on the probabilities that the user gave them. */
	private final JPanel missed = new JPanel(new BorderLayout());
	private final JTextArea missedText = Look.wrapped("");
	private final transient MissedNumbers missedNumbers;
	/** The window behind <b>Show</b>; null before the first one. */
	private JDialog missedList;
	private final JTextArea refused = Look.wrapped("");
	/** Over the top of the canvas and not above it, so that it moves no card away from the pointer. */
	private final JPanel refusedLine = new JPanel(new BorderLayout(UIScale.scale(8), 0));
	private final BeliefCanvas canvas;
	private final JScrollPane canvasScroll = new JScrollPane();
	private final ZoomBox zoom;

	private final SidePanel panel = new SidePanel();
	private final JPanel details = column();
	private final JTextArea name = Look.wrapped("");
	private final NodeBars bars;
	/** Holds Core's panel about a number. There is one panel for each answer, because its controller keeps it as long as it lives. */
	private final JPanel numberPart = new JPanel(new BorderLayout());
	/** The lines of the log about the probability of the evidence, the oldest first. */
	private final transient List<String> evidenceLines = new ArrayList<String>();
	/** How an observation of the chosen number is added. */
	private final JPanel measured = column();
	/** <i>Accuracy…</i>, below why an answer is close. */
	private final JPanel accuracy = column();
	/** <i>Use 128 steps and ask</i>, when most of the answer about a number is in one step. */
	private final JPanel moreSteps = column();
	private final JTextArea moreStepsText = Look.wrapped("");
	private final JButton useSteps = Look.button("beliefsUseSteps", "", null);
	/** the numbers that these two are about */
	private transient ResidentNode accurate, wide;
	/** the steps that the button says, so that a click does that and nothing else */
	private int nextSteps;
	/** the node that the panel is about, for those two */
	private transient Node inPanel;
	private final JLabel knowTitle = new JLabel();
	private transient NumberAnswerPanel numberPanel;
	/** Told when a number that takes longer to calculate is ready, so that the cards and the lists show it too. */
	private final Runnable numberReady = this::showNumbers;
	private final JTextArea close = Look.wrapped("");
	/** What an observed number was observed at, in the place of bars. */
	private final JLabel value = new JLabel();
	private final JTextArea missedHere = Look.wrapped("");
	private final JTextArea changed = Look.wrapped("");
	private final JTextArea fromKnowledgeBase;
	private final JButton askAgain, copy, openMFrag;
	private final JLabel dependsTitle = new JLabel();
	private final JTextArea dependsNone;
	private final NodeValueList depends = new NodeValueList();

	private final JPanel elsewhere = new JPanel(new GridBagLayout()); // it keeps the message in the middle
	private final JLabel elsewhereText = new JLabel();
	private final JButton elsewhereShow;
	private transient BooleanSupplier showElsewhere;
	/** in which the numbers of the log are written */
	private final Locale numberLocale;

	/** While this class sets <i>Show</i> itself. */
	private boolean quiet;

	BeliefsView(Words words, Locale locale, Host host) {
		this.words = words;
		this.host = host;
		percent = new PercentText(1, locale);
		numberLocale = locale;
		missedNumbers = new MissedNumbers(words, percent);
		files = new AnswerFiles(words, this, host);
		setLayout(cards);
		setName("beliefsView");

		// left
		evidenceTitle.setText(words.get("beliefsEvidence"));
		evidenceCount.setName("evidenceCount");
		evidenceNone = Look.wrapped(words.get("beliefsNoEvidence"));
		evidence.setName("evidence");
		evidence.setChooser(this::choose);
		evidence.setRemover(node -> {
			answer.takeBack(node);
			beliefsChanged(null);
			leaveEmptyEvidence();
		});
		JPanel head = new JPanel(new BorderLayout());
		head.setOpaque(false);
		head.setAlignmentX(LEFT_ALIGNMENT);
		head.add(evidenceTitle, BorderLayout.CENTER);
		head.add(evidenceCount, BorderLayout.EAST);
		evidencePart.add(head);
		evidencePart.add(Box.createVerticalStrut(UIScale.scale(8)));
		addTo(evidencePart, evidenceNone, evidence);
		evidenceScroll.setBorder(BorderFactory.createEmptyBorder());
		evidenceScroll.setOpaque(false);
		evidenceScroll.getViewport().setOpaque(false);
		nodes.setKindShown(false); // all are of one kind
		nodes.addChangeListener(e -> choose(nodes.getSelectedNode()));
		left.setName("beliefsList");
		left.add(evidenceScroll);
		left.add(nodes);

		// middle
		showLabel.setText(words.get("beliefsShow"));
		showLabel.setLabelFor(show);
		show.setName("beliefsShow");
		show.addItem(words.get("scopeParents"));
		show.addItem(words.get("scopeDepends"));
		show.addItem(words.get("scopeAll"));
		show.setSelectedIndex(rememberedScope().ordinal());
		show.addActionListener(e -> {
			if (!quiet && answer != null) {
				remembered.put(SHOW, scope().name());
				broughtIn.clear();
				showNetwork();
				select(selectedOrAsked());
				openWell();
			}
		});
		count.setName("beliefsCount");
		JButton saveNetwork = Look.button("saveNetwork", words.get("saveNetwork"), null);
		saveNetwork.addActionListener(e -> files.saveNetwork(answer.getNetwork(), question(), answer.getSSBN().getNumbers()));
		JButton savePicture = Look.button("saveBeliefsPicture", words.get("savePicture"), null);
		savePicture.addActionListener(e -> savePicture());
		JPanel row = new WrapRow(8);
		for (Component part : new Component[] {showLabel, show, count, saveNetwork, savePicture}) {
			row.add(part);
		}
		tools.add(row);
		tools.setName("beliefsTools");
		warningsText.setName("beliefsWarnings");
		JButton showWarnings = Look.button("showWarnings", words.get("show"), null);
		showWarnings.addActionListener(e -> files.showText(words.get("beliefsWarningsTitle"), warningsOf(answer), question()));
		fillLine(warnings, warningsText, showWarnings);
		missedText.setName("beliefsMissed");
		JButton showMissed = Look.button("showMissed", words.get("show"), null);
		showMissed.addActionListener(e -> showMissedList());
		fillLine(missed, missedText, showMissed);
		refused.setName("beliefsRefused");
		refusedLine.add(new JLabel(SvgIcons.tinted(SvgIcons.LUCIDE_DIR + "triangle-alert.svg", 16, () -> CanvasPalette.current().warning())),
				BorderLayout.WEST);
		refusedLine.add(refused, BorderLayout.CENTER);
		refusedLine.setVisible(false);
		getInputMap(WHEN_ANCESTOR_OF_FOCUSED_COMPONENT).put(KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0), "closeRefused");
		getActionMap().put("closeRefused", new AbstractAction() {
			private static final long serialVersionUID = 1L;

			/** Only while the line shows: otherwise Esc is for whoever else wants it. */
			@Override
			public boolean isEnabled() {
				return refusedLine.isVisible();
			}

			@Override
			public void actionPerformed(ActionEvent e) {
				refusedLine.setVisible(false);
			}
		});
		canvas = new BeliefCanvas(beliefs, percent);
		canvas.setName("beliefsCanvas");
		canvas.getAccessibleContext().setAccessibleName(words.get("viewBeliefs"));
		canvas.setObserver(this::observe);
		canvas.addChangeListener(e -> select(canvas.getSelectedNode()));
		canvas.getInputMap().put(KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, 0), "details");
		canvas.getActionMap().put("details", new AbstractAction() {
			private static final long serialVersionUID = 1L;

			@Override
			public void actionPerformed(ActionEvent e) {
				openPanel(true);
			}
		});
		canvasScroll.setViewportView(canvas);
		canvasScroll.setBorder(BorderFactory.createEmptyBorder());
		zoom = new ZoomBox(canvas);
		JPanel above = new JPanel();
		above.setLayout(new BoxLayout(above, BoxLayout.Y_AXIS));
		addTo(above, tools, warnings, missed);
		JPanel centre = new JPanel(new BorderLayout());
		centre.add(above, BorderLayout.NORTH);
		centre.add(new WithZoom(), BorderLayout.CENTER);

		// right
		name.setName("beliefsNode");
		bars = new NodeBars(beliefs, percent);
		bars.setName("beliefsBars");
		bars.setObserver(this::observe);
		missedHere.setName("beliefsMissedHere");
		missedHere.setBorder(BorderFactory.createEmptyBorder(UIScale.scale(8), 0, UIScale.scale(8), 0));
		changed.setName("beliefsChanged");
		fromKnowledgeBase = Look.wrapped(words.get("beliefsKnown"));
		fromKnowledgeBase.setName("beliefsKnown");
		askAgain = Look.button("beliefsAskAgain", words.get("askAgainOpens"), null);
		askAgain.addActionListener(e -> host.askAgain());
		copy = Look.button("copyBeliefs", words.get("copy"), null);
		copy.addActionListener(e -> {
			files.copy(textOf(canvas.getSelectedNode()));
			host.say(words.get("beliefsCopied", answer.nameOf(canvas.getSelectedNode())));
		});
		JPanel buttons = new WrapRow(8);
		buttons.setOpaque(false);
		buttons.add(askAgain);
		buttons.add(copy);
		dependsTitle.setText(words.get("dependsOn"));
		openMFrag = Look.link("openItsMFrag", words.get("openItsMFrag"));
		openMFrag.addActionListener(e -> host.openMFrag(answer.residentOf(canvas.getSelectedNode())));
		dependsNone = Look.wrapped(words.get("beliefsNoParents"));
		depends.setName("beliefsParents");
		depends.setChooser(this::choose);
		JPanel dependsHead = new JPanel(new BorderLayout());
		dependsHead.setOpaque(false);
		dependsHead.add(dependsTitle, BorderLayout.CENTER);
		dependsHead.add(openMFrag, BorderLayout.EAST);
		numberPart.setName("beliefsNumber");
		numberPart.setOpaque(false);
		close.setName("beliefsClose");
		JButton page = Look.link("beliefsAccuracy", words.get("beliefsAccuracy"));
		page.addActionListener(e -> host.openAccuracy(accurate));
		accuracy.add(page);
		accuracy.setVisible(false);
		moreStepsText.setName("beliefsMoreSteps");
		useSteps.setText(words.get("beliefsUseSteps", 2)); // hidden until an answer needs it
		useSteps.addActionListener(e -> host.useSteps(wide, nextSteps));
		addTo(moreSteps, moreStepsText, space(6), useSteps, space(8));
		moreSteps.setVisible(false);
		value.setName("beliefsValue");
		value.setBorder(BorderFactory.createEmptyBorder(0, 0, UIScale.scale(6), 0));
		knowTitle.setText(words.get("beliefsKnowTitle"));
		knowTitle.setName("beliefsKnowTitle");
		JButton addObservation = Look.link("beliefsAddObservation", words.get("beliefsAddObservation"));
		addObservation.addActionListener(e -> host.addObservation(answer.residentOf(canvas.getSelectedNode()),
				answer.entitiesOf(canvas.getSelectedNode())));
		addTo(measured, space(20), knowTitle, space(4), addObservation);
		close.setBorder(BorderFactory.createEmptyBorder(UIScale.scale(8), 0, UIScale.scale(8), 0));
		addTo(details, name, space(12), value, bars, numberPart, moreSteps, close, accuracy, missedHere, changed, fromKnowledgeBase, space(10), buttons, measured, space(20), dependsHead, space(4), dependsNone, depends);
		panel.setName("beliefsPanel");
		panel.setContent(details);
		panel.addCloseListener(e -> columns().setPanelOpen(false));

		columns = new EditorColumns(left, centre, panel);
		columns.addChangeListener(e -> host.columnsChanged());

		elsewhereText.setName("beliefsElsewhere");
		elsewhereShow = Look.button("beliefsShowIt", words.get("showIt"), null);
		elsewhereShow.addActionListener(e -> {
			if (showElsewhere == null) {
				host.askAgain();
			} else if (!showElsewhere.getAsBoolean()) {
				showElsewhere = null;
				sayElsewhere(words.get("beliefsWindowClosed"), words.get("askAgainOpens"));
			}
		});
		JPanel message = column();
		addTo(message, elsewhereText, space(12), elsewhereShow);
		elsewhereText.setAlignmentX(CENTER_ALIGNMENT);
		elsewhereShow.setAlignmentX(CENTER_ALIGNMENT);
		elsewhereText.putClientProperty("html.disable", true); // it has the names of the user's entities
		elsewhere.add(message);

		add(columns, NETWORK);
		add(elsewhere, ELSEWHERE);
		applyTheme();
	}

	/** A line above the network: the text, and a button in the middle of its height. */
	private static void fillLine(JPanel line, JTextArea text, JButton button) {
		JPanel beside = new JPanel(new GridBagLayout());
		beside.setOpaque(false);
		beside.add(button);
		line.add(text, BorderLayout.CENTER);
		line.add(beside, BorderLayout.EAST);
	}

	private static JPanel column() {
		JPanel column = new Column();
		column.setLayout(new BoxLayout(column, BoxLayout.Y_AXIS));
		column.setOpaque(false);
		return column;
	}

	private static JComponent space(int high) {
		return (JComponent) Box.createVerticalStrut(UIScale.scale(high));
	}

	private static void addTo(JPanel column, JComponent... parts) {
		for (JComponent part : parts) {
			part.setAlignmentX(LEFT_ALIGNMENT);
			column.add(part);
		}
	}

	/** The list keeps the focus on a row. Without any row, it would get lost. */
	private void leaveEmptyEvidence() {
		if (answer.getAdded().isEmpty() && answer.getKnown().isEmpty()) {
			focus(canvas);
		}
	}

	private void focus(Component part) {
		if (part != null) {
			part.requestFocusInWindow();
		}
	}

	// ---- the answer ----

	/**
	 * Shows an answer, with the asked node selected.
	 *
	 * @param observations how many observations the knowledge base had
	 */
	void setAnswer(Answer answer, int observations) {
		forget();
		this.answer = answer;
		this.observations = observations;
		evidenceLines.clear();
		sayEvidence();
		refusedLine.setVisible(false);
		if (answer.getNumbers() != null) {
			numberPanel = new NumberAnswerPanel(answer.getNumbers());
			numberPanel.setVisible(false);
			numberPart.add(numberPanel);
			answer.getNumbers().getAnswer().addNumberListener(numberReady); // after the panel's own, which Copy reads
		}
		int found = answer.getWarnings().size();
		warnings.setVisible(found > 0);
		warningsText.setText(found == 0 ? "" : words.count("beliefsWarnings", found));
		showMissed();
		showNodeTexts();
		nodes.setNodes(answer.getNodes());
		showNetwork();
		showEvidence();
		if (!columns.isPanelFolded()) {
			columns.setPanelOpen(true);
		}
		select(answer.getAsked());
		cards.show(this, NETWORK);
		openWell();
	}

	/**
	 * Says that the answer has a window of its own: this view can't show a network with decisions.
	 *
	 * @param show brings that window to the front, and says whether it could: the user may have closed it
	 */
	void setElsewhere(String window, BooleanSupplier show) {
		forget();
		showElsewhere = show;
		sayElsewhere(words.get("askInWindow", window), words.get("showIt"));
		cards.show(this, ELSEWHERE);
	}

	private void sayElsewhere(String text, String button) {
		elsewhereText.setText(text);
		elsewhereShow.setText(button);
	}

	/** Lets go of the answer, so that it can be freed. */
	void forget() {
		evidenceLines.clear();
		closeMissedList(); // its names belong to this answer
		if (answer != null && answer.getNumbers() != null) {
			answer.getNumbers().getAnswer().removeNumberListener(numberReady);
		}
		answer = null;
		showElsewhere = null;
		broughtIn.clear();
		canvas.setNodes(Collections.<Node>emptyList(), Node::getParentNodes);
		nodes.setNodes(Collections.<Node>emptyList());
		nodes.setObserved(node -> false);
		nodes.setTexts(null, null);
		bars.setNode(null);
		bars.setVisible(true);
		value.setVisible(false);
		numberPart.removeAll();
		numberPanel = null;
		close.setVisible(false);
		accuracy.setVisible(false);
		moreSteps.setVisible(false);
		evidence.setGroups(Collections.<NodeValueList.Group>emptyList());
		depends.setGroups(Collections.<NodeValueList.Group>emptyList());
	}

	/** @return the answer it shows; null for none, and for one in a window of its own */
	Answer getAnswer() {
		return answer;
	}

	private String question() {
		return answer.nameOf(answer.getAsked());
	}

	/** @return what the status line says about the network */
	String summary() {
		int used = answer.getKnown().size();
		String key = used == 0 ? "beliefsBuiltNone" : observations == 1 ? "beliefsBuiltOne" : "beliefsBuilt";
		return words.get(key, words.count("builtNodes", answer.getNodes().size()), words.count("builtArcs", answer.getArcs()), used, observations);
	}

	// ---- what shows ----
	private void showNumbers() {
		canvas.beliefsChanged();
		showNodeTexts();
		showDetails();
	}


	/** What the cards, the bars and the lists show of a node. */
	private class Shown implements NodeBeliefs {

		@Override
		public String getName(Node node) {
			return answer.nameOf(node);
		}

		@Override
		public List<Integer> getStates(Node node) {
			return answer.statesOf(node);
		}

		@Override
		public double getBelief(Node node, int state) {
			return answer.beliefIn(node, state);
		}

		@Override
		public boolean hasNumbers(Node node) {
			return !answer.isObservedNumber(node) && NodeBeliefs.super.hasNumbers(node); // its value says all
		}

		@Override
		public boolean isObserved(Node node, int state) {
			return node.getStateAt(state).equals(answer.observedState(node));
		}

		@Override
		public boolean isObservable(Node node) {
			return !answer.isKnown(node) && !answer.isNumber(node); // a number can't be observed in the answer's network
		}

		@Override
		public boolean isNumber(Node node) {
			return answer.isNumber(node);
		}

		@Override
		public NumberAnswer getNumber(Node node) {
			return answer.numberOf(node);
		}

		@Override
		public boolean isApproximate(Node node) {
			return answer.isApproximate(node);
		}

		@Override
		public boolean isWarning(Node node, int state) {
			return Answer.isAbsurd(node, state);
		}

		@Override
		public double getBeliefBefore(Node node, int state) {
			return answer.getAdded().isEmpty() ? Double.NaN : answer.beliefBefore(node, state);
		}

		@Override
		public String getHint(Node node) {
			return answer.isKnown(node) ? answer.nameOf(node) + ". " + words.get("beliefsKnown") : answer.nameOf(node);
		}
	}

	private Answer.Scope scope() {
		return Answer.Scope.values()[Math.max(0, show.getSelectedIndex())];
	}

	private static Answer.Scope rememberedScope() {
		try {
			return Answer.Scope.valueOf(remembered.get(SHOW, Answer.Scope.PARENTS.name()));
		} catch (IllegalArgumentException e) { // written by another version
			return Answer.Scope.PARENTS;
		}
	}

	private Node selectedOrAsked() {
		return canvas.getSelectedNode() == null ? answer.getAsked() : canvas.getSelectedNode();
	}

	private void showNetwork() {
		Set<Node> shown = answer.shown(scope());
		shown.addAll(broughtIn);
		List<Node> inOrder = new ArrayList<Node>(answer.getNodes());
		inOrder.retainAll(shown);
		canvas.setNodes(inOrder, answer::parentsOf);
		count.setText(words.get("beliefsCount", inOrder.size(), answer.getNodes().size()));
		count.getAccessibleContext().setAccessibleName(count.getText());
	}

	/** Once the view has its size, a network that is too large for it gets smaller, and the asked node is in the middle. */
	private void openWell() {
		SwingUtilities.invokeLater(() -> {
			Rectangle content = canvas.getContentBounds();
			Dimension room = canvasScroll.getViewport().getExtentSize();
			if (answer == null || content == null || room.width == 0) {
				return;
			}
			canvas.resetZoom();
			if (content.width > room.width || content.height > room.height) {
				canvas.zoomToFit();
				if (canvas.getZoom() < SMALLEST_AT_FIRST) {
					canvas.setZoom(SMALLEST_AT_FIRST);
					canvas.showNode(canvas.getSelectedNode());
				}
			}
		});
	}

	private void showNodeTexts() {
		nodes.setObserved(this::isObserved);
		nodes.setTexts(answer::nameOf, this::mostLikely);
	}

	private boolean isObserved(Node node) {
		return !answer.isNumber(node) && node.getStateAt(answer.mostLikely(node)).equals(answer.observedState(node));
	}

	/** @return the most likely state and its number; an observed one needs no number, which leaves more room for the name */
	private String mostLikely(Node node) {
		if (answer.isNumber(node)) {
			return NumberTexts.beside(answer.numberOf(node), null, null);
		}
		int state = answer.mostLikely(node);
		return isObserved(node) ? node.getStateAt(state)
				: node.getStateAt(state) + " " + (answer.isApproximate(node) ? NumberTexts.CLOSE + " " : "") + percent.format(answer.beliefIn(node, state));
	}

	private void showEvidence() {
		List<Node> added = answer.getAdded(), known = answer.getKnown();
		List<NodeValueList.Group> groups = new ArrayList<NodeValueList.Group>();
		if (!added.isEmpty()) {
			groups.add(new NodeValueList.Group(words.get("addedHere"), added.size(), observationRows(added, true),
					words.get("clearAdded"), () -> {
						answer.clearAdded();
						beliefsChanged(null);
						leaveEmptyEvidence();
					}));
		}
		if (!known.isEmpty()) {
			groups.add(new NodeValueList.Group(words.get("fromKnowledgeBase"), FIRST_ROWS, observationRows(known, false)));
		}
		evidence.setGroups(groups);
		evidenceCount.setText(String.valueOf(added.size() + known.size()));
		evidenceNone.setVisible(groups.isEmpty());
		left.revalidate();
	}

	private List<NodeValueList.Row> observationRows(List<Node> observed, boolean added) {
		List<NodeValueList.Row> rows = new ArrayList<NodeValueList.Row>();
		for (Node node : observed) {
			String state = answer.observedState(node);
			rows.add(new NodeValueList.Row(node, answer.nameOf(node), state == null ? words.get("uncertain") : state,
					added ? null : words.get("beliefsKnown"),
					state == null ? NodeValueList.Mark.NONE : NodeValueList.Mark.CHECK, added)); // the check means certain
		}
		return rows;
	}

	/** A node was chosen in a list: it comes to the middle, also when <i>Show</i> hides it. */
	void choose(Node node) {
		if (node == null) {
			return;
		}
		if (!canvas.shows(node)) {
			broughtIn.add(node);
			showNetwork();
		}
		select(node);
		canvas.showNode(node);
	}

	private void select(Node node) {
		if (node != canvas.getSelectedNode() || node != nodes.getSelectedNode()) { // the canvas or the list has it already
			refusedLine.setVisible(false); // the user went on to something else
		}
		canvas.setSelectedNode(node);
		nodes.setSelectedNode(node);
		showDetails();
		if (!columns.isPanelFolded()) {
			columns.setPanelOpen(true);
		}
	}

	private void showDetails() {
		Node node = canvas.getSelectedNode();
		if (node == null) {
			return;
		}
		boolean asked = node == answer.getAsked();
		panel.setTitle(null, words.get(asked ? "beliefsAnswer" : "beliefsOther"));
		name.setText(answer.nameOf(node));
		boolean number = answer.isNumber(node);
		boolean observed = answer.isObservedNumber(node);
		bars.setNode(number || observed ? null : node);
		bars.setVisible(!number && !observed);
		value.setText(observed ? answer.observedState(node) : "");
		value.setFont(value.getFont().deriveFont(Font.BOLD));
		value.setVisible(observed);
		if (numberPanel != null) {
			numberPanel.setVisible(number && numberPanel.showNumber(node));
		}
		name.setVisible(numberPanel == null || !numberPanel.isVisible()); // Core's panel has the name, with the curve's sign
		// a number can't be observed in the answer\u0027s network, whose steps were chosen without that value
		measured.setVisible(number && !observed && !answer.isKnown(node) && answer.residentOf(node) != null);
		String why = answer.whyClose(node);
		close.setText(why == null ? "" : words.get("beliefsCloseTitle") + "\n" + why);
		close.setVisible(why != null);
		accurate = answer.accuracyNode(node);
		accuracy.setVisible(accurate != null);
		showMoreSteps(node);
		String numbers = "";
		for (NewProbabilities each : answer.getMissed()) {
			numbers = each.getNode() == node ? missedNumbers.about(each, answer.nameOf(node)) : numbers;
		}
		missedHere.setText(numbers);
		missedHere.setVisible(!numbers.isEmpty());
		changed.setText(whatChanged(node));
		changed.setVisible(!changed.getText().isEmpty());
		fromKnowledgeBase.setVisible(answer.isKnown(node));
		openMFrag.setVisible(answer.residentOf(node) != null);
		List<NodeValueList.Row> rows = new ArrayList<NodeValueList.Row>();
		for (Node parent : answer.parentsOf(node)) {
			rows.add(new NodeValueList.Row(parent, answer.nameOf(parent), mostLikely(parent), null,
					isObserved(parent) ? NodeValueList.Mark.TICK : NodeValueList.Mark.NONE, false));
		}
		depends.setGroups(Collections.singletonList(new NodeValueList.Group(null, FIRST_ROWS, rows)));
		depends.setVisible(!rows.isEmpty());
		dependsNone.setVisible(rows.isEmpty());
		details.revalidate();
	}

	/** @return what the user's own observations did to the state that changed most; empty while there are none */
	private String whatChanged(Node node) {
		if (answer.getAdded().isEmpty() || answer.isNumber(node) || answer.isObservedNumber(node)) { // the panel of a number says what it was before
			return "";
		}
		int most = -1;
		float far = 0;
		for (int state : answer.statesOf(node)) {
			float moved = Math.abs(answer.beliefIn(node, state) - answer.beliefBefore(node, state));
			if (moved > far) {
				far = moved;
				most = state;
			}
		}
		return most < 0 ? words.get("changedNothing") : whatChanged(node.getStateAt(most), answer.beliefBefore(node, most), answer.beliefIn(node, most));
	}

	/** @param state the state that changed most; @param before its probability without the user's observations; @param now with them */
	String whatChanged(String state, float before, float now) {
		if (Math.abs(now - before) <= ROUNDING) {
			return words.get("changedNothing");
		}
		String from = percent.format(before), to = percent.format(now);
		if (from.equals(to)) {
			return words.get("changedLittle");
		}
		return words.get(now > before ? "changedRaised" : "changedLowered", state, from, to) + " " + words.get("changedMark");
	}

	/** @return the node and its numbers, as <b>Copy</b> puts them on the clipboard: a tab is a new cell in a spreadsheet */
	String textOf(Node node) {
		StringBuilder text = new StringBuilder(answer.nameOf(node)).append('\n');
		if (answer.isNumber(node)) {
			return text.append(numberText(node)).append('\n').toString();
		}
		for (int state : answer.statesOf(node)) {
			text.append(node.getStateAt(state));
			if (!answer.isObservedNumber(node)) {
				text.append('\t').append(percent.format(answer.beliefIn(node, state)));
			}
			text.append('\n');
		}
		return text.toString();
	}

	/** @return what the panel says about a number, with the reason when it is close */
	private String numberText(Node node) {
		StringBuilder text = new StringBuilder();
		for (String part : new String[] {"knownSentence", "knownCloseWhy"}) {
			JTextComponent found = (JTextComponent) find(numberPanel, part);
			if (found != null && found.isVisible() && !found.getText().isEmpty()) {
				text.append(text.length() == 0 ? "" : " ").append(found.getText());
			}
		}
		return text.toString();
	}

	private static Component find(Container in, String name) {
		for (Component part : in.getComponents()) {
			Component found = name.equals(part.getName()) ? part : part instanceof Container ? find((Container) part, name) : null;
			if (found != null) {
				return found;
			}
		}
		return null;
	}

	/** @return the warnings, one paragraph each, with the node that each is about */
	private String warningsOf(Answer answer) {
		StringBuilder text = new StringBuilder();
		for (SSBNWarning warning : answer.getWarnings()) {
			String node = warning.getNodeCause() == null ? null : warning.getNodeCause().getName();
			text.append(node == null ? "" : node + ": ").append(warning.getExplanation()).append('\n');
			if (warning.getDetalhedExplanation() != null) {
				text.append(warning.getDetalhedExplanation()).append('\n');
			}
			text.append('\n');
		}
		return text.toString().trim();
	}

	// ---- the "what if" ----

	/** A click on a state. */
	void observe(Node node, int state) {
		FindingsCheck.Outcome outcome = answer.observe(node, state);
		String observation = answer.nameOf(node) + " = " + node.getStateAt(state);
		beliefsChanged(outcome == FindingsCheck.Outcome.ANSWERED ? null
				: words.get(outcome == FindingsCheck.Outcome.IMPOSSIBLE ? "beliefsImpossible" : "beliefsImprobable", observation));
	}

	/**
	 * Adds what the user had added to an earlier answer of the same question.
	 *
	 * @param states the state of each node, by the node's name
	 * @return the names that this answer can't take: the node isn't in it, the knowledge base says otherwise, or it can't be true with the rest
	 */
	List<String> addAgain(Map<String, String> states) {
		List<String> left = new ArrayList<String>();
		for (Map.Entry<String, String> one : states.entrySet()) {
			Node node = null;
			for (Node candidate : answer.getNodes()) {
				if (answer.nameOf(candidate).equals(one.getKey())) {
					node = candidate;
				}
			}
			int state = -1;
			for (int i = 0; node != null && i < node.getStatesSize(); i++) {
				if (node.getStateAt(i).equals(one.getValue())) {
					state = i;
				}
			}
			try {
				if (state < 0 || (answer.isKnown(node) ? !one.getValue().equals(answer.observedState(node))
						: answer.observe(node, state) != FindingsCheck.Outcome.ANSWERED)) {
					left.add(one.getKey());
				}
			} catch (RuntimeException e) { // the answer is as before this one; the others are still tried
				Debug.println(getClass(), "Could not add " + one.getKey() + " again", e);
				left.add(one.getKey());
			}
		}
		beliefsChanged(null);
		return left;
	}

	/** Says which nodes aren't on the probabilities that the user gave them, or nothing if all are. */
	private void showMissed() {
		List<NewProbabilities> found = answer.getMissed();
		missed.setVisible(!found.isEmpty());
		String name = found.isEmpty() ? null : answer.nameOf((Node) found.get(0).getNode());
		String text = name == null ? "" : missedNumbers.line(found, name);
		if (!text.equals(missedText.getText()) || name == null) {
			missedText.getAccessibleContext().setAccessibleName(null); // a change of the name is how a screen reader learns of it
		}
		missedText.setText(text);
		missedText.setToolTipText(name == null || MissedNumbers.shorter(name).equals(name) ? null : name);
		missedText.getAccessibleContext().setAccessibleName(text.isEmpty() ? null : text);
		if (found.isEmpty()) {
			closeMissedList();
		} else if (isMissedListOpen()) { // it follows what the user tries
			fillMissedList();
		}
	}

	/** Opens the list of the nodes that aren't on the user's numbers, or brings the open one to the front. */
	private void showMissedList() {
		if (isMissedListOpen()) {
			missedList.toFront();
		} else {
			missedList = files.show(words.get("missedTitle"), missedNumbers.list(answer.getMissed(), answer, this::choose));
		}
	}

	private boolean isMissedListOpen() {
		return missedList != null && missedList.isDisplayable();
	}

	/** Shows the numbers of now in the open list, and leaves it scrolled where it was. */
	private void fillMissedList() {
		int place = MissedNumbers.scrollBarOf(missedList.getContentPane().getComponent(0)).getValue();
		JComponent list = missedNumbers.list(answer.getMissed(), answer, this::choose);
		missedList.getContentPane().removeAll();
		missedList.getContentPane().add(list);
		missedList.getContentPane().validate();
		missedList.getContentPane().repaint();
		MissedNumbers.scrollBarOf(list).setValue(place);
	}

	private void closeMissedList() {
		if (missedList != null) {
			missedList.dispose();
			missedList = null;
		}
	}

	/** @param problem why an observation wasn't added; null if nothing went wrong */
	private void beliefsChanged(String problem) {
		refused.setText(problem);
		refused.getAccessibleContext().setAccessibleName(null); // a change of the name is how a screen reader learns of it, also for the same text again
		refused.getAccessibleContext().setAccessibleName(problem);
		refusedLine.setVisible(problem != null);
		if (problem == null) {
			sayEvidence();
		}
		canvas.beliefsChanged();
		showMissed();
		showNodeTexts();
		showEvidence();
		showDetails();
	}

	// ---- for the editor ----

	void savePicture() {
		files.savePicture(canvas, question());
	}

	void print() {
		files.print(canvas, question());
	}

	void showLog() {
		files.showText(words.get("showLog"), log(), question());
	}

	private static int mostStepsNext(ResidentNode node) {
		return Math.min(NumberEdits.MOST_STEPS, 2 * node.getNumber().getWantedBins());
	}

	/** Fills <i>Use 128 steps and ask</i> again, because the steps of the number may have been changed since. */
	void shown() {
		if (answer != null && inPanel != null) {
			showMoreSteps(inPanel);
		}
	}

	private void showMoreSteps(Node node) {
		inPanel = node;
		wide = answer.isInOneStep(node) ? answer.residentOf(node) : null;
		// a number given in shares has their steps, and its page has Steps off
		boolean more = wide != null && wide.getNumber() != null && wide.getNumber().getWantedBins() < NumberEdits.MOST_STEPS
				&& !NumberEdits.hasShares(wide);
		if (more) {
			nextSteps = mostStepsNext(wide);
			moreStepsText.setText(words.get("beliefsStepsUndo", wide.getName(), nextSteps, wide.getNumber().getWantedBins()));
			useSteps.setText(words.get("beliefsUseSteps", nextSteps));
		}
		moreSteps.setVisible(more);
	}

	/** The log has the probability of the evidence after the question and after each observation that is added or taken back. */
	private void sayEvidence() {
		String line = answer.evidenceLine(words, numberLocale);
		if (line != null) {
			evidenceLines.add(line);
		}
	}

	/** @return the log of the question; empty if its algorithm wrote none */
	String log() {
		String log = answer == null || answer.getSSBN().getLogManager() == null ? null : answer.getSSBN().getLogManager().getLog();
		StringBuilder all = new StringBuilder(log == null ? "" : log);
		for (String line : evidenceLines) {
			all.append(all.length() == 0 ? "" : "\n").append(line);
		}
		return all.toString();
	}

	/** Opens the details, also in a narrow window, with the focus on the states. */
	void openPanel(boolean open) {
		columns.setPanelOpen(open);
		if (open) {
			focus(bars.isFocusable() ? bars : copy);
		}
	}

	void openList(boolean open) {
		columns.setListOpen(open);
		if (open) {
			nodes.focusFilter();
		}
	}

	EditorColumns columns() {
		return columns;
	}

	BeliefCanvas getCanvas() {
		return canvas;
	}

	NodeListPanel getNodeList() {
		return nodes;
	}

	SidePanel getPanel() {
		return panel;
	}

	AnswerFiles getFiles() {
		return files;
	}

	/** @return the parts that F6 goes through */
	JComponent[] parts() {
		return new JComponent[] {left, tools, canvasScroll, panel};
	}

	@Override
	public void updateUI() {
		super.updateUI();
		if (elsewhereShow != null) { // null while JPanel's constructor calls this
			applyTheme();
		}
	}

	private void applyTheme() {
		CanvasPalette palette = CanvasPalette.current();
		int beside = UIScale.scale(12);
		left.setBackground(palette.nodeFill());
		evidencePart.setBorder(BorderFactory.createEmptyBorder(UIScale.scale(15), beside, UIScale.scale(4), beside));
		tools.setBackground(palette.nodeFill());
		tools.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createMatteBorder(0, 0, UIScale.scale(1), 0, palette.divider()),
				BorderFactory.createEmptyBorder(UIScale.scale(8), beside, UIScale.scale(8), beside)));
		for (JComponent line : new JComponent[] {warnings, missed, refusedLine}) {
			line.setBackground(palette.canvas());
			line.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createMatteBorder(0, 0, UIScale.scale(1), 0, palette.divider()),
					BorderFactory.createEmptyBorder(UIScale.scale(6), beside, UIScale.scale(6), beside)));
		}
		warningsText.setBorder(BorderFactory.createEmptyBorder(UIScale.scale(5), 0, 0, beside)); // in the middle of the button's height
		missedText.setBorder(warningsText.getBorder());
		canvasScroll.getViewport().setBackground(palette.canvas());
		elsewhere.setBackground(palette.canvas());
		Look.theme(evidenceTitle, Font.BOLD, 0, false);
		Look.theme(evidenceCount, Font.PLAIN, 0, true);
		Look.theme(evidenceNone, Font.PLAIN, 0, true);
		Look.theme(showLabel, Font.PLAIN, 0, false);
		Look.theme(count, Font.PLAIN, 0, true);
		Look.theme(warningsText, Font.PLAIN, 0, false);
		Look.theme(missedText, Font.PLAIN, 0, false);
		Look.theme(missedHere, Font.PLAIN, 0, false);
		Look.theme(close, Font.PLAIN, 0, true);
		Look.theme(refused, Font.PLAIN, 0, false);
		refused.setForeground(palette.warning());
		Look.theme(name, Font.BOLD, 1, false);
		Look.theme(changed, Font.PLAIN, 0, false);
		Look.theme(fromKnowledgeBase, Font.PLAIN, -1, true);
		Look.theme(dependsTitle, Font.BOLD, 0, false);
		Look.theme(knowTitle, Font.BOLD, 0, false);
		Look.theme(dependsNone, Font.PLAIN, 0, true);
		Look.theme(elsewhereText, Font.PLAIN, 0, false);
	}

	/** As wide as what holds it, so that long names are cut and only its height scrolls. */
	private static class Column extends JPanel implements Scrollable {

		private static final long serialVersionUID = 1L;

		/** Text that wraps knows its height only once it has its width. A text that shows for the first time would be cut without this. */
		private void giveTextsTheirWidth() {
			for (Component part : getComponents()) {
				int wide = getWidth() - getInsets().left - getInsets().right;
				if (part instanceof JTextArea && wide > 0 && part.getWidth() != wide) {
					part.setSize(wide, Short.MAX_VALUE);
				}
			}
			((BoxLayout) getLayout()).invalidateLayout(this);
		}

		@Override
		public Dimension getPreferredSize() {
			giveTextsTheirWidth();
			return super.getPreferredSize();
		}

		@Override
		public void doLayout() {
			giveTextsTheirWidth();
			super.doLayout();
		}

		@Override
		public Dimension getPreferredScrollableViewportSize() {
			return getPreferredSize();
		}

		@Override
		public int getScrollableUnitIncrement(Rectangle visible, int orientation, int direction) {
			return UIScale.scale(25);
		}

		@Override
		public int getScrollableBlockIncrement(Rectangle visible, int orientation, int direction) {
			return visible.height;
		}

		@Override
		public boolean getScrollableTracksViewportWidth() {
			return true;
		}

		@Override
		public boolean getScrollableTracksViewportHeight() {
			return false;
		}
	}

	/** The evidence above the nodes. It gets what it needs, but no more than half of the height. */
	private class Left extends JPanel {

		private static final long serialVersionUID = 1L;

		Left() {
			super(null);
		}

		@Override
		public Dimension getPreferredSize() {
			return new Dimension(UIScale.scale(252), UIScale.scale(400));
		}

		@Override
		public void doLayout() {
			int high = Math.min(evidencePart.getPreferredSize().height, getHeight() / 2);
			evidenceScroll.setBounds(0, 0, getWidth(), high);
			nodes.setBounds(0, high, getWidth(), getHeight() - high);
		}
	}

	/** The canvas with the zoom's buttons on its corner. */
	private class WithZoom extends JLayeredPane {

		private static final long serialVersionUID = 1L;

		WithZoom() {
			add(canvasScroll, DEFAULT_LAYER);
			add(refusedLine, MODAL_LAYER);
			add(zoom, PALETTE_LAYER);
		}

		@Override
		public Dimension getPreferredSize() {
			return canvasScroll.getPreferredSize();
		}

		@Override
		public void doLayout() {
			canvasScroll.setBounds(0, 0, getWidth(), getHeight());
			Dimension size = zoom.getPreferredSize();
			refused.setSize(Math.max(1, getWidth() - UIScale.scale(48)), Short.MAX_VALUE); // text that wraps knows its height only for a width
			refusedLine.setBounds(0, 0, getWidth(), refusedLine.getPreferredSize().height);
			int beside = UIScale.scale(26); // clear of the scroll bars
			zoom.setBounds(getWidth() - size.width - beside, getHeight() - size.height - beside, size.width, size.height);
		}
	}
}
