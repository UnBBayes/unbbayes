package unbbayes.gui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.awt.Component;
import java.awt.Container;
import java.awt.GraphicsEnvironment;
import java.io.File;
import java.lang.reflect.Field;
import java.util.Enumeration;
import java.util.concurrent.Callable;
import java.util.concurrent.atomic.AtomicReference;

import javax.swing.AbstractButton;
import javax.swing.JTree;
import javax.swing.SwingUtilities;
import javax.swing.tree.DefaultMutableTreeNode;
import javax.swing.tree.DefaultTreeModel;
import javax.swing.tree.TreeModel;
import javax.swing.tree.TreePath;

import org.junit.Assume;
import org.junit.Test;

import unbbayes.io.NetIO;
import unbbayes.prs.Node;
import unbbayes.prs.bn.ProbabilisticNetwork;

/**
 * The hierarchy pane ({@link HierarchicDefinitionPane}) shows the network's node hierarchy, and
 * edits made in it are kept in the network: they are saved, and another window on the same
 * network shows them (issue #66). Needs a display (e.g. Xvfb).
 */
public class HierarchicDefinitionPaneTest {

	/** Hierarchy of asia-folders.net after loading (see unbbayes.io.NodeHierarchyRoundTripTest). */
	private static final String LOADED = "Information Variable(Symptoms(Positive X-ray?,Dyspnoea?),"
			+ "Causes(Habits(Smoker?),Visit to Asia?),Empty folder,"
			+ "Has bronchitis,Has lung cancer,Has tuberculosis,Tuberculosis or cancer)";

	/** Hierarchy after deleting the "Symptoms" folder and adding "Added folder" at the top level. */
	private static final String EDITED = "Information Variable(Causes(Habits(Smoker?),Visit to Asia?),Empty folder,"
			+ "Has bronchitis,Has lung cancer,Has tuberculosis,Tuberculosis or cancer,Added folder)";

	static <T> T onEdt(final Callable<T> task) throws Exception {
		final AtomicReference<T> result = new AtomicReference<T>();
		final AtomicReference<Exception> error = new AtomicReference<Exception>();
		SwingUtilities.invokeAndWait(new Runnable() {
			public void run() {
				try {
					result.set(task.call());
				} catch (Exception e) {
					error.set(e);
				}
			}
		});
		if (error.get() != null) {
			throw error.get();
		}
		return result.get();
	}

	/** @return the value of a private field of the pane (its trees). */
	static JTree paneTree(HierarchicDefinitionPane pane, String fieldName) throws Exception {
		Field field = HierarchicDefinitionPane.class.getDeclaredField(fieldName);
		field.setAccessible(true);
		return (JTree) field.get(pane);
	}

	static String describe(TreeModel model) {
		StringBuilder sb = new StringBuilder();
		describe(model, model.getRoot(), sb);
		return sb.toString();
	}

	private static void describe(TreeModel model, Object node, StringBuilder sb) {
		sb.append(node.toString());
		int count = model.getChildCount(node);
		if (count > 0) {
			sb.append('(');
			for (int i = 0; i < count; i++) {
				if (i > 0) {
					sb.append(',');
				}
				describe(model, model.getChild(node, i), sb);
			}
			sb.append(')');
		}
	}

	static AbstractButton findButton(Container container, String toolTip) {
		for (Component child : container.getComponents()) {
			if (child instanceof AbstractButton && toolTip.equals(((AbstractButton) child).getToolTipText())) {
				return (AbstractButton) child;
			}
			if (child instanceof Container) {
				AbstractButton found = findButton((Container) child, toolTip);
				if (found != null) {
					return found;
				}
			}
		}
		return null;
	}

	static DefaultMutableTreeNode findChild(DefaultMutableTreeNode parent, String label) {
		for (Enumeration<?> e = parent.children(); e.hasMoreElements();) {
			DefaultMutableTreeNode child = (DefaultMutableTreeNode) e.nextElement();
			if (label.equals(child.toString())) {
				return child;
			}
		}
		return null;
	}

	/**
	 * Shows the hierarchy pane, deletes a folder with the pane's button, adds a folder as the
	 * "Add Folder" button does, and checks that the network keeps the edits.
	 */
	@Test
	public void testEditsInPaneAreKeptInNetwork() throws Exception {
		Assume.assumeFalse("Needs a display", GraphicsEnvironment.isHeadless());
		File file = new File(getClass().getResource("/testCases/hierarchy/asia-folders.net").toURI());
		final ProbabilisticNetwork net = (ProbabilisticNetwork) new NetIO().load(file);

		final NetworkWindow window = onEdt(new Callable<NetworkWindow>() {
			public NetworkWindow call() throws Exception {
				NetworkWindow window = new NetworkWindow(net);
				window.changeToHierarchy();
				return window;
			}
		});
		final HierarchicDefinitionPane pane = window.getHierarchicDefinitionPanel();
		final JTree descriptionTree = paneTree(pane, "hierarchicTree");
		final JTree explanationTree = paneTree(pane, "explanationTree");
		assertEquals(LOADED, onEdt(new Callable<String>() {
			public String call() {
				return describe(descriptionTree.getModel());
			}
		}));

		onEdt(new Callable<Void>() {
			public Void call() {
				DefaultTreeModel model = (DefaultTreeModel) descriptionTree.getModel();
				DefaultMutableTreeNode root = (DefaultMutableTreeNode) model.getRoot();
				// delete the "Symptoms" folder with the pane's button: its nodes become explanation nodes
				DefaultMutableTreeNode symptoms = findChild(root, "Symptoms");
				descriptionTree.setSelectionPath(new TreePath(symptoms.getPath()));
				AbstractButton delete = findButton(pane, "Delete Folder");
				assertNotNull(delete);
				delete.doClick();
				// add a top-level folder, as HierarchicDefinitionPane#insertNewNode does
				model = (DefaultTreeModel) descriptionTree.getModel();
				root = (DefaultMutableTreeNode) model.getRoot();
				model.insertNodeInto(new DefaultMutableTreeNode("Added folder"), root, root.getChildCount());
				return null;
			}
		});
		assertEquals(EDITED, describe(descriptionTree.getModel()));
		assertEquals(Node.EXPLANATION_TYPE, net.getNode("X").getInformationType());
		assertEquals(Node.EXPLANATION_TYPE, net.getNode("D").getInformationType());
		String explanation = describe(explanationTree.getModel());
		assertTrue(explanation, explanation.contains("Positive X-ray?") && explanation.contains("Dyspnoea?"));

		// the edits are saved
		File saved = File.createTempFile("HierarchicDefinitionPaneTest", ".net");
		saved.deleteOnExit();
		new NetIO().save(saved, net);
		assertEquals(EDITED.substring("Information Variable".length()),
				unbbayes.io.NodeHierarchyRoundTripTest.savedTreeDeclaration(saved));

		// another window on the same network shows them
		final NetworkWindow other = onEdt(new Callable<NetworkWindow>() {
			public NetworkWindow call() throws Exception {
				NetworkWindow other = new NetworkWindow(net);
				other.changeToHierarchy();
				return other;
			}
		});
		assertEquals(EDITED, describe(paneTree(other.getHierarchicDefinitionPanel(), "hierarchicTree").getModel()));

		onEdt(new Callable<Void>() {
			public Void call() {
				window.dispose();
				other.dispose();
				return null;
			}
		});
	}
}
