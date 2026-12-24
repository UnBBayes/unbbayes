package unbbayes.gui.mebn.editor;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Container;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.util.List;
import java.util.function.Consumer;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollBar;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;

import com.formdev.flatlaf.util.UIScale;

import unbbayes.prs.Node;
import unbbayes.prs.mebn.ssbn.NewProbabilities;
import unbbayes.util.PercentText;

/** What <i>Beliefs</i> says about nodes that didn't end on the probabilities that the user gave them (#3482). It shows an answer and changes nothing. */
final class MissedNumbers {

	/** A name with more letters is cut in the middle, where the start and the entities at the end still tell which node it is. */
	private static final int LONGEST_NAME = 48;

	/** A link has room for its focus ring on the left: the text below it starts at the same place. */
	private static final int LINK_INDENT = 3;

	private final Words words;
	private final PercentText percent;

	/** @param percent writes a probability of the answer */
	MissedNumbers(Words words, PercentText percent) {
		this.words = words;
		this.percent = percent;
	}

	/** @return the name, cut in the middle if it is long */
	static String shorter(String name) {
		int half = LONGEST_NAME / 2;
		return name.length() <= LONGEST_NAME ? name : name.substring(0, half) + "\u2026" + name.substring(name.length() - half + 1);
	}

	private String given(NewProbabilities numbers, int state) {
		return words.percent(Math.round(numbers.getGiven(state) * 1e6) / 1e4); // 0.2f is 0.200000003
	}

	/** @return the sentence about one node, with the state that is farthest from its number */
	String about(NewProbabilities numbers, String name) {
		int state = numbers.getFarthestState();
		return words.get("missedOne", name, numbers.getStateName(state), given(numbers, state), percent.format(numbers.getInAnswer(state)));
	}

	/**
	 * @param missed the largest difference first; not empty
	 * @return the line above the network
	 */
	String line(List<NewProbabilities> missed, String nameOfFirst) {
		NewProbabilities first = missed.get(0);
		int state = first.getFarthestState();
		return missed.size() == 1 ? about(first, shorter(nameOfFirst))
				: words.get("missedMany", missed.size(), shorter(nameOfFirst), first.getStateName(state), given(first, state),
						percent.format(first.getInAnswer(state)));
	}

	/**
	 * @param answer names the nodes
	 * @param choose gets the node whose name was clicked
	 * @return the list behind <b>Show</b>: a part for each node, with all of its states
	 */
	JComponent list(List<NewProbabilities> missed, Answer answer, Consumer<Node> choose) {
		JPanel rows = new JPanel(new GridBagLayout());
		rows.setName("missedList");
		GridBagConstraints at = new GridBagConstraints();
		at.gridy = 0;
		for (NewProbabilities numbers : missed) {
			Node node = (Node) numbers.getNode();
			String full = answer.nameOf(node);
			JButton name = Look.link("missedNode", shorter(full));
			name.setToolTipText(shorter(full).equals(full) ? null : full);
			name.getAccessibleContext().setAccessibleName(full);
			name.addActionListener(e -> choose.accept(node));
			at.gridx = 0;
			at.gridwidth = 3;
			at.weightx = 1;
			at.anchor = GridBagConstraints.LINE_START;
			at.insets = new Insets(UIScale.scale(at.gridy == 0 ? 0 : 18), 0, UIScale.scale(4), 0);
			rows.add(name, at);
			at.gridwidth = 1;
			at.gridy++;
			addRow(rows, at, Font.PLAIN, true, words.get("missedState"), words.get("missedGiven"), words.get("missedInAnswer"));
			for (int state : answer.statesOf(node)) {
				addRow(rows, at, numbers.isMissed(state) ? Font.BOLD : Font.PLAIN, false, numbers.getStateName(state), given(numbers, state),
						percent.format(numbers.getInAnswer(state)));
			}
		}
		JPanel top = new JPanel(new BorderLayout());
		top.add(rows, BorderLayout.NORTH); // it doesn't grow with the window
		top.setBorder(BorderFactory.createEmptyBorder(0, 0, 0, UIScale.scale(16)));
		JScrollPane scroll = new JScrollPane(top);
		scroll.setBorder(BorderFactory.createEmptyBorder());
		scroll.getVerticalScrollBar().setUnitIncrement(UIScale.scale(16));
		JTextArea why = Look.wrapped(words.get("missedWhy"));
		why.setName("missedWhy");
		Look.theme(why, Font.PLAIN, 0, true);
		why.setBorder(BorderFactory.createEmptyBorder(UIScale.scale(12), UIScale.scale(LINK_INDENT), 0, 0));
		int wide = UIScale.scale(440);
		why.setSize(wide, Short.MAX_VALUE); // text that wraps knows its height only for a width
		JPanel content = new JPanel(new BorderLayout());
		content.setBorder(BorderFactory.createEmptyBorder(UIScale.scale(16), UIScale.scale(16), UIScale.scale(16), UIScale.scale(16)));
		content.add(scroll, BorderLayout.CENTER);
		content.add(why, BorderLayout.SOUTH);
		int high = Math.min(top.getPreferredSize().height, UIScale.scale(360)) + why.getPreferredSize().height + UIScale.scale(36);
		content.setPreferredSize(new Dimension(wide + UIScale.scale(32), high));
		return content;
	}

	/** @return the vertical scroll bar of what {@link #list} gave */
	static JScrollBar scrollBarOf(Component list) {
		return ((JScrollPane) ((BorderLayout) ((Container) list).getLayout()).getLayoutComponent(BorderLayout.CENTER)).getVerticalScrollBar();
	}

	private static void addRow(JPanel rows, GridBagConstraints at, int style, boolean muted, String... cells) {
		for (int i = 0; i < cells.length; i++) {
			JLabel cell = Look.plain(cells[i]);
			Look.theme(cell, style, 0, muted);
			at.gridx = i;
			at.weightx = i == 0 ? 1 : 0;
			at.anchor = i == 0 ? GridBagConstraints.LINE_START : GridBagConstraints.LINE_END;
			at.insets = new Insets(UIScale.scale(3), UIScale.scale(i == 0 ? LINK_INDENT : 24), UIScale.scale(3), 0);
			rows.add(cell, at);
		}
		at.gridy++;
	}
}
