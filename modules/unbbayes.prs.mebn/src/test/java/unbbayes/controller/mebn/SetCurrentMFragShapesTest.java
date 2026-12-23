package unbbayes.controller.mebn;

import java.awt.Component;
import java.io.File;
import java.util.HashSet;
import java.util.Set;

import junit.framework.TestCase;
import unbbayes.draw.UShape;
import unbbayes.draw.UShapeLine;
import unbbayes.gui.GraphPane;
import unbbayes.gui.mebn.MEBNNetworkWindow;
import unbbayes.io.mebn.UbfIO;
import unbbayes.prs.Node;
import unbbayes.prs.mebn.MFrag;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;

/**
 * {@link MEBNController#setCurrentMFrag(MFrag)} draws the MFrag in the graph pane even when the window is never shown
 * (#2504): it resets the graph pane, whose {@link GraphPane#update()} creates a shape for every node. A caller that
 * paints the editor without showing it, such as the learner's round trip test (#2485), needs no extra update().
 */
public class SetCurrentMFragShapesTest extends TestCase {

	public void testEveryNodeOfTheCurrentMFragHasAShapeInANeverShownWindow() throws Exception {
		MultiEntityBayesianNetwork mebn = (MultiEntityBayesianNetwork) UbfIO.getInstance()
				.load(new File("../../examples/mebn/StarTrek/StarTrek.ubf"));
		MEBNNetworkWindow window = new MEBNNetworkWindow(mebn);
		MEBNController controller = new MEBNController(mebn, window);
		assertFalse(window.isShowing());
		GraphPane pane = controller.getScreen().getGraphPane();
		assertTrue(mebn.getMFragList().size() > 1);
		for (MFrag mfrag : mebn.getMFragList()) {
			controller.setCurrentMFrag(mfrag);
			Set<Node> drawn = new HashSet<Node>();
			int lines = 0;
			for (Component component : pane.getComponents()) {
				if (component instanceof UShapeLine) {
					lines++;
				} else if (component instanceof UShape) {
					drawn.add(((UShape) component).getNode());
				}
			}
			assertEquals(mfrag.getName(), new HashSet<Node>(mfrag.getNodeList()), drawn);
			assertEquals(mfrag.getName() + ": edges", mfrag.getEdges().size(), lines);
		}
	}
}
