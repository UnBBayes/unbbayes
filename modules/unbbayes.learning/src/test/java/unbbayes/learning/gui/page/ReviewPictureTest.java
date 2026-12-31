package unbbayes.learning.gui.page;

import static org.junit.Assert.assertEquals;

import java.awt.Graphics2D;
import java.awt.event.FocusEvent;
import java.awt.event.FocusListener;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.Arrays;
import java.util.Locale;
import java.util.ResourceBundle;

import javax.imageio.ImageIO;
import javax.swing.SwingUtilities;

import org.junit.Test;

import unbbayes.draw.UShape;
import unbbayes.draw.UShapeLine;

/** The learned arcs are shown on Core's canvas, and one can be selected (#1096). */
public class ReviewPictureTest {

	private static final ResourceBundle WORDS = ResourceBundle.getBundle(PageResources.class.getName(), Locale.ENGLISH);

	private final ReviewPicture picture = new ReviewPicture(() -> {
	});

	private void showTwoArcs() throws Exception {
		SwingUtilities.invokeAndWait(() -> {
			picture.setSize(600, 400);
			picture.show(Arrays.asList("a", "b", "c"),
					Arrays.asList(new String[] { "a", "b" }, new String[] { "b", "c" }), Arrays.asList("73%", "100%"),
					Arrays.asList(false, true), Arrays.asList("first", "second"));
		});
	}

	/** A picture for the designer, only where a folder for it is named. */
	private void paint() {
		String folder = System.getProperty("learning.pictures");
		if (folder == null) {
			return;
		}
		BufferedImage image = new BufferedImage(600, 400, BufferedImage.TYPE_INT_RGB);
		Graphics2D g = image.createGraphics();
		picture.printAll(g);
		g.dispose();
		try {
			ImageIO.write(image, "png", new File(folder, "review-canvas.png"));
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
	}

	private UShapeLine line(int arc) {
		for (java.awt.Component each : picture.getComponents()) {
			if (each instanceof UShapeLine && ((UShapeLine) each).getEdge() == picture.edges().get(arc)) {
				return (UShapeLine) each;
			}
		}
		throw new AssertionError("no line for arc " + arc);
	}

	@Test
	public void anArcThatGetsTheFocusOrIsClickedIsSelectedAndRead() throws Exception {
		showTwoArcs();
		SwingUtilities.invokeAndWait(this::paint);
		SwingUtilities.invokeAndWait(() -> {
			assertEquals("second", line(1).getAccessibleContext().getAccessibleName());
			for (FocusListener each : line(1).getFocusListeners()) {
				each.focusGained(new FocusEvent(line(1), FocusEvent.FOCUS_GAINED));
			}
		});
		SwingUtilities.invokeAndWait(() -> assertEquals(1, picture.selected));
		SwingUtilities.invokeAndWait(() -> {
			picture.setShapeStateAll(UShape.STATE_NONE, null);
			line(0).setState(UShape.STATE_SELECTED, null);
			picture.onSelectionChanged();
		});
		SwingUtilities.invokeAndWait(() -> assertEquals(0, picture.selected));
	}

	@Test
	public void anArcIsReadWithItsShare() {
		assertEquals("From Cancer to Dyspnoea; share of resamples: connected in 51% of 200 resamples",
				ReviewPicture.described(WORDS, "Cancer", "Dyspnoea", "51%", 200, false));
		assertEquals("From a to b; direction not certain", ReviewPicture.described(WORDS, "a", "b", null, 0, true));
	}
}
