package unbbayes.gui.table;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.Locale;

import javax.swing.JLabel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.SwingConstants;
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
import unbbayes.prs.bn.ProbabilisticNode;

/** Tests for the CPT editor's look (issue #50): {@link CptTableStyle} and its renderers. */
public class CptTableStyleTest {

	private static final CanvasPalette[] PALETTES = {CanvasPalette.LIGHT, CanvasPalette.DARK};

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

	// ------------------------------------------------------------ column sums

	@Test
	public void columnSumUsesTheToleranceOfCompiling() {
		assertTrue(CptTableStyle.isNormalized(new float[] {0.6f, 0.4f}));
		assertTrue(CptTableStyle.isNormalized(new float[] {1f, 0f, 0f}));
		float third = 0.33333334f;
		assertTrue(CptTableStyle.isNormalized(new float[] {third, third, third}));
		// within 0.01 percentage points of 100%, as ProbabilisticTable.verifyConsistency
		assertTrue(CptTableStyle.isNormalized(new float[] {0.99995f, 0f}));
		assertTrue("rounded", CptTableStyle.isNormalized(new float[] {0.9992f, 0f}));
		assertFalse(CptTableStyle.isNormalized(new float[] {0.998f, 0f}));
		assertFalse("a negative number", CptTableStyle.isNormalized(new float[] {1.2f, -0.2f}));
		assertFalse(CptTableStyle.isNormalized(new float[] {0.5f, 0.4f}));
		assertFalse(CptTableStyle.isNormalized(new float[] {0.6f, 0.6f}));
		assertFalse("an empty column is not a distribution", CptTableStyle.isNormalized(new float[0]));
		assertEquals(0.9f, CptTableStyle.sum(new float[] {0.5f, 0.4f}), 1e-6);
	}

	@Test
	public void warningTextGivesTheSum() {
		assertEquals("This column sums to 0.9, not 1.", CptTableStyle.warningText(0.9f));
		assertEquals("This column sums to 1.25, not 1.", CptTableStyle.warningText(1.25f));
	}

	@Test
	public void factoryTableWarnsAboutColumnsThatDoNotSumToOneAndFollowsEdits() throws Exception {
		PotentialTable cpt = cpt("Bronchitis");
		cpt.setValue(0, 0.5f); // first column: 0.5 + 0.4 + 0 = 0.9
		JTable table = new GUIPotentialTableFactoryImpl(cpt).makeTable().getTable();
		assertTrue(CptTableStyle.isColumnWarned(table, 1));
		assertFalse(CptTableStyle.isColumnWarned(table, 2));
		assertFalse("the state-name column is never checked", CptTableStyle.isColumnWarned(table, 0));

		// an edit goes through the factory's own listener to the CPT, and the warning follows
		table.setValueAt("0.6", 0, 1);
		assertEquals(0.6f, cpt.getValue(0), 1e-6);
		assertFalse(CptTableStyle.isColumnWarned(table, 1));
	}

	@Test
	public void pagedFactoryTableWarnsToo() throws Exception {
		PotentialTable cpt = cpt("Dyspnoea");
		int rows = cpt.getVariableAt(0).getStatesSize();
		cpt.setValue(2 * rows, 0.2f); // third column
		JTable table = new PagedGUIPotentialTableFactoryImpl(cpt).makeTable().getTable();
		assertFalse(CptTableStyle.isColumnWarned(table, 1));
		assertTrue(CptTableStyle.isColumnWarned(table, 3));
	}

	@Test
	public void likelihoodTablesAreNotChecked() throws Exception {
		PotentialTable cpt = cpt("Bronchitis");
		cpt.setValue(0, 0.5f);
		GUIPotentialTableFactoryImpl factory = new GUIPotentialTableFactoryImpl(cpt);
		assertTrue("checked by default", factory.isToCheckColumnSums());
		factory.setToCheckColumnSums(false);
		JTable table = factory.makeTable().getTable();
		assertFalse(CptTableStyle.isColumnWarned(table, 1));
	}

	@Test
	public void warnedColumnRendersWithWarningTintTooltipAndHeaderIcon() throws Exception {
		PotentialTable cpt = cpt("Bronchitis");
		cpt.setValue(0, 0.5f);
		JTable table = new GUIPotentialTableFactoryImpl(cpt).makeTable().getTable();

		CptValueRenderer cell = (CptValueRenderer) table.getDefaultRenderer(Object.class);
		cell.getTableCellRendererComponent(table, table.getValueAt(0, 1), false, false, 0, 1);
		assertTrue(cell.isWarned());
		assertEquals(CanvasPalette.LIGHT.warningFill(), cell.getBackground());
		assertNotNull(cell.getToolTipText());
		cell.getTableCellRendererComponent(table, table.getValueAt(0, 2), false, false, 0, 2);
		assertFalse(cell.isWarned());
		assertEquals(CanvasPalette.LIGHT.nodeFill(), cell.getBackground());
		assertNull(cell.getToolTipText());

		CptHeaderRenderer header = (CptHeaderRenderer) table.getTableHeader().getDefaultRenderer();
		JLabel h = (JLabel) header.getTableCellRendererComponent(table, "yes", false, false, -1, 1);
		assertTrue(header.isWarned());
		assertEquals(CanvasPalette.LIGHT.warning(), h.getForeground());
		assertNotNull(h.getIcon());
		h = (JLabel) header.getTableCellRendererComponent(table, "no", false, false, -1, 2);
		assertFalse(header.isWarned());
		assertNull(h.getIcon());
		assertEquals(CanvasPalette.LIGHT.tableHeaderText(), h.getForeground());
	}

	// ------------------------------------------------------------ installed look

	@Test
	public void installReplacesTheGridAndKeepsRenderersAndEditors() throws Exception {
		PotentialTable cpt = cpt("Dyspnoea");
		JTable table = new GUIPotentialTableFactoryImpl(cpt).makeTable().getTable();
		assertFalse(table.getShowHorizontalLines());
		assertFalse(table.getShowVerticalLines());
		assertEquals(0, table.getIntercellSpacing().width);
		assertEquals(CptTableStyle.ROW_HEIGHT, table.getRowHeight());
		assertNotNull(CptTableStyle.state(table));
		assertTrue(table.getTableHeader().getDefaultRenderer() instanceof CptHeaderRenderer);
		// still the factory's renderers, editors and cell selection
		assertTrue(table.getDefaultRenderer(Object.class) instanceof CptValueRenderer);
		assertTrue(table.getColumnModel().getColumn(1).getCellEditor() instanceof ReplaceTextCellEditor);
		assertTrue(table.getCellSelectionEnabled());
		// installing twice changes nothing
		Object state = CptTableStyle.state(table);
		CptTableStyle.install(table, null);
		assertSame(state, CptTableStyle.state(table));
	}

	@Test
	public void themeSwitchRestylesAnOpenTableAndKeepsTheGroupedHeader() throws Exception {
		JTable table = new GUIPotentialTableFactoryImpl(cpt("Dyspnoea")).makeTable().getTable();
		JScrollPane scroll = new JScrollPane(table);
		CptTableStyle.applyColours(table);
		assertEquals(CanvasPalette.LIGHT.canvas(), table.getBackground());
		assertEquals(CanvasPalette.LIGHT.canvas(), scroll.getViewport().getBackground());

		FlatDarkLaf.setup();
		SwingUtilities.updateComponentTreeUI(scroll);
		assertEquals(CanvasPalette.DARK.canvas(), table.getBackground());
		assertEquals(CanvasPalette.DARK.canvas(), scroll.getViewport().getBackground());
		assertTrue("the parent rows must survive a theme switch",
				table.getTableHeader().getUI() instanceof GroupableTableHeaderUI);
		CptValueRenderer cell = (CptValueRenderer) table.getDefaultRenderer(Object.class);
		cell.getTableCellRendererComponent(table, table.getValueAt(0, 1), false, false, 0, 1);
		assertEquals(CanvasPalette.DARK.nodeFill(), cell.getBackground());
	}

	@Test
	public void groupingFlagSurvivesUpdateUi() {
		GroupableTableHeader header = new GroupableTableHeader(new GroupableTableColumnModel(),
				new GroupableTableHeaderUI(false));
		header.updateUI();
		assertTrue(header.getUI() instanceof GroupableTableHeaderUI);
		assertFalse(((GroupableTableHeaderUI) header.getUI()).isToGroupHeaders());
	}

	@Test
	public void editedCellGetsTheAccentRingAndTheCellsAlignment() throws Exception {
		JTable table = new GUIPotentialTableFactoryImpl(cpt("Bronchitis")).makeTable().getTable();
		ReplaceTextCellEditor editor = (ReplaceTextCellEditor) table.getColumnModel().getColumn(1).getCellEditor();

		JTextField value = (JTextField) editor.getTableCellEditorComponent(table, "0.6", true, 0, 1);
		assertEquals("0.6", value.getText());
		assertEquals(SwingConstants.RIGHT, value.getHorizontalAlignment());
		assertEquals(table.getFont(), value.getFont());
		assertNotNull(value.getBorder());
		assertEquals(CanvasPalette.LIGHT.accent(), value.getCaretColor());

		JTextField name = (JTextField) editor.getTableCellEditorComponent(table, "yes", true, 0, 0);
		assertEquals(SwingConstants.LEFT, name.getHorizontalAlignment());
		// unchanged semantics: an unselected cell is still not edited
		assertNull(editor.getTableCellEditorComponent(table, "yes", false, 0, 0));
	}

	// ------------------------------------------------------------ colours

	@Test
	public void cellBackgroundsAreDistinctAndOrdered() {
		for (CanvasPalette p : PALETTES) {
			Color plain = CptTableStyle.cellBackground(p, false, false, false, false, false);
			Color column = CptTableStyle.cellBackground(p, false, false, false, false, true);
			Color hover = CptTableStyle.cellBackground(p, false, false, false, true, true);
			Color selected = CptTableStyle.cellBackground(p, false, false, true, true, true);
			assertEquals(p.nodeFill(), plain);
			assertEquals(p.tableHeader(), CptTableStyle.cellBackground(p, true, false, false, false, false));
			assertEquals(p.warningFill(), CptTableStyle.cellBackground(p, false, true, false, false, false));
			// each step moves further towards the accent
			double d0 = distance(plain, p.accent()), d1 = distance(column, p.accent()),
					d2 = distance(hover, p.accent()), d3 = distance(selected, p.accent());
			assertTrue(d0 > d1 && d1 > d2 && d2 > d3);
			assertNotEquals(plain, column);
			// the selection of a warned cell is still visible
			assertNotEquals(p.warningFill(), CptTableStyle.cellBackground(p, false, true, true, false, false));
		}
	}

	@Test
	public void textIsReadableOnEveryCellBackground() {
		for (CanvasPalette p : PALETTES) {
			for (boolean header : new boolean[] {false, true}) {
				for (boolean warned : new boolean[] {false, true}) {
					for (boolean selected : new boolean[] {false, true}) {
						for (boolean hover : new boolean[] {false, true}) {
							Color bg = CptTableStyle.cellBackground(p, header, warned, selected, hover, hover);
							assertTrue(CanvasPalette.contrast(p.text(), bg) >= 7);
							if (!selected) {
								// zeros are muted, but not when selected
								assertTrue(CanvasPalette.contrast(p.mutedText(), bg) >= 4.5);
							}
						}
					}
				}
			}
			assertTrue(CanvasPalette.contrast(p.warning(), p.tableHeader()) >= 3);
			assertTrue(CanvasPalette.contrast(p.warning(), p.nodeFill()) >= 3);
			assertTrue(CanvasPalette.contrast(p.warning(), p.warningFill()) >= 3);
			assertTrue(CanvasPalette.contrast(p.accent(), p.nodeFill()) >= 3);
		}
	}

	@Test
	public void zerosAreMuted() {
		for (String zero : new String[] {"0", "0.0", "0,00", "-0"}) {
			assertTrue(zero, CptTableStyle.isZero(zero));
			assertEquals(CanvasPalette.DARK.mutedText(), CptTableStyle.valueForeground(CanvasPalette.DARK, zero, false));
			assertEquals(CanvasPalette.DARK.text(), CptTableStyle.valueForeground(CanvasPalette.DARK, zero, true));
		}
		for (String other : new String[] {"0.5", "10", "", "1", "-", "."}) {
			assertFalse(other, CptTableStyle.isZero(other));
		}
		assertFalse(CptTableStyle.isZero(null));
		assertEquals(CanvasPalette.LIGHT.text(), CptTableStyle.valueForeground(CanvasPalette.LIGHT, "0.25", false));
	}

	@Test
	public void mixInterpolates() {
		assertEquals(Color.BLACK, CptTableStyle.mix(Color.BLACK, Color.WHITE, 0));
		assertEquals(Color.WHITE, CptTableStyle.mix(Color.BLACK, Color.WHITE, 1));
		assertEquals(new Color(128, 128, 128), CptTableStyle.mix(Color.BLACK, Color.WHITE, 0.5));
		assertEquals(Color.WHITE, CptTableStyle.mix(Color.BLACK, Color.WHITE, 3));
	}

	// ------------------------------------------------------------ tabular figures

	@Test
	public void digitsTakeTheSameRoom() {
		FontMetrics fm = metrics();
		int slot = CptTableStyle.digitSlot(fm);
		assertTrue(slot > 0);
		assertEquals(CptTableStyle.tabularWidth("11", fm), CptTableStyle.tabularWidth("00", fm));
		assertEquals(2 * slot + fm.charWidth('.'), CptTableStyle.tabularWidth("0.1", fm));
	}

	@Test
	public void valuesLineUpOnTheDecimalPoint() {
		FontMetrics fm = metrics();
		int slot = CptTableStyle.digitSlot(fm);
		assertEquals(2, CptTableStyle.fractionDigits("0.95", '.'));
		assertEquals(0, CptTableStyle.fractionDigits("1", '.'));
		assertEquals(3, CptTableStyle.fractionDigits("0,125", ','));
		assertEquals(0, CptTableStyle.decimalPad("0.95", 2, '.', fm));
		assertEquals(slot, CptTableStyle.decimalPad("0.9", 2, '.', fm));
		assertEquals(2 * slot + fm.charWidth('.'), CptTableStyle.decimalPad("1", 2, '.', fm));
		assertEquals("no padding when no value has a fraction", 0, CptTableStyle.decimalPad("1", 0, '.', fm));
		// right edges of "1" and "0.95", once padded, put the separator at the same x
		int right = 100;
		int dotOf095 = right - CptTableStyle.tabularWidth("0.95", fm) + slot;
		int endOf1 = right - CptTableStyle.decimalPad("1", 2, '.', fm);
		assertEquals(dotOf095, endOf1);
	}

	@Test
	public void maxFractionDigitsReadsTheColumn() {
		JTable table = new JTable(new Object[][] {{"a", "1"}, {"b", "0.125"}, {"c", "0.5"}}, new Object[] {"x", "y"});
		assertEquals(3, CptTableStyle.maxFractionDigits(table, 1, '.'));
	}

	// ------------------------------------------------------------ helpers

	private static FontMetrics metrics() {
		BufferedImage img = new BufferedImage(1, 1, BufferedImage.TYPE_INT_ARGB);
		Graphics2D g = img.createGraphics();
		try {
			return g.getFontMetrics(new Font(Font.SANS_SERIF, Font.PLAIN, 13));
		} finally {
			g.dispose();
		}
	}

	private static double distance(Color a, Color b) {
		int dr = a.getRed() - b.getRed(), dg = a.getGreen() - b.getGreen(), db = a.getBlue() - b.getBlue();
		return Math.sqrt(dr * dr + dg * dg + db * db);
	}

	private PotentialTable cpt(String node) throws Exception {
		ProbabilisticNetwork net = (ProbabilisticNetwork) new NetIO().load(
				new File(getClass().getResource("/ChestClinic2.net").toURI()));
		return ((ProbabilisticNode) net.getNode(node)).getProbabilityFunction();
	}
}
