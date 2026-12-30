package unbbayes.gui;

import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.text.MessageFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.ResourceBundle;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JMenuItem;
import javax.swing.JPanel;
import javax.swing.JPopupMenu;
import javax.swing.JScrollPane;
import javax.swing.SwingConstants;

import com.formdev.flatlaf.util.UIScale;

import unbbayes.controller.Observation;
import unbbayes.draw.CanvasPalette;
import unbbayes.draw.NodeBeliefs;
import unbbayes.prs.id.DecisionNode;
import unbbayes.prs.id.DecisionOrder;
import unbbayes.prs.Node;
import unbbayes.prs.bn.TreeVariable;

/**
 * The left column of <i>Beliefs</i> in Core 5.0 (#2989): what is observed, and below it the nodes, each with its most likely state. It takes the
 * place of {@link EvidenceTree}, and of the buttons for that tree, which are now in the menu <i>List</i>.
 */
final class BeliefsList extends JPanel {

	private static final long serialVersionUID = 1L;

	private static final int SIDE = 12;

	private final transient NetworkBeliefs beliefs;
	private final transient NodeBeliefs shown;
	private final transient ResourceBundle words;
	private final JLabel title = new CutLabel();
	private final JLabel count = new JLabel();
	private final WrappedText none = new WrappedText(true);
	private final NodeValueList evidence;
	private final JPanel evidencePart = new SidePanel.Body();
	/** What scrolls above the nodes. */
	private final JPanel top = new SidePanel.Body();
	private final JScrollPane evidenceScroll = new JScrollPane(top, JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED,
			JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
	private final JPanel evidenceHead = new JPanel(new BorderLayout());
	private final NodeListPanel nodes;
	/** The decisions of a network that has some, in a part of their own above the nodes (#2993). */
	private final JPanel decisionsPart = new SidePanel.Body();
	private final JLabel decisionsTitle = new CutLabel();
	private final NodeValueList decisions;
	private final JButton menuButton;

	/** @param shown the numbers of the cards */
	BeliefsList(NetworkBeliefs beliefs, NodeBeliefs shown, BeliefCanvas.ExcludingObserver observer, BeliefCanvas.StateMenu menu,
			ResourceBundle words) {
		super(null);
		this.beliefs = beliefs;
		this.shown = shown;
		this.words = words;
		title.setText(words.getString("evidenceTitle"));
		count.setName("evidenceCount");
		count.setHorizontalAlignment(SwingConstants.RIGHT);
		none.setWords(words.getString("evidenceNone"));
		evidence = new NodeValueList(words);
		evidence.setName("evidence");
		evidence.getAccessibleContext().setAccessibleName(title.getText());
		evidence.setChooser(beliefs::choose);
		evidence.setRemover(node -> beliefs.getSteps().observe((TreeVariable) node, null));

		evidenceHead.setOpaque(false);
		evidenceHead.add(title, BorderLayout.CENTER);
		evidenceHead.add(count, BorderLayout.EAST);
		evidencePart.setOpaque(false);
		evidencePart.add(evidenceHead, BorderLayout.NORTH);
		evidencePart.add(evidence, BorderLayout.CENTER);
		decisionsTitle.setText(words.getString("listDecisions"));
		decisions = new NodeValueList(words);
		decisions.setName("decisions");
		decisions.getAccessibleContext().setAccessibleName(decisionsTitle.getText());
		decisions.setChooser(beliefs::choose);
		// as the rows of the node list: the icon 8 inside the fill, the value 15 before its end
		evidence.setSides(8, 15);
		decisions.setSides(8, 15);
		decisionsTitle.setLabelFor(decisions);
		decisionsPart.setOpaque(false);
		decisionsPart.add(decisionsTitle, BorderLayout.NORTH);
		decisionsPart.add(decisions, BorderLayout.CENTER);
		decisionsPart.setVisible(false);
		top.setOpaque(false);
		top.add(evidencePart, BorderLayout.NORTH);
		top.add(decisionsPart, BorderLayout.SOUTH);
		evidenceScroll.setOpaque(false);
		evidenceScroll.getViewport().setOpaque(false);
		evidenceScroll.getVerticalScrollBar().setUnitIncrement(16);

		nodes = new NodeListPanel(words);
		nodes.setBeliefs(shown, beliefs.getPercentText(), observer, menu);
		nodes.setTexts(shown::getName, this::getMostLikely);
		nodes.addChangeListener(e -> beliefs.choose(nodes.getSelectedNode()));
		menuButton = new JButton(words.getString("modelList"), new ModelHeader.MenuArrow());
		menuButton.setName("listMenu");
		menuButton.setHorizontalTextPosition(SwingConstants.LEADING);
		menuButton.setIconTextGap(UIScale.scale(8));
		MenuClicks.open(menuButton, () -> {
			JPopupMenu list = menu();
			list.addPopupMenuListener(new ModelHeader.Outline(menuButton));
			list.show(menuButton, 0, menuButton.getHeight());
			return list;
		});
		nodes.setTitleButton(menuButton);
		add(evidenceScroll);
		add(nodes);
		look();
	}

	NodeListPanel getNodeList() {
		return nodes;
	}

	NodeValueList getEvidence() {
		return evidence;
	}

	NodeValueList getDecisions() {
		return decisions;
	}

	/** Shows which node is selected, in whichever part has its row. */
	void setSelectedNode(Node node) {
		evidence.setSelected(node);
		decisions.setSelected(node);
		if (nodes.getSelectedNode() != node) {
			nodes.setSelectedNode(node);
		}
	}

	/** @return a new menu <i>List</i> */
	JPopupMenu menu() {
		JPopupMenu menu = new JPopupMenu();
		JLabel heading = new JLabel(words.getString("listOrder"));
		heading.setEnabled(false);
		heading.setBorder(BorderFactory.createEmptyBorder(UIScale.scale(4), UIScale.scale(28), UIScale.scale(4), UIScale.scale(12)));
		menu.add(heading);
		EvidenceTreeOrderControls.fillAsList(menu, words);
		menu.addSeparator();
		ModelHeader.item(menu, "listOpenAll", words, null, () -> nodes.setAllOpen(true));
		ModelHeader.item(menu, "listCloseAll", words, null, () -> nodes.setAllOpen(false));
		return menu;
	}

	/** @return the state and its number, as <i>yes 70.2%</i> */
	private String getMostLikely(Node node) {
		return beliefs.getMostLikelyText(node);
	}

	/** Shows what is observed now, the new numbers, and the order that the user chose. */
	void refresh() {
		Map<TreeVariable, Observation> observations = beliefs.getUpdates().getObservations();
		int waiting = 0;
		for (TreeVariable node : observations.keySet()) {
			waiting += beliefs.getUpdates().isCounted(node) ? 0 : 1;
		}
		boolean allWait = waiting > 0 && waiting == observations.size();
		List<NodeValueList.Row> rows = new ArrayList<NodeValueList.Row>();
		observations.forEach((node, observation) -> {
			boolean counted = beliefs.getUpdates().isCounted(node);
			String names = beliefs.getObservationHint(node, observation), waits = counted ? null : words.getString("evidenceWaits");
			rows.add(new NodeValueList.Row(node, shown.getName(node), beliefs.getObservationText(node, observation),
					names == null || waits == null ? names == null ? waits : names : names + ". " + waits, counted ? NodeValueList.Mark.CHECK : NodeValueList.Mark.WAITS, true, null,
					counted || allWait ? null : words.getString("evidenceNotCounted")));
		});
		evidence.setGroups(rows.isEmpty() ? Collections.<NodeValueList.Group>emptyList()
				: Collections.singletonList(new NodeValueList.Group(null, rows.size(), rows)));
		count.setText(allWait ? MessageFormat.format(words.getString("evidenceNoneCounted"), rows.size()) : String.valueOf(rows.size()));
		none.setWords(words.getString(beliefs.getNodes().stream().anyMatch(node -> node instanceof DecisionNode) ? "evidenceNoneDecisions" : "evidenceNone"));
		if ((none.getParent() != null) != rows.isEmpty()) {
			if (rows.isEmpty()) {
				evidencePart.add(none, BorderLayout.SOUTH);
			} else {
				evidencePart.remove(none);
			}
		}
		boolean onTop = EvidenceTreeOrder.isObservedOnTop();
		showDecisions(onTop, observations);
		nodes.setElsewhere(node -> node instanceof DecisionNode || onTop && observations.containsKey(node), words.getString("listAllObserved"));
		nodes.setObserved(node -> observations.containsKey(node) && beliefs.getUpdates().isCounted((TreeVariable) node));
		nodes.update(EvidenceTreeOrder.sortForList(beliefs.getNodes(), observations::containsKey));
		revalidate();
		repaint();
	}

	/** In the order in which they are taken. A decided one that stands on top, with the evidence, isn't listed twice. */
	private void showDecisions(boolean onTop, Map<TreeVariable, Observation> observations) {
		List<NodeValueList.Row> rows = new ArrayList<NodeValueList.Row>();
		for (DecisionNode node : DecisionOrder.of(beliefs.getNodes()).getDecisions()) {
			boolean observed = observations.containsKey(node);
			if (!(onTop && observed)) {
				rows.add(new NodeValueList.Row(node, shown.getName(node), beliefs.getMostLikelyText(node), shown.getTitleNote(node),
						observed && beliefs.getUpdates().isCounted(node) ? NodeValueList.Mark.TICK : NodeValueList.Mark.NONE, false,
						NodeShape.of(node)));
			}
		}
		decisions.setGroups(rows.isEmpty() ? Collections.<NodeValueList.Group>emptyList()
				: Collections.singletonList(new NodeValueList.Group(null, rows.size(), rows)));
		decisionsPart.setVisible(!rows.isEmpty());
	}

	@Override
	public Dimension getPreferredSize() {
		return new Dimension(UIScale.scale(252), UIScale.scale(400));
	}

	/** Much evidence and many decisions scroll in the upper half, so that the nodes keep the other one. */
	@Override
	public void doLayout() {
		evidencePart.setSize(getWidth(), evidencePart.getHeight()); // the text wraps at this width
		int high = Math.min(top.getPreferredSize().height, getHeight() / 2);
		evidenceScroll.setBounds(0, 0, getWidth(), high);
		nodes.setBounds(0, high, getWidth(), getHeight() - high);
	}

	@Override
	public void updateUI() {
		super.updateUI();
		if (menuButton != null) { // null while the constructor of the superclass calls this
			look();
		}
	}

	private void look() {
		title.setFont(PartButton.font(Font.BOLD, 13));
		count.setFont(PartButton.font(Font.PLAIN, 12));
		evidenceScroll.setBorder(BorderFactory.createEmptyBorder());
		evidenceHead.setBorder(BorderFactory.createEmptyBorder(0, 0, UIScale.scale(8), UIScale.scale(4)));
		evidencePart.setBorder(BorderFactory.createEmptyBorder(UIScale.scale(15), UIScale.scale(SIDE), UIScale.scale(4), UIScale.scale(SIDE)));
		evidence.setBorder(BorderFactory.createEmptyBorder());
		decisionsTitle.setFont(PartButton.font(Font.BOLD, 13));
		decisionsTitle.setBorder(BorderFactory.createEmptyBorder(0, 0, UIScale.scale(8), 0));
		decisionsPart.setBorder(BorderFactory.createEmptyBorder(UIScale.scale(15), UIScale.scale(SIDE), UIScale.scale(4), UIScale.scale(SIDE)));
		decisions.setBorder(BorderFactory.createEmptyBorder());
	}

	@Override
	protected void paintComponent(Graphics g) {
		CanvasPalette palette = CanvasPalette.current();
		title.setForeground(palette.text());
		count.setForeground(palette.mutedText());
		decisionsTitle.setForeground(palette.text());
		g.setColor(palette.nodeFill());
		g.fillRect(0, 0, getWidth(), getHeight());
	}
}
