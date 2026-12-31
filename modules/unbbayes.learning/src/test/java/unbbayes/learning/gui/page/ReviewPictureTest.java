package unbbayes.learning.gui.page;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;

import java.awt.Graphics2D;
import java.awt.event.ComponentEvent;
import java.awt.event.FocusEvent;
import java.awt.event.FocusListener;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.ResourceBundle;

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

	/** @return the pixels of a canvas with arcs a to b and b to c */
	private int[] painted(List<String> labels, boolean dashed) throws Exception {
		BufferedImage image = new BufferedImage(600, 400, BufferedImage.TYPE_INT_RGB);
		SwingUtilities.invokeAndWait(() -> {
			ReviewPicture drawn = new ReviewPicture(() -> {
			});
			drawn.setSize(600, 400);
			drawn.show(Arrays.asList("a", "b", "c"),
					Arrays.asList(new String[] { "a", "b" }, new String[] { "b", "c" }), labels,
					Arrays.asList(false, dashed), Arrays.asList("first", "second"));
			Graphics2D g = image.createGraphics();
			drawn.printAll(g);
			g.dispose();
		});
		return image.getRGB(0, 0, 600, 400, null, 0, 600);
	}

	@Test
	public void theSharesAndTheDashesAreDrawn() throws Exception {
		List<String> shares = Arrays.asList("73%", "100%");
		int[] both = painted(shares, true);
		assertFalse("no dashed line", Arrays.equals(both, painted(shares, false)));
		assertFalse("no shares", Arrays.equals(both, painted(Arrays.asList("", ""), true)));
	}

	@Test
	public void longNamesThatStartAlikeAreBothShown() throws Exception {
		String start = String.join("", Collections.nCopies(100, "long name "));
		SwingUtilities.invokeAndWait(() -> picture.show(Arrays.asList(start + "a", start + "b"), new ArrayList<String[]>(),
				new ArrayList<String>(), new ArrayList<Boolean>(), new ArrayList<String>()));
		assertEquals(2, picture.getComponentCount());
	}

	@Test
	public void aVeryLongNameIsCutInTheNode() throws Exception {
		String name = String.join("", Collections.nCopies(100, "long name "));
		SwingUtilities.invokeAndWait(() -> picture.show(Arrays.asList(name), new ArrayList<String[]>(),
				new ArrayList<String>(), new ArrayList<Boolean>(), new ArrayList<String>()));
		assertEquals(KnownPicture.shortened(name), ((UShape) picture.getComponent(0)).getNode().getName());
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
		SwingUtilities.invokeAndWait(() -> {
			assertEquals("second", line(1).getAccessibleContext().getAccessibleName());
			for (FocusListener each : line(1).getFocusListeners()) {
				each.focusGained(new FocusEvent(line(1), FocusEvent.FOCUS_GAINED));
			}
		});
		SwingUtilities.invokeAndWait(() -> assertEquals(1, picture.selected));
		// scrolling moves the canvas, and the arc stays selected
		SwingUtilities.invokeAndWait(() -> picture.componentMoved(new ComponentEvent(picture, ComponentEvent.COMPONENT_MOVED)));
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
