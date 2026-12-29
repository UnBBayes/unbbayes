package unbbayes.gui.table.extension;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import javax.swing.JTable;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import unbbayes.gui.table.ExcelAdapter;
import unbbayes.gui.table.GUIPotentialTableImpl;
import unbbayes.prs.Edge;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;

/** Numbers typed, pasted and kept in the Noisy-MAX tables, in English and Portuguese (#4474). */
public class TableNumbersTest {

	private final Locale before = Locale.getDefault();
	private final List<String> told = new ArrayList<String>();
	private PotentialTable cpt;

	@Before
	public void listen() throws Exception {
		NumberCellsModel.teller = told::add;
		ProbabilisticNetwork net = new ProbabilisticNetwork("n");
		ProbabilisticNode child = node(net, "child");
		ProbabilisticNode parent = node(net, "parent");
		net.addEdge(new Edge(parent, child));
		cpt = child.getProbabilityFunction();
		cpt.setValue(0, 1f);
		cpt.setValue(1, 0f);
		cpt.setValue(2, 1f);
		cpt.setValue(3, 0f);
	}

	@After
	public void reset() {
		Locale.setDefault(before);
	}

	private static ProbabilisticNode node(ProbabilisticNetwork net, String name) {
		ProbabilisticNode node = new ProbabilisticNode();
		node.setName(name);
		node.appendState("no");
		node.appendState("yes");
		node.getProbabilityFunction().addVariable(node);
		node.initMarginalList();
		net.addNode(node);
		return node;
	}

	private JTable table() {
		return ((GUIPotentialTableImpl) new NoisyMaxPotentialTableGUI(cpt).makeTable()).getTable();
	}

	/** what the cell of the one state "yes" of the parent holds, after the 1st state of the child */
	private float stored() {
		return cpt.getValue(cpt.getLinearCoord(new int[] { 1, 1 }));
	}

	@Test
	public void typedAndPastedInBothLanguages() throws Exception {
		for (Locale locale : new Locale[] { Locale.ENGLISH, new Locale("pt", "BR") }) {
			Locale.setDefault(locale);
			for (String text : new String[] { "0.25", "0,25", "0.123456" }) {
				float expected = Float.parseFloat(text.replace(',', '.'));
				JTable typed = table();
				typed.setValueAt(text, 0, 1);
				assertEquals(locale + " " + text, expected, stored(), 0f);

				cpt.setValue(cpt.getLinearCoord(new int[] { 1, 1 }), 0f);
				JTable pasted = table();
				Method paste = ExcelAdapter.class.getDeclaredMethod("paste", String.class, int.class, int.class);
				paste.setAccessible(true);
				paste.invoke(new ExcelAdapter(pasted), text, 0, 1);
				assertEquals(locale + " pasted " + text, expected, stored(), 0f);
			}
		}
		assertTrue(told.toString(), told.isEmpty());
	}

	@Test
	public void theCellShowsFourDecimalsAndKeepsAll() {
		Locale.setDefault(Locale.ENGLISH);
		JTable table = table();
		table.setValueAt("0.123456", 0, 1);
		assertEquals("0.1235", table.getValueAt(0, 1));
		assertEquals(0.123456f, ((NumberCellsModel) table.getModel()).numberAt(0, 1), 0f);
	}

	@Test
	public void twoReadingsAreRefused() {
		Locale.setDefault(Locale.ENGLISH);
		JTable table = table();
		table.setValueAt("0,5", 0, 1);
		table.setValueAt("0,125", 0, 1);
		assertEquals(0.125f, stored(), 0f); // "0,125" has one reading: no group starts with 0
		table.setValueAt("1,234", 0, 1);
		assertEquals(0.125f, stored(), 0f);
		assertEquals(1, told.size());
		assertTrue(told.get(0), told.get(0).contains("1234") && told.get(0).contains("1.234"));
	}

	@Test
	public void weightsReadTheSameWay() {
		Locale.setDefault(Locale.ENGLISH);
		NumberCellsModel model = new NumberCellsModel(new String[] { "parent" }, new float[][] { { 0f, 1f } }, new String[] { "Node", "Weight" });
		model.setValueAt("1,234", 0, 1);
		assertEquals(1f, model.numberAt(0, 1), 0f);
		assertEquals(1, told.size());
		model.setValueAt("0,25", 0, 1);
		assertEquals(0.25f, model.numberAt(0, 1), 0f);
		model.setValueAt("", 0, 1);
		assertEquals(0.25f, model.numberAt(0, 1), 0f);
	}
}
