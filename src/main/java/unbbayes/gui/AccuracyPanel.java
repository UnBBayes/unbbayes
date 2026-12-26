package unbbayes.gui;

import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Insets;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;
import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.function.IntFunction;
import java.util.function.Predicate;
import java.util.stream.Collectors;

import javax.swing.BorderFactory;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextArea;
import javax.swing.JTextField;

import com.formdev.flatlaf.util.UIScale;

import unbbayes.actions.NumberOrStates;
import unbbayes.draw.CanvasPalette;
import unbbayes.prs.Node;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.bn.numeric.NumericPart;
import unbbayes.prs.bn.numeric.NumericTables;

/**
 * In how many steps UnBBayes calculates a number (issue #2804, design page "Numeric nodes", <i>Accuracy</i>). Nobody has to open it.
 * <p>
 * The network never has a table that is too large: a number of steps that would make one is refused. It stays in the field, marked,
 * while the panel is shown, and the network keeps the steps it had.
 */
final class AccuracyPanel extends JPanel {

	private static final long serialVersionUID = 1L;

	/** Each step is a state in the lists of the window, so far more would only make it slow. A file can have more. */
	static final int MOST = 1000;

	private final transient ProbabilisticNode node;
	/** makes the change, and gives null or why nothing was changed */
	private final transient IntFunction<String> change;
	/** whether a node with a table of its own can get lines with limits, which don't hold the steps */
	private final transient Predicate<Node> canHaveLimits;
	private final JLabel title = new JLabel(" ");
	private final JTextField steps = new JTextField(5);
	private final JTextArea sentence = new JTextArea(" ");
	/** what the field showed when nothing was typed yet */
	private String shown;

	AccuracyPanel(ProbabilisticNode node, IntFunction<String> change, Predicate<Node> canHaveLimits) {
		super(new BorderLayout());
		this.node = node;
		this.change = change;
		this.canHaveLimits = canHaveLimits;
		title.setName("accuracyTitle");
		steps.setName("steps");
		steps.addActionListener(e -> commit());
		steps.addFocusListener(new FocusAdapter() {
			@Override
			public void focusLost(FocusEvent e) {
				if (!e.isTemporary()) { // another program came to the front
					commit();
				}
			}
		});
		sentence.setName("accuracySentence");
		sentence.setEditable(false);
		sentence.setFocusable(false);
		sentence.setOpaque(false);
		sentence.setMargin(new Insets(0, 0, 0, 0)); // it starts where the title does
		sentence.setLineWrap(true);
		sentence.setWrapStyleWord(true);
		sentence.setFont(title.getFont());
		sentence.addComponentListener(new ComponentAdapter() {
			@Override
			public void componentResized(ComponentEvent e) {
				revalidate(); // its height comes from its width
			}
		});
		JLabel name = new JLabel(DistributionPanel.word("accuracySteps"));
		name.setLabelFor(steps);
		JPanel row = new JPanel(new FlowLayout(FlowLayout.LEADING, 0, 0));
		row.setBorder(BorderFactory.createEmptyBorder(UIScale.scale(6), 0, UIScale.scale(6), 0));
		name.setBorder(BorderFactory.createEmptyBorder(0, 0, 0, UIScale.scale(8)));
		row.add(name);
		row.add(steps);
		JPanel all = new JPanel(new BorderLayout());
		all.setBorder(BorderFactory.createEmptyBorder(UIScale.scale(4), UIScale.scale(8), UIScale.scale(4), UIScale.scale(8)));
		all.add(title, BorderLayout.PAGE_START);
		all.add(row, BorderLayout.CENTER);
		all.add(sentence, BorderLayout.PAGE_END);
		add(all, BorderLayout.PAGE_START);
		showSteps();
	}

	/** Shows what the network has now. */
	void showSteps() {
		NumericPart part = node.getNumericPart();
		if (part == null || part.getEdges() == null) {
			return; // it has states since then
		}
		List<Node> holding = node.getChildren().stream().filter(child -> NumberOrStates.depends(child, node)).collect(Collectors.toList());
		boolean shares = NumberOrStates.hasShares(node);
		int now = part.getEdges().getBinCount();
		shown = String.valueOf(shares ? now : part.getWantedBins());
		steps.setText(shown);
		steps.setEnabled(holding.isEmpty() && !shares);
		List<String> texts = new ArrayList<String>();
		if (shares) {
			texts.add(GraphPane.text("accuracyShares", node.getName()));
		} else if (!holding.isEmpty()) {
			String names = NumberEditing.together(holding.stream().map(Node::getName).collect(Collectors.toList()));
			texts.add(GraphPane.text(holding.size() == 1 ? "accuracyHeldByOne" : "accuracyHeldBySeveral", names));
			if (holding.stream().allMatch(canHaveLimits)) {
				texts.add(holding.size() == 1 ? GraphPane.text("accuracyFreeOne", names) : DistributionPanel.word("accuracyFreeSeveral"));
			}
		} else {
			texts.add(DistributionPanel.word("accuracyRuler")); // what to do with the field, where it can change
		}
		if (!shares && now != part.getWantedBins()) {
			texts.add(GraphPane.text(now > part.getWantedBins() ? "accuracyMore" : "accuracyFewer", node.getName(), String.valueOf(now)));
		}
		int size = node.getProbabilityFunction().tableSize();
		say(size == 1 ? DistributionPanel.word("accuracySizeOne") : GraphPane.text("accuracySize", NumberFormat.getIntegerInstance().format(size)), false,
				String.join(" ", texts));
	}

	/** Applies the number that was typed, if it is another one. */
	void commit() {
		String typed = steps.getText().trim();
		if (!steps.isEnabled() || typed.equals(shown)) {
			return;
		}
		shown = typed; // it isn't tried twice, for example when the focus leaves after Enter
		int wanted = typed.matches("[0-9]{1,9}") ? Integer.parseInt(typed) : 0;
		String wrong = wanted > 0 && wanted <= MOST ? change.apply(wanted)
				: GraphPane.text("accuracyTypeSteps", String.valueOf(MOST));
		if (wrong == null) {
			showSteps();
		} else {
			String still = GraphPane.text("accuracyStill", node.getName(), String.valueOf(node.getNumericPart().getEdges().getBinCount()));
			int fit = getMostThatFit();
			say("! " + wrong, true, wanted > fit && wanted <= MOST ? still + " " + GraphPane.text("accuracyFit", String.valueOf(fit)) : still);
		}
	}

	/** @return with how many steps this node's table and those below it are within the limit; each has the same size for every step */
	private int getMostThatFit() {
		double now = node.getNumericPart().getEdges().getBinCount();
		double largest = node.getProbabilityFunction().tableSize() / now;
		for (Node child : node.getChildren()) {
			if (child instanceof ProbabilisticNode) {
				largest = Math.max(largest, ((ProbabilisticNode) child).getProbabilityFunction().tableSize() / now);
			}
		}
		return (int) Math.min(MOST, Math.floor(NumericTables.getMaxCells() / largest));
	}

	private void say(String about, boolean wrong, String more) {
		title.setText(about);
		title.setToolTipText(wrong ? about : null); // whole, also where a narrow window cuts the line
		title.getAccessibleContext().setAccessibleName(about.replaceFirst("^! ", ""));
		title.setForeground(wrong ? CanvasPalette.current().warning() : null); // null is the colour of the panel
		title.setFont(getFont().deriveFont(wrong ? Font.BOLD : Font.PLAIN));
		steps.putClientProperty("JComponent.outline", wrong ? CanvasPalette.current().warning() : null);
		steps.setToolTipText(wrong ? about.substring(2) : null);
		sentence.setText(more);
	}
}
