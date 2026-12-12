package unbbayes.gui.table;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.awt.Insets;
import java.io.File;

import javax.swing.JLabel;
import javax.swing.JTable;
import javax.swing.SwingConstants;

import org.junit.Test;

import unbbayes.io.NetIO;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;

/** Tests for {@link CptValueRenderer} and its use by the CPT table factories. */
public class CptValueRendererTest {

	/** Values are right-aligned, keep their text and have padding on both sides. */
	@Test
	public void rendersRightAlignedWithPadding() {
		JTable table = new JTable(new Object[][] { { "0.95" } }, new Object[] { "x" });
		JLabel label = (JLabel) new CptValueRenderer().getTableCellRendererComponent(
				table, "0.95", false, false, 0, 0);
		assertEquals(SwingConstants.RIGHT, label.getHorizontalAlignment());
		assertEquals("0.95", label.getText());
		Insets insets = label.getInsets();
		assertTrue("left padding " + insets.left, insets.left >= CptValueRenderer.PADDING);
		assertTrue("right padding " + insets.right, insets.right >= CptValueRenderer.PADDING);
	}

	/** Repeated calls do not keep adding padding (the border is rebuilt each time). */
	@Test
	public void paddingDoesNotGrow() {
		JTable table = new JTable(new Object[][] { { "1" } }, new Object[] { "x" });
		CptValueRenderer renderer = new CptValueRenderer();
		int first = ((JLabel) renderer.getTableCellRendererComponent(table, "1", false, false, 0, 0)).getInsets().left;
		int second = ((JLabel) renderer.getTableCellRendererComponent(table, "1", false, false, 0, 0)).getInsets().left;
		assertEquals(first, second);
	}

	/** Both CPT table factories use it for the value columns. */
	@Test
	public void factoriesUseItForValues() throws Exception {
		ProbabilisticNetwork net = (ProbabilisticNetwork) new NetIO().load(
				new File(getClass().getResource("/ChestClinic2.net").toURI()));
		PotentialTable cpt = ((ProbabilisticNode) net.getNode("Dyspnoea")).getProbabilityFunction();

		JTable paged = new PagedGUIPotentialTableFactoryImpl(cpt).makeTable().getTable();
		assertTrue(paged.getDefaultRenderer(Object.class) instanceof CptValueRenderer);
		JTable plain = new GUIPotentialTableFactoryImpl(cpt).makeTable().getTable();
		assertTrue(plain.getDefaultRenderer(Object.class) instanceof CptValueRenderer);
	}
}
