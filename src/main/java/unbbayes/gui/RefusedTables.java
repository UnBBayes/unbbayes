package unbbayes.gui;

import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.Node;
import unbbayes.prs.INode;
import java.util.ArrayList;
import java.awt.Component;
import java.util.Arrays;
import java.util.List;
import java.util.ResourceBundle;

import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JOptionPane;
import javax.swing.JTextPane;
import javax.swing.text.BadLocationException;
import javax.swing.text.SimpleAttributeSet;
import javax.swing.text.StyleConstants;
import javax.swing.text.StyledDocument;

import unbbayes.gui.resources.GuiResources;
import unbbayes.prs.bn.TableCheck;
import unbbayes.prs.bn.TablesRefusedException;
import unbbayes.util.Debug;
import unbbayes.util.ResourceController;

/**
 * What the user reads when compiling refuses a table (#4250): which column it is, and two ways on. One shows it. The other makes
 * all refused columns add up to 1, as one <i>Undo</i> step, and compiles again; it isn't offered when a cell has a negative number
 * or none, because only the user knows the right one.
 */
class RefusedTables {

	/** Marks a name inside a sentence, so that it is shown in bold. A name is always text, never markup. */
	private static final String BOLD = "\u0001";
	private static final String PLAIN = "\u0002";
	private static final int WIDTH = 440;

	/** Shows the message. */
	interface Question {
		/**
		 * @param message both paragraphs
		 * @param buttons the first is the default; a Mac shows them from right to left
		 * @return the number of the button that was pressed, or -1 if the message was only closed
		 */
		int ask(Component parent, String title, JComponent message, String text, List<String> buttons);
	}

	private final NetworkWindow window;
	private final ResourceBundle resource = ResourceController.newInstance().getBundle(GuiResources.class.getName());
	private Question question = RefusedTables::showDialog;

	RefusedTables(NetworkWindow window) {
		this.window = window;
	}

	/** For tests: a dialog waits for a click. */
	void setQuestion(Question question) {
		this.question = question;
	}

	/** Shows the message, and does what the user chooses. */
	void ask(TablesRefusedException refused) {
		if (window.isClosed() || openWrongTable(refused)) {
			return;
		}
		String text = firstParagraph(refused) + "\n\n" + secondParagraph(refused);
		int columns = refused.getColumns().size();
		List<String> buttons = refused.canBeScaled()
				? Arrays.asList(resource.getString("refusedShow"), resource.getString(columns == 1 ? "refusedScaleOne" : "refusedScaleMany"))
				: Arrays.asList(resource.getString("refusedShow"));
		int answer = question.ask(window, refused.getTitle(), message(refused.getTitle(), text), text.replace(BOLD, "").replace(PLAIN, ""), buttons);
		if (answer == 0) {
			window.getGraphPane().selectAndShow(refused.getNamed().getNode());
			window.getNetWindowEdition().showColumn(refused.getNamed().getIndex());
		} else if (answer == 1) {
			scaleAndCompile(refused);
		}
	}

	/**
	 * In the new window there is no message: the table with the first wrong column opens under the canvas, and marks what is wrong
	 * (#2987).
	 *
	 * @return false in today's window, which asks
	 */
	private boolean openWrongTable(TablesRefusedException refused) {
		if (window.getNetWindowEdition().getTableDock() == null) {
			return false; // today's window: nothing is selected before the user answers
		}
		window.getGraphPane().selectAndShow(refused.getNamed().getNode());
		if (!window.openTable(refused.getNamed().getNode())) {
			return false;
		}
		window.getNetWindowEdition().showColumn(refused.getNamed().getIndex());
		showLine(refused);
		return true;
	}

	/** The line above the canvas says why the network didn't compile, and has the way out where there is one. */
	private void showLine(TablesRefusedException refused) {
		int columns = refused.getColumns().size();
		int tables = refused.getNodes().size();
		String text = !refused.canBeScaled() ? resource.getString("refusedLineCorrect")
				: tables > 1 ? GraphPane.text("refusedLineTables", columns, tables) : refused.getTitle();
		String button = null;
		String does = null;
		if (refused.canBeScaled()) {
			button = resource.getString(columns == 1 ? "refusedScaleOne" : "refusedScaleMany");
			does = whatScalingDoes(refused);
		}
		List<Object> found = lookAtNetwork();
		window.getNetWindowEdition().getTableDock().showRefusal(text, button, does, () -> scaleAndCompile(refused),
				() -> found.equals(lookAtNetwork()));
	}

	/** @return what of the network decides whether it can be compiled: the nodes, their states, parents and numbers */
	private List<Object> lookAtNetwork() {
		List<Object> ret = new ArrayList<Object>();
		for (Node node : window.getSingleEntityNetwork().getNodes()) {
			ret.add(System.identityHashCode(node));
			ret.add(node.getStatesSize());
			for (INode parent : node.getParentNodes()) {
				ret.add(System.identityHashCode(parent));
			}
			if (node instanceof ProbabilisticNode) {
				PotentialTable table = ((ProbabilisticNode) node).getProbabilityFunction();
				for (int i = 0; i < table.tableSize(); i++) {
					ret.add(table.getValue(i));
				}
			}
		}
		return ret;
	}

	/** Repairs the columns that are wrong now, which may be others than the ones that the refusal named, and compiles. */
	private void scaleAndCompile(TablesRefusedException refused) {
		List<TableCheck.Column> wrong = new ArrayList<TableCheck.Column>();
		for (Node node : window.getSingleEntityNetwork().getNodes()) {
			if (refused.getNodes().stream().anyMatch(named -> named == node)) {
				wrong.addAll(TableCheck.wrongColumnsOf(((ProbabilisticNode) node).getProbabilityFunction()));
			}
		}
		if (!wrong.isEmpty() && wrong.stream().allMatch(column -> column.getKind().canBeScaled())) {
			window.getGraphPane().makeColumnsAddUpTo1(wrong);
		}
		window.getNetWindowEdition().getBtnCompile().doClick();
	}

	private String firstParagraph(TablesRefusedException refused) {
		int columns = refused.getColumns().size();
		int tables = refused.getNodes().size();
		String sentence = refused.getSentence(BOLD, PLAIN);
		return columns == 1 ? sentence
				: sentence + " " + (tables == 1 ? GraphPane.text("refusedInTable", columns) : GraphPane.text("refusedInAll", columns, tables));
	}

	private String secondParagraph(TablesRefusedException refused) {
		if (!refused.canBeScaled()) {
			return resource.getString(refused.getColumns().size() == 1 ? "refusedOnlyCorrect"
					: refused.getNodes().size() == 1 ? "refusedOnlyCorrectMany" : "refusedOnlyCorrectTables");
		}
		if (zeros(refused) == refused.getColumns().size()) {
			return resource.getString("refusedAllZeros");
		}
		return resource.getString("refusedCorrect") + " " + whatScalingDoes(refused);
	}

	private static int zeros(TablesRefusedException refused) {
		int zeros = 0;
		for (TableCheck.Column column : refused.getColumns()) {
			zeros += column.getKind() == TableCheck.Kind.ZEROS ? 1 : 0;
		}
		return zeros;
	}

	/** What the button that repairs the columns does: it divides, it fills a column of zeros, and Undo takes it back. */
	private String whatScalingDoes(TablesRefusedException refused) {
		int columns = refused.getColumns().size();
		int zeros = zeros(refused);
		if (zeros == columns) {
			return resource.getString("refusedAllZeros");
		}
		StringBuilder ret = new StringBuilder(resource.getString(columns == 1 ? "refusedDivideOne" : "refusedDivideMany"));
		if (zeros > 0) {
			ret.append(' ').append(resource.getString("refusedZeros"));
		}
		return ret.append(' ').append(resource.getString("refusedUndo")).toString();
	}

	/** The title stands in the message too, because it is easy to miss in the title bar. */
	private static JComponent message(String title, String text) {
		JTextPane ret = new JTextPane();
		StyledDocument document = ret.getStyledDocument();
		SimpleAttributeSet bold = new SimpleAttributeSet();
		StyleConstants.setBold(bold, true);
		SimpleAttributeSet heading = new SimpleAttributeSet(bold);
		StyleConstants.setFontSize(heading, ret.getFont().getSize() + 3);
		try {
			document.insertString(0, title + "\n\n", heading);
			for (String part : text.split(BOLD)) {
				int end = part.indexOf(PLAIN);
				document.insertString(document.getLength(), part.substring(0, Math.max(end, 0)), bold);
				document.insertString(document.getLength(), part.substring(end + 1), null);
			}
		} catch (BadLocationException e) {
			throw new IllegalStateException(e); // it is always the end of the text
		}
		ret.setEditable(false);
		ret.setFocusable(false);
		ret.setOpaque(false);
		ret.setBorder(null);
		ret.setSize(WIDTH, Short.MAX_VALUE); // so that the lines break, and the height is the one they need
		ret.setPreferredSize(new java.awt.Dimension(WIDTH, ret.getPreferredSize().height));
		return ret;
	}

	private static int showDialog(Component parent, String title, JComponent message, String text, List<String> buttons) {
		JOptionPane pane = new JOptionPane(message, JOptionPane.WARNING_MESSAGE, JOptionPane.DEFAULT_OPTION, null, buttons.toArray(),
				buttons.get(0));
		JDialog dialog = pane.createDialog(parent, title);
		dialog.getAccessibleContext().setAccessibleDescription(text); // a screen reader reads it with the title
		dialog.setVisible(true);
		dialog.dispose();
		Debug.println(RefusedTables.class, "The user chose " + pane.getValue());
		return buttons.indexOf(pane.getValue());
	}
}
