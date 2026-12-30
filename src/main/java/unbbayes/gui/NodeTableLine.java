package unbbayes.gui;

import java.awt.Component;
import java.awt.Font;
import java.text.MessageFormat;
import java.util.List;
import java.util.Locale;
import java.util.ResourceBundle;
import java.util.function.Consumer;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextArea;
import javax.swing.SwingUtilities;

import com.formdev.flatlaf.util.UIScale;

import unbbayes.draw.CanvasPalette;
import unbbayes.gui.table.TableNumber;
import unbbayes.prs.Node;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.bn.TableCheck;
import unbbayes.prs.id.UtilityNode;

/**
 * The part of a node's panel about its table (#2986): the size of the table, whether its columns add up to 1 (for a utility, the
 * lowest and the highest value), and <i>Edit table</i>, which opens it under the network. A decision has no numbers, and a node
 * without a table of its own, such as an explanation node, has no such part.
 */
final class NodeTableLine extends JPanel {

	private static final long serialVersionUID = 1L;

	private final ResourceBundle words;
	private final JLabel heading = new JLabel();
	private final JTextArea size = line("tableSize");
	private final JTextArea problem = line("tableProblem");
	private final JButton edit = new JButton();
	private transient Node node;
	private transient Consumer<Node> opener = node -> { };

	NodeTableLine(ResourceBundle words) {
		this.words = words;
		setLayout(new BoxLayout(this, BoxLayout.PAGE_AXIS));
		setOpaque(false);
		setName("tableLine");
		edit.setName("editTable");
		edit.setText(words.getString("nodePanelEditTable"));
		edit.addActionListener(e -> opener.accept(node));
		for (Component part : new Component[] { heading, size, problem, edit }) {
			((javax.swing.JComponent) part).setAlignmentX(Component.LEFT_ALIGNMENT);
		}
		add(heading);
		add(Box.createVerticalStrut(UIScale.scale(6)));
		add(size);
		add(problem);
		add(Box.createVerticalStrut(UIScale.scale(8)));
		add(edit);
		add(Box.createVerticalStrut(UIScale.scale(18)));
	}

	/** @param opener opens the table of a node */
	void setOpener(Consumer<Node> opener) {
		this.opener = opener;
	}

	/** Shows what the table of the node is like now; null or a node without such a table hides this part. */
	void show(Node shown) {
		node = shown;
		boolean utility = shown instanceof UtilityNode;
		PotentialTable table = utility ? ((UtilityNode) shown).getProbabilityFunction()
				: shown != null && shown.getType() == Node.PROBABILISTIC_NODE_TYPE && shown instanceof ProbabilisticNode
						? ((ProbabilisticNode) shown).getProbabilityFunction() : null;
		setVisible(table != null && table.tableSize() > 0 && shown.getStatesSize() > 0);
		if (!isVisible()) {
			return;
		}
		heading.setText(words.getString(utility ? "nodePanelValues" : "nodePanelTable"));
		heading.setFont(PartButton.font(Font.BOLD, 13f));
		int cases = utility ? table.tableSize() : table.tableSize() / shown.getStatesSize();
		String inCases = cases == 1 ? words.getString("nodePanelOneCase")
				: MessageFormat.format(words.getString("nodePanelCases"), cases);
		List<TableCheck.Column> wrong = utility ? java.util.Collections.emptyList() : TableCheck.wrongColumnsOf(table);
		if (utility) {
			float low = table.getValue(0), high = low;
			for (int i = 1; i < table.tableSize(); i++) {
				low = Math.min(low, table.getValue(i));
				high = Math.max(high, table.getValue(i));
			}
			size.setText(table.tableSize() == 1 ? MessageFormat.format(words.getString("nodePanelValuesOne"), number(low))
					: MessageFormat.format(words.getString("nodePanelRange"), inCases, number(low), number(high)));
		} else {
			String addsUp = cases == 1 ? "nodePanelSizeAddsUpOne" : "nodePanelSizeAddsUp"; // one column "adds", many "add"
			size.setText(MessageFormat.format(words.getString(wrong.isEmpty() ? addsUp : "nodePanelSize"),
					shown.getStatesSize(), inCases));
		}
		problem.setVisible(!wrong.isEmpty());
		problem.setForeground(CanvasPalette.current().warning());
		problem.setText(wrong.isEmpty() ? "" : "! " + ModelTableDock.problemText(words, wrong));
		size.setForeground(CanvasPalette.current().mutedText());
	}

	/** A text of this part, which breaks into lines at the width of the panel. */
	private JTextArea line(String name) {
		JTextArea text = new JTextArea() {
			private static final long serialVersionUID = 1L;

			@Override
			public java.awt.Dimension getPreferredSize() {
				java.awt.Container panel = SwingUtilities.getAncestorOfClass(NodePanel.class, this);
				int width = panel == null ? 0 : panel.getWidth() - panel.getInsets().left - panel.getInsets().right;
				if (width > 0) {
					setSize(width, Short.MAX_VALUE);
				}
				return super.getPreferredSize();
			}
		};
		text.setName(name);
		text.setEditable(false);
		text.setFocusable(false);
		text.setOpaque(false);
		text.setLineWrap(true);
		text.setWrapStyleWord(true);
		text.setFont(PartButton.font(Font.PLAIN, 13f));
		text.setBorder(BorderFactory.createEmptyBorder());
		return text;
	}

	private static String number(float value) {
		// as the table writes it: no digit is rounded away, so 0.0004 doesn't read 0
		String exact = TableNumber.exact(value, Locale.getDefault());
		return exact.startsWith("-") ? "\u2212" + exact.substring(1) : exact;
	}
}
