package unbbayes.gui.umpst;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ResourceBundle;

import javax.imageio.ImageIO;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.LookAndFeel;
import javax.swing.UIManager;
import javax.swing.table.DefaultTableModel;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import com.formdev.flatlaf.FlatDarkLaf;

/**
 * The UMP-ST traceability tables are readable in the dark theme, and the entity form's border names an
 * entity (#570).
 */
public class TraceabilityTablesTest {

	private LookAndFeel previous;

	@Before
	public void useDarkTheme() throws Exception {
		previous = UIManager.getLookAndFeel();
		UIManager.setLookAndFeel(new FlatDarkLaf());
	}

	@After
	public void restoreTheme() throws Exception {
		UIManager.setLookAndFeel(previous);
	}

	private static JTable traceTable() {
		Object[][] data = { { "Hypothesis", "The ship is hostile" }, { "Entity", "Starship" } };
		return new JTable(new DefaultTableModel(data, new Object[] { "Type", "Name" }));
	}

	/** The table stays enabled (so its text isn't drawn as disabled), in the theme's colours, not white. */
	@Test
	public void tableKeepsTheThemeColoursAndNormalText() {
		JTable table = TraceabilityTables.readOnly(traceTable());
		assertTrue("a disabled table draws its text light grey in the dark theme", table.isEnabled());
		assertEquals(UIManager.getColor("Table.background"), table.getBackground());
		assertNotEquals(Color.WHITE, table.getBackground());
		assertNotEquals(Color.WHITE, table.getGridColor());
	}

	/** Nothing in the table can be edited or selected. */
	@Test
	public void tableIsReadOnly() {
		JTable table = TraceabilityTables.readOnly(traceTable());
		assertFalse(table.editCellAt(0, 1));
		assertFalse(table.editCellAt(1, 0));
		assertFalse(table.getRowSelectionAllowed());
		assertFalse(table.isFocusable());
	}

	/**
	 * Paints a traceability table in the dark theme (printAll, no window) to target/traceability-dark.png
	 * for the review; its cells are dark, not white.
	 */
	@Test
	public void paintsDarkInTheDarkTheme() throws Exception {
		JTable table = TraceabilityTables.readOnly(traceTable());
		JScrollPane pane = new JScrollPane(table);
		pane.setSize(400, 90);
		pane.doLayout();
		pane.getViewport().doLayout();
		table.setSize(table.getPreferredSize());
		BufferedImage image = new BufferedImage(400, 90, BufferedImage.TYPE_INT_RGB);
		Graphics2D g = image.createGraphics();
		pane.printAll(g);
		g.dispose();
		ImageIO.write(image, "png", new File("target/traceability-dark.png"));
		// a cell's background: inside the first data row, left of its text
		int y = table.getRowHeight() + table.getTableHeader().getPreferredSize().height + table.getRowHeight() / 2;
		assertNotEquals(Color.WHITE.getRGB(), image.getRGB(3, y));
	}

	/** Each form's border has its own title; the entity form no longer reuses the goal's "Goals Details". */
	@Test
	public void entityFormHasItsOwnTitle() throws Exception {
		ResourceBundle resource = ResourceBundle.getBundle(unbbayes.gui.umpst.resources.Resources.class.getName());
		assertEquals("Entity Details", resource.getString("ttEntityDetails"));
		assertEquals("Goal Details", resource.getString("ttGoalDetails"));
		assertEquals("Hypothesis Details", resource.getString("ttHypothesisDetails"));
		try (InputStream in = getClass().getResourceAsStream("/unbbayes/gui/umpst/entity/EntitiesEditionPanel.class")) {
			String bytes = new String(in.readAllBytes(), StandardCharsets.ISO_8859_1);
			assertFalse(bytes.contains("Goals Details"));
			assertTrue(bytes.contains("ttEntityDetails"));
		}
	}

	/**
	 * The goal, hypothesis, entity and rule forms build their traceability tables with
	 * {@link TraceabilityTables#readOnly(JTable)} and no longer force white (java.awt.Color.WHITE).
	 */
	@Test
	public void formsUseTheReadOnlyTablesAndNoWhite() throws Exception {
		String[] forms = { "goal/GoalsEditionPanel", "goal/HypothesisEditionPanel", "entity/EntitiesEditionPanel",
				"rule/RulesEditionPanel" };
		for (String form : forms) {
			try (InputStream in = getClass().getResourceAsStream("/unbbayes/gui/umpst/" + form + ".class")) {
				String bytes = new String(in.readAllBytes(), StandardCharsets.ISO_8859_1);
				assertTrue(form, bytes.contains("unbbayes/gui/umpst/TraceabilityTables"));
				assertFalse(form + " still sets a white colour", bytes.contains("WHITE"));
			}
		}
	}
}
