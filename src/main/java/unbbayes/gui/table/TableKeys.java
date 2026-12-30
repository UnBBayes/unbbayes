package unbbayes.gui.table;

import java.awt.Toolkit;
import java.awt.datatransfer.DataFlavor;
import java.awt.event.ActionListener;
import java.util.Objects;
import unbbayes.gui.util.Shortcuts;
import unbbayes.util.Debug;
import javax.swing.ListSelectionModel;
import java.awt.event.ActionEvent;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.util.EventObject;

import javax.swing.AbstractAction;
import javax.swing.DefaultListSelectionModel;
import javax.swing.InputMap;
import javax.swing.JComponent;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.KeyStroke;

/**
 * The keys of a table of numbers in the new window (#2987, docs/design/core-5.md): Enter goes down, and after the last row to
 * the top of the next column; Tab and Shift+Tab go from number to number, and out of the table after the last one; F6
 * leaves it from any cell. After a number was started by typing it, an arrow counts it and goes to the next cell; after a
 * double-click or F2, the left and right arrows move inside the number. The first column has the names of the states.
 */
public final class TableKeys {

	private TableKeys() {
	}

	/** Puts the keys on a table. */
	public static void install(JTable table) {
		// one block: what is copied can be pasted again
		table.getSelectionModel().setSelectionMode(ListSelectionModel.SINGLE_INTERVAL_SELECTION);
		table.getColumnModel().getSelectionModel().setSelectionMode(ListSelectionModel.SINGLE_INTERVAL_SELECTION);
		InputMap focused = table.getInputMap(JComponent.WHEN_FOCUSED);
		InputMap around = table.getInputMap(JComponent.WHEN_ANCESTOR_OF_FOCUSED_COMPONENT);
		for (InputMap map : new InputMap[] { focused, around }) {
			map.put(KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, 0), "numberBelow");
			map.put(KeyStroke.getKeyStroke(KeyEvent.VK_TAB, 0), "numberAfter");
			map.put(KeyStroke.getKeyStroke(KeyEvent.VK_TAB, InputEvent.SHIFT_DOWN_MASK), "numberBefore");
		}
		action(table, "numberBelow", () -> below(table));
		action(table, "numberAfter", () -> along(table, 1));
		action(table, "numberBefore", () -> along(table, -1));
	}

	/**
	 * For a table whose names stay in a column beside it (#2987). The table's own first column has no width there, so the selection,
	 * and with it typing and pasting, stays out of it: a name would change out of sight. Names are pasted into the column beside it.
	 *
	 * @param table the table of the numbers
	 * @param names the column beside it, one name in each row
	 */
	public static void namesBeside(JTable table, JTable names) {
		names.putClientProperty(NUMBERS, table);
		KeyStroke paste = KeyStroke.getKeyStroke(KeyEvent.VK_V, Shortcuts.menuMask());
		ActionListener pasted = table.getActionForKeyStroke(paste);
		if (pasted instanceof ExcelAdapter) {
			names.registerKeyboardAction(e -> {
				int from = names.getSelectedRow();
				String text = clipboardText();
				if (from < 0 || text == null || !names.isEnabled()) {
					return;
				}
				((ExcelAdapter) pasted).paste(text, from, 0);
				for (int row = 0; row < names.getRowCount(); row++) {
					Object now = table.getValueAt(row, 0);
					if (!Objects.equals(now, names.getValueAt(row, 0))) {
						names.setValueAt(now, row, 0);
					}
				}
			}, paste, JComponent.WHEN_FOCUSED);
		}
		table.getColumnModel().setSelectionModel(new NumberColumns());
	}

	/**
	 * @return whether a copy has the names: whole rows are selected, and in a way that would have taken in the column of names, as
	 *         Select all does. Never a part of a row: pasted a column further on, its name would be taken as a number.
	 */
	static boolean namesAsked(JTable table) {
		ListSelectionModel columns = table.getColumnModel().getSelectionModel();
		return columns instanceof NumberColumns && ((NumberColumns) columns).names
				&& table.getSelectedColumnCount() == table.getColumnCount() - 1;
	}

	/** @return whether the table's own first column is out of sight, its names standing beside it */
	static boolean namesAreBeside(JTable table) {
		return table.getColumnModel().getSelectionModel() instanceof NumberColumns;
	}

	/** The selection of columns without the first one, which remembers whether it was asked for. */
	private static final class NumberColumns extends DefaultListSelectionModel {
		private static final long serialVersionUID = 1L;

		private boolean names;

		@Override
		public void setSelectionInterval(int anchor, int lead) {
			boolean asked = (anchor == 0) != (lead == 0); // Left or Home at the first number only stays there
			super.setSelectionInterval(number(anchor), number(lead));
			names = asked;
		}

		@Override
		public void addSelectionInterval(int anchor, int lead) {
			boolean asked = names || anchor == 0 || lead == 0;
			super.addSelectionInterval(number(anchor), number(lead));
			names = asked;
		}

		@Override
		public void clearSelection() {
			super.clearSelection();
			names = false;
		}

		@Override
		public void setAnchorSelectionIndex(int anchor) {
			super.setAnchorSelectionIndex(number(anchor));
		}

		@Override
		public void setLeadSelectionIndex(int lead) {
			super.setLeadSelectionIndex(number(lead));
		}

		@Override
		public void moveLeadSelectionIndex(int lead) {
			super.moveLeadSelectionIndex(number(lead));
		}

		/** The first column becomes the one beside it; -1 still means none. */
		private int number(int column) {
			return column == 0 ? 1 : column;
		}
	}

	/** @return the text on the clipboard, or null without one */
	private static String clipboardText() {
		try {
			return (String) Toolkit.getDefaultToolkit().getSystemClipboard().getData(DataFlavor.stringFlavor);
		} catch (Exception e) {
			Debug.println(TableKeys.class, "Could not paste", e);
			return null;
		}
	}

	/** A client property of a page's table: a {@link Runnable} that opens the next page, where Enter and Tab go on. */
	public static final String NEXT_PAGE = "unbbayes.gui.table.nextPage";

	private static void action(JTable table, String name, Runnable run) {
		table.getActionMap().put(name, new AbstractAction() {
			private static final long serialVersionUID = 1L;

			@Override
			public void actionPerformed(ActionEvent e) {
				if (!table.isEditing() || counted(table)) {
					run.run();
				}
			}
		});
	}

	/** On a column of names, the table of numbers beside it, where a refused name is marked. */
	private static final String NUMBERS = "unbbayes.gui.table.numbers";

	/**
	 * Ends the typing in a table's cell.
	 *
	 * @param table the table of the numbers, or the column of names beside it
	 * @return whether what was typed counts; after a refusal the selection stays on that cell, to type again
	 */
	public static boolean counted(JTable table) {
		Object beside = table.getClientProperty(NUMBERS);
		JTable marked = beside instanceof JTable ? (JTable) beside : table;
		marked.putClientProperty(CptTableListener.REFUSED, null);
		return table.getCellEditor().stopCellEditing() && marked.getClientProperty(CptTableListener.REFUSED) == null;
	}

	private static void below(JTable table) {
		int row = table.getSelectedRow();
		int column = table.getSelectedColumn();
		if (row < 0 || column < 0) {
			go(table, 0, 1);
		} else if (row + 1 < table.getRowCount()) {
			go(table, row + 1, column);
		} else if (column + 1 < table.getColumnCount()) {
			go(table, 0, column + 1);
		} else {
			nextPage(table);
		}
	}

	private static void along(JTable table, int step) {
		if (table.getSelectedRow() < 0 || table.getSelectedColumn() < 0) {
			go(table, 0, 1); // nothing selected: to the first number
			return;
		}
		int numbers = table.getColumnCount() - 1; // in a row
		int at = table.getSelectedRow() * numbers + table.getSelectedColumn() - 1 + step;
		if (at < 0) {
			table.transferFocusBackward();
		} else if (at >= table.getRowCount() * numbers) {
			if (!nextPage(table)) {
				table.transferFocus();
			}
		} else {
			go(table, at / numbers, at % numbers + 1);
		}
	}

	/** @return whether there was a next page to go to */
	private static boolean nextPage(JTable table) {
		Object next = table.getClientProperty(NEXT_PAGE);
		if (next instanceof Runnable) {
			((Runnable) next).run();
			return true;
		}
		return false;
	}

	private static void go(JTable table, int row, int column) {
		table.changeSelection(row, column, false, false);
		table.requestFocusInWindow();
	}

	/**
	 * Gives the field of a cell that is being edited its keys. Called each time the field is put into a cell.
	 *
	 * @param field  the field
	 * @param table  the table it is put into
	 * @param opened what started the editing: a key, a click, or null
	 */
	static void editing(JTextField field, JTable table, EventObject opened) {
		boolean typed = opened instanceof KeyEvent && ((KeyEvent) opened).getKeyCode() != KeyEvent.VK_F2;
		bind(field, KeyEvent.VK_ENTER, () -> below(table), table);
		int[] keys = { KeyEvent.VK_UP, KeyEvent.VK_DOWN, KeyEvent.VK_LEFT, KeyEvent.VK_RIGHT };
		int[][] ways = { { -1, 0 }, { 1, 0 }, { 0, -1 }, { 0, 1 } };
		for (int i = 0; i < keys.length; i++) {
			KeyStroke key = KeyStroke.getKeyStroke(keys[i], 0);
			if (typed) {
				int[] way = ways[i];
				bind(field, keys[i], () -> go(table,
						Math.max(0, Math.min(table.getRowCount() - 1, table.getSelectedRow() + way[0])),
						Math.max(1, Math.min(table.getColumnCount() - 1, table.getSelectedColumn() + way[1]))), table);
			} else {
				field.getInputMap().remove(key); // back to moving inside the number
			}
		}
	}

	private static void bind(JTextField field, int key, Runnable then, JTable table) {
		String name = "cell" + key;
		field.getInputMap().put(KeyStroke.getKeyStroke(key, 0), name);
		field.getActionMap().put(name, new AbstractAction() {
			private static final long serialVersionUID = 1L;

			@Override
			public void actionPerformed(ActionEvent e) {
				if (table.isEditing() && counted(table)) {
					then.run();
				}
			}
		});
	}
}
