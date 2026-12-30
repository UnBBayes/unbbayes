package unbbayes.gui.table;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;
import unbbayes.gui.WindowStyle;
import java.awt.*;
import java.awt.event.*;
import javax.swing.*;

import unbbayes.util.Debug;

import java.awt.datatransfer.*;
import java.util.*;
import java.util.List; // not the one of java.awt
import java.util.Locale;

/**
 * ExcelAdapter enables Copy-Paste Clipboard functionality on JTables. The
 * clipboard data format used by the adapter is compatible with the clipboard
 * format used by Excel. This provides for clipboard interoperability between
 * enabled JTables and Excel.
 * From: http://www.javaworld.com/javaworld/javatips/jw-javatip77.html
 */
public class ExcelAdapter implements ActionListener {

	private Clipboard system;

	private StringSelection stsel;

	private JTable jTable1;

	/**
	 * The Excel Adapter is constructed with a JTable on which it enables
	 * Copy-Paste and acts as a Clipboard listener.
	 */
	public ExcelAdapter(JTable myJTable) {
		jTable1 = myJTable;
		KeyStroke copy = KeyStroke.getKeyStroke(KeyEvent.VK_C,
				unbbayes.gui.util.Shortcuts.menuMask(), false); // headless-safe
		// Identifying the copy KeyStroke user can modify this
		// to copy on some other Key combination.
		KeyStroke paste = KeyStroke.getKeyStroke(KeyEvent.VK_V,
				unbbayes.gui.util.Shortcuts.menuMask(), false); // headless-safe
		// Identifying the Paste KeyStroke user can modify this
		// to copy on some other Key combination.
		jTable1.registerKeyboardAction(this, "Copy", copy,
				JComponent.WHEN_FOCUSED);
		jTable1.registerKeyboardAction(this, "Paste", paste,
				JComponent.WHEN_FOCUSED);
		// the system clipboard is fetched when copying or pasting, not here: asking for it
		// throws without a display, which made the CPT table fail to build headless
	}

	/**
	 * Public Accessor methods for the Table on which this adapter acts.
	 */
	public JTable getJTable() {
		return jTable1;
	}

	private static final String LINES = "\r\n|\r|\n";

	/** the lines of the last copy, of whatever table, if each starts with its row's name; null otherwise (#2987) */
	private static String[] copyWithNames;

	public void setJTable(JTable jTable1) {
		this.jTable1 = jTable1;
	}

	/**
	 * This method is activated on the Keystrokes we are listening to in this
	 * implementation. Here it listens for Copy and Paste ActionCommands.
	 * Selections comprising non-adjacent cells result in invalid selection and
	 * then copy action cannot be performed. Paste is done by aligning the upper
	 * left corner of the selection with the 1st element in the current
	 * selection of the JTable.
	 */
	public void actionPerformed(ActionEvent e) {
		if (e.getActionCommand().compareTo("Copy") == 0) {
			StringBuffer sbf = new StringBuffer();
			// Check to ensure we have selected only a contiguous block of
			// cells
			int numcols = jTable1.getSelectedColumnCount();
			int numrows = jTable1.getSelectedRowCount();
			int[] rowsselected = jTable1.getSelectedRows();
			int[] colsselected = jTable1.getSelectedColumns();
			if (rowsselected.length == 0 || colsselected.length == 0) {
				return; // nothing selected: nothing to copy (used to throw, CORE-15)
			}
			if (!((numrows - 1 == rowsselected[rowsselected.length - 1]
					- rowsselected[0] && numrows == rowsselected.length) && (numcols - 1 == colsselected[colsselected.length - 1]
					- colsselected[0] && numcols == colsselected.length))) {
				JOptionPane.showMessageDialog(null, "Invalid Copy Selection",
						"Invalid Copy Selection", JOptionPane.ERROR_MESSAGE);
				return;
			}
			boolean names = TableKeys.namesAsked(jTable1) && colsselected[0] == 1; // they stand beside the table (#2987)
			// in a table in pages the names are its own first column, so a copy from there has them too
			boolean withNames = names || WindowStyle.current() == WindowStyle.NEW && colsselected[0] == 0 && numcols > 1;
			for (int i = 0; i < numrows; i++) {
				if (names) {
					sbf.append(CptTableModel.exactText(jTable1, rowsselected[i], 0)).append('\t');
				}
				for (int j = 0; j < numcols; j++) {
					// all decimals, not only those shown (#4426)
					sbf.append(CptTableModel.exactText(jTable1, rowsselected[i], colsselected[j]));
					if (j < numcols - 1)
						sbf.append("\t");
				}
				sbf.append(System.getProperty("line.separator"));
			}
			copyWithNames = withNames ? sbf.toString().split(LINES) : null;
			stsel = new StringSelection(sbf.toString());
			system = Toolkit.getDefaultToolkit().getSystemClipboard();
			system.setContents(stsel, stsel);
		}
		if (e.getActionCommand().compareTo("Paste") == 0) {
			Debug.println("Trying to Paste");
			int[] rows = jTable1.getSelectedRows();
			int[] cols = jTable1.getSelectedColumns();
			if (rows.length == 0 || cols.length == 0) {
				return; // no target cell: nothing to paste into (used to throw, CORE-15)
			}
			int startRow = rows[0];
			int startCol = cols[0];
			try {
				system = Toolkit.getDefaultToolkit().getSystemClipboard();
				String trstring = (String) (system.getContents(this)
						.getTransferData(DataFlavor.stringFlavor));
				Debug.println("String is:" + trstring);
				paste(trstring, startRow, startCol);
			} catch (Exception ex) {
				Debug.println(getClass(), "Could not paste", ex);
			}
		}
	}

	/**
	 * Writes lines of values into the table, from this cell on; what lies outside is left out. A cell without a text leaves
	 * the cell of the table as it is (issue #4505). If one of the cells belongs to a
	 * table that is calculated, or a text isn't a number that can be read in one way, nothing is written and the user reads why
	 * (issues #3483 and #4426).
	 */
	void paste(String text, int startRow, int startCol) {
		List<String[]> lines = new ArrayList<String[]>();
		String refusal = null;
		// split, not StringTokenizer: an empty cell or row keeps its place (issue #4505)
		String[] rows = text.split(LINES);
		if (startCol >= 1 && WindowStyle.current() == WindowStyle.NEW && Arrays.equals(rows, copyWithNames)) {
			// our own copy with names, pasted among the numbers: a name such as 0 or 1 would go in as a probability
			for (int i = 0; i < rows.length; i++) {
				rows[i] = rows[i].substring(rows[i].indexOf('\t') + 1);
			}
		} else if (startCol == 1 && TableKeys.namesAreBeside(jTable1)) {
			dropNames(rows, startRow); // such a copy that came back from elsewhere, with its whole rows
		}
		for (String row : rows) {
			String[] line = row.split("\t", -1);
			for (int j = 0; j < line.length; j++) {
				if (refusal == null && !line[j].isEmpty() && isInside(startRow + lines.size(), startCol + j)
						&& jTable1.getModel() instanceof CptTableModel) {
					refusal = refusal((CptTableModel) jTable1.getModel(), line[j], startRow + lines.size(), startCol + j);
				}
			}
			lines.add(line);
		}
		if (WindowStyle.current() == WindowStyle.NEW) { // today's window leaves out what doesn't fit (#2987)
			int columns = lines.stream().mapToInt(line -> line.length).max().orElse(0);
			if (columns > jTable1.getColumnCount() - startCol) {
				refusal = TableNumber.message("tableNotPasted",
						TableNumber.message("tableTooManyColumns", columns, jTable1.getColumnCount() - startCol));
			} else if (lines.size() > jTable1.getRowCount() - startRow) {
				refusal = TableNumber.message("tableNotPasted",
						TableNumber.message("tableTooManyRows", lines.size(), jTable1.getRowCount() - startRow));
			}
		}
		if (refusal == null && startCol == 0 && WindowStyle.current() == WindowStyle.NEW) {
			refusal = takenName(lines, startRow);
		}
		if (refusal != null) {
			tellRefused(refusal);
			return;
		}
		for (int i = 0; i < lines.size(); i++) {
			for (int j = 0; j < lines.get(i).length; j++) {
				if (!lines.get(i)[j].isEmpty() && isInside(startRow + i, startCol + j)) {
					jTable1.setValueAt(lines.get(i)[j], startRow + i, startCol + j);
				}
			}
		}
	}

	/**
	 * Takes the names off a block whose rows start with each row's own name and are as wide as the table with them: a copy of
	 * whole rows, pasted back where the numbers are.
	 */
	private void dropNames(String[] rows, int startRow) {
		for (int i = 0; i < rows.length; i++) {
			String[] cells = rows[i].split("\t", -1);
			if (cells.length != jTable1.getColumnCount() || startRow + i >= jTable1.getRowCount()
					|| !cells[0].trim().equals(String.valueOf(jTable1.getValueAt(startRow + i, 0)))) {
				return;
			}
		}
		for (int i = 0; i < rows.length; i++) {
			rows[i] = rows[i].substring(rows[i].indexOf('\t') + 1);
		}
	}

	/**
	 * Names of states are stored one by one, so the whole block is judged first. A name that another state has now is refused
	 * too, even if that state gets another one from the same paste: names in another order would change what the numbers, and
	 * the tables of the children, are about.
	 *
	 * @return why the names of the block can't be pasted, or null if they can
	 */
	private String takenName(List<String[]> lines, int startRow) {
		Set<String> pasted = new HashSet<String>();
		for (int i = 0; i < lines.size(); i++) {
			String name = lines.get(i)[0].trim();
			if (name.isEmpty()) {
				continue;
			}
			boolean taken = !pasted.add(name);
			for (int row = 0; row < jTable1.getRowCount(); row++) {
				taken |= row != startRow + i && name.equals(String.valueOf(jTable1.getValueAt(row, 0)));
			}
			if (taken) {
				return TableNumber.message("tableNotPasted", TableNumber.message("tableStateTaken", name));
			}
		}
		return null;
	}

	/** @return why this text can't go into this cell of the view, or null if it can */
	private String refusal(CptTableModel model, String text, int row, int column) {
		int modelColumn = jTable1.convertColumnIndexToModel(column);
		String refusal = model.refusal(modelColumn);
		boolean hasNumber = model.numberAt(jTable1.convertRowIndexToModel(row), modelColumn) != null;
		if (refusal != null || !hasNumber || text.trim().isEmpty()) {
			return refusal;
		}
		TableNumber number = TableNumber.read(text, Locale.getDefault());
		String problem = number.getProblem();
		if (problem == null && number.getValue() < 0 && WindowStyle.current() == WindowStyle.NEW) {
			problem = TableNumber.message("tableBelowZero");
		}
		return problem == null ? null : TableNumber.message("tableNotPasted", problem);
	}

	private boolean isInside(int row, int column) {
		return row < jTable1.getRowCount() && column < jTable1.getColumnCount();
	}

	/** Shows why nothing was pasted. */
	void tellRefused(String why) {
		if (jTable1.getClientProperty(CptTableListener.SAY) != null) {
			CptTableListener.tell(jTable1, why);
		} else if (!GraphicsEnvironment.isHeadless()) {
			JOptionPane.showMessageDialog(jTable1, why, CptTableModel.resource("nothingChangedTitle"), JOptionPane.INFORMATION_MESSAGE);
		}
	}
}
