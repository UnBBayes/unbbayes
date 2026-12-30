package unbbayes.gui.mebn.editor;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.awt.Dimension;
import java.awt.Rectangle;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

import org.junit.Test;

/** Where the frames of the full MTheory are (#4745). */
public class FramePackingTest {

	@Test
	public void noFrameCoversAnotherAndTheShapeDecides() {
		Random random = new Random(4745);
		List<Dimension> frames = new ArrayList<>();
		for (int i = 0; i < 22; i++) { // as many as Hepar II has
			frames.add(new Dimension(150 + random.nextInt(500), 90 + random.nextInt(300)));
		}
		for (FramePacking.Shape shape : FramePacking.Shape.values()) {
			List<Rectangle> places = FramePacking.arrange(frames, shape);
			assertEquals(frames.size(), places.size());
			for (int i = 0; i < places.size(); i++) {
				assertEquals(frames.get(i), places.get(i).getSize());
				List<Rectangle> others = new ArrayList<>(places);
				others.remove(i);
				assertTrue("frame " + i, FramePacking.isFree(places.get(i), others));
				assertTrue(places.get(i).x >= 0 && places.get(i).y >= 0);
			}
		}
		Dimension wide = FramePacking.sizeOf(FramePacking.arrange(frames, FramePacking.Shape.WIDE));
		Dimension tall = FramePacking.sizeOf(FramePacking.arrange(frames, FramePacking.Shape.TALL));
		assertTrue(wide + " is wider than " + tall, (double) wide.width / wide.height > (double) tall.width / tall.height);
		assertTrue(FramePacking.Shape.TALL.scaleOf(tall) >= FramePacking.Shape.TALL.scaleOf(wide));
	}

	@Test
	public void oneFrameAndNone() {
		assertEquals(Collections.singletonList(new Rectangle(0, 0, 200, 100)),
				FramePacking.arrange(Collections.singletonList(new Dimension(200, 100)), FramePacking.Shape.WIDE));
		assertTrue(FramePacking.arrange(Collections.<Dimension>emptyList(), FramePacking.Shape.TALL).isEmpty());
	}
	/** A frame that is dropped on another goes to the nearest free place, and a step of the keyboard jumps over it. */
	@Test
	public void aMovedFrameNeverEndsOnAnother() {
		java.awt.Rectangle first = new java.awt.Rectangle(20, 20, 100, 100), second = new java.awt.Rectangle(148, 20, 100, 100);
		java.util.List<java.awt.Rectangle> others = java.util.Collections.singletonList(second);
		java.awt.Point near = FramePacking.nearestFree(new java.awt.Rectangle(130, 30, 100, 100), others);
		org.junit.Assert.assertTrue(FramePacking.isFree(new java.awt.Rectangle(near.x, near.y, 100, 100), others));
		org.junit.Assert.assertEquals(new java.awt.Point(276, 20), FramePacking.step(first, 1, 0, 10, others));
		org.junit.Assert.assertEquals("not past the edge", first.getLocation(), FramePacking.step(first, -1, 0, 10, others));
		org.junit.Assert.assertEquals(new java.awt.Point(20, 30), FramePacking.step(first, 0, 1, 10, others));
		java.awt.Rectangle grown = new java.awt.Rectangle(20, 20, 140, 100);
		java.util.List<java.awt.Rectangle> all = java.util.Arrays.asList(grown, new java.awt.Rectangle(second));
		FramePacking.makeRoom(all);
		org.junit.Assert.assertEquals("pushed as little as it takes", new java.awt.Point(188, 20), all.get(1).getLocation());
	}

}
