package unbbayes.gui.mebn.editor;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Container;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.KeyboardFocusManager;
import java.awt.Toolkit;
import java.awt.Window;
import java.awt.datatransfer.StringSelection;
import java.awt.event.ActionEvent;
import java.awt.event.KeyEvent;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.stream.Collectors;

import javax.swing.AbstractAction;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.KeyStroke;
import javax.swing.SwingConstants;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.TableCellRenderer;
import javax.swing.table.TableColumn;

import com.formdev.flatlaf.util.UIScale;

import unbbayes.prs.mebn.entity.NumberEntity;
import unbbayes.draw.CanvasPalette;
import unbbayes.prs.bn.numeric.NumericType;
import unbbayes.prs.mebn.RandomVariableFinding;
import unbbayes.prs.mebn.kb.FindingsLoad;
import unbbayes.prs.mebn.kb.FindingsLoad.Choice;
import unbbayes.prs.mebn.kb.FindingsLoad.Difference;
import unbbayes.prs.mebn.kb.FindingsLoad.Problem;

/**
 * The two dialogs of a load that doesn't fit the model (#3388): the question which values win, before anything is loaded, and the
 * list of what wasn't loaded, after it. Esc closes both; in the question that is <i>Cancel</i>.
 */
final class LoadDialog extends JDialog {

	private static final long serialVersionUID = 1L;

	/** The least width of the texts and the table, and the most rows that show without scrolling. */
	private static final int WIDTH = 500, ROWS = 8;
	/** The space around the content, and beside the text of a cell. */
	private static final int EDGE = 18, CELL_EDGE = 12;

	private Choice choice;

	private LoadDialog(Window owner, String title, String name) {
		super(owner, title, ModalityType.APPLICATION_MODAL);
		setName(name);
		setDefaultCloseOperation(HIDE_ON_CLOSE);
		getRootPane().getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW).put(KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0), "cancel");
		getRootPane().getActionMap().put("cancel", new AbstractAction() {

			private static final long serialVersionUID = 1L;

			@Override
			public void actionPerformed(ActionEvent e) {
				setVisible(false);
			}
		});
	}

	/** @param source the file's name; null for a knowledge base that isn't in a file */
	static LoadDialog question(Window owner, Words words, Evidence evidence, FindingsLoad load, String source) {
		LoadDialog dialog = new LoadDialog(owner, words.get("loadEvidence").replace("\u2026", ""), "loadQuestion");
		List<Difference> differences = load.getDifferences();
		String title = words.count("clash", differences.size());
		int others = load.countObservations() - differences.size();
		String question = words.get("clashQuestion");
		if (others > 0 && source != null) {
			question += " " + (others == 1 ? words.get("clashOthersOne", source) : words.get("clashOthersMany", others, source));
		}
		List<String[]> rows = new ArrayList<String[]>();
		List<String[]> tips = new ArrayList<String[]>();
		for (Difference difference : differences) {
			RandomVariableFinding here = difference.getHere();
			rows.add(new String[] {here.getNode().getName() + "(" + Evidence.about(here) + ")", evidence.valueOf(here),
					evidence.valueOf(difference.getRead())});
			tips.add(new String[] {null, Evidence.isUncertain(here) ? evidence.numbersOf(here) : null, null});
		}
		JTable table = table("clashes", rows, tips, words.get("observation"), words.get("hereNow"), words.get("inTheFile"));
		table.getAccessibleContext().setAccessibleName(title);
		JButton keep = dialog.answer("keepHere", words.get("keepHere"), Choice.KEEP);
		Look.primary(keep);
		dialog.getRootPane().setDefaultButton(keep);
		dialog.fill(title, question, table, words.get("clashWarning"), dialog.answer("cancel", words.get("cancel"), null),
				dialog.answer("useFile", words.get("useFile"), Choice.REPLACE), keep);
		keep.requestFocusInWindow();
		return dialog;
	}

	/**
	 * @param title what the list is about
	 * @param copy  gets the list as text, a line for each row, when <i>Copy</i> is pressed
	 */
	static LoadDialog problems(Window owner, Words words, List<Problem> problems, String title, Consumer<String> copy) {
		LoadDialog dialog = new LoadDialog(owner, title, "loadProblems");
		boolean lines = problems.stream().anyMatch(problem -> !problem.getLines().isEmpty());
		List<String[]> rows = new ArrayList<String[]>();
		for (Problem problem : problems) {
			String line = problem.getLines().stream().map(String::valueOf).collect(Collectors.joining(", "));
			String text = text(words, problem);
			rows.add(lines ? new String[] {line, text} : new String[] {text});
		}
		JTable table = lines ? table("problems", rows, null, words.get("fileLine"), words.get("observationAndReason"))
				: table("problems", rows, null, words.get("observationAndReason"));
		table.getAccessibleContext().setAccessibleName(title);
		JButton copyAll = Look.button("copy", words.get("copy"), null);
		copyAll.addActionListener(e -> copy.accept(
				rows.stream().map(row -> String.join("\t", row)).collect(Collectors.joining("\n"))));
		JButton close = dialog.answer("close", words.get("close"), null);
		dialog.getRootPane().setDefaultButton(close);
		dialog.fill(title, null, table, null, copyAll, close);
		return dialog;
	}

	static void copy(String text) {
		Toolkit.getDefaultToolkit().getSystemClipboard().setContents(new StringSelection(text), null);
	}

	/**
	 * @param observation the line, such as "Visits(R1) = 2.5"
	 * @param type        the node's type, such as "Real[-50..150] \u00b0C"
	 * @return what is wrong with the number: it has decimals where only whole numbers go, or it is outside the limits
	 */
	private static String notInType(Words words, String observation, String type) {
		String[] parts = type.split(" ", 2);
		NumericType read = NumericType.parse(parts[0]).withUnit(parts.length > 1 ? parts[1] : null);
		NumberEntity number = NumberEntity.read(observation.substring(observation.lastIndexOf('=') + 1).trim());
		if (read.isWhole() && number != null && number.getValue() != Math.rint(number.getValue())) {
			return words.get("notWhole", observation);
		}
		return words.get("notInType", observation, NumberEdits.rangeOf(read, words));
	}

	/** @return a problem in the editor's words */
	private static String text(Words words, Problem problem) {
		List<Object> parts = new ArrayList<Object>();
		parts.add(problem.getObservation());
		parts.addAll(problem.getDetails());
		switch (problem.getReason()) {
		case NOT_A_STATE:
			return words.get("notAState", parts.toArray());
		case NOT_A_NUMBER:
			return words.get("notANumber", parts.toArray());
		case NOT_IN_TYPE:
			return notInType(words, problem.getObservation(), problem.getDetails().get(0));
		case WRONG_TYPE:
			return words.get("wrongType", parts.toArray());
		case NO_NODE:
			return words.get("noSuchNode", parts.toArray());
		case ARGUMENTS:
			return words.get("1".equals(problem.getDetails().get(1)) ? "wrongArgumentsOne" : "wrongArgumentsMany", parts.toArray());
		case TWO_VALUES:
			return words.get("twoValues", parts.toArray());
		case REFUSED:
			return words.get("valueRefused", parts.toArray());
		case REFUSED_NAME:
			return words.get("nameRefused", parts.toArray());
		case NOT_READ:
			return words.get("notRead", parts.toArray());
		case SAME_NAME:
			return words.get("sameName", parts.toArray());
		case CANT_BE_ASKED:
			return words.get("cantBeAsked", parts.toArray());
		case VARIABLE:
			return words.get("variableLine", parts.toArray());
		default:
			return words.get("notDeclared", parts.toArray());
		}
	}

	/** @return what was chosen; null for <i>Cancel</i> */
	Choice getChoice() {
		return choice;
	}

	private JButton answer(String name, String word, Choice answer) {
		JButton button = Look.button(name, word, null);
		button.addActionListener(e -> {
			choice = answer;
			setVisible(false);
		});
		return button;
	}

	private void fill(String title, String text, JTable table, String warning, JButton first, JButton... others) {
		JPanel content = new JPanel();
		content.setLayout(new BoxLayout(content, BoxLayout.Y_AXIS));
		int edge = UIScale.scale(EDGE);
		int width = fit(table, getOwner());
		content.setBorder(BorderFactory.createEmptyBorder(edge, edge, edge, edge));
		JLabel heading = Look.plain(title);
		Look.theme(heading, Font.BOLD, 1, false);
		heading.setAlignmentX(LEFT_ALIGNMENT);
		content.add(heading);
		content.add(Box.createVerticalStrut(UIScale.scale(8)));
		if (text != null) {
			content.add(wrapped(text, width));
			content.add(Box.createVerticalStrut(UIScale.scale(12)));
		}
		JScrollPane scroll = new JScrollPane(table);
		scroll.setAlignmentX(LEFT_ALIGNMENT);
		content.add(scroll);
		if (warning != null) {
			content.add(Box.createVerticalStrut(UIScale.scale(12)));
			content.add(wrapped(warning, width));
		}
		content.add(Box.createVerticalStrut(UIScale.scale(18)));
		JPanel buttons = new JPanel();
		buttons.setLayout(new BoxLayout(buttons, BoxLayout.X_AXIS));
		buttons.setAlignmentX(LEFT_ALIGNMENT);
		buttons.add(first);
		buttons.add(Box.createHorizontalGlue());
		for (JButton other : others) {
			buttons.add(Box.createHorizontalStrut(UIScale.scale(8)));
			buttons.add(other);
		}
		content.add(buttons);
		// a screen reader says the texts when the dialog opens
		getAccessibleContext().setAccessibleDescription((text == null ? title : title + ". " + text) + (warning == null ? "" : " " + warning));
		Container pane = getContentPane();
		pane.setLayout(new BorderLayout());
		pane.add(content, BorderLayout.CENTER);
		pack();
		setLocationRelativeTo(getOwner());
	}

	/**
	 * Makes the columns as wide as their longest text, up to the width of the window: a reason that is cut says little.
	 *
	 * @return the table's width
	 */
	private static int fit(JTable table, Window window) {
		int width = 0;
		for (int column = 0; column < table.getColumnCount(); column++) {
			TableColumn one = table.getColumnModel().getColumn(column);
			int longest = table.getTableHeader().getDefaultRenderer()
					.getTableCellRendererComponent(table, one.getHeaderValue(), false, false, -1, column).getPreferredSize().width;
			for (int row = 0; row < table.getRowCount(); row++) {
				longest = Math.max(longest, table.prepareRenderer(table.getCellRenderer(row, column), row, column).getPreferredSize().width);
			}
			one.setPreferredWidth(longest + 1); // with the line between the columns
			width += longest + 1;
		}
		width += UIScale.scale(16); // a scroll bar, if there are many rows
		int most = window == null ? Integer.MAX_VALUE : window.getWidth() - 2 * UIScale.scale(EDGE) - UIScale.scale(8);
		width = Math.max(UIScale.scale(WIDTH), Math.min(width, most));
		table.setPreferredScrollableViewportSize(new Dimension(width, table.getRowHeight() * Math.min(ROWS, table.getRowCount())));
		return width;
	}

	private static JTextArea wrapped(String text, int width) {
		JTextArea area = Look.wrapped(text);
		Look.theme(area, Font.PLAIN, 0, true);
		area.setAlignmentX(LEFT_ALIGNMENT);
		area.setSize(width, Short.MAX_VALUE); // now it knows how many lines it needs
		area.setPreferredSize(new Dimension(width, area.getPreferredSize().height));
		return area;
	}

	/** @param tips the tooltips of the cells, or null; a cell without one gives its text if it is cut */
	private static JTable table(String name, List<String[]> rows, List<String[]> tips, String... columns) {
		JTable table = new JTable(new DefaultTableModel(rows.toArray(new String[0][]), columns) {

			private static final long serialVersionUID = 1L;

			@Override
			public boolean isCellEditable(int row, int column) {
				return false;
			}
		});
		table.setName(name);
		table.setRowHeight(UIScale.scale(26));
		table.setShowHorizontalLines(true);
		table.setGridColor(CanvasPalette.current().divider());
		table.getTableHeader().setReorderingAllowed(false);
		// Tab goes on to the buttons, not from cell to cell; the arrow keys move in the table
		table.setFocusTraversalKeys(KeyboardFocusManager.FORWARD_TRAVERSAL_KEYS, null);
		table.setFocusTraversalKeys(KeyboardFocusManager.BACKWARD_TRAVERSAL_KEYS, null);
		TableCellRenderer header = table.getTableHeader().getDefaultRenderer();
		table.getTableHeader().setDefaultRenderer((in, value, selected, focus, row, column) -> {
			JLabel label = (JLabel) header.getTableCellRendererComponent(in, value, selected, focus, row, column);
			label.setHorizontalAlignment(SwingConstants.LEADING);
			label.setFont(label.getFont().deriveFont(Font.BOLD));
			label.setBorder(BorderFactory.createEmptyBorder(UIScale.scale(5), UIScale.scale(CELL_EDGE), UIScale.scale(5), UIScale.scale(4)));
			return label;
		});
		table.setDefaultRenderer(Object.class, new DefaultTableCellRenderer() {

			private static final long serialVersionUID = 1L;

			{
				putClientProperty("html.disable", Boolean.TRUE); // a name from a file is text
			}

			@Override
			public Component getTableCellRendererComponent(JTable in, Object value, boolean selected, boolean focus, int row, int column) {
				super.getTableCellRendererComponent(in, value, selected, false, row, column);
				setBorder(BorderFactory.createEmptyBorder(0, UIScale.scale(CELL_EDGE), 0, UIScale.scale(4)));
				String tip = tips == null ? null : tips.get(row)[column];
				boolean cut = getPreferredSize().width > in.getColumnModel().getColumn(column).getWidth();
				setToolTipText(tip != null ? tip : cut ? String.valueOf(value) : null);
				return this;
			}
		});
		return table;
	}
}
