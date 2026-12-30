package unbbayes.draw;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.awt.Graphics2D;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;

import javax.swing.SwingUtilities;

import org.junit.Test;

import unbbayes.prs.Edge;
import unbbayes.prs.Node;
import unbbayes.prs.bn.ProbabilisticNode;

/** Text on an arc (#3133): only where asked for, above the other arcs, away from nodes, and part of the arc for the mouse. */
public class ArcLabelsTest {

	private final UCanvas canvas = new UCanvas();

	private UShape node(String name, int x, int y) {
		ProbabilisticNode node = new ProbabilisticNode();
		node.setName(name);
		UShape shape = new UShapeProbabilisticNode(canvas, node, x, y, 80, 40);
		canvas.addShape(shape);
		return shape;
	}

	private UShapeLine arc(UShape from, UShape to) {
		UShapeLine line = new UShapeLine(canvas, from, to);
		line.setEdge(new Edge(from.getNode(), to.getNode()));
		canvas.addShape(line);
		line.update();
		return line;
	}

	private BufferedImage paint() {
		canvas.setSize(600, 400);
		BufferedImage image = new BufferedImage(600, 400, BufferedImage.TYPE_INT_RGB);
		Graphics2D g = image.createGraphics();
		canvas.paintAtActualSize(g);
		g.dispose();
		return image;
	}

	@Test
	public void noTextUnlessACallerAsks() throws Exception {
		SwingUtilities.invokeAndWait(() -> {
			UShapeLine line = arc(node("A", 20, 180), node("B", 500, 180));
			paint();
			assertNull(line.labelBox);
			assertFalse("beside the arc", line.contains(line.getWidth() / 2, line.getHeight() / 2 - 10));
		});
	}

	@Test
	public void theBoxStandsInTheMiddleAndBelongsToTheArc() throws Exception {
		SwingUtilities.invokeAndWait(() -> {
			UShapeLine line = arc(node("A", 20, 180), node("B", 500, 180));
			canvas.setArcLabels(edge -> "73%");
			int plain = paint().getRGB(300, 193);
			Rectangle2D box = line.labelBox;
			assertNotNull(box);
			assertEquals(300, box.getCenterX(), 3);
			assertEquals(200, box.getCenterY(), 3);
			assertTrue("a click on the text is a click on the arc",
					line.contains(line.getWidth() / 2, line.getHeight() / 2 - 7));
			canvas.setArcLabels(null);
			assertNotEquals(plain, paint().getRGB(300, 193));
			assertNull(line.labelBox);
		});
	}

	@Test
	public void noOtherBoxTakesTheSamePlace() throws Exception {
		SwingUtilities.invokeAndWait(() -> {
			UShapeLine across = arc(node("A", 20, 180), node("B", 500, 180));
			UShapeLine down = arc(node("C", 260, 10), node("D", 260, 340));
			canvas.setArcLabels(edge -> "a long label that reaches far");
			paint();
			assertFalse(across.labelBox.intersects(down.labelBox));
		});
	}

	@Test
	public void theSelectedBoxStillCoversTheArcBelow() throws Exception {
		SwingUtilities.invokeAndWait(() -> {
			UShapeLine across = arc(node("A", 20, 180), node("B", 500, 180));
			UShapeLine down = arc(node("C", 260, 10), node("D", 260, 340));
			canvas.setArcLabels(edge -> "a very long label that cannot keep clear of the other arc at all, anywhere");
			across.setState(UShape.STATE_SELECTED, null);
			BufferedImage image = paint();
			Rectangle2D box = across.labelBox;
			int y = (int) box.getY() + 3;
			assertTrue("the box lies on the other arc", box.intersectsLine(300, 0, 300, 400));
			assertEquals("no line shows through", image.getRGB((int) box.getX() + 8, y), image.getRGB(300, y));
		});
	}

	@Test
	public void whereArcsCrossTheBoxesMoveOffTheOtherArc() throws Exception {
		SwingUtilities.invokeAndWait(() -> {
			UShapeLine across = arc(node("A", 20, 180), node("B", 500, 180));
			UShapeLine down = arc(node("C", 260, 10), node("D", 260, 340));
			canvas.setArcLabels(edge -> "73%");
			paint();
			assertFalse(across.labelBox.intersectsLine(300, 0, 300, 400));
			assertFalse(down.labelBox.intersectsLine(0, 200, 600, 200));
			Rectangle2D roomy = (Rectangle2D) across.labelBox.clone();
			roomy.setRect(roomy.getX() - 5, roomy.getY() - 5, roomy.getWidth() + 10, roomy.getHeight() + 10);
			assertFalse("room between boxes", roomy.intersects(down.labelBox));
		});
	}

	@Test
	public void aClickOnABoxIsForItsArcAlsoOverAnotherArc() throws Exception {
		SwingUtilities.invokeAndWait(() -> {
			UShapeLine down = arc(node("C", 260, 10), node("D", 260, 340)); // first on the canvas, so on top for the mouse
			UShapeLine across = arc(node("A", 20, 180), node("B", 500, 180));
			// too long to get clear of the other arc anywhere on its own
			canvas.setArcLabels(edge -> edge.getOriginNode() == across.getEdge().getOriginNode()
					? "a very long label that cannot keep clear of the other arc at all, anywhere" : null);
			paint();
			assertTrue("the other arc runs under the box", across.labelBox.intersectsLine(300, 0, 300, 400));
			int x = 300 - across.getX(), y = (int) across.labelBox.getCenterY() - 5 - across.getY();
			assertTrue(across.contains(x, y));
			assertFalse(down.contains(300 - down.getX(), y + across.getY() - down.getY()));
			assertEquals(across, canvas.getComponentAt(300, y + across.getY()));
		});
	}

	@Test
	public void theBoxKeepsOffANode() throws Exception {
		SwingUtilities.invokeAndWait(() -> {
			UShapeLine line = arc(node("A", 20, 180), node("B", 500, 180));
			UShape between = node("C", 265, 205);
			between.setLocation(265, 195);
			canvas.setArcLabels(edge -> "73%");
			paint();
			assertFalse(line.labelBox.intersects(between.getBounds()));
		});
	}

	@Test
	public void anArcWithoutTextHasNoBox() throws Exception {
		SwingUtilities.invokeAndWait(() -> {
			UShapeLine first = arc(node("A", 20, 60), node("B", 500, 60));
			UShapeLine second = arc(node("C", 20, 300), node("D", 500, 300));
			Node from = first.getEdge().getOriginNode();
			canvas.setArcLabels(edge -> edge.getOriginNode() == from ? "73%" : " ");
			paint();
			assertNotNull(first.labelBox);
			assertNull(second.labelBox);
		});
	}
}
