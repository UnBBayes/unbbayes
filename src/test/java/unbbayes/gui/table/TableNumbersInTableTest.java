package unbbayes.gui.table;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.function.BiConsumer;

import javax.swing.JTable;
import javax.swing.JTextField;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.id.UtilityNode;

/** Typing, copying and pasting numbers in the plain table and in the one with pages, in both languages (issue #4426). */
public class TableNumbersInTableTest {

	private static final Locale PT = new Locale("pt", "BR");
	private static final float[] NUMBERS = { 250000, 1234.5f, 999999, 1000000, -250000, 0.25f, 1e-5f, 0.123456f };

	private final Locale before = Locale.getDefault();
	private final BiConsumer<JTable, String> tellerBefore = CptTableListener.teller;
	private final List<String> told = new ArrayList<String>();

	@Before
	public void listen() {
		CptTableListener.teller = (table, why) -> told.add(why);
	}

	@After
	public void restore() {
		Locale.setDefault(before);
		CptTableListener.teller = tellerBefore;
	}

	/** A utility with a parent of eight states: one row of eight numbers. */
	private static PotentialTable utility(float... values) {
		ProbabilisticNode parent = new ProbabilisticNode();
		parent.setName("Parent");
		for (int i = 0; i < NUMBERS.length; i++) {
			parent.appendState("s" + i);
		}
		UtilityNode node = new UtilityNode();
		node.setName("Value");
		PotentialTable table = (PotentialTable) node.getProbabilityFunction();
		table.addVariable(node);
		table.addVariable(parent);
		for (int i = 0; i < values.length; i++) {
			table.setValue(i, values[i]);
		}
		return table;
	}

	private static List<JTable> tables(PotentialTable potentials) {
		return Arrays.asList(new GUIPotentialTableFactoryImpl(potentials).makeTable().getTable(),
				new PagedGUIPotentialTableFactoryImpl(potentials).makeTable().getTable());
	}

	private static String copied(JTable table, int column) {
		return String.valueOf(CptTableModel.exactText(table, 0, column));
	}

	@Test
	public void everyNumberComesBackAfterCopyAndPaste() {
		for (Locale locale : new Locale[] { Locale.US, PT }) {
			Locale.setDefault(locale);
			PotentialTable potentials = utility(NUMBERS);
			for (JTable table : tables(potentials)) {
				StringBuilder text = new StringBuilder();
				for (int i = 0; i < NUMBERS.length; i++) {
					text.append(i == 0 ? "" : "\t").append(copied(table, i + 1));
				}
				for (int i = 0; i < NUMBERS.length; i++) {
					potentials.setValue(i, 7);
				}
				new ExcelAdapter(table).paste(text + "\n", 0, 1);
				for (int i = 0; i < NUMBERS.length; i++) {
					assertEquals(text.toString(), NUMBERS[i], potentials.getValue(i), 0);
					assertEquals(TableNumber.show(NUMBERS[i], locale), table.getValueAt(0, i + 1));
				}
			}
		}
		assertEquals(Arrays.asList(), told);
	}

	/** What a cell shows can be typed. */
	@Test
	public void aLargeNumberTypedAsItIsShownStaysTheSame() {
		for (Locale locale : new Locale[] { Locale.US, PT }) {
			Locale.setDefault(locale);
			PotentialTable potentials = utility(NUMBERS);
			for (JTable table : tables(potentials)) {
				for (int i = 0; i < 7; i++) {
					String shown = (String) table.getValueAt(0, i + 1);
					potentials.setValue(i, 7);
					table.setValueAt(shown, 0, i + 1);
					assertEquals(shown, NUMBERS[i], potentials.getValue(i), 0);
					assertEquals(shown, table.getValueAt(0, i + 1));
				}
			}
		}
	}

	@Test
	public void theCellShowsWhatIsStored() {
		Locale.setDefault(Locale.US);
		PotentialTable potentials = utility(NUMBERS);
		for (JTable table : tables(potentials)) {
			table.setValueAt("1,250,000", 0, 1);
			assertEquals(1250000, potentials.getValue(0), 0);
			assertEquals("1250000", table.getValueAt(0, 1));
			table.setValueAt("250.000", 0, 1);
			assertEquals("250", table.getValueAt(0, 1));
			table.setValueAt("0,5", 0, 1);
			assertEquals("0.5", table.getValueAt(0, 1));
		}
	}

	@Test
	public void aTextWithTwoReadingsChangesNothingAndSaysWhy() {
		Locale.setDefault(Locale.US);
		PotentialTable potentials = utility(120);
		for (JTable table : tables(potentials)) {
			told.clear();
			table.setValueAt("250,000", 0, 1);
			assertEquals(120, potentials.getValue(0), 0);
			assertEquals("120", table.getValueAt(0, 1));
			assertEquals(Arrays.asList("“250,000” can mean 250000 or 250. The cell keeps 120."), told);
			table.setValueAt("", 0, 1);
			assertEquals("an emptied cell gets its number back, without a message", "120", table.getValueAt(0, 1));
			assertEquals(1, told.size());
		}
	}

	/** One bad text, and no cell changes. */
	@Test
	public void aPasteIsAllOrNothing() {
		Locale.setDefault(PT);
		PotentialTable potentials = utility(1, 2, 3);
		for (JTable table : tables(potentials)) {
			told.clear();
			new ExcelAdapter(table) {
				@Override
				void tellRefused(String why) {
					told.add(why);
				}
			}.paste("10\t250.000\t30", 0, 1);
			assertEquals(1, potentials.getValue(0), 0);
			assertEquals(2, potentials.getValue(1), 0);
			assertEquals("1", table.getValueAt(0, 1));
			assertEquals(Arrays.asList("Não foi colado: “250.000” pode significar 250000 ou 250."), told);
		}
	}

	/** A cell that was only opened keeps all its digits. */
	@Test
	public void editingStartsWithTheWholeNumber() {
		Locale.setDefault(PT);
		PotentialTable potentials = utility(0.123456f);
		for (JTable table : tables(potentials)) {
			assertEquals("0,1235", table.getValueAt(0, 1));
			JTextField field = (JTextField) table.getColumnModel().getColumn(1).getCellEditor().getTableCellEditorComponent(table, "0,1235", true, 0, 1);
			assertEquals("0,123456", field.getText());
			table.setValueAt(field.getText(), 0, 1);
			assertEquals(0.123456f, potentials.getValue(0), 0);
		}
	}

	/** On a later page a cell stores, copies and keeps its own number, not one of the first page. */
	@Test
	public void aLaterPageUsesItsOwnNumbers() {
		Locale.setDefault(Locale.US);
		PotentialTable potentials = utility(NUMBERS);
		PagedGUIPotentialTableFactoryImpl.PagedGUIPotentialTableImpl paged =
				new PagedGUIPotentialTableFactoryImpl(potentials).new PagedGUIPotentialTableImpl(potentials, 4);
		paged.setCurrentPageCell(4);
		JTable table = paged.getTable();
		assertEquals("-250000", table.getValueAt(0, 1));
		assertEquals("0.123456", copied(table, 4));
		table.setValueAt("0.654321", 0, 4);
		assertEquals(0.654321f, potentials.getValue(7), 0);
		assertEquals(1000000, potentials.getValue(3), 0);
		assertEquals("0.6543", table.getValueAt(0, 4));
	}

	@Test
	public void aStatesNameIsNotANumber() {
		Locale.setDefault(Locale.US);
		ProbabilisticNode node = new ProbabilisticNode();
		node.setName("Node");
		node.appendState("a");
		node.appendState("b");
		node.getProbabilityFunction().addVariable(node);
		for (JTable table : tables(node.getProbabilityFunction())) {
			new ExcelAdapter(table).paste("250,000", 1, 0);
			assertEquals("250,000", node.getStateAt(1));
			assertEquals("250,000", copied2(table));
			table.setValueAt(" ", 1, 0);
			assertEquals("250,000", table.getValueAt(1, 0));
		}
		assertTrue(told.isEmpty());
	}

	private static String copied2(JTable table) {
		return String.valueOf(CptTableModel.exactText(table, 1, 0));
	}
}
