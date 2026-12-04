package unbbayes.gui.table;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.awt.Color;
import java.awt.Component;

import javax.swing.JLabel;
import javax.swing.JTable;
import javax.swing.SwingConstants;

import org.junit.AfterClass;
import org.junit.Test;

import com.formdev.flatlaf.FlatDarkLaf;
import com.formdev.flatlaf.FlatLightLaf;

import unbbayes.draw.CanvasPalette;

/** Unit tests for the CPT parent-name and state-name cells (issues #7 and #50). */
public class GroupableTableCellRendererTest {

	@AfterClass
	public static void restoreLightLaf() {
		FlatLightLaf.setup();
	}

	@Test
	public void legacyHeaderColoursFollowThePalette() {
		for (CanvasPalette p : new CanvasPalette[] {CanvasPalette.LIGHT, CanvasPalette.DARK}) {
			assertArrayEquals(new Color[] {p.mutedText(), p.tableHeader()},
					GroupableTableCellRenderer.themedColors(Color.WHITE, Color.BLUE, p));
			assertArrayEquals(new Color[] {p.tableHeaderText(), p.tableHeader()},
					GroupableTableCellRenderer.themedColors(Color.BLACK, Color.YELLOW, p));
		}
	}

	@Test
	public void otherColoursAreKept() {
		Color fg = new Color(1, 2, 3), bg = new Color(200, 100, 50);
		assertArrayEquals(new Color[] {fg, bg},
				GroupableTableCellRenderer.themedColors(fg, bg, CanvasPalette.DARK));
	}

	@Test
	public void headerTextIsReadableInBothThemes() {
		for (CanvasPalette p : new CanvasPalette[] {CanvasPalette.LIGHT, CanvasPalette.DARK}) {
			assertTrue(contrast(p.tableHeaderText(), p.tableHeader()) >= 7);
			// parent names are muted, but still body-text readable
			assertTrue(contrast(p.mutedText(), p.tableHeader()) >= 4.5);
		}
	}

	@Test
	public void rendererUsesDarkColoursUnderDarkLaf() {
		FlatDarkLaf.setup();
		JTable table = new JTable(1, 1);
		JLabel c = (JLabel) new GroupableTableCellRenderer()
				.getTableCellRendererComponent(table, "T", false, false, -1, 0);
		assertEquals(CanvasPalette.DARK.tableHeader(), c.getBackground());
		assertEquals(CanvasPalette.DARK.mutedText(), c.getForeground());
		assertEquals("parent names sit next to their states", SwingConstants.RIGHT, c.getHorizontalAlignment());
		assertTrue(c.getFont().isBold());
		JLabel state = (JLabel) new GroupableTableCellRenderer(Color.BLACK, Color.YELLOW)
				.getTableCellRendererComponent(table, "no", false, false, 0, 0);
		assertEquals(CanvasPalette.DARK.tableHeader(), state.getBackground());
		assertEquals(CanvasPalette.DARK.tableHeaderText(), state.getForeground());
		assertEquals(SwingConstants.LEFT, state.getHorizontalAlignment());
	}

	@Test
	public void selectedStateNameIsTintedWithTheAccent() {
		FlatLightLaf.setup();
		JTable table = new JTable(1, 1);
		Component state = new GroupableTableCellRenderer(Color.BLACK, Color.YELLOW)
				.getTableCellRendererComponent(table, "no", true, true, 0, 0);
		assertEquals(CptTableStyle.cellBackground(CanvasPalette.LIGHT, true, false, true, false, false),
				state.getBackground());
	}

	@Test
	public void customColoursKeepTheOldLook() {
		JTable table = new JTable(1, 1);
		Color fg = new Color(10, 20, 30), bg = new Color(200, 210, 220);
		JLabel c = (JLabel) new GroupableTableCellRenderer(fg, bg)
				.getTableCellRendererComponent(table, "x", false, false, 0, 0);
		assertEquals(fg, c.getForeground());
		assertEquals(bg, c.getBackground());
		assertEquals(SwingConstants.CENTER, c.getHorizontalAlignment());
	}

	private static double lum(Color c) {
		double[] v = {c.getRed() / 255.0, c.getGreen() / 255.0, c.getBlue() / 255.0};
		for (int i = 0; i < 3; i++) {
			v[i] = v[i] <= 0.03928 ? v[i] / 12.92 : Math.pow((v[i] + 0.055) / 1.055, 2.4);
		}
		return 0.2126 * v[0] + 0.7152 * v[1] + 0.0722 * v[2];
	}

	private static double contrast(Color a, Color b) {
		double x = lum(a), y = lum(b);
		return (Math.max(x, y) + 0.05) / (Math.min(x, y) + 0.05);
	}
}
