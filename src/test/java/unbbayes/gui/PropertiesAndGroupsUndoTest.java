package unbbayes.gui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;

import java.awt.Component;
import java.awt.Container;
import java.util.ArrayList;
import java.util.List;
import java.util.ResourceBundle;

import javax.swing.AbstractButton;
import javax.swing.JTextArea;
import javax.swing.tree.DefaultMutableTreeNode;

import org.junit.After;
import org.junit.Assume;
import org.junit.Before;
import org.junit.Test;

import unbbayes.gui.resources.GuiResources;
import unbbayes.prs.Node;
import unbbayes.prs.NodeHierarchy;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;

/** <i>Properties</i> and <i>Groups of nodes</i> are one step of Undo per change, and Cancel changes nothing (#4973). */
public class PropertiesAndGroupsUndoTest {

	private static final ResourceBundle WORDS = ResourceBundle.getBundle(GuiResources.class.getName());

	private String style;

	@Before
	public void keepTheStyle() {
		Assume.assumeFalse("needs a display", java.awt.GraphicsEnvironment.isHeadless());
		style = System.getProperty(WindowStyle.PROPERTY);
	}

	@After
	public void restore() {
		if (style == null) {
			System.clearProperty(WindowStyle.PROPERTY);
		} else {
			System.setProperty(WindowStyle.PROPERTY, style);
		}
	}

	@Test
	public void addRenameAndDeleteInGroupsAreOneStepEach() throws Throwable {
		inAsia("classic", (window, net) -> {
			HierarchicDefinitionPane groups = window.getHierarchicDefinitionPanel();
			groups.updateExplanationTree();
			HierarchicTree tree = all(groups, HierarchicTree.class).get(0);
			oneStep(window, net, () -> groups.addFolder(null, "Folder"));
			oneStep(window, net, () -> groups.rename(tree, child(tree, "Folder"), "Symptoms"));
			// a node in the tree: its full name goes with the name there
			oneStep(window, net, () -> groups.rename(tree, child(tree, net.getNodes().get(0).getDescription()), "Another name"));
			for (String entry : new String[] { "Symptoms", net.getNodes().get(1).getDescription() }) {
				oneStep(window, net, () -> {
					tree.setSelectionPath(new javax.swing.tree.TreePath(child(tree, entry).getPath()));
					button(groups, null, "Delete Folder").doClick(0);
				});
			}
		});
	}

	@Test
	public void aFolderWithAFolderInItIsDeletedInOneStep() throws Throwable {
		inAsia("classic", (window, net) -> {
			HierarchicDefinitionPane groups = window.getHierarchicDefinitionPanel();
			groups.updateExplanationTree();
			HierarchicTree tree = all(groups, HierarchicTree.class).get(0);
			groups.addFolder(null, "A");
			groups.addFolder(child(tree, "A"), "B");
			oneStep(window, net, () -> {
				tree.setSelectionPath(new javax.swing.tree.TreePath(child(tree, "A").getPath()));
				button(groups, null, "Delete Folder").doClick(0);
			});
		});
	}

	/** A drag from one tree to the other, with the model changes that dropping and ending it make. */
	@Test
	public void aDragIntoAFolderIsAStepOfItsOwn() throws Throwable {
		inAsia("classic", (window, net) -> {
			HierarchicDefinitionPane groups = window.getHierarchicDefinitionPanel();
			Node node = net.getNodes().get(0);
			node.setInformationType(Node.EXPLANATION_TYPE);
			groups.updateExplanationTree();
			HierarchicTree tree = all(groups, HierarchicTree.class).get(0);
			groups.addFolder(null, "Folder");
			oneStep(window, net, () -> {
				Runnable end = groups.beginStep();
				node.setInformationType(Node.DESCRIPTION_TYPE);
				((javax.swing.tree.DefaultTreeModel) tree.getModel()).insertNodeInto(
						new DefaultMutableTreeNode(node.getDescription()), child(tree, "Folder"), 0);
				end.run();
			});
			window.getGraphPane().undo(); // the drag
			groups.updateExplanationTree();
			HierarchicTree explaining = all(groups, HierarchicTree.class).get(1);
			assertEquals(1, ((DefaultMutableTreeNode) explaining.getModel().getRoot()).getChildCount());
			window.getGraphPane().undo(); // the folder
			window.getGraphPane().redo();
			window.getGraphPane().redo();
			assertEquals(1, child(tree, "Folder").getChildCount());
		});
	}

	@Test
	public void propertiesInTheClassicWindowAreOneStep() throws Throwable {
		inAsia("classic", (window, net) -> {
			ProbabilisticNode node = (ProbabilisticNode) net.getNodes().get(0);
			oneStep(window, net, () -> {
				ExplanationProperties properties = open(window, net, node);
				all(properties, JTextArea.class).forEach(area -> area.setText("Because"));
				button(properties, "Trigger", null).doClick(0);
				button(properties, "OK", null).doClick(0);
			});
		});
	}

	@Test
	public void explanationPhrasesAreOneStepAndLeaveTheNotes() throws Throwable {
		inAsia("new", (window, net) -> {
			ProbabilisticNode node = (ProbabilisticNode) net.getNodes().get(0);
			node.setInformationType(Node.EXPLANATION_TYPE);
			ExplanationProperties stale = open(window, net, node);
			node.setExplanationDescription("Written in Notes while the window is open");
			button(stale, "OK", null).doClick(0);
			assertEquals("Written in Notes while the window is open", node.getExplanationDescription());

			oneStep(window, net, () -> {
				ExplanationProperties phrases = open(window, net, node);
				assertEquals("the phrase alone", 1, all(phrases, JTextArea.class).size());
				all(phrases, JTextArea.class).get(0).setText("Because");
				button(phrases, "Trigger", null).doClick(0);
				button(phrases, "OK", null).doClick(0);
			});
		});
	}

	@Test
	public void cancelAndClosingLeaveNoStepAndNoChange() throws Throwable {
		for (String windowStyle : new String[] { "classic", "new" }) {
			inAsia(windowStyle, (window, net) -> {
				ProbabilisticNode node = (ProbabilisticNode) net.getNodes().get(0);
				String before = picture(net);
				for (int way = 0; way < 2; way++) {
					ExplanationProperties properties = open(window, net, node);
					assertTrue("nothing else can change the node meanwhile", properties.isModal());
					all(properties, JTextArea.class).forEach(area -> area.setText("Never mind"));
					button(properties, "Trigger", null).doClick(0); // writes the phrase to the node at once
					assertNotEquals(before, picture(net));
					if (way == 0) {
						button(properties, WORDS.getString("cancelLabel"), null).doClick(0);
					} else {
						properties.dispatchEvent(new java.awt.event.WindowEvent(properties, java.awt.event.WindowEvent.WINDOW_CLOSING));
					}
					assertEquals(before, picture(net));
					assertFalse(window.getGraphPane().canUndo());
				}
			});
		}
	}

	private interface Change {
		void run() throws Exception;
	}

	/** Does this, takes all of it back with one <i>Undo</i> and does it again with one <i>Redo</i>. */
	private static void oneStep(NetworkWindow window, ProbabilisticNetwork net, Change change) throws Exception {
		GraphPane pane = window.getGraphPane();
		String before = picture(net);
		change.run();
		String after = picture(net);
		assertNotEquals(before, after);
		assertTrue("a step", pane.canUndo());
		pane.undo();
		assertEquals(before, picture(net));
		pane.redo();
		assertEquals(after, picture(net));
	}

	private static ExplanationProperties open(NetworkWindow window, ProbabilisticNetwork net, ProbabilisticNode node) {
		ExplanationProperties properties = new ExplanationProperties(window, net);
		properties.setProbabilisticNode(node);
		return properties;
	}

	private static String picture(ProbabilisticNetwork net) {
		StringBuilder picture = new StringBuilder();
		groups(picture, net.getNodeHierarchy().getRoot());
		for (Node node : net.getNodes()) {
			picture.append('\n').append(node.getDescription()).append('|').append(node.getInformationType()).append('|')
					.append(node.getExplanationDescription());
			ProbabilisticNode probabilistic = (ProbabilisticNode) node;
			if (probabilistic.getPhrasesMap() != null) {
				for (String key : probabilistic.getPhrasesMap().getKeys()) {
					picture.append('|').append(key).append('=').append(probabilistic.getPhrasesMap().get(key).getEvidenceType())
							.append(probabilistic.getPhrasesMap().get(key).getPhrase());
				}
			}
		}
		return picture.toString();
	}

	private static void groups(StringBuilder picture, NodeHierarchy.Entry entry) {
		picture.append(entry.getLabel()).append('(');
		for (int i = 0; i < entry.getChildCount(); i++) {
			groups(picture, entry.getChildAt(i));
		}
		picture.append(')');
	}

	private static DefaultMutableTreeNode child(HierarchicTree tree, String label) {
		DefaultMutableTreeNode root = (DefaultMutableTreeNode) tree.getModel().getRoot();
		for (int i = 0; i < root.getChildCount(); i++) {
			DefaultMutableTreeNode child = (DefaultMutableTreeNode) root.getChildAt(i);
			if (label.equals(String.valueOf(child.getUserObject()))) {
				return child;
			}
		}
		throw new AssertionError("no " + label);
	}

	private static <T> List<T> all(Container in, Class<T> kind) {
		List<T> found = new ArrayList<T>();
		for (Component each : in.getComponents()) {
			if (kind.isInstance(each)) {
				found.add(kind.cast(each));
			}
			if (each instanceof Container) {
				found.addAll(all((Container) each, kind));
			}
		}
		return found;
	}

	private static AbstractButton button(Container in, String text, String tip) {
		for (AbstractButton button : all(in, AbstractButton.class)) {
			if (text != null && text.equals(button.getText()) || tip != null && tip.equals(button.getToolTipText())) {
				return button;
			}
		}
		throw new AssertionError("no button " + text + " " + tip);
	}

	private interface InWindow {
		void run(NetworkWindow window, ProbabilisticNetwork net) throws Exception;
	}

	/** Shows asia.net in a window of this style, does this on the interface thread, and closes. */
	private static void inAsia(String windowStyle, InWindow what) throws Throwable {
		System.setProperty(WindowStyle.PROPERTY, windowStyle);
		UnBBayesFrame[] frame = new UnBBayesFrame[1];
		NetworkWindow[] window = new NetworkWindow[1];
		ProbabilisticNetwork[] net = new ProbabilisticNetwork[1];
		EdtTestSupport.runOnEdt(() -> {
			frame[0] = new unbbayes.controller.MainController().getScreen();
			frame[0].setDefaultCloseOperation(javax.swing.JFrame.DISPOSE_ON_CLOSE);
			net[0] = (ProbabilisticNetwork) new unbbayes.io.NetIO().load(new java.io.File("examples/bn/net/asia.net"));
			window[0] = new NetworkWindow(net[0]);
			frame[0].addWindow(window[0]);
			frame[0].setVisible(true);
			window[0].setVisible(true);
			frame[0].validate();
		});
		try {
			EdtTestSupport.settle();
			EdtTestSupport.settle();
			EdtTestSupport.runOnEdt(() -> what.run(window[0], net[0]));
		} finally {
			EdtTestSupport.runOnEdt(() -> frame[0].dispose());
		}
	}
}
