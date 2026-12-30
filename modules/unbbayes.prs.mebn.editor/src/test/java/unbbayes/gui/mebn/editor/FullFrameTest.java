package unbbayes.gui.mebn.editor;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.ArrayList;
import java.util.List;

import org.junit.Test;

import unbbayes.io.mebn.UbfIO;
import unbbayes.prs.Node;
import unbbayes.prs.mebn.MFrag;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;

/** One MFrag of the full MTheory (#4745). */
public class FullFrameTest {

	@Test
	public void everyNodeIsInsideItsFrameAndCoversNoOtherAndTheModelStays() throws Exception {
		MultiEntityBayesianNetwork starTrek = new UbfIO().loadMebn(new File("examples/mebn/StarTrek/StarTrek.ubf"));
		Words words = new Words();
		for (MFrag mfrag : starTrek.getDomainMFragList()) {
			List<Node> nodes = new ArrayList<Node>(mfrag.getResidentNodeList());
			nodes.addAll(mfrag.getInputNodeList());
			nodes.addAll(mfrag.getContextNodeList());
			nodes.addAll(mfrag.getOrdinaryVariableList());
			List<String> before = new ArrayList<>();
			for (Node node : nodes) {
				before.add(node.getPosition().x + " " + node.getPosition().y + " " + node.getWidth() + " " + node.getHeight());
			}
			FullFrame frame = new FullFrame(mfrag, words);
			Rectangle whole = new Rectangle(frame.getSize());
			List<Rectangle> bodies = new ArrayList<>();
			for (int i = 0; i < nodes.size(); i++) {
				Node node = nodes.get(i);
				Rectangle body = frame.bodyOf(node);
				assertNotNull(node.getName(), body);
				assertTrue(mfrag.getName() + " " + node.getName(), whole.contains(body));
				for (Rectangle other : bodies) {
					assertTrue(mfrag.getName() + " " + node.getName(), !other.intersects(body));
				}
				bodies.add(body);
				assertEquals(before.get(i),
						node.getPosition().x + " " + node.getPosition().y + " " + node.getWidth() + " " + node.getHeight());
			}
			BufferedImage picture = new BufferedImage(whole.width, whole.height, BufferedImage.TYPE_INT_RGB);
			Graphics2D g = picture.createGraphics();
			frame.paint(g, false);
			g.dispose();
		}
	}
}
