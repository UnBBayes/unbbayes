package unbbayes.gui;

import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.beans.PropertyVetoException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.ResourceBundle;
import java.util.Set;
import java.util.function.UnaryOperator;
import java.util.stream.Collectors;

import javax.swing.BorderFactory;
import javax.swing.JComponent;
import javax.swing.JDesktopPane;
import javax.swing.JInternalFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import javax.swing.event.InternalFrameAdapter;
import javax.swing.event.InternalFrameEvent;
import javax.swing.undo.AbstractUndoableEdit;
import javax.swing.undo.UndoableEdit;

import unbbayes.actions.CaseLines;
import unbbayes.actions.CaseLines.Field;
import unbbayes.actions.CaseLines.Parent;
import unbbayes.actions.LineCurves;
import unbbayes.actions.NumberOrStates;
import unbbayes.actions.NumericNodes;
import unbbayes.actions.TableLines;
import unbbayes.prs.Graph;
import unbbayes.prs.Network;
import unbbayes.prs.Node;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.extension.IPluginNode;
import unbbayes.prs.bn.numeric.NumericEdit;
import unbbayes.prs.bn.numeric.NumericModelException;
import unbbayes.prs.bn.numeric.NumericPart;
import unbbayes.prs.hybridbn.ContinuousNode;
import unbbayes.prs.id.DecisionNode;
import unbbayes.prs.id.UtilityNode;
import unbbayes.util.Debug;

/**
 * Lets the user make a node a number, or a number a node with states, and change its distribution, in one network window (issue
 * #2804, docs/design/numeric-nodes.md). It decides what is asked, refused and recorded; {@link DistributionPanel} only shows.
 */
class NumberEditing {

	/** More states than this are counted in the question, not named. */
	private static final int NAMED_STATES = 5;

	/** The question names this many children, so that it fits on the screen. */
	private static final int NAMED_CHILDREN = 5;

	private static final ResourceBundle resource = unbbayes.util.ResourceController.newInstance()
			.getBundle(unbbayes.gui.resources.GuiResources.class.getName());

	/** Asks before typed numbers go away. */
	interface Question {
		/** @return whether to go on; the buttons are first the one that keeps everything, then the one that goes on */
		boolean goesOn(String title, String message, String keep, String change);
	}

	/** Text that couldn't be applied; it stays with its node while the network keeps the last good numbers. */
	private static final class Draft {
		final CaseLines lines;
		final boolean following;
		final String refusal;
		/** what the network had */
		final CaseLines instead;
		/** whether the lines were right until something above went away; then Undo brings the marks back too */
		final boolean marked;

		Draft(CaseLines lines, boolean following, String refusal, CaseLines instead, boolean marked) {
			this.marked = marked;
			this.lines = lines;
			this.following = following;
			this.refusal = refusal;
			this.instead = instead;
		}
	}

	private final NetworkWindow window;
	private final ViewSwitch values = new ViewSwitch(resource.getString("valuesName"), resource.getString("valuesStates"),
			resource.getString("valuesNumber"));
	private final Map<Node, Draft> drafts = new IdentityHashMap<Node, Draft>();
	/** nodes that became a number here, so that their first numbers are the program's */
	private final Set<Node> madeHere = Collections.newSetFromMap(new IdentityHashMap<Node, Boolean>());
	/** nodes for which the user typed the very numbers that a scale starts with */
	private final Set<Node> confirmed = Collections.newSetFromMap(new IdentityHashMap<Node, Boolean>());
	/** nodes whose distribution the user looks at as a text */
	private final Set<Node> asText = Collections.newSetFromMap(new IdentityHashMap<Node, Boolean>());
	/** nodes with states whose table the user fills in, although lines could show it */
	private final Set<Node> ownTable = Collections.newSetFromMap(new IdentityHashMap<Node, Boolean>());
	/** how many steps the node of {@link #panel} has, or null */
	private AccuracyPanel accuracy;
	/** the number whose <i>Accuracy</i> is open and not its distribution, or null */
	private Node accuracyOf;
	/** the open tables with all cases */
	private final Map<Node, CasesWindow> tables = new IdentityHashMap<Node, CasesWindow>();
	private Question question = this::ask;
	private Node node;
	private DistributionPanel panel;
	/** the switch in the panel, or null */
	private ViewSwitch lineWays;
	private boolean following;
	private boolean showing;

	NumberEditing(NetworkWindow window) {
		this.window = window;
		values.setName("values");
		window.addInternalFrameListener(new InternalFrameAdapter() {
			@Override
			public void internalFrameClosed(InternalFrameEvent e) {
				closeTables();
			}
		});
		values.addChangeListener(e -> {
			if (!showing) {
				chosen();
			}
		});
	}

	/**
	 * Shows <i>Values</i> only while the node it belongs to is the one that is shown: a frame drawn around another node
	 * selects that one without telling this class, and the choice would change the node before (#4851).
	 */
	void showValuesFor(Node shown) {
		values.setVisible(shown != null && shown == node && isFor(node));
	}

	/** @return the choice <i>States</i> or <i>A number</i>, for the bar with the node's name */
	ViewSwitch getValues() {
		return values;
	}

	/** Replaces the question, for tests. */
	void setQuestion(Question other) {
		this.question = other;
	}

	/**
	 * @return whether this window can change what this node's values are: a chance node of an ordinary network. A plug-in's node has a
	 * panel of its own, which knows nothing of a distribution, so it keeps its states.
	 */
	private boolean isFor(Node candidate) {
		return candidate instanceof ProbabilisticNode && !(candidate instanceof IPluginNode) && candidate.getType() == Node.PROBABILISTIC_NODE_TYPE && canChangeNumbers();
	}

	/** @return whether this is the window of an ordinary network: the canvases of MEBN fragments and OOBN classes have their own rules */
	private boolean canChangeNumbers() {
		GraphPane canvas = window.getGraphPane();
		return canvas != null && canvas.getClass() == GraphPane.class && network() != null;
	}

	private Network network() {
		Graph graph = window.getController() == null ? null : window.getController().getGraph();
		return graph instanceof Network ? (Network) graph : null;
	}

	/** @return whether lines of the node's formula are waiting to be finished */
	boolean hasUnfinishedLines(Node node) {
		return drafts.containsKey(node);
	}

	/** @return whether the panel shows the distribution of this node; if not, its table is shown */
	boolean isEditable(Node candidate) {
		if (!isFor(candidate)) {
			return false;
		}
		return NumericNodes.isCalculated(candidate) || hasNumberAbove(candidate) && !ownTable.contains(candidate)
				&& TableLines.numbersIn(candidate).isEmpty() && linesOf(candidate) != null;
	}

	/** @return whether this node is a number that this window can change */
	boolean isEditableNumber(Node candidate) {
		return isFor(candidate) && NumericNodes.isNumber(candidate);
	}

	private static boolean hasNumberAbove(Node node) {
		return node.getParents().stream().anyMatch(NumericNodes::isNumber);
	}

	/** @return the lines that say what the node has; null for a typed table that lines can't show */
	private static CaseLines linesOf(Node node) {
		ProbabilisticNode shown = (ProbabilisticNode) node;
		return shown.getNumericPart() == null ? TableLines.of(shown, parentsOf(node), Locale.getDefault()).getLines()
				: linesOf(shown.getNumericPart(), statesOf(node), parentsOf(node));
	}

	private static CaseLines linesOf(NumericPart part, List<String> states, List<Parent> parents) {
		return part.isNumeric() ? CaseLines.from(part, parents, Locale.getDefault())
				: CaseLines.from(part.getDistribution(), states, parents, Locale.getDefault());
	}

	private static List<String> statesOf(Node node) {
		List<String> states = new ArrayList<String>();
		for (int i = 0; i < node.getStatesSize(); i++) {
			states.add(node.getStateAt(i));
		}
		return states;
	}

	/** @return the nodes that the lines can name */
	private static List<Parent> parentsOf(Node node) {
		return parentsOf(node, null);
	}

	private static List<Parent> parentsOf(Node node, Node without) {
		List<Parent> parents = new ArrayList<Parent>();
		for (Node parent : node.getParents()) {
			if (parent == without) {
				continue;
			}
			if (NumericNodes.isNumber(parent)) {
				parents.add(Parent.number(parent.getName(), parent.getDescription(), ((ProbabilisticNode) parent).getNumericPart().getType()));
			} else if (parent.getStatesSize() > 0) {
				parents.add(Parent.withStates(parent.getName(), parent.getDescription(), statesOf(parent)));
			}
		}
		return parents;
	}

	/** Applies what was typed for the node that is shown. */
	void applyTypedText() {
		if (panel != null) {
			panel.commit();
		}
		if (accuracy != null) {
			accuracy.commit();
		}
		new ArrayList<CasesWindow>(tables.values()).forEach(CasesWindow::commit);
	}

	/** Another node, or none, is shown from now on. */
	void setNode(Node next) {
		if (panel != null) {
			DistributionPanel old = panel;
			panel = null;
			old.close();
		}
		if (accuracy != null) {
			AccuracyPanel old = accuracy;
			accuracy = null;
			old.commit();
		}
		if (next != null && next != accuracyOf) {
			accuracyOf = null; // another node opens with its distribution; an undo shows no node for a moment
		}
		node = next;
		values.setVisible(isFor(next));
		showChoice();
	}

	private void showChoice() {
		showing = true;
		try {
			values.setSelectedIndex(node != null && NumericNodes.isNumber(node) ? 1 : 0);
		} finally {
			showing = false;
		}
	}

	/** @return the fields for the node of {@link #setNode}, which must be {@link #isEditable} */
	JComponent buildPanel() {
		final Node shown = node;
		panel = new DistributionPanel(shown::getName, window.getWidth(), new DistributionPanel.Listener() {
			@Override
			public void changed(CaseLines lines, Field field) {
				NumberEditing.this.changed(shown, lines, field);
			}

			@Override
			public void shownAs(CaseLines lines) {
				NumberEditing.this.shownAs(shown, lines);
			}

			@Override
			public void showCases() {
				NumberEditing.this.showCases(shown);
			}

			@Override
			public void stateRenamed(int state, String name) {
				NumberEditing.this.stateRenamed(shown, state, name);
			}

			@Override
			public void arranged() {
				SwingUtilities.invokeLater(window.getNetWindowEdition()::makeRoomIfTaller); // when the new fields have their texts
			}
		});
		lineWays = NumericNodes.isNumber(shown) ? null : ways(shown, false);
		if (lineWays != null) {
			panel.setWays(besides(lineWays));
		}
		showLines(shown);
		return panel;
	}

	/** @return the tab <i>Accuracy</i> for the node of {@link #setNode}, which must be {@link #isEditableNumber} */
	JComponent buildAccuracy() {
		final ProbabilisticNode shown = (ProbabilisticNode) node;
		accuracy = new AccuracyPanel(shown, steps -> changeSteps(shown, steps), this::canHaveLimits);
		return accuracy;
	}

	/** @return whether <i>By limits</i> can be chosen for this node with a table of its own */
	private boolean canHaveLimits(Node node) {
		return isFor(node) && TableLines.of((ProbabilisticNode) node, parentsOf(node), Locale.getDefault()).getObstacle() == null;
	}

	/** The panels are built again for each tab, so this remembers which one the user looks at. */
	void setAccuracyOpen(Node shown, boolean open) {
		accuracyOf = open ? shown : null;
	}

	boolean isAccuracyOpen(Node shown) {
		return shown != null && shown == accuracyOf && isEditableNumber(shown);
	}

	/** @return null, or why the steps are as they were */
	private String changeSteps(ProbabilisticNode number, int steps) {
		Network network = network();
		if (network == null || !isEditableNumber(number) || network.getNodes().stream().noneMatch(each -> each == number)) {
			return null; // it went away with what was typed
		}
		NumericPart part = number.getNumericPart();
		return part.getWantedBins() == steps ? null : window.getGraphPane().recordNumberChange(refresh -> NumericEdit.change(network,
				Collections.singletonMap(number, NumericPart.numeric(part.getType(), part.getDistribution(), part.getUserEdges(), steps)),
				resource.getString("accuracyEdit"), refresh));
	}

	/** Shows what the node has now in the panel, or what is typed and couldn't be applied. Fields that stay keep the focus. */
	private void showLines(Node shown) {
		CaseLines lines = linesOf(shown);
		Draft draft = unfinished(shown);
		if (draft != null) {
			following = draft.following;
			show(draft.lines.withParents(parentsOf(shown)), draft.refusal);
		} else {
			drafts.remove(shown); // an undo changed the numbers since then
			following = madeHere.contains(shown) && !confirmed.contains(shown) && lines.hasStartingNumbers();
			show(asText.contains(shown) ? lines.asText() : lines, null);
		}
		showCurves(shown, lines);
	}

	/** Shows these lines, and in the switch whether they are lines at all: a text can be more than they can show. */
	private void show(CaseLines lines, String refusal) {
		panel.show(lines, following, refusal);
		if (lineWays == null) {
			return;
		}
		boolean limits = !lines.isText() || lines.asLines() != null;
		lineWays.setEnabledAt(0, limits, limits ? null : lines.getObstacle() == null ? resource.getString("distributionAsNeedsRight")
				: GraphPane.text("limitsCannotShow", resource.getString("obstacle." + lines.getObstacle())));
		if (!limits) {
			lineWays.selectNone();
		} else if (lineWays.getSelectedIndex() < 0) {
			lineWays.setSelectedIndex(0);
		}
	}

	/** The curves are of the network's lines. If its last one only stands in for the user's own, there are none. */
	private void showCurves(Node shown, CaseLines used) {
		if (used.getOwnStates() != null) {
			Node above = used.getLimited() == null ? null : shown.getParents().stream()
					.filter(each -> each.getName().equals(used.getLimited().getName())).findFirst().orElse(null);
			panel.showCurves(above == null ? null : LineCurves.of(linesOf(above), above), used);
			return;
		}
		Draft draft = drafts.get(shown);
		boolean standIn = draft != null && draft.marked && !used.endsLike(draft.lines);
		panel.showCurves(standIn ? null : LineCurves.of(used, shown), used);
	}

	/** The node that is shown has another name; what is typed stays in the fields. */
	void nameChanged() {
		if (panel != null) {
			panel.showSentences();
		}
	}

	/** The user looks at the same distribution in the other way; the network doesn't change. */
	private void shownAs(Node shown, CaseLines lines) {
		if (lines.isText()) {
			asText.add(shown);
		} else {
			asText.remove(shown);
		}
		Draft draft = drafts.get(shown);
		if (draft != null) {
			drafts.put(shown, new Draft(lines, draft.following, draft.refusal, draft.instead, draft.marked));
		}
		if (panel != null && node == shown) {
			show(lines, draft == null ? null : draft.refusal);
		}
	}

	/** The user typed or chose something in the panel of this node. */
	private void changed(Node changed, CaseLines typed, Field field) {
		Network network = network();
		if (network == null || !(changed instanceof ProbabilisticNode) || !isEditable(changed)
				|| network.getNodes().stream().noneMatch(each -> each == changed)) {
			return; // it went away with its text
		}
		CaseLines lines = typed;
		if (field == Field.LOWEST || field == Field.HIGHEST) {
			if (following && lines.following() != null) {
				lines = lines.following();
			}
			following &= !lines.getText(field).isEmpty();
		} else if (field != Field.UNIT) {
			following = false;
			if (lines.hasStartingNumbers()) {
				confirmed.add(changed); // typed, although they are the same
			}
		}
		CaseLines before = linesOf(changed);
		Draft old = drafts.get(changed);
		boolean marked = old != null && old.marked;
		String refusal = null;
		if (lines.getMistakes().isEmpty()) {
			refusal = apply(network, (ProbabilisticNode) changed, lines, marked ? old : null);
		}
		if (refusal == null && lines.getMistakes().isEmpty()) {
			drafts.remove(changed);
		} else {
			drafts.put(changed, new Draft(lines, following, refusal, before, marked));
		}
		if (marked) {
			tellMarked();
		}
		if (panel != null && node == changed) {
			show(lines, refusal);
			CaseLines used = linesOf(changed); // of wrong text there is no picture
			showCurves(changed, used);
		}
		showInTable(changed);
	}

	// ---- all cases in a table

	/** Opens the table with all cases of this number, or brings it to the front. */
	private void showCases(Node number) {
		CasesWindow table = tables.get(number);
		JDesktopPane desktop = window.getDesktopPane();
		if (table == null) {
			table = new CasesWindow(number::getName, new CasesWindow.Listener() {
				@Override
				public void changed(CaseLines lines, Field field) {
					changedInTable(number, lines, field);
				}

				@Override
				public void undo() {
					window.getGraphPane().undo();
				}

				@Override
				public void redo() {
					window.getGraphPane().redo();
				}

				@Override
				public void join() {
					tables.get(number).dispose();
					select(window);
					window.getGraphPane().selectAndShow(number);
				}

				@Override
				public void toNetwork() {
					select(window);
				}

				@Override
				public void pasteRefused(String message) {
					window.getGraphPane().tellRefused("casesPasteTitle", message);
				}
			});
			table.addInternalFrameListener(new InternalFrameAdapter() {
				@Override
				public void internalFrameClosed(InternalFrameEvent e) {
					tables.remove(number);
				}
			});
			tables.put(number, table);
			showInTable(number);
			if (desktop != null) {
				if (desktop instanceof MDIDesktopPane) {
					((MDIDesktopPane) desktop).add(table); // with its icon
				} else {
					desktop.add(table);
				}
				table.place(desktop.getSize());
			}
			table.setVisible(true);
		}
		select(table);
	}

	private static void select(JInternalFrame frame) {
		try {
			frame.setSelected(true);
		} catch (PropertyVetoException e) {
			Debug.println(NumberEditing.class, frame.getTitle() + " doesn't come to the front now", e);
		}
	}

	/** As {@link #changed}, for a node that needn't be the one in the panel. */
	private void changedInTable(Node changed, CaseLines typed, Field field) {
		boolean inPanel = panel != null && node == changed;
		boolean ofPanel = following;
		following = inPanel && following;
		changed(changed, asText.contains(changed) ? typed.asText() : typed, field);
		following = inPanel ? following : ofPanel;
	}

	/** Shows in the table, if there is one, what the node has now. */
	private void showInTable(Node number) {
		CasesWindow table = tables.get(number);
		if (table == null) {
			return;
		}
		Network network = network();
		if (network == null || !isEditable(number) || network.getNodes().stream().noneMatch(each -> each == number)
				|| linesOf(number).getCaseCount() < 2) {
			table.dispose(); // it went away, or has no cases any more
			return;
		}
		CaseLines used = linesOf(number);
		Draft draft = unfinished(number);
		boolean standIn = draft != null && draft.marked && !used.endsLike(draft.lines);
		String file = window.getFileName() == null ? network.getName() : window.getFileName();
		table.show(draft == null ? used : draft.lines.withParents(parentsOf(number)), used, standIn ? null : LineCurves.of(used, number),
				draft == null ? null : draft.refusal, file);
	}

	/** The network was compiled, or its window goes away. */
	void closeTables() {
		new ArrayList<CasesWindow>(tables.values()).forEach(CasesWindow::dispose);
	}

	/** The network has changed, by an edit, an undo or a redo. */
	void networkChanged() {
		new ArrayList<Node>(tables.keySet()).forEach(this::showInTable);
		tellMarked();
	}

	/** @param marks lines that were marked and are right now, or null */
	private String apply(Network network, ProbabilisticNode number, CaseLines lines, Draft marks) {
		return window.getGraphPane().recordNumberChange(refresh -> {
			UndoableEdit edit = NumericEdit.change(network, Collections.singletonMap(number, lines.toPart(number.getNumericPart())),
					resource.getString("editDistributionEdit"), refresh);
			return edit == null || marks == null ? edit
					: with(edit, Collections.<Node, Draft>singletonMap(number, marks), Collections.<Node, Draft>singletonMap(number, null));
		});
	}

	/** Changes which lines are unfinished, together with an edit of the network. */
	private final class DraftsEdit extends AbstractUndoableEdit {
		private static final long serialVersionUID = 1L;

		private final transient Map<Node, Draft> before;
		private final transient Map<Node, Draft> after;

		DraftsEdit(Map<Node, Draft> before, Map<Node, Draft> after) {
			this.before = before;
			this.after = after;
		}

		@Override
		public void undo() {
			super.undo();
			put(before);
		}

		@Override
		public void redo() {
			super.redo();
			put(after);
		}
	}

	private void put(Map<Node, Draft> some) {
		some.forEach((each, draft) -> {
			if (draft == null) {
				drafts.remove(each);
			} else {
				drafts.put(each, draft);
			}
		});
		if (panel != null && some.containsKey(node) && isEditable(node)) {
			window.getGraphPane().refreshTablePanel();
		}
		tellMarked();
	}

	/** @return what is unfinished in this node of the network, or null; an edit or an undo may have changed its numbers since then */
	private Draft unfinished(Node number) {
		Draft draft = drafts.get(number);
		return draft != null && isEditable(number) && draft.instead.equals(linesOf(number)) ? draft : null;
	}

	/**
	 * Says in the status line which distributions an edit elsewhere has marked, because their nodes needn't be selected. Each
	 * edit, undo and redo can change that: a marked node goes away, comes back, or gets another name or states.
	 */
	private void tellMarked() {
		Network network = network();
		if (network == null || drafts.isEmpty() && !window.getNetWindowEdition().isOffering()) {
			return;
		}
		List<Node> marked = new ArrayList<Node>();
		for (Node each : network.getNodes()) {
			Draft draft = unfinished(each);
			if (draft != null && draft.marked) {
				marked.add(each);
			}
		}
		if (!marked.isEmpty()) {
			window.getNetWindowEdition().setStatus(GraphPane.text(marked.size() == 1 ? "distributionMarked" : "distributionsMarked",
					namesOf(marked)), this::showsUnfinished);
		} else if (window.getNetWindowEdition().isOffering()) {
			window.getNetWindowEdition().setStatus(resource.getString("statusReadyLabel"));
		}
	}

	/** @return the first few names: A, B and C */
	private static String namesOf(List<Node> nodes) {
		return together(nodes.stream().map(Node::getName).collect(Collectors.toList()));
	}

	/** @return the first few of these names: A, B and C */
	static String together(List<String> all) {
		return together(all, "conditionAnd", NAMED_CHILDREN);
	}

	/** @param word the key of the word before the last name */
	static String together(List<String> all, String word, int most) {
		List<String> names = new ArrayList<String>(all.subList(0, Math.min(all.size(), most)));
		if (all.size() > most) {
			return String.join(", ", names) + " \u2026";
		}
		String last = names.remove(names.size() - 1);
		return names.isEmpty() ? last : String.join(", ", names) + " " + resource.getString(word) + " " + last;
	}

	/** The marks change before and after the edit, because the panel is built again in the middle of it. */
	private UndoableEdit with(UndoableEdit edit, Map<Node, Draft> before, Map<Node, Draft> after) {
		return before.isEmpty() ? edit : NumericNodes.together(edit.getPresentationName(),
				Arrays.asList(new DraftsEdit(before, after), edit, new DraftsEdit(before, after)));
	}

	/**
	 * The numbers whose lines name something that an edit above them takes away or renames (issue #2804). The network goes on with
	 * the lines that are left. The user's own lines stay, marked, until they are right.
	 */
	final class Below {
		/** what the user sees of them, before the edit's step is recorded */
		private final Map<Node, CaseLines> shown = new IdentityHashMap<Node, CaseLines>();
		private final Map<Node, Draft> before = new IdentityHashMap<Node, Draft>();
		private final Map<ProbabilisticNode, NumericPart> parts = new IdentityHashMap<ProbabilisticNode, NumericPart>();

		/**
		 * @param changed the distributions that the edit changes already
		 * @param other a node that changes between states and a number, or null
		 * @param renaming what the edit does to the names in lines that aren't finished
		 * @param statesBefore a node whose states the edit changes, with the ones it had; or nothing
		 */
		private Below(Map<ProbabilisticNode, NumericPart> changed, Node other, UnaryOperator<CaseLines> renaming,
				Map<Node, List<String>> statesBefore) {
			parts.putAll(changed);
			if (other != null && unfinished(other) != null) {
				before.put(other, unfinished(other)); // it goes away with the node's numbers, and comes back with them
			}
			for (Node each : network().getNodes()) {
				if (each == other || !isEditable(each) || changed.containsKey(each) && changed.get(each) == null) {
					continue;
				}
				ProbabilisticNode number = (ProbabilisticNode) each;
				Draft draft = unfinished(each);
				NumericPart part = changed.getOrDefault(number, number.getNumericPart());
				if (part == null) { // a typed table, which the edit has already changed itself
					if (draft != null) {
						before.put(each, draft);
						shown.put(each, renaming.apply(draft.lines).withOwnStates(statesOf(each), false));
					}
					continue;
				}
				List<String> had = statesBefore.get(each);
				if (had != null && had.size() != each.getStatesSize() && !part.isNumeric()) {
					CaseLines lines = linesOf(part, had, parentsOf(each, other));
					if (!lines.isText()) { // else the edit is refused, because nobody can tell what the formulas would be
						parts.put(number, lines.withOwnStates(statesOf(each), true).toPart(part));
						before.put(each, draft);
						shown.put(each, (draft != null ? draft.lines : lines).withOwnStates(statesOf(each), false));
					}
					continue;
				}
				CaseLines lines = linesOf(part, statesOf(each), parentsOf(each, other));
				CaseLines left = lines.withoutWhatIsGone();
				if (left != lines) {
					parts.put(number, left.toPart(part));
				}
				if (left != lines || draft != null) {
					before.put(each, draft);
					shown.put(each, draft != null ? renaming.apply(draft.lines).withOwnStates(statesOf(each), false)
							: !asText.contains(each) ? lines : part.isNumeric()
							? CaseLines.textFrom(part, parentsOf(each, other), Locale.getDefault())
							: CaseLines.textFrom(part.getDistribution(), statesOf(each), parentsOf(each, other), Locale.getDefault()));
				}
			}
		}

		/** @return the distribution of each node that gets another one with the edit */
		Map<ProbabilisticNode, NumericPart> getParts() {
			return parts;
		}

		/**
		 * Marks the lines, after the network has changed.
		 * @return the step with the marks, and with lines that are right again because of it
		 */
		UndoableEdit mark(UndoableEdit step, Runnable refresh) {
			if (shown.isEmpty() && before.isEmpty()) {
				return step;
			}
			UndoableEdit all = step;
			Map<Node, Draft> after = new IdentityHashMap<Node, Draft>();
			for (Node each : before.keySet()) {
				if (!shown.containsKey(each)) {
					after.put(each, null);
				}
			}
			for (Map.Entry<Node, CaseLines> each : shown.entrySet()) {
				ProbabilisticNode number = (ProbabilisticNode) each.getKey();
				Draft old = before.get(number);
				if (!isEditable(number)) { // its table is an ordinary one again
					after.put(number, null);
					continue;
				}
				CaseLines lines = each.getValue().withParents(parentsOf(number));
				if (lines.getMistakes().isEmpty()) {
					try {
						UndoableEdit own = NumericEdit.change(network(), Collections.singletonMap(number, lines.toPart(number.getNumericPart())),
								step.getPresentationName(), refresh);
						all = own == null ? all : NumericNodes.together(step.getPresentationName(), Arrays.asList(all, own));
						after.put(number, null);
						continue;
					} catch (NumericModelException e) {
						Debug.println(NumberEditing.class, "The lines are right, but their table can't be calculated", e);
					}
				}
				boolean gone = lines.getMistakes().stream().anyMatch(mistake -> mistake.getProblem().isAboutNodesAbove());
				Draft now = new Draft(lines, old != null && old.following, old == null ? null : old.refusal, linesOf(number),
						gone || old != null && old.marked);
				if (old != null && old.marked == now.marked && old.lines.equals(now.lines) && old.instead.equals(now.instead)) {
					before.remove(number); // the edit has nothing to do with it, so Undo doesn't either
				} else {
					after.put(number, now);
				}
			}
			all = with(all, before, after);
			put(after);
			return all;
		}
	}

	/** As the constructor of {@link Below} says; null if this window can't change numbers. */
	Below below(Map<ProbabilisticNode, NumericPart> changed, Node other, UnaryOperator<CaseLines> renaming,
			Map<Node, List<String>> statesBefore) {
		return canChangeNumbers() ? new Below(changed, other, renaming, statesBefore) : null;
	}

	// ---- the ways to say the chances of a node with states

	/**
	 * @param own whether the table is shown
	 * @return the choice between lines with limits and a table; null if the node has neither a number above nor a distribution
	 */
	private ViewSwitch ways(Node node, boolean own) {
		if (!isFor(node) || NumericNodes.isNumber(node) || !NumericNodes.isCalculated(node) && !hasNumberAbove(node)) {
			return null;
		}
		ViewSwitch ways = new ViewSwitch(resource.getString("limitsWays"), resource.getString("limitsWay"), resource.getString("ownTableWay"));
		ways.setName("ways");
		ways.setSelectedIndex(own ? 1 : 0);
		if (own) {
			TableLines.Obstacle obstacle = TableLines.of((ProbabilisticNode) node, parentsOf(node), Locale.getDefault()).getObstacle();
			ways.setEnabledAt(0, obstacle == null, obstacle == null ? null : resource.getString("limitsOff." + obstacle));
		}
		ways.addChangeListener(e -> wayChosen(node, ways));
		return ways;
	}

	/** The switch, at the start of a row of its own. */
	private static JComponent besides(ViewSwitch ways) {
		JPanel row = new JPanel(new FlowLayout(FlowLayout.LEADING, 0, 0));
		row.add(ways);
		return row;
	}

	/**
	 * What stands above the table of a node with states below a number.
	 * @return the switch, and that the number keeps its steps for the table; null for any other node
	 */
	JComponent buildTableHeader(Node node) {
		ViewSwitch ways = NumericNodes.isCalculated(node) ? null : ways(node, true);
		if (ways == null) {
			return null;
		}
		ownTable.add(node); // it stays a table, also when all its columns are the same for a while
		JPanel header = new JPanel(new BorderLayout());
		List<Node> numbers = TableLines.numbersIn(node);
		JLabel kept = new JLabel(numbers.isEmpty() ? " " : numbers.size() > 1 ? GraphPane.text("ownTableSeveral", namesOf(numbers))
				: GraphPane.text("ownTableKeeps", numbers.get(0).getName(), numbers.get(0).getStatesSize()));
		kept.setName("ownTableKeeps");
		kept.setBorder(BorderFactory.createEmptyBorder(3, 8, 0, 8));
		header.add(kept, BorderLayout.PAGE_START);
		header.add(besides(ways), BorderLayout.CENTER);
		return header;
	}

	private void wayChosen(Node chosen, ViewSwitch ways) {
		boolean own = ways.getSelectedIndex() == 1;
		applyTypedText();
		Network network = network();
		ProbabilisticNode node = (ProbabilisticNode) chosen;
		if (network == null || own != isEditable(node)) {
			return;
		}
		if (own && unfinished(node) != null) {
			window.getGraphPane().tellRefused("nothingChangedTitle", resource.getString("distributionAsNeedsRight"));
		} else if (own && NumericNodes.isCalculated(node) && linesOf(node).isText() && !question.goesOn(
				GraphPane.text("ownTableTitle", node.getName()), resource.getString("ownTableFormula"),
				resource.getString("ownTableKeep"), resource.getString("ownTableWay"))) {
			Debug.println(NumberEditing.class, "The formula stays");
		} else {
			NumericPart part = own ? null : TableLines.numbersIn(node).isEmpty() ? node.getNumericPart()
					: TableLines.of(node, parentsOf(node), Locale.getDefault()).getLines().toPart(null);
			String refusal = window.getGraphPane().recordNumberChange(refresh -> NumericEdit.change(network,
					Collections.singletonMap(node, part), resource.getString(own ? "ownTableEdit" : "limitsEdit"), refresh));
			if (refusal != null) {
				window.getGraphPane().tellRefused("nothingChangedTitle", refusal);
			} else if (own) {
				ownTable.add(node);
				asText.remove(node);
			} else {
				ownTable.remove(node);
			}
		}
		window.getGraphPane().refreshTablePanel();
	}

	/** An empty name isn't one, as in a table. The panel stays, so that Tab goes on from the field. */
	private void stateRenamed(Node node, int state, String name) {
		if (!name.isEmpty()) {
			window.getGraphPane().recordingNodeEdit(node, "renameStateEdit", () -> node.setStateAt(name, state));
		}
		if (panel != null && this.node == node) {
			showLines(node);
			if (!name.equals(node.getStateAt(state))) {
				panel.goToState(state); // the message about the name had the focus, and the panel is another one
			}
		}
	}

	/**
	 * Shows the first node whose text couldn't be applied, so that it can be corrected.
	 * @return whether there is one, so that the network can't be calculated yet
	 */
	boolean showsUnfinished() {
		applyTypedText();
		Network network = network();
		if (network == null || drafts.isEmpty()) {
			return false;
		}
		for (Node each : new ArrayList<Node>(network.getNodes())) {
			if (unfinished(each) != null) {
				accuracyOf = null; // what is wrong stands in the other tab
				window.getGraphPane().selectAndShow(each);
				if (panel != null) {
					panel.getWrongField().requestFocusInWindow();
				}
				return true;
			}
		}
		return false;
	}

	/** The user chose <i>States</i> or <i>A number</i>. */
	private void chosen() {
		if (panel != null) {
			panel.commit();
		}
		boolean number = values.getSelectedIndex() == 1;
		if (!isFor(node) || number == NumericNodes.isNumber(node)) {
			return;
		}
		ProbabilisticNode changed = (ProbabilisticNode) node;
		String refusal = refusal(changed, number);
		String goesAway = refusal != null ? null : number ? typedStates(changed) : typedNumber(changed);
		if (refusal == null && (goesAway == null || question.goesOn(
				GraphPane.text(number ? "makeNumberTitle" : "makeStatesTitle", changed.getName()), goesAway,
				resource.getString(number ? "keepStates" : "keepNumber"), resource.getString(number ? "makeNumber" : "makeStates")))) {
			refusal = number ? toNumber(changed) : toStates(changed);
		}
		if (refusal != null) {
			window.getGraphPane().tellRefused("nothingChangedTitle", refusal);
		}
		showChoice(); // back, if nothing was changed
	}

	private String toNumber(ProbabilisticNode changed) {
		CaseLines lines = CaseLines.starting(Locale.getDefault());
		String refusal = window.getGraphPane().recordNumberChange(refresh -> {
			Below below = new Below(Collections.<ProbabilisticNode, NumericPart>emptyMap(), changed, UnaryOperator.identity(),
					Collections.<Node, List<String>>emptyMap());
			return below.mark(NumberOrStates.toNumber(network(), changed, lines.toPart(null), below.getParts(),
					resource.getString("makeNumberEdit"), refresh), refresh);
		});
		if (refusal == null) {
			madeHere.add(changed);
			confirmed.remove(changed);
			showAgain(changed);
		}
		return refusal;
	}

	private String toStates(ProbabilisticNode changed) {
		ResourceBundle names = unbbayes.util.ResourceController.newInstance()
				.getBundle(unbbayes.controller.resources.ControllerResources.class.getName());
		List<String> states = Arrays.asList(names.getString("firstStateProbabilisticName"), names.getString("secondStateProbabilisticName"));
		String refusal = window.getGraphPane().recordNumberChange(refresh -> {
			Below below = new Below(Collections.<ProbabilisticNode, NumericPart>emptyMap(), changed, UnaryOperator.identity(),
					Collections.<Node, List<String>>emptyMap());
			return below.mark(NumberOrStates.toStates(network(), changed, states, below.getParts(),
					resource.getString("makeStatesEdit"), refresh), refresh);
		});
		if (refusal == null) {
			showAgain(changed);
		}
		return refusal;
	}

	private void showAgain(Node changed) {
		drafts.remove(changed);
		asText.remove(changed);
		window.getGraphPane().refreshTablePanel();
		window.getGraphPane().repaint();
	}

	/** @return why the node can't change, or null */
	private String refusal(Node changed, boolean toNumber) {
		for (Node child : changed.getChildren()) {
			if (toNumber && (child instanceof DecisionNode || child instanceof UtilityNode || child instanceof ContinuousNode)) {
				return GraphPane.text(child instanceof DecisionNode ? "arcNumberToDecision"
						: child instanceof UtilityNode ? "arcNumberToUtility" : "oldNumberNotOnNumber");
			}
		}
		List<Node> users = NumberOrStates.usersOf(changed);
		users.removeIf(this::isEditable); // their lines are marked
		return users.isEmpty() ? null
				: GraphPane.text(users.size() == 1 ? "valuesUsedByOne" : "valuesUsedBySeveral", changed.getName(), names(users));
	}

	private static String names(List<Node> nodes) {
		List<String> names = new ArrayList<String>();
		nodes.forEach(each -> names.add(each.getName()));
		return String.join(", ", names);
	}

	/** @return what goes away with the states, if somebody typed numbers for them; else null */
	private String typedStates(ProbabilisticNode changed) {
		boolean own = !window.getGraphPane().isAddedHere(changed) || !isFirstTable(changed.getProbabilityFunction(), changed.getStatesSize());
		// a table that is calculated has a formula, and that goes away too
		return message(changed, own ? resource.getString("goesAwayTable") : null);
	}

	/** @return what goes away with the number, if somebody typed it; else null */
	private String typedNumber(ProbabilisticNode changed) {
		CaseLines lines = linesOf(changed);
		boolean own = !madeHere.contains(changed) || confirmed.contains(changed) || drafts.containsKey(changed)
				|| !CaseLines.starting(Locale.getDefault()).equals(lines);
		return message(changed, own ? resource.getString("goesAwayDistribution") : null);
	}

	private String message(ProbabilisticNode changed, String own) {
		List<String> lines = new ArrayList<String>();
		if (own != null) {
			if (!NumericNodes.isNumber(changed)) {
				lines.add("\u2022 " + states(changed));
			}
			lines.add("\u2022 " + own);
		}
		int children = 0;
		List<Node> marked = new ArrayList<Node>();
		for (Node child : changed.getChildren()) {
			if (isEditable(child) && NumericNodes.uses(child, changed)) {
				marked.add(child);
			} else if (NumberOrStates.depends(child, changed) && ++children <= NAMED_CHILDREN) {
				lines.add("\u2022 " + GraphPane.text("goesAwayChild", child.getName(), changed.getName()));
			}
		}
		if (children > NAMED_CHILDREN) {
			lines.add(GraphPane.text("pasteMore", children - NAMED_CHILDREN));
		}
		if (lines.isEmpty()) {
			return null;
		}
		lines.add(0, resource.getString("goesAway"));
		lines.add("");
		if (!marked.isEmpty()) {
			lines.add(GraphPane.text("linesStayMarked", namesOf(marked), changed.getName()));
		}
		lines.add(resource.getString("goesAwayUndo"));
		return String.join("\n", lines);
	}

	private static String states(Node node) {
		int count = node.getStatesSize();
		if (count > NAMED_STATES) {
			return GraphPane.text("goesAwayManyStates", count);
		}
		List<String> names = new ArrayList<String>();
		for (int i = 0; i < count; i++) {
			names.add(node.getStateAt(i));
		}
		return count == 1 ? GraphPane.text("goesAwayState", names.get(0))
				: GraphPane.text("goesAwayStates", String.join(", ", names.subList(0, count - 1)), names.get(count - 1));
	}

	/** Whether the table still says that the first state is certain, as in a node that was just added. */
	private static boolean isFirstTable(PotentialTable table, int states) {
		for (int cell = 0; cell < table.tableSize(); cell++) {
			if (table.getValue(cell) != (cell % states == 0 ? 1 : 0)) {
				return false;
			}
		}
		return true;
	}

	private boolean ask(String title, String message, String keep, String change) {
		// Esc and the button that closes the window keep everything too
		return JOptionPane.showOptionDialog(window, message, title, JOptionPane.DEFAULT_OPTION, JOptionPane.QUESTION_MESSAGE, null,
				new Object[] { keep, change }, keep) == 1;
	}

	/** @return what still needs correcting in each node, in the order of the nodes; a file doesn't get it (issue #4031) */
	List<MarkedLines> getMarkedLines() {
		List<MarkedLines> marked = new ArrayList<MarkedLines>();
		Network network = network();
		if (network == null || drafts.isEmpty()) {
			return marked;
		}
		for (Node each : network.getNodes()) {
			Draft draft = unfinished(each);
			if (draft != null) {
				marked.add(new MarkedLines(each, draft.lines, linesOf(each)));
			}
		}
		return marked;
	}
}
