import java.awt.Rectangle;
import java.io.File;

import unbbayes.gui.GraphPane;
import unbbayes.gui.NetworkWindow;
import unbbayes.gui.UnBBayesFrame;
import unbbayes.prs.Node;

/**
 * Screenshots for "Make a decision with an influence diagram" ({@code docs/tutorials/influence-diagrams.md}),
 * issue #413. Run it on the core download (see {@code capture.sh}, {@code UNBBAYES_HOME}). Each step is the one
 * the page describes, through the menus, buttons and evidence tree a reader uses:
 * <ol>
 * <li>{@code 01-open.png}: File &gt; Open of {@code oil-wildcatter.net}, in edit mode;</li>
 * <li>{@code 02-payoff.png}: the utility node Payoff selected, its utility table shown;</li>
 * <li>{@code 03-compiled.png}: after Compile, the expected utilities of the decision Test;</li>
 * <li>{@code 04-test.png}: Test = yes double-clicked in the evidence tree, then Propagate evidence;</li>
 * <li>{@code 05-closed.png}: then Seismic = closed: drilling is best;</li>
 * <li>{@code 06-diffuse.png}: Reset beliefs, Test = yes and Seismic = diffuse: not drilling is best.</li>
 * </ol>
 * Arguments: output folder, network file ({@code examples/bn/net/oil-wildcatter.net}).
 */
public final class InfluenceDiagramTutorial {

	/**
	 * The height of the main window: taller than {@link Shots#HEIGHT}, so that the whole diagram fits below Payoff's
	 * table in step 2 (#3523). All six pictures use it, so the page shows one window.
	 */
	private static final int HEIGHT = 940;

	private InfluenceDiagramTutorial() {
	}

	/**
	 * @param args the output folder and the path of {@code oil-wildcatter.net}
	 * @throws Exception if a step fails
	 */
	public static void main(String[] args) throws Exception {
		File out = new File(args[0]);
		UnBBayesFrame frame = Shots.start();
		Shots.onEdt(() -> {
			frame.setSize(Shots.WIDTH, HEIGHT);
			frame.validate();
		});
		Shots.settle();

		// 1. File > Open
		Dialogs.clickLater(Dialogs.menuItem(frame, "Open...", "Abrir..."));
		Dialogs.chooseFile(Dialogs.waitForFileChooser(), new File(args[1]));
		NetworkWindow window = waitForNetworkWindow(frame);
		shoot(frame, window, out, "01-open.png");

		// 2. Click the utility node Payoff: its utility table appears above the drawing
		Shots.onEdt(() -> {
			GraphPane pane = window.getGraphPane();
			Node payoff = window.getNet().getNode("Payoff");
			pane.selectNode(payoff);
			pane.showCPT(payoff);
			frame.validate();
		});
		shoot(frame, window, out, "02-payoff.png");

		// 3. Compile (after a click on empty canvas, so no node is drawn as selected)
		Shots.onEdt(() -> window.getNetworkController().unselectAll());
		Shots.onEdt(() -> window.getNetWindowEdition().getBtnCompile().doClick());
		Shots.settle();
		shoot(frame, window, out, "03-compiled.png");

		// 4. Decide to test: Test = yes, then Propagate evidence
		evidence(window, "Test", "yes");
		shoot(frame, window, out, "04-test.png");

		// 5. The test shows a closed structure
		evidence(window, "Seismic", "closed");
		shoot(frame, window, out, "05-closed.png");

		// 6. Reset beliefs, then the other outcome: a diffuse structure
		Shots.onEdt(() -> window.getNetWindowCompilation().getReset().doClick());
		Shots.settle();
		evidence(window, "Test", "yes");
		evidence(window, "Seismic", "diffuse");
		shoot(frame, window, out, "06-diffuse.png");

		Shots.quit();
	}

	/** Takes a picture, after checking that no node of the diagram is cut off: the page tells the reader to click them. */
	private static void shoot(UnBBayesFrame frame, NetworkWindow window, File out, String name) throws Exception {
		Shots.settle();
		Shots.onEdt(() -> {
			Rectangle visible = window.getGraphPane().getVisibleRect();
			for (Node node : window.getNet().getNodes()) {
				// a node's position is its top left corner
				Rectangle box = new Rectangle((int) node.getPosition().getX(), (int) node.getPosition().getY(),
						node.getWidth(), node.getHeight());
				if (!visible.contains(box)) {
					throw new IllegalStateException(name + ": " + node.getName() + " is cut off, " + box + " in " + visible);
				}
			}
		});
		Shots.shoot(frame, out, name);
	}

	/** Enters a state of a node as a double-click in the evidence tree does, then propagates. */
	private static void evidence(NetworkWindow window, String node, String state) throws Exception {
		Shots.onEdt(() -> window.getEvidenceTree().selectTreeItemByState(window.getNet().getNode(node), state));
		Shots.settle();
		Shots.onEdt(() -> window.getNetWindowCompilation().getPropagate().doClick());
		Shots.settle();
	}

	/** Waits for the window of the opened network and maximizes it. */
	private static NetworkWindow waitForNetworkWindow(UnBBayesFrame frame) throws Exception {
		for (int i = 0; i < 300; i++) {
			Object[] selected = new Object[1];
			Shots.onEdt(() -> selected[0] = frame.getSelectedWindow());
			if (selected[0] instanceof NetworkWindow) {
				NetworkWindow window = (NetworkWindow) selected[0];
				Shots.onEdt(() -> {
					try {
						window.setMaximum(true);
					} catch (java.beans.PropertyVetoException e) {
						throw new RuntimeException(e);
					}
				});
				Shots.settle();
				return window;
			}
			Thread.sleep(200);
		}
		throw new IllegalStateException("the network did not open");
	}
}
