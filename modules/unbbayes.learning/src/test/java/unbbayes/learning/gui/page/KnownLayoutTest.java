package unbbayes.learning.gui.page;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.awt.geom.Line2D;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import java.util.ResourceBundle;

import org.junit.Test;

/** Where the picture of <i>What you already know</i> puts its boxes, arrows and words. */
public class KnownLayoutTest {

	private static final List<String> CLINIC = Arrays.asList("Asia", "Tuberculose", "Fumante", "Cance", "Bronquite",
			"TbOrca", "XRay", "Dispneia");

	private final ResourceBundle words = ResourceBundle.getBundle(PageResources.class.getName(), new Locale("en"));

	private KnownLayout of(List<String> names, int width, KnownLines.Line... lines) {
		return new KnownLayout(words, names, Arrays.asList(lines), Collections.emptySet(), text -> 7 * text.length(),
				width);
	}

	private static KnownLines.Line line(String first, KnownLines.Kind kind, String second) {
		return new KnownLines.Line(first, kind, second);
	}

	/** No arrow goes behind a box that isn't one of its ends, and no word covers a box, a word or another arrow. */
	private static void readable(KnownLayout layout) {
		List<java.awt.Rectangle> taken = new ArrayList<>();
		layout.boxes.forEach(box -> taken.add(box.at));
		for (KnownLayout.Arrow arrow : layout.arrows) {
			for (KnownLayout.Box box : layout.boxes) {
				for (int i = 1; box != arrow.from && box != arrow.to && i < arrow.path.size(); i++) {
					assertFalse(arrow.from.text + " to " + arrow.to.text + " passes behind " + box.text,
							box.at.intersectsLine(new Line2D.Double(arrow.path.get(i - 1), arrow.path.get(i))));
				}
			}
			if (arrow.label != null) {
				assertFalse(taken.stream().anyMatch(arrow.label::intersects));
				taken.add(arrow.label);
				for (KnownLayout.Arrow other : layout.arrows) {
					for (int i = 1; other != arrow && i < other.path.size(); i++) {
						assertFalse("the word of " + arrow.from.text + " to " + arrow.to.text + " is on another arrow",
								arrow.label.intersectsLine(new Line2D.Double(other.path.get(i - 1), other.path.get(i))));
					}
				}
			}
		}
	}

	@Test
	public void theFiveLinesOfTheReviewAreReadable() {
		KnownLayout layout = of(CLINIC, 950, line("Asia", KnownLines.Kind.MUST, "Tuberculose"),
				line("Asia", KnownLines.Kind.BEFORE, "Fumante"), line("Tuberculose", KnownLines.Kind.MUST, "Fumante"),
				line("Cance", KnownLines.Kind.BEFORE, "TbOrca"), line("Cance", KnownLines.Kind.BEFORE, "XRay"));
		assertEquals(5, layout.arrows.size());
		readable(layout);
		assertNotNull(layout.arrows.get(0).label);
	}

	@Test
	public void theWordOfOneOfTwoOppositeArrowsStaysOffAThirdArrow() {
		KnownLayout layout = of(Arrays.asList("Asia", "Tuberculosis", "Smoking", "Lung cancer"), 568,
				line("Lung cancer", KnownLines.Kind.CANT, "Tuberculosis"),
				line("Tuberculosis", KnownLines.Kind.CANT, "Lung cancer"),
				line("Tuberculosis", KnownLines.Kind.BEFORE, "Lung cancer"),
				line("Lung cancer", KnownLines.Kind.MUST, "Smoking"));
		readable(layout);
		assertNotNull("the third arrow keeps its word", layout.arrows.get(layout.arrows.size() - 1).label);
	}

	@Test
	public void manyLinesStayReadable() {
		Random random = new Random(7);
		for (int round = 0; round < 50; round++) {
			List<KnownLines.Line> lines = new ArrayList<>();
			for (int i = 0; i < 6; i++) {
				lines.add(line(CLINIC.get(random.nextInt(8)), KnownLines.Kind.values()[random.nextInt(3)],
						CLINIC.get(random.nextInt(8))));
			}
			readable(of(CLINIC, 560, lines.toArray(new KnownLines.Line[0])));
		}
	}

	@Test
	public void aLineAboutAllTheOthersHasOneArrowToABoxOfItsOwn() {
		KnownLayout layout = of(CLINIC, 950, line("Asia", KnownLines.Kind.CANT, KnownLines.EVERY_OTHER),
				line(KnownLines.EVERY_OTHER, KnownLines.Kind.BEFORE, "XRay"));
		assertEquals(2, layout.arrows.size());
		assertEquals(CLINIC.size() + 2, layout.boxes.size());
		assertEquals("any other variable", layout.arrows.get(0).to.text);
		assertEquals("every other variable", layout.arrows.get(1).from.text);
		readable(layout);
	}

	@Test
	public void aCircleIsTwoArrowsSideBySideAndTheMarkedLineMarksItsArrow() {
		KnownLines.Line there = line("Asia", KnownLines.Kind.MUST, "XRay");
		KnownLines.Line back = line("XRay", KnownLines.Kind.MUST, "Asia");
		KnownLayout layout = new KnownLayout(words, CLINIC, Arrays.asList(there, back), Collections.singleton(back),
				text -> 7 * text.length(), 950);
		assertFalse(layout.arrows.get(0).wrong);
		assertTrue(layout.arrows.get(1).wrong);
		assertTrue(layout.arrows.get(0).path.get(0).distance(layout.arrows.get(1).path.get(1)) > 5);
		readable(layout);
	}
}
