package unbbayes.prs.medg.ssid;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.awt.Component;

import javax.swing.SwingUtilities;

import org.junit.Test;

import unbbayes.draw.UShape;
import unbbayes.gui.NetworkWindow;
import unbbayes.prs.Node;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.id.DecisionNode;

/**
 * Tests {@link SSIDGenerator#fitDecisionsAndShow}, what the SSID window does once it shows the compiled diagram
 * (#687): decision boxes fit their names, the size is kept on the node (the pane rebuilds shapes from it), and
 * the drawing scrolls to the node asked about. Runs headless: the window is never shown.
 */
public class SSIDGeneratorWindowTest {

	/** A name far longer than the default box, as the generator makes them. */
	private static final String LONG_NAME = "AllowableCatchVolume__NORTHSEA_YEAR2015";

	@Test
	public void decisionBoxFitsItsNameAndTheViewShowsIt() throws Exception {
		ProbabilisticNetwork net = new ProbabilisticNetwork("test");
		DecisionNode decision = new DecisionNode();
		decision.setName(LONG_NAME);
		decision.appendState("High");
		decision.appendState("Low");
		decision.setPosition(900, 1400);
		net.addNode(decision);
		double before = decision.getSize().getX();

		NetworkWindow[] window = new NetworkWindow[1];
		SwingUtilities.invokeAndWait(() -> {
			window[0] = new NetworkWindow(net);
			window[0].getJspGraph().setSize(600, 400);
			window[0].getJspGraph().doLayout();
			SSIDGenerator.fitDecisionsAndShow(window[0], decision);
		});

		UShape shape = shape(window[0], decision);
		assertTrue("the box widened from " + before + " to " + shape.getWidth(), shape.getWidth() > before + 100);
		assertEquals("the node keeps the width", shape.getWidth(), decision.getSize().getX(), 0.5);
		// the view leaves the empty corner and starts above and left of the node (by 100 and 300, less if the
		// drawing is too small to scroll that far), so the node and its parents' row show
		java.awt.Point view = window[0].getJspGraph().getViewport().getViewPosition();
		assertTrue("view at " + view, view.x > 0 && view.x <= 900 && view.y > 0 && view.y <= 1400);
	}

	/** @return the shape that draws this node in the window's drawing */
	private static UShape shape(NetworkWindow window, Node node) {
		for (Component component : window.getGraphPane().getComponents()) {
			if (component instanceof UShape && ((UShape) component).getNode() == node) {
				return (UShape) component;
			}
		}
		throw new AssertionError("no shape for " + node.getName());
	}
}
