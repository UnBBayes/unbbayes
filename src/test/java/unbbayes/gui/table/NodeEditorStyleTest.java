package unbbayes.gui.table;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import java.awt.Component;
import java.io.File;
import java.util.Locale;

import javax.swing.JLabel;
import javax.swing.JTable;
import javax.swing.SwingUtilities;

import org.junit.After;
import org.junit.AfterClass;
import org.junit.Before;
import org.junit.Test;

import com.formdev.flatlaf.FlatDarkLaf;
import com.formdev.flatlaf.FlatLightLaf;

import unbbayes.draw.CanvasPalette;
import unbbayes.io.NetIO;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.id.UtilityNode;

/**
 * Tests for the decision node's state list and the utility table, drawn like the CPT
 * editor (issue #79).
 */
public class NodeEditorStyleTest {

	private Locale previousLocale;

	@Before
	public void setUp() {
		previousLocale = Locale.getDefault();
		Locale.setDefault(Locale.US);
		FlatLightLaf.setup();
	}

	@After
	public void tearDown() {
		Locale.setDefault(previousLocale);
	}

	@AfterClass
	public static void restoreLightLaf() {
		FlatLightLaf.setup();
	}

	private static JTable stateList(String... states) {
		JTable table = new JTable(states.length, 1);
		for (int i = 0; i < states.length; i++) {
			table.setValueAt(states[i], i, 0);
		}
		table.setAutoResizeMode(JTable.AUTO_RESIZE_OFF);
		table.setTableHeader(null);
		CptTableStyle.installStateList(table);
		return table;
	}

	@Test
	public void stateListTakesTheCptMetrics() {
		JTable table = stateList("no test", "steering");
		assertNotNull(CptTableStyle.state(table));
		assertEquals(CptTableStyle.ROW_HEIGHT, table.getRowHeight());
		assertFalse(table.getShowHorizontalLines());
		assertFalse(table.getShowVerticalLines());
		assertTrue(table.getCellRenderer(0, 0) instanceof CptTableStyle.StateListRenderer);
	}

	@Test
	public void stateListColumnFitsTheLongestNameAndFollowsEdits() {
		JTable table = stateList("a", "b");
		assertEquals("short names keep the minimum width", CptTableStyle.STATE_LIST_MIN_WIDTH,
				table.getColumnModel().getColumn(0).getPreferredWidth());

		String longName = "transmission and differential check";
		table.setValueAt(longName, 1, 0);
		JLabel probe = new JLabel(longName);
		probe.setFont(table.getFont());
		int textWidth = probe.getPreferredSize().width;
		int width = table.getColumnModel().getColumn(0).getPreferredWidth();
		assertTrue("column " + width + " fits text " + textWidth + " and padding",
				width >= textWidth + 2 * CptTableStyle.PADDING_X);
	}

	@Test
	public void stateListInstallIsIdempotent() {
		JTable table = stateList("x");
		Object state = CptTableStyle.state(table);
		CptTableStyle.installStateList(table);
		assertSame(state, CptTableStyle.state(table));
	}

	@Test
	public void stateListCellsUseThePaletteInBothThemes() throws Exception {
		for (boolean dark : new boolean[] {false, true}) {
			if (dark) {
				FlatDarkLaf.setup();
			} else {
				FlatLightLaf.setup();
			}
			CanvasPalette p = CanvasPalette.current();
			assertEquals(dark, p.isDarkPalette());
			JTable table = stateList("yes", "no");
			Component plain = table.prepareRenderer(table.getCellRenderer(0, 0), 0, 0);
			assertEquals(p.nodeFill(), plain.getBackground());
			assertEquals(p.text(), plain.getForeground());
			assertEquals(p.canvas(), table.getBackground());

			table.changeSelection(1, 0, false, false);
			Component selected = table.prepareRenderer(table.getCellRenderer(1, 0), 1, 0);
			assertEquals(CptTableStyle.selectionBackground(p, p.nodeFill()), selected.getBackground());
		}
	}

	@Test
	public void utilityTableIsStyledAndNeverWarned() throws Exception {
		ProbabilisticNetwork net = (ProbabilisticNetwork) new NetIO().load(
				new File(getClass().getResource("/RegularID.net").toURI()));
		PotentialTable utility = ((UtilityNode) net.getNode("U8")).getProbabilityFunction();
		JTable table = new GUIPotentialTableFactoryImpl(utility).makeTable().getTable();
		assertNotNull("the utility table gets the CPT editor's style", CptTableStyle.state(table));
		assertEquals(CptTableStyle.ROW_HEIGHT, table.getRowHeight());
		for (int c = 1; c < table.getColumnCount(); c++) {
			assertFalse("utilities need not sum to 1", CptTableStyle.isColumnWarned(table, c));
		}
		// flush anything the style queued
		SwingUtilities.invokeAndWait(() -> { });
	}
}
