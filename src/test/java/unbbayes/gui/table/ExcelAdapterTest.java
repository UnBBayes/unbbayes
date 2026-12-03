package unbbayes.gui.table;

import static org.junit.Assert.assertNotNull;

import javax.swing.JTable;
import javax.swing.KeyStroke;
import java.awt.event.KeyEvent;

import org.junit.Test;

import unbbayes.gui.util.Shortcuts;

/** Tests for {@link ExcelAdapter}, the copy/paste support of CPT tables. */
public class ExcelAdapterTest {

	/**
	 * Building the adapter must not need a display. It used to ask the toolkit for the
	 * menu shortcut mask and the system clipboard up front, which throws headless and made
	 * every CPT table fail to build without a display. Run the suite with
	 * -Djava.awt.headless=true to cover that case.
	 */
	@Test
	public void constructorWorksWithoutDisplay() {
		new ExcelAdapter(new JTable(2, 2));
	}

	/** ⌘C / ⌘V (Ctrl elsewhere) are bound on the table. */
	@Test
	public void bindsMenuShortcutCopyAndPaste() {
		JTable table = new JTable(2, 2);
		new ExcelAdapter(table);
		assertNotNull(table.getActionForKeyStroke(
				KeyStroke.getKeyStroke(KeyEvent.VK_C, Shortcuts.menuMask(), false)));
		assertNotNull(table.getActionForKeyStroke(
				KeyStroke.getKeyStroke(KeyEvent.VK_V, Shortcuts.menuMask(), false)));
	}

	/** Copy and paste with nothing selected do nothing (they used to throw, CORE-15). */
	@Test
	public void copyAndPasteWithoutSelectionDoNothing() {
		JTable table = new JTable(2, 2);
		ExcelAdapter adapter = new ExcelAdapter(table);
		table.clearSelection();
		adapter.actionPerformed(new java.awt.event.ActionEvent(table, 0, "Copy"));
		adapter.actionPerformed(new java.awt.event.ActionEvent(table, 0, "Paste"));
		org.junit.Assert.assertNull(table.getValueAt(0, 0));
	}
}
