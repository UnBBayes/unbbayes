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
 * <p>
 * Every read of the drawing runs on the event dispatch thread, after the events already queued there (#887).
 * {@code NetworkWindow}'s scroll bar listeners rebuild the shapes ({@code GraphPane.updateKeepingSelection()}:
 * {@code removeAll()}, then one shape per node) on that thread, and {@code fitDecisionsAndShow} scrolls, so
 * such a rebuild is queued when it returns. A read from the test thread could run while the pane was empty and
 * fail with "no shape for ...", intermittently in CI.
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

		// let the rebuilds the scroll queued run, then read the drawing on the same thread that rebuilds it
		SwingUtilities.invokeAndWait(() -> { });
		double[] width = new double[1];
		java.awt.Point[] view = new java.awt.Point[1];
		SwingUtilities.invokeAndWait(() -> {
			width[0] = shape(window[0], decision).getWidth();
			view[0] = window[0].getJspGraph().getViewport().getViewPosition();
		});

		assertTrue("the box widened from " + before + " to " + width[0], width[0] > before + 100);
		assertEquals("the node keeps the width", width[0], decision.getSize().getX(), 0.5);
		// the view leaves the empty corner and starts above and left of the node (by 100 and 300, less if the
		// drawing is too small to scroll that far), so the node and its parents' row show
		assertTrue("view at " + view[0], view[0].x > 0 && view[0].x <= 900 && view[0].y > 0 && view[0].y <= 1400);
	}

	/**
	 * The shapes are rebuilt from the node's size, so the fitted width survives a rebuild: run the rebuild the
	 * scroll bars trigger, as CI's timing could, and read the box again.
	 */
	@Test
	public void fittedWidthSurvivesARebuildOfTheShapes() throws Exception {
		ProbabilisticNetwork net = new ProbabilisticNetwork("test");
		DecisionNode decision = new DecisionNode();
		decision.setName(LONG_NAME);
		decision.appendState("High");
		decision.appendState("Low");
		decision.setPosition(900, 1400);
		net.addNode(decision);
		double before = decision.getSize().getX();

		double[] width = new double[1];
		SwingUtilities.invokeAndWait(() -> {
			NetworkWindow window = new NetworkWindow(net);
			window.getJspGraph().setSize(600, 400);
			window.getJspGraph().doLayout();
			SSIDGenerator.fitDecisionsAndShow(window, decision);
			window.getGraphPane().updateKeepingSelection();
			width[0] = shape(window, decision).getWidth();
		});
		assertTrue("after a rebuild the box is still wide: " + width[0], width[0] > before + 100);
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
