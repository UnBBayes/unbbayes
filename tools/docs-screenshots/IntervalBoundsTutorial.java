import java.awt.Rectangle;
import java.awt.event.InputEvent;
import java.awt.event.MouseEvent;
import java.io.File;
import java.nio.file.Files;

import javax.swing.tree.DefaultMutableTreeNode;
import javax.swing.tree.TreePath;

import org.json.JSONObject;

import unbbayes.actions.ActionRegistry;
import unbbayes.actions.ActionResult;
import unbbayes.actions.NetworkSession;
import unbbayes.gui.EvidenceTree;
import unbbayes.gui.NetworkWindow;
import unbbayes.gui.UnBBayesFrame;
import unbbayes.prs.Node;

/**
 * Screenshot of the bounds display (#2589): the disease test of the MCP tutorial, step 9, whose tables have ranges,
 * compiled in the desktop with Test = positive. Run it through {@code capture.sh}:
 * <pre>
 * tools/docs-screenshots/capture.sh IntervalBoundsTutorial examples/bn/net/asia.net /path/to/out [en|pt]
 * </pre>
 * The network argument is unused: the scenario builds the tutorial's network with the same actions and saves it, so
 * the ranges come from the side file that {@code save_network} writes, as they do for a reader of the tutorial.
 */
public class IntervalBoundsTutorial {

	/**
	 * @param args the output folder, then the (unused) network file
	 * @throws Exception if a step fails
	 */
	public static void main(String[] args) throws Exception {
		Shots.failFast();
		File out = new File(args[0]);
		File file = new File(Files.createTempDirectory("bounds").toFile(), "DiseaseTest.net");
		save(file);
		UnBBayesFrame frame = Shots.start();
		NetworkWindow window = Shots.open(frame, file);
		Shots.onEdt(() -> window.getNetWindowEdition().getBtnCompile().doClick());
		Thread.sleep(3000); // compiles on a background thread, then the first answer
		Shots.settle();
		Shots.onEdt(() -> doubleClick(window.getEvidenceTree(), "Test", 0));
		Shots.onEdt(() -> window.getNetWindowCompilation().getPropagate().doClick()); // so the beliefs follow too
		Thread.sleep(2000); // the bounds are computed on a background thread
		Shots.settle();
		Shots.shoot(frame, out, "bounds.png");
		Shots.quit();
	}

	/** Builds the tutorial's network, with its ranges, and saves it with its side file. */
	private static void save(File file) {
		ActionRegistry actions = ActionRegistry.standard();
		NetworkSession session = new NetworkSession();
		String[][] calls = { { "new_network", "{'name': 'DiseaseTest'}" },
				{ "add_node", "{'name': 'Disease', 'states': ['yes', 'no']}" },
				{ "add_node", "{'name': 'Test', 'states': ['positive', 'negative']}" },
				{ "add_edge", "{'from': 'Disease', 'to': 'Test'}" },
				{ "set_cpt", "{'node': 'Disease', 'probabilities': [0.01, 0.99], 'source': 'literature', "
						+ "'reference': 'study', 'range': [0.005, 0.02]}" },
				{ "set_cpt", "{'node': 'Test', 'source': 'literature', 'reference': 'study', 'rows': ["
						+ "{'given': {'Disease': 'yes'}, 'probabilities': [0.9, 0.1], 'range': [0.85, 0.95]},"
						+ "{'given': {'Disease': 'no'}, 'probabilities': [0.05, 0.95], 'range': [0.03, 0.08]}]}" } };
		for (String[] call : calls) {
			run(actions, session, call[0], new JSONObject(call[1].replace('\'', '"')));
		}
		run(actions, session, "save_network", new JSONObject().put("path", file.getAbsolutePath()));
	}

	private static void run(ActionRegistry actions, NetworkSession session, String name, JSONObject args) {
		ActionResult result = actions.run(session, name, args);
		if (!result.isOk()) {
			throw new IllegalStateException(name + ": " + result);
		}
	}

	/** Sets a finding as a user does: a double-click on the state's row, sent to the tree (no real mouse). */
	@SuppressWarnings("deprecation") // the tree reads the old BUTTON1_MASK through getModifiers()
	private static void doubleClick(EvidenceTree tree, String node, int state) {
		DefaultMutableTreeNode root = (DefaultMutableTreeNode) tree.getModel().getRoot();
		for (int i = 0; i < root.getChildCount(); i++) {
			DefaultMutableTreeNode row = (DefaultMutableTreeNode) root.getChildAt(i);
			Node mapped = tree.getNodeMap(row);
			if (mapped != null && mapped.getName().equals(node)) {
				tree.expandPath(new TreePath(row.getPath()));
				TreePath path = new TreePath(((DefaultMutableTreeNode) row.getChildAt(state)).getPath());
				Rectangle r = tree.getPathBounds(path);
				tree.dispatchEvent(new MouseEvent(tree, MouseEvent.MOUSE_PRESSED, System.currentTimeMillis(),
						InputEvent.BUTTON1_MASK, r.x + r.width / 2, r.y + r.height / 2, 2, false, MouseEvent.BUTTON1));
				return;
			}
		}
		throw new IllegalStateException("no row for " + node);
	}
}
