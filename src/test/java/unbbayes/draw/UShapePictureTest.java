package unbbayes.draw;

import static org.junit.Assert.assertArrayEquals;

import java.awt.Graphics2D;
import java.awt.image.BufferedImage;

import org.junit.Test;

import unbbayes.prs.bn.ProbabilisticNode;

/** A picture of a network for a file or the printer shows nothing of the selection or the mouse (#3868). */
public class UShapePictureTest {

	@Test
	public void aSelectedNodeUnderTheMouseLooksLikeAnyOther() {
		UCanvas canvas = new UCanvas();
		canvas.setSize(300, 200);
		ProbabilisticNode node = new ProbabilisticNode();
		node.setName("A");
		node.setDescription("A");
		node.appendState("yes");
		UShapeProbabilisticNode shape = new UShapeProbabilisticNode(canvas, node, 80, 60, 120, 60);
		canvas.addShape(shape);
		BufferedImage plain = picture(canvas);
		shape.setState(UShape.STATE_SELECTED, null);
		shape.drawColor = CanvasPalette.LEGACY_HOVER; // as with the mouse over it
		assertArrayEquals(pixels(plain), pixels(picture(canvas)));
	}

	private static BufferedImage picture(UCanvas canvas) {
		BufferedImage image = new BufferedImage(canvas.getWidth(), canvas.getHeight(), BufferedImage.TYPE_INT_RGB);
		Graphics2D g = image.createGraphics();
		canvas.paintAtActualSize(g);
		g.dispose();
		return image;
	}

	private static int[] pixels(BufferedImage image) {
		return image.getRGB(0, 0, image.getWidth(), image.getHeight(), null, 0, image.getWidth());
	}
}
