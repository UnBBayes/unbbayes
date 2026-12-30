package unbbayes.gui.table;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;

import javax.swing.JTable;
import javax.swing.table.TableCellRenderer;
import javax.swing.table.TableColumn;

import org.junit.After;
import org.junit.Test;

import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNode;

/** The headings of a table without parents, such as the one for uncertain evidence: translated and whole (issue #4842). */
public class TableHeadingsTest {

	private final Locale before = Locale.getDefault();

	@After
	public void restore() {
		Locale.setDefault(before);
	}

	private static List<JTable> tables() {
		ProbabilisticNode node = new ProbabilisticNode();
		node.setName("N");
		node.appendState("yes");
		node.appendState("no");
		PotentialTable potentials = node.getProbabilityFunction();
		potentials.addVariable(node);
		return Arrays.asList(new GUIPotentialTableFactoryImpl(potentials).makeTable().getTable(),
				new PagedGUIPotentialTableFactoryImpl(potentials).makeTable().getTable());
	}

	private static void assertHeadings(String state, String probability) {
		for (JTable table : tables()) {
			assertEquals(state, table.getColumnModel().getColumn(0).getHeaderValue());
			assertEquals(probability, table.getColumnModel().getColumn(1).getHeaderValue());
			for (int i = 0; i < 2; i++) {
				TableColumn column = table.getColumnModel().getColumn(i);
				TableCellRenderer renderer = column.getHeaderRenderer() != null ? column.getHeaderRenderer()
						: table.getTableHeader().getDefaultRenderer();
				int needed = renderer
						.getTableCellRendererComponent(table, column.getHeaderValue(), false, false, -1, i)
						.getPreferredSize().width;
				assertTrue(column.getHeaderValue() + " is cut: " + column.getWidth() + " < " + needed,
						column.getWidth() >= needed);
			}
		}
	}

	@Test
	public void headingsAreInTheUsersLanguageAndWhole() {
		Locale.setDefault(Locale.US);
		assertHeadings("State", "Probability");
		Locale.setDefault(new Locale("pt", "BR"));
		assertHeadings("Estado", "Probabilidade");
	}
}
