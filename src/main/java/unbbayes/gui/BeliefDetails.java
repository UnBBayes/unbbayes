package unbbayes.gui;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.event.ActionEvent;
import java.awt.event.KeyEvent;
import java.text.MessageFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.ResourceBundle;
import java.util.function.IntPredicate;

import javax.swing.SwingConstants;
import javax.swing.AbstractAction;
import javax.swing.BorderFactory;
import javax.swing.BoxLayout;
import javax.swing.Icon;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JRadioButton;
import javax.swing.JTextField;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;

import com.formdev.flatlaf.icons.FlatSearchIcon;
import com.formdev.flatlaf.util.UIScale;

import unbbayes.controller.BeliefUpdates;
import unbbayes.controller.Observation;
import unbbayes.draw.CanvasPalette;
import unbbayes.draw.NodeBeliefs;
import unbbayes.prs.INode;
import unbbayes.prs.Node;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.bn.TreeVariable;
import unbbayes.prs.id.DecisionNode;
import unbbayes.prs.bn.numeric.NumericFinding;
import unbbayes.util.PercentText;

/**
 * What the panel of <i>Beliefs</i> says in Core 5.0 (#2989). About the selected node: its states, what the evidence changed, what the user knows
 * about it, and what it depends on. Without one, a few words about the network.
 */
final class BeliefDetails extends JPanel {

	private static final long serialVersionUID = 1L;

	/** Stands for the state in a sentence, so that the state can be written in bold. */
	private static final String STATE = "\u0001";
	/** A smaller change is only rounding, and one below 0.1% would show the same number twice. */
	private static final double NOTHING = 1e-6, LITTLE = 0.001;

	private final transient NetworkBeliefs beliefs;
	private final transient NodeBeliefs shown;
	private final transient ResourceBundle words;
	private transient PercentText percent;

	private final WrappedText size = new WrappedText(true);
	/** The first line of a node whose numbers assume choices. */
	private final WrappedText assumed = new WrappedText(true);
	private final JLabel statesTitle = new JLabel();
	/** From so many states on, a field filters them. */
	private static final int MANY_STATES = 10;
	private final JTextField stateFilter = new JTextField();
	private final WrappedText noState = new WrappedText(true);
	/** Whether this node has bars, when its states aren't filtered away. */
	private boolean barsShown;
	/** Whether the bars have a mark for what was believed before any evidence. */
	private boolean legendShown;
	private final NodeBars bars;
	private final JLabel legend;
	private final WrappedText sentence = new WrappedText(false);
	private final WrappedText clickName = new WrappedText(true);
	private final WrappedText decisionHeading = new WrappedText(false);
	private final WrappedText decisionSentence = new WrappedText(false);
	private final WrappedText decisionAssumes = new WrappedText(true);
	private final JLabel knowTitle = new JLabel();
	private final JPanel choices = new JPanel();
	private final WrappedText knowHint = new WrappedText(true);
	private final JLabel dependsTitle = new JLabel();
	private final JPanel dependsLine = new JPanel(new BorderLayout());
	private final JButton edit;
	/** The same link below the list of a decision: between its longer heading and the list it would look like a node of it. */
	private final JButton editBelow;
	private final NodeValueList parents;
	private final WrappedText noParents = new WrappedText(true);
	private final JPanel below = new JPanel(new BorderLayout());
	/** What is believed and known about a number (#4031). It is made for the first one. */
	private final JPanel numberPart = new JPanel(new BorderLayout());
	private transient KnownPanel known;
	/** The number that {@link #known} shows; null while it is hidden. */
	private transient Node knownNode;
	private final JPanel closeLine = new JPanel(new BorderLayout());
	private final JLabel closeTitle = new JLabel();
	private final JButton accuracy;
	private final WrappedText closeWhy = new WrappedText(true);

	private transient Node node;
	/** What the radio buttons were made for. */
	private transient List<Object> choicesFor = Collections.emptyList();
	private final transient List<Choice> all = new ArrayList<Choice>();

	BeliefDetails(NetworkBeliefs beliefs, NodeBeliefs shown, BeliefCanvas.ExcludingObserver observer, BeliefCanvas.StateMenu menu,
			ResourceBundle words) {
		this.beliefs = beliefs;
		this.shown = shown;
		this.words = words;
		this.percent = beliefs.getPercentText();
		setLayout(new BoxLayout(this, BoxLayout.Y_AXIS));
		setOpaque(false);
		bars = new NodeBars(shown, percent, words);
		bars.setName("beliefBars");
		bars.setObserver(observer);
		bars.setMenu(menu);
		stateFilter.setName("filterStates");
		String filterName = words.getString("detailsStateFilter");
		stateFilter.getAccessibleContext().setAccessibleName(filterName);
		stateFilter.putClientProperty("JTextField.placeholderText", filterName);
		stateFilter.putClientProperty("JTextField.showClearButton", true);
		stateFilter.getDocument().addDocumentListener(new DocumentListener() {
			@Override
			public void insertUpdate(DocumentEvent e) {
				applyFilter();
			}

			@Override
			public void removeUpdate(DocumentEvent e) {
				applyFilter();
			}

			@Override
			public void changedUpdate(DocumentEvent e) {
				// only the text counts
			}
		});
		stateFilter.getInputMap().put(KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0), "clearFilter");
		stateFilter.getActionMap().put("clearFilter", new AbstractAction() {
			private static final long serialVersionUID = 1L;

			/** Off when there is nothing to clear, so that Esc can mean something else to the window. */
			@Override
			public boolean isEnabled() {
				return !stateFilter.getText().isEmpty();
			}

			@Override
			public void actionPerformed(ActionEvent e) {
				stateFilter.setText("");
			}
		});
		noState.setName("noState");
		legend = new JLabel(words.getString("detailsBefore"), new BeforeMark(), JLabel.LEADING);
		clickName.setWords(words.getString("detailsClickName"));
		sentence.setName("whatChanged");
		decisionHeading.setName("decisionHeading");
		decisionSentence.setName("decisionSentence");
		decisionAssumes.setName("decisionAssumes");
		assumed.setName("assumedChoices");
		knowTitle.setName("knowTitle");
		knowTitle.setText(words.getString("knowTitle"));
		choices.setLayout(new BoxLayout(choices, BoxLayout.Y_AXIS));
		choices.setOpaque(false);
		choices.setName("beliefChoices");
		choices.getAccessibleContext().setAccessibleName(knowTitle.getText());
		knowHint.setName("knowHint");
		knowHint.setWords(words.getString("knowHint"));
		dependsTitle.setText(words.getString("dependsOn"));
		edit = NodeValueList.link(words.getString("editInModel"));
		edit.setName("editInModel");
		edit.addActionListener(e -> beliefs.editInModel(node));
		editBelow = NodeValueList.link(words.getString("editInModel"));
		editBelow.setName("editInModelBelow");
		editBelow.addActionListener(e -> beliefs.editInModel(node));
		editBelow.setHorizontalAlignment(SwingConstants.LEADING);
		dependsLine.setOpaque(false);
		dependsLine.add(dependsTitle, BorderLayout.CENTER);
		dependsLine.add(edit, BorderLayout.EAST);
		parents = new NodeValueList(words);
		parents.setName("dependsOn");
		parents.getAccessibleContext().setAccessibleName(dependsTitle.getText());
		parents.setChooser(beliefs::choose);
		noParents.setName("dependsNone");
		noParents.setWords(words.getString("dependsNone"));
		below.setOpaque(false);
		numberPart.setOpaque(false);
		accuracy = NodeValueList.link(words.getString("closeAccuracy"));
		accuracy.setName("closeAccuracy");
		accuracy.addActionListener(e -> beliefs.editAccuracy((Node) beliefs.getAnswer().getPrecision(node).getParent()));
		closeTitle.setText(words.getString("knownClose"));
		closeTitle.setName("closeTitle");
		closeWhy.setName("closeWhy");
		closeLine.setOpaque(false);
		closeLine.add(closeTitle, BorderLayout.CENTER);
		closeLine.add(accuracy, BorderLayout.EAST);
		for (JComponent each : new JComponent[] {size, assumed, statesTitle, stateFilter, bars, noState, legend, sentence, clickName, numberPart, decisionHeading, decisionSentence, decisionAssumes, knowTitle, choices, knowHint, dependsLine,
				parents, noParents, editBelow, closeLine, closeWhy, below}) {
			each.setAlignmentX(LEFT_ALIGNMENT);
			JPanel line = new Line(each);
			add(line);
		}
		look();
	}

	/** One part, with the space above it. It is not there when the part isn't. */
	private static class Line extends JPanel {

		private static final long serialVersionUID = 1L;

		Line(JComponent part) {
			super(new BorderLayout());
			setOpaque(false);
			setAlignmentX(LEFT_ALIGNMENT);
			add(part);
		}

		void setSpaceAbove(int space) {
			setBorder(BorderFactory.createEmptyBorder(UIScale.scale(space), 0, 0, 0));
		}

		@Override
		public Dimension getMaximumSize() {
			return new Dimension(Integer.MAX_VALUE, getPreferredSize().height);
		}
	}

	private static void show(JComponent part, boolean shows) {
		part.setVisible(shows);
		part.getParent().setVisible(shows);
	}

	NodeBars getBars() {
		return bars;
	}

	void setPercentText(PercentText percent) {
		this.percent = percent;
		bars.setPercentText(percent);
	}

	/** @param part shows below everything else, as the bounds of a network with ranges do; null for nothing */
	void setBelow(Component part) {
		below.removeAll();
		if (part != null) {
			below.add(part);
		}
	}

	/** Shows a list of nodes, each with its most likely state. A click on one selects only that one. */
	void setNodes(List<Node> nodes) {
		setNode(null);
		for (JComponent part : new JComponent[] {size, assumed, statesTitle, clickName}) {
			show(part, false);
		}
		show(sentence, beliefs.getUpdates().isOutOfDate()); // the numbers are the old ones then
		show(parents, true);
		showRows(nodes, 20);
	}

	/** Shows a node with its new numbers. @param node null for the network */
	void setNode(Node node) {
		if (knownNode != null && knownNode != node) {
			leaveNumber();
		}
		if (node != this.node) {
			stateFilter.setText("");
		}
		this.node = node;
		boolean number = node != null && shown.isNumber(node);
		// a utility has nothing to observe; a decision, and a node after an open one, can have no probabilities
		boolean one = node != null, known = node instanceof TreeVariable, probable = known && (number || shown.hasNumbers(node)), counts = !beliefs.getUpdates().getCounted().isEmpty();
		int observed = beliefs.getUpdates().getCounted().size();
		// after an open decision the numbers follow the best plan: what they were before the evidence isn't known
		boolean compared = !one || !probable || number || !Double.isNaN(shown.getBeliefBefore(node, 0));
		statesTitle.setText(words.getString(number ? "numberExpect" : one && counts && compared ? "detailsChanged" : "detailsProbable"));
		show(size, !one);
		show(statesTitle, true);
		((Line) statesTitle.getParent()).setSpaceAbove(one ? 8 : 20);
		show(statesTitle, !one || probable);
		barsShown = one && !number && probable;
		legendShown = one && !number && counts && probable && compared;
		show(numberPart, number);
		show(clickName, !one);
		for (JComponent part : new JComponent[] {knowTitle, choices, knowHint}) {
			show(part, one && !number && known);
		}
		boolean decision = node instanceof DecisionNode;
		sayAssumed(one ? beliefs.getAssumedSentence(node) : null); // what came before; a decision also says what comes later
		sayDecision(one && decision);
		knowTitle.setText(words.getString(decision ? "knowTitleDecision" : "knowTitle"));
		choices.getAccessibleContext().setAccessibleName(knowTitle.getText());
		knowHint.setWords(words.getString(decision ? "knowHintDecision" : "knowHint"));
		if (decision && !shown.isObservable(node) || node != null && beliefs.getCanvas().isShape(node)) {
			show(knowHint, false); // a decision's card can have a row for each result, and a shape has no states to click
		}
		dependsTitle.setText(words.getString(decision ? "knownWhenDeciding" : "dependsOn"));
		show(edit, !decision);
		show(editBelow, one && decision);
		parents.getAccessibleContext().setAccessibleName(dependsTitle.getText());
		show(dependsLine, one);
		bars.setNode(number || !probable ? null : node);
		if (number) {
			show(sentence, beliefs.getUpdates().isOutOfDate());
			sentence.setWords(beliefs.getUpdates().isOutOfDate() ? outOfDate() : "");
			showNumber();
			showParents();
		} else if (one && !known) {
			show(sentence, false);
			showParents();
		} else if (one) {
			if (probable && (compared || beliefs.getUpdates().isOutOfDate())) {
				sayWhatChanged(observed);
			} else {
				show(sentence, false);
			}
			showChoices();
			showParents();
		} else {
			choicesFor = Collections.emptyList();
			size.setWords(beliefs.getSizeText());
			sentence.setWords(beliefs.getUpdates().isOutOfDate() ? outOfDate()
					: observed == 0 ? words.getString("detailsNothing") : MessageFormat.format(words.getString("detailsCounts"), observed));
			show(sentence, true);
			show(parents, false);
			show(noParents, false);
		}
		applyFilter();
		showClose(number);
		revalidate();
		repaint();
	}

	// ---- a number

	private void showNumber() {
		if (known == null) {
			known = beliefs.newKnownPanel(() -> {
				revalidate();
				repaint();
			});
			numberPart.add(known);
		}
		if (knownNode == node) {
			known.refresh();
		} else {
			knownNode = node;
			known.show((ProbabilisticNode) node);
		}
	}

	/** Another node comes before the field loses the focus. What was typed there counts, as when the field is left. */
	private void leaveNumber() {
		Node was = knownNode;
		knownNode = null; // the observation comes back to setNode
		if (beliefs.canObserve(was)) {
			int said = beliefs.getSaidTimes();
			String why = known.leave();
			if (why != null && said == beliefs.getSaidTimes()) { // the panel goes, and with it the reason beside the field
				beliefs.say(shown.getName(was) + ": " + why);
			}
		}
		known.forgetTyped();
	}

	/** The update that took a while had no answer with this. */
	void numberRefused(ProbabilisticNode number, NumericFinding finding, String why) {
		if (knownNode == number) {
			known.refused(finding, why);
		}
	}

	/** @return the panel of the number that shows; null for another node */
	KnownPanel getKnown() {
		return knownNode == null ? null : known;
	}

	/** Why the numbers are close and not exact, once for the node, at the end. */
	private void showClose(boolean number) {
		String title = null, why = null;
		boolean formula = false;
		if (number) {
			title = known.getClose()[0];
			why = known.getClose()[1];
		} else if (node != null && shown.isApproximate(node)) {
			title = words.getString("knownClose");
			why = KnownPanel.precision(beliefs.getAnswer(), node);
		}
		if (title != null && shown.isApproximate(node)) {
			formula = KnownPanel.precision(beliefs.getAnswer(), node) != null; // else more steps don't help
		}
		show(closeLine, title != null);
		closeTitle.setText(title);
		accuracy.setVisible(formula);
		show(closeWhy, why != null);
		closeWhy.setWords(why == null ? "" : why);
	}

	private String outOfDate() {
		return beliefs.getOutOfDateText();
	}

	private void sayWhatChanged(int observed) {
		boolean old = beliefs.getUpdates().isOutOfDate();
		show(sentence, old || observed > 0);
		if (old) {
			sentence.setWords(outOfDate());
			return;
		}
		int most = -1;
		double change = 0;
		for (int state : shown.getStates(node)) {
			if (shown.isRuledOut(node, state)) {
				continue; // the user has just said that it can't be
			}
			double now = Math.abs(shown.getBelief(node, state) - shown.getBeliefBefore(node, state));
			if (now > change + NOTHING) { // the first one of several
				change = now;
				most = state;
			}
		}
		if (most < 0 || change < LITTLE) {
			sentence.setWords(MessageFormat.format(words.getString(most < 0 ? "detailsSame" : "detailsLittle"), observed));
			return;
		}
		double before = shown.getBeliefBefore(node, most), now = shown.getBelief(node, most);
		String text = MessageFormat.format(words.getString(now > before ? "detailsRaised" : "detailsLowered"), observed, STATE,
				percent.format(before), percent.format(now));
		int at = text.indexOf(STATE);
		sentence.setWords(text.substring(0, at), node.getStateAt(most), text.substring(at + 1));
	}

	// ---- what the user knows

	/** One answer to <i>What do you know about it?</i> The arrows only move: the answers aren't given until Space, a click or Enter. */
	private final class Choice extends JRadioButton {

		private static final long serialVersionUID = 1L;

		private final transient Observation observation;

		Choice(String name, String text, Observation observation, Runnable choose) {
			this.observation = observation;
			setName(name);
			putClientProperty("html.disable", true);
			setText(text);
			setOpaque(false);
			setFont(PartButton.font(Font.PLAIN, 13));
			// room after the word: where the screen is scaled it is drawn a little wider than measured
			setBorder(BorderFactory.createEmptyBorder(UIScale.scale(2), 0, UIScale.scale(2), UIScale.scale(3)));
			setIconTextGap(UIScale.scale(6));
			addActionListener(e -> {
				showChosen(); // it stays as it was, until it is so
				choose.run();
			});
			onKey(KeyEvent.VK_UP, -1);
			onKey(KeyEvent.VK_DOWN, 1);
			getInputMap().put(KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, 0), "choose");
			getActionMap().put("choose", new AbstractAction() {
				private static final long serialVersionUID = 1L;

				@Override
				public void actionPerformed(ActionEvent e) {
					doClick(0);
				}
			});
		}

		private void onKey(int key, int step) {
			getInputMap().put(KeyStroke.getKeyStroke(key, 0), "choice" + step);
			getActionMap().put("choice" + step, new AbstractAction() {
				private static final long serialVersionUID = 1L;

				@Override
				public void actionPerformed(ActionEvent e) {
					int next = all.indexOf(Choice.this) + step;
					while (next >= 0 && next < all.size() && !all.get(next).isVisible()) {
						next += step; // the filter hides it
					}
					if (next >= 0 && next < all.size()) {
						all.get(next).requestFocusInWindow();
						choices.scrollRectToVisible(all.get(next).getBounds());
					}
				}
			});
		}
	}

	private void showChoices() {
		Observation observation = beliefs.getUpdates().getObservations().get(node);
		Observation not = observation != null && observation.isNot() ? observation : null;
		List<Object> madeFor = new ArrayList<Object>();
		madeFor.add(System.identityHashCode(node));
		madeFor.add(not);
		for (int state : shown.getStates(node)) {
			madeFor.add(node.getStateAt(state));
		}
		if (!Objects.equals(madeFor, choicesFor)) { // not each time: the focus may be on one of them
			boolean hadFocus = all.stream().anyMatch(Component::isFocusOwner);
			choicesFor = madeFor;
			TreeVariable variable = (TreeVariable) node;
			all.clear();
			all.add(new Choice("knowNothing", words.getString("knowNothing"), null, () -> beliefs.observe(variable, null)));
			for (int state : shown.getStates(node)) {
				Observation is = Observation.is(state);
				all.add(new Choice("knowState" + state, node instanceof DecisionNode ? node.getStateAt(state)
						: MessageFormat.format(words.getString("knowIs"), node.getStateAt(state)), is,
						() -> beliefs.observe(variable, is)));
			}
			if (not != null) {
				List<Integer> states = not.getExcluded();
				Choice chosen = new Choice("knowNot", states.size() == 1 ? MessageFormat.format(words.getString("knowIsNot"), node.getStateAt(states.get(0)))
						: states.size() == 2 ? MessageFormat.format(words.getString("knowIsNotTwo"), node.getStateAt(states.get(0)), node.getStateAt(states.get(1)))
						: beliefs.getObservationText(node, not), not, () -> { });
				chosen.setToolTipText(beliefs.getObservationHint(node, not));
				all.add(chosen);
			}
			if (!(node instanceof DecisionNode)) {
				all.add(new Choice("knowUncertain", words.getString("stateUncertain"), null, () -> beliefs.askUncertain(variable)));
			}
			choices.removeAll();
			for (Choice each : all) {
				choices.add(each);
			}
			if (hadFocus) {
				all.stream().filter(each -> isChosen(each, observation)).forEach(Component::requestFocusInWindow);
			}
		}
		showChosen();
	}

	/** Shows the states whose name has what was typed; what is chosen stays. */
	private void applyFilter() {
		boolean many = node instanceof TreeVariable && !(node instanceof DecisionNode) && !shown.isNumber(node)
				&& shown.getStates(node).size() >= MANY_STATES;
		String typed = many ? stateFilter.getText().trim() : "";
		String wanted = NodeListPanel.simple(typed);
		Node of = node;
		IntPredicate matches = state -> NodeListPanel.simple(of.getStateAt(state)).contains(wanted);
		bars.setFilter(wanted.isEmpty() ? null : matches);
		boolean none = !wanted.isEmpty() && shown.getStates(node).stream().noneMatch(matches::test);
		for (Choice each : all) {
			boolean state = each.getName().startsWith("knowState");
			each.setVisible(!state || wanted.isEmpty() || each.isSelected() || matches.test(each.observation.getState()));
		}
		show(stateFilter, many);
		show(bars, barsShown && !none);
		show(legend, legendShown && !none);
		show(noState, none);
		noState.setWords(none ? MessageFormat.format(words.getString("detailsNoState"), typed) : "");
		choices.revalidate();
	}

	private boolean isChosen(Choice choice, Observation observation) {
		return "knowUncertain".equals(choice.getName()) ? observation != null && observation.getLikelihood() != null
				: Objects.equals(choice.observation, observation);
	}

	private void showChosen() {
		Observation observation = beliefs.getUpdates().getObservations().get(node);
		for (Choice each : all) {
			each.setSelected(isChosen(each, observation));
		}
	}

	private void sayAssumed(String sentence) {
		assumed.setWords(sentence == null ? "" : sentence);
		show(assumed, sentence != null);
	}

	private void sayDecision(boolean decision) {
		DecisionWords said = decision ? beliefs.getDecisionWords(node) : DecisionWords.NONE;
		String assumes = decision ? beliefs.getDecisionAssumes(node) : "";
		decisionHeading.setWords("", said.heading, "");
		decisionSentence.setMarked(said.sentence);
		decisionAssumes.setMarked(assumes);
		show(decisionHeading, !said.heading.isEmpty());
		show(decisionSentence, !said.sentence.isEmpty());
		show(decisionAssumes, !assumes.isEmpty());
	}

	private void showParents() {
		showRows(node.getParentNodes(), 8);
		show(parents, !node.getParentNodes().isEmpty());
		noParents.setWords(words.getString(node instanceof DecisionNode ? "dependsNothing" : "dependsNone"));
		show(noParents, node.getParentNodes().isEmpty());
	}

	/** @param first how many are there before the user asks for all */
	private void showRows(List<? extends INode> nodes, int first) {
		List<NodeValueList.Row> rows = new ArrayList<NodeValueList.Row>();
		BeliefUpdates updates = beliefs.getUpdates();
		for (INode each : nodes) {
			Node one = (Node) each;
			boolean observed = updates.getObservations().containsKey(one) && updates.isCounted((TreeVariable) one);
			rows.add(new NodeValueList.Row(one, shown.getName(one), beliefs.getMostLikelyText(one), null,
					observed ? NodeValueList.Mark.TICK : NodeValueList.Mark.NONE, false, NodeShape.of(one)));
		}
		parents.setGroups(Collections.singletonList(new NodeValueList.Group(null, first, rows)));
	}

	// ---- the look

	@Override
	public void updateUI() {
		super.updateUI();
		if (all != null) { // null while the constructor of the superclass calls this
			look();
		}
	}

	private void look() {
		CanvasPalette palette = CanvasPalette.current();
		stateFilter.putClientProperty("JTextField.leadingIcon", new FlatSearchIcon()); // it keeps the colours it is made with
		for (JLabel title : new JLabel[] {statesTitle, knowTitle, dependsTitle, closeTitle}) {
			title.setFont(PartButton.font(Font.BOLD, 13));
			title.setForeground(palette.text());
		}
		if (knownNode != null) {
			SwingUtilities.invokeLater(() -> {
				if (knownNode != null) {
					known.refresh(); // its texts take the colours of the theme when they are written
				}
			});
		}
		legend.setFont(PartButton.font(Font.PLAIN, 12));
		legend.setForeground(palette.mutedText());
		legend.setIconTextGap(UIScale.scale(6));
		for (Choice each : all) {
			each.setFont(PartButton.font(Font.PLAIN, 13));
		}
		JComponent[] parts = {assumed, statesTitle, stateFilter, bars, noState, legend, sentence, clickName, numberPart, decisionHeading, decisionSentence, decisionAssumes, knowTitle, choices, knowHint, dependsLine, parents, noParents, editBelow,
				closeLine, closeWhy, below};
		int[] spaces = {8, 8, 8, 4, 4, 6, 8, 10, 4, 8, 4, 8, 22, 4, 8, 22, 4, 4, 4, 22, 4, 22};
		for (int i = 0; i < parts.length; i++) {
			((Line) parts[i].getParent()).setSpaceAbove(spaces[i]);
		}
	}

	/** The mark on a bar, as {@link NodeBars} draws it. */
	private static class BeforeMark implements Icon {

		@Override
		public void paintIcon(Component c, Graphics g, int x, int y) {
			g.setColor(CanvasPalette.current().text());
			g.fillRect(x + UIScale.scale(1), y, UIScale.scale(2), getIconHeight());
		}

		@Override
		public int getIconWidth() {
			return UIScale.scale(4);
		}

		@Override
		public int getIconHeight() {
			return UIScale.scale(12);
		}
	}
}
