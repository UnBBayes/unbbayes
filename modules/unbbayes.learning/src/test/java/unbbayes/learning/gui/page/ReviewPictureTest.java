package unbbayes.learning.gui.page;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.util.Arrays;
import java.util.Collections;
import java.util.Locale;
import java.util.ResourceBundle;

import org.junit.Test;

/** The arcs of a learned network are drawn with their words, and one can be selected (#1096). */
public class ReviewPictureTest {

	private int told;
	private final ReviewPicture picture = new ReviewPicture(() -> told++);

	private void showTwoArcs() {
		picture.show(Arrays.asList("a", "b", "c"), Arrays.asList(new String[] { "a", "b" }, new String[] { "b", "c" }),
				Arrays.asList("73%", "100%"), Arrays.asList(false, true));
		picture.setSize(600, 400);
		Graphics2D g = new BufferedImage(600, 400, BufferedImage.TYPE_INT_RGB).createGraphics();
		picture.paint(g);
		g.dispose();
	}

	private void press(String key) {
		picture.getActionMap().get(key).actionPerformed(null);
	}

	@Test
	public void theArrowKeysGoFromArcToArc() {
		showTwoArcs();
		assertEquals(-1, picture.selected);
		press("RIGHT");
		assertEquals(0, picture.selected);
		press("DOWN");
		assertEquals(1, picture.selected);
		press("RIGHT");
		assertEquals(0, picture.selected);
		press("LEFT");
		assertEquals(1, picture.selected);
		assertEquals(4, told);
	}

	@Test
	public void aClickOnTheWordOfAnArcSelectsIt() {
		showTwoArcs();
		Rectangle word = picture.placed().arrows.get(1).label;
		picture.dispatchEvent(new MouseEvent(picture, MouseEvent.MOUSE_PRESSED, 0, 0,
				(int) word.getCenterX() + 16, (int) word.getCenterY(), 1, false, MouseEvent.BUTTON1));
		assertEquals(1, picture.selected);
	}

	@Test
	public void aVeryLongNameIsCutWhereItIsSaid() {
		String name = String.join("", Collections.nCopies(1000, "n"));
		KnownLines known = new KnownLines();
		known.lines.add(new KnownLines.Line(name, KnownLines.Kind.MUST, "b"));
		KnownPicture lines = new KnownPicture(
				ResourceBundle.getBundle(PageResources.class.getName(), Locale.ENGLISH), known, line -> {
				});
		lines.show(Arrays.asList(name, "b"), Collections.emptySet());

		String said = lines.getAccessibleContext().getAccessibleDescription();
		assertTrue(said, said.contains("n\u2026") && said.length() < 400);
	}
}
