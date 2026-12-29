package unbbayes.gui.table;

import static org.junit.Assert.assertNotNull;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import javax.swing.JTable;
import javax.swing.KeyStroke;
import java.awt.event.KeyEvent;

import org.junit.Test;

import unbbayes.gui.util.Shortcuts;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.bn.numeric.NumericParser;
import unbbayes.prs.bn.numeric.NumericPart;
import unbbayes.prs.bn.numeric.ParentTypes;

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

	/** Cells outside the table are left out. */
	@Test
	public void pastesLinesFromACellOn() {
		JTable table = new JTable(2, 2);
		new ExcelAdapter(table).paste("1\t2\n3\t4\n5\t6", 0, 1);
		org.junit.Assert.assertEquals("1", table.getValueAt(0, 1));
		org.junit.Assert.assertEquals("3", table.getValueAt(1, 1));
		org.junit.Assert.assertNull(table.getValueAt(0, 0));
	}

	/** The cases of issue #4505, pasted from the first number on. */
	@Test
	public void anEmptyCellKeepsItsPlaceInAProbabilityTable() {
		assertPasted(1, "1\t2\t3\n4\t5\t6\n", new String[][] { { "1", "2", "3" }, { "4", "5", "6" } });
		assertPasted(1, "1\t\t3", new String[][] { { "1", null, "3" } });
		assertPasted(1, "\t2\t3", new String[][] { { null, "2", "3" } });
		assertPasted(1, "1\t2\t3\n\n7\t8\t9", new String[][] { { "1", "2", "3" }, {}, { "7", "8", "9" } });
		assertPasted(1, "1\t2\t\r\n\t\t\r\n7\t8\t9\r\n", new String[][] { { "1", "2" }, {}, { "7", "8", "9" } });
	}

	/** The same cases from the column of the node's state names on. */
	@Test
	public void anEmptyCellKeepsItsPlaceInTheStateNames() {
		assertPasted(0, "a\t2\t3\r\nb\t5\t6\r\n", new String[][] { { "a", "2", "3" }, { "b", "5", "6" } });
		assertPasted(0, "a\t\t3", new String[][] { { "a", null, "3" } });
		assertPasted(0, "\t2\t3", new String[][] { { null, "2", "3" } });
		assertPasted(0, "a\t2\t3\n\nc\t8\t9", new String[][] { { "a", "2", "3" }, {}, { "c", "8", "9" } });
		assertPasted(0, "a\n\nc\n", new String[][] { { "a" }, {}, { "c" } });
	}

	/**
	 * Pastes into both kinds of table of a node with three states and a parent with three states, from the first row and the given
	 * column on, and compares every cell; null, or a cell that isn't listed, must stay as it was.
	 */
	private static void assertPasted(int column, String text, String[][] written) {
		for (boolean paged : new boolean[] { false, true }) {
			ProbabilisticNode parent = new ProbabilisticNode();
			parent.setName("Parent");
			ProbabilisticNode node = new ProbabilisticNode();
			node.setName("Node");
			for (int i = 0; i < 3; i++) {
				parent.appendState("p" + i);
				node.appendState("s" + i);
			}
			PotentialTable potentials = node.getProbabilityFunction();
			potentials.addVariable(node);
			potentials.addVariable(parent);
			JTable table = (paged ? new PagedGUIPotentialTableFactoryImpl(potentials).makeTable()
					: new GUIPotentialTableFactoryImpl(potentials).makeTable()).getTable();
			String[][] expected = new String[table.getRowCount()][table.getColumnCount()];
			for (int i = 0; i < expected.length; i++) {
				for (int j = 0; j < expected[i].length; j++) {
					boolean listed = i < written.length && j >= column && j - column < written[i].length;
					expected[i][j] = listed && written[i][j - column] != null ? written[i][j - column]
							: String.valueOf(table.getValueAt(i, j));
				}
			}
			new ExcelAdapter(table).paste(text, 0, column);
			for (int i = 0; i < expected.length; i++) {
				for (int j = 0; j < expected[i].length; j++) {
					org.junit.Assert.assertEquals(text + " at " + i + "," + j, expected[i][j], String.valueOf(table.getValueAt(i, j)));
				}
			}
		}
	}

	/** One message for all cells, and none of them changes, not even a state that could (issue #3483). */
	@Test
	public void pastingIntoACalculatedTableChangesNothing() {
		ProbabilisticNode node = new ProbabilisticNode();
		node.setName("Alarm");
		node.appendState("on");
		node.appendState("off");
		node.getProbabilityFunction().addVariable(node);
		node.setNumericPart(NumericPart.discrete(NumericParser.discrete("case { else -> on }", Arrays.asList("on", "off"),
				ParentTypes.of(Collections.emptyMap(), Collections.emptyMap()))));
		CptTableModel model = new CptTableModel(node.getProbabilityFunction());
		model.setDataVector(new Object[][] { { "on", "1" }, { "off", "0" } }, new Object[] { "State", "Probability" });
		JTable table = new JTable(model);
		List<String> told = new ArrayList<String>();
		ExcelAdapter adapter = new ExcelAdapter(table) {
			@Override
			void tellRefused(String why) {
				told.add(why);
			}
		};
		adapter.paste("a\t0.5\nb\t0.5", 0, 0);
		org.junit.Assert.assertEquals(Arrays.asList("The table of Alarm is calculated from its distribution, so it can't be changed by hand."), told);
		org.junit.Assert.assertEquals("on", table.getValueAt(0, 0));
		org.junit.Assert.assertEquals("1", table.getValueAt(0, 1));
		adapter.paste("ring\nsilent", 0, 0);
		org.junit.Assert.assertEquals("its states are its own", "silent", table.getValueAt(1, 0));
		org.junit.Assert.assertEquals(1, told.size());
	}
}
