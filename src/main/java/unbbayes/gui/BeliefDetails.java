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

import javax.swing.AbstractAction;
import javax.swing.BorderFactory;
import javax.swing.BoxLayout;
import javax.swing.Icon;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JRadioButton;
import javax.swing.KeyStroke;

import com.formdev.flatlaf.util.UIScale;

import unbbayes.controller.BeliefUpdates;
import unbbayes.controller.Observation;
import unbbayes.draw.CanvasPalette;
import unbbayes.draw.NodeBeliefs;
import unbbayes.prs.INode;
import unbbayes.prs.Node;
import unbbayes.prs.bn.TreeVariable;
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
	private final JLabel statesTitle = new JLabel();
	private final NodeBars bars;
	private final JLabel legend;
	private final WrappedText sentence = new WrappedText(false);
	private final WrappedText clickName = new WrappedText(true);
	private final JLabel knowTitle = new JLabel();
	private final JPanel choices = new JPanel();
	private final WrappedText knowHint = new WrappedText(true);
	private final JLabel dependsTitle = new JLabel();
	private final JPanel dependsLine = new JPanel(new BorderLayout());
	private final NodeValueList parents;
	private final WrappedText noParents = new WrappedText(true);
	private final JPanel below = new JPanel(new BorderLayout());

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
		legend = new JLabel(words.getString("detailsBefore"), new BeforeMark(), JLabel.LEADING);
		clickName.setWords(words.getString("detailsClickName"));
		sentence.setName("whatChanged");
		knowTitle.setText(words.getString("knowTitle"));
		choices.setLayout(new BoxLayout(choices, BoxLayout.Y_AXIS));
		choices.setOpaque(false);
		choices.setName("beliefChoices");
		choices.getAccessibleContext().setAccessibleName(knowTitle.getText());
		knowHint.setWords(words.getString("knowHint"));
		dependsTitle.setText(words.getString("dependsOn"));
		JButton edit = NodeValueList.link(words.getString("editInModel"));
		edit.setName("editInModel");
		edit.addActionListener(e -> beliefs.editInModel(node));
		dependsLine.setOpaque(false);
		dependsLine.add(dependsTitle, BorderLayout.CENTER);
		dependsLine.add(edit, BorderLayout.EAST);
		parents = new NodeValueList(words);
		parents.setName("dependsOn");
		parents.getAccessibleContext().setAccessibleName(dependsTitle.getText());
		parents.setChooser(beliefs::choose);
		noParents.setWords(words.getString("dependsNone"));
		below.setOpaque(false);
		for (JComponent each : new JComponent[] {size, statesTitle, bars, legend, sentence, clickName, knowTitle, choices, knowHint, dependsLine,
				parents, noParents, below}) {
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
		for (JComponent part : new JComponent[] {size, statesTitle, clickName}) {
			show(part, false);
		}
		show(sentence, beliefs.getUpdates().isOutOfDate()); // the numbers are the old ones then
		show(parents, true);
		showRows(nodes, 20);
	}

	/** Shows a node with its new numbers. @param node null for the network */
	void setNode(Node node) {
		this.node = node;
		boolean one = node != null, counts = !beliefs.getUpdates().getCounted().isEmpty();
		int observed = beliefs.getUpdates().getCounted().size();
		statesTitle.setText(words.getString(one && counts ? "detailsChanged" : "detailsProbable"));
		show(size, !one);
		show(statesTitle, true);
		((Line) statesTitle.getParent()).setSpaceAbove(one ? 8 : 20);
		show(bars, one);
		show(legend, one && counts);
		show(clickName, !one);
		for (JComponent part : new JComponent[] {knowTitle, choices, knowHint, dependsLine}) {
			show(part, one);
		}
		bars.setNode(node);
		if (one) {
			sayWhatChanged(observed);
			showChoices();
			showParents();
		} else {
			choicesFor = Collections.emptyList();
			size.setWords(beliefs.getSizeText());
			sentence.setWords(beliefs.getUpdates().isOutOfDate() ? outOfDate(observed)
					: observed == 0 ? words.getString("detailsNothing") : MessageFormat.format(words.getString("detailsCounts"), observed));
			show(sentence, true);
			show(parents, false);
			show(noParents, false);
		}
		revalidate();
		repaint();
	}

	private String outOfDate(int counted) {
		return words.getString(counted == 0 ? "beliefsNotCounted" : "detailsOld");
	}

	private void sayWhatChanged(int observed) {
		boolean old = beliefs.getUpdates().isOutOfDate();
		show(sentence, old || observed > 0);
		if (old) {
			sentence.setWords(outOfDate(observed));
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
			setBorder(BorderFactory.createEmptyBorder(UIScale.scale(2), 0, UIScale.scale(2), 0));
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
				all.add(new Choice("knowState" + state, MessageFormat.format(words.getString("knowIs"), node.getStateAt(state)), is,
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
			all.add(new Choice("knowUncertain", words.getString("stateUncertain"), null, () -> beliefs.askUncertain(variable)));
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

	private boolean isChosen(Choice choice, Observation observation) {
		return choice == all.get(all.size() - 1) ? observation != null && observation.getLikelihood() != null
				: Objects.equals(choice.observation, observation);
	}

	private void showChosen() {
		Observation observation = beliefs.getUpdates().getObservations().get(node);
		for (Choice each : all) {
			each.setSelected(isChosen(each, observation));
		}
	}

	private void showParents() {
		showRows(node.getParentNodes(), 8);
		show(parents, !node.getParentNodes().isEmpty());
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
		for (JLabel title : new JLabel[] {statesTitle, knowTitle, dependsTitle}) {
			title.setFont(PartButton.font(Font.BOLD, 13));
			title.setForeground(palette.text());
		}
		legend.setFont(PartButton.font(Font.PLAIN, 12));
		legend.setForeground(palette.mutedText());
		legend.setIconTextGap(UIScale.scale(6));
		for (Choice each : all) {
			each.setFont(PartButton.font(Font.PLAIN, 13));
		}
		JComponent[] parts = {statesTitle, bars, legend, sentence, clickName, knowTitle, choices, knowHint, dependsLine, parents, noParents, below};
		int[] spaces = {8, 4, 6, 8, 10, 22, 4, 8, 22, 4, 4, 22};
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
