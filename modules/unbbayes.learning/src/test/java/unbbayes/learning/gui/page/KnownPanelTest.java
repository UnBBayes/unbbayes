package unbbayes.learning.gui.page;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.ResourceBundle;

import org.junit.Test;

import unbbayes.draw.CanvasPalette;
import unbbayes.learning.StructureConstraints;
import unbbayes.learning.gui.page.KnownLines.Kind;
import unbbayes.learning.gui.page.KnownLines.Line;

public class KnownPanelTest {

	private static final List<String> NAMES = Arrays.asList("Asia", "Tuberculosis", "TbOrCa", "Smoking");

	private final KnownLines known = new KnownLines();
	private int changes;

	private KnownPanel panel() {
		return new KnownPanel(ResourceBundle.getBundle(PageResources.class.getName(), Locale.ENGLISH), known,
				() -> NAMES, () -> changes++);
	}

	private static Object outline(KnownPanel.Row row) {
		Object mark = row.first.getClientProperty("JComponent.outline");
		return mark == null ? null : ((java.awt.Color[]) mark)[1];
	}

	@Test
	public void aLineMeansWhatTheTableSays() {
		known.lines.add(new Line("Asia", Kind.MUST, "Tuberculosis"));
		known.lines.add(new Line("Asia", Kind.CANT, "TbOrCa"));
		known.lines.add(new Line("Smoking", Kind.BEFORE, "TbOrCa"));
		StructureConstraints facts = known.constraints(NAMES);

		assertTrue(facts.isRequired("Asia", "Tuberculosis"));
		assertFalse(facts.isAllowed("Asia", "TbOrCa"));
		assertTrue("the other direction is still possible", facts.isAllowed("TbOrCa", "Asia"));
		assertFalse(facts.isAllowed("TbOrCa", "Smoking"));
		assertTrue("possible, not required", facts.isAllowed("Smoking", "TbOrCa"));
		assertFalse(facts.isRequired("Smoking", "TbOrCa"));
		assertTrue("no tiers", facts.getTiers().isEmpty() && facts.isAllowed("TbOrCa", "Tuberculosis"));
	}

	@Test
	public void everyOtherVariableAndALineThatIsNotFinished() {
		known.lines.add(new Line("Smoking", Kind.BEFORE, KnownLines.EVERY_OTHER));
		known.lines.add(new Line("Asia", Kind.MUST, null));
		known.lines.add(new Line("Smoking", Kind.BEFORE, "Asia"));

		assertEquals(3, known.count(Kind.BEFORE, NAMES));
		assertEquals(0, known.count(Kind.MUST, NAMES));
		assertTrue(known.constraints(NAMES).isBefore("Smoking", "TbOrCa"));
	}

	@Test
	public void theLinesOfACircleAreMarkedAndTheOthersAreNot() {
		known.lines.add(new Line("Asia", Kind.MUST, "Tuberculosis"));
		known.lines.add(new Line("Tuberculosis", Kind.MUST, "TbOrCa"));
		known.lines.add(new Line("Smoking", Kind.MUST, "TbOrCa"));
		KnownPanel panel = panel();
		assertFalse(panel.warning.isVisible());

		panel.add.doClick();
		Line added = known.lines.get(3);
		assertNull(added.first);
		panel.shown.get(3).first.setSelectedItem("TbOrCa");
		panel.shown.get(3).kind.setSelectedItem(Kind.BEFORE);
		panel.shown.get(3).second.setSelectedItem("Asia");

		assertTrue(panel.warning.isVisible());
		assertEquals("These lines form a circle: " + String.join(", ", known.constraints(NAMES).getCircle()) + ".",
				panel.warning.text.getText());
		assertEquals(CanvasPalette.current().warning(), outline(panel.shown.get(0)));
		assertEquals(CanvasPalette.current().warning(), outline(panel.shown.get(1)));
		assertNull(outline(panel.shown.get(2)));
		assertEquals(CanvasPalette.current().warning(), outline(panel.shown.get(3)));
		assertEquals(4, changes);
	}

	@Test
	public void anArcThatIsRequiredAndRuledOutMarksBothLines() {
		known.lines.add(new Line("Asia", Kind.MUST, "Tuberculosis"));
		known.lines.add(new Line("Tuberculosis", Kind.BEFORE, "Asia"));
		known.lines.add(new Line("Asia", Kind.CANT, "TbOrCa"));
		KnownPanel panel = panel();

		assertEquals("An arc is both required and ruled out: Asia, Tuberculosis.", panel.warning.text.getText());
		assertEquals(CanvasPalette.current().warning(), outline(panel.shown.get(0)));
		assertEquals(CanvasPalette.current().warning(), outline(panel.shown.get(1)));
		assertNull(outline(panel.shown.get(2)));
	}

	@Test
	public void removingALineKeepsTheKeyboardInItsPlace() {
		known.lines.add(new Line("Asia", Kind.MUST, "Tuberculosis"));
		known.lines.add(new Line("Smoking", Kind.CANT, "Asia"));
		KnownPanel panel = panel();
		assertEquals("Remove line 1", panel.shown.get(0).remove.getAccessibleContext().getAccessibleName());

		panel.shown.get(0).remove.doClick();
		assertEquals("Smoking", known.lines.get(0).first);
		assertSame(panel.shown.get(0).remove, panel.focused);

		panel.shown.get(0).remove.doClick();
		assertTrue(known.lines.isEmpty());
		assertSame(panel.add, panel.focused);
	}

	@Test
	public void aLineAboutOneVariableSaysSo() {
		known.lines.add(new Line("Asia", Kind.MUST, "Asia"));
		known.lines.add(new Line("Smoking", Kind.CANT, "Asia"));
		KnownPanel panel = panel();

		assertEquals("A line needs two different variables", panel.warning.title.getText());
		assertEquals("Choose another variable in the marked line.", panel.warning.text.getText());
		assertEquals(CanvasPalette.current().warning(), outline(panel.shown.get(0)));
		assertNull(outline(panel.shown.get(1)));
	}

	@Test
	public void anUnfinishedLineSaysThatItDoesNotCountYet() {
		known.lines.add(new Line("Asia", Kind.MUST, null));
		KnownPanel panel = panel();
		assertTrue(panel.unfinished.isVisible());

		panel.shown.get(0).second.setSelectedItem("Smoking");
		assertFalse(panel.unfinished.isVisible());
	}

	@Test
	public void allTheOthersReadAsNoneOfThemAfterCantPointTo() {
		known.lines.add(new Line(KnownLines.EVERY_OTHER, Kind.MUST, KnownLines.EVERY_OTHER));
		KnownPanel.Row row = panel().shown.get(0);
		assertEquals("every other variable", row.second.getToolTipText());

		row.kind.setSelectedItem(Kind.CANT);
		assertEquals("any other variable", row.second.getToolTipText());
		assertEquals("every other variable", row.first.getToolTipText());
	}

	@Test
	public void aVariableThatWasLeftOutStaysInItsLine() {
		known.lines.add(new Line("XRay", Kind.MUST, "Asia"));
		assertEquals("XRay", panel().shown.get(0).first.getSelectedItem());
	}
}
