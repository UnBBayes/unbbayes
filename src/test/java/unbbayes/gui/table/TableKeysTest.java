package unbbayes.gui.table;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import javax.swing.JTable;
import javax.swing.table.DefaultTableModel;

import org.junit.Test;

/** {@link TableKeys#counted}, which also F6 asks before it leaves a cell (#2994). */
public class TableKeysTest {

	/** A name is refused by the listener of the numbers' table, which stands beside the column of names. */
	@Test
	public void aRefusedNameInTheColumnBesideDoesntCount() {
		JTable numbers = new JTable(2, 3);
		JTable names = new JTable(2, 1);
		TableKeys.namesBeside(numbers, names);
		((DefaultTableModel) names.getModel()).addTableModelListener(e -> {
			if ("taken".equals(names.getValueAt(e.getFirstRow(), 0))) {
				numbers.putClientProperty(CptTableListener.REFUSED, Boolean.TRUE);
			}
		});

		assertTrue(typed(names, "free"));
		assertFalse(typed(names, "taken"));
		assertTrue("the next one counts again", typed(names, "other"));
	}

	private static boolean typed(JTable table, String text) {
		assertTrue(table.editCellAt(0, 0));
		((javax.swing.text.JTextComponent) table.getEditorComponent()).setText(text);
		return TableKeys.counted(table);
	}
}
