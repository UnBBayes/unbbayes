package unbbayes.gui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;

import java.awt.Cursor;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.datatransfer.DataFlavor;
import java.awt.datatransfer.Transferable;
import java.awt.dnd.DnDConstants;
import java.awt.dnd.DragGestureEvent;
import java.awt.dnd.DragSource;
import java.awt.dnd.DragSourceContext;
import java.awt.dnd.DragSourceDropEvent;
import java.awt.dnd.DragSourceListener;
import java.awt.dnd.DropTarget;
import java.awt.dnd.DropTargetContext;
import java.awt.dnd.DropTargetDropEvent;
import java.awt.event.MouseEvent;
import java.util.Collections;

import javax.swing.tree.DefaultMutableTreeNode;
import javax.swing.tree.TreePath;

import org.junit.Rule;
import org.junit.Test;

import unbbayes.prs.Node;
import unbbayes.prs.NodeHierarchy;
import unbbayes.prs.bn.ProbabilisticNetwork;

/** Each change in <i>Groups of nodes</i> is one step of Undo (#4973). */
public class GroupsUndoTest {

	@Rule
	public final PropertiesUndoTest.Style style = new PropertiesUndoTest.Style();

	@Test
	public void addRenameAndDeleteInGroupsAreOneStepEach() throws Throwable {
		PropertiesUndoTest.inAsia("classic", (window, net) -> {
			HierarchicDefinitionPane groups = window.getHierarchicDefinitionPanel();
			groups.updateExplanationTree();
			HierarchicTree tree = PropertiesUndoTest.all(groups, HierarchicTree.class).get(0);
			oneStep(window, net, () -> groups.addFolder(null, "Folder"));
			oneStep(window, net, () -> groups.rename(tree, child(tree, "Folder"), "Symptoms"));
			// a node in the tree: its full name goes with the name there
			oneStep(window, net, () -> groups.rename(tree, child(tree, net.getNodes().get(0).getDescription()), "Another name"));
			groups.addFolder(child(tree, "Symptoms"), "Inside");
			for (String entry : new String[] { "Symptoms", net.getNodes().get(1).getDescription() }) {
				oneStep(window, net, () -> {
					tree.setSelectionPath(new TreePath(child(tree, entry).getPath()));
					PropertiesUndoTest.button(groups, null, "Delete Folder").doClick(0);
				});
			}
		});
	}

	/** A node dragged from the explanation tree into a folder, through the trees' own drag handlers. */
	@Test
	public void aDragIntoAFolderIsAStepOfItsOwn() throws Throwable {
		PropertiesUndoTest.inAsia("classic", (window, net) -> {
			HierarchicDefinitionPane groups = window.getHierarchicDefinitionPanel();
			Node node = net.getNodes().get(0);
			groups.updateExplanationTree();
			HierarchicTree tree = PropertiesUndoTest.all(groups, HierarchicTree.class).get(0);
			HierarchicTree explaining = PropertiesUndoTest.all(groups, HierarchicTree.class).get(1);
			groups.addFolder(null, "Folder");
			// out of the folders' tree first, which is a step by itself
			oneStep(window, net, () -> drag(tree, node.getDescription(), explaining, null));
			assertEquals(Node.EXPLANATION_TYPE, node.getInformationType());
			oneStep(window, net, () -> drag(explaining, node.getDescription(), tree, "Folder"));
			assertEquals(1, child(tree, "Folder").getChildCount());
		});
	}

	/** Starts, drops and ends a drag as the toolkit would, with no mouse. */
	private static void drag(HierarchicTree from, String what, HierarchicTree to, String folder) throws Exception {
		Transferable[] carried = new Transferable[1];
		DragSource source = new DragSource() {
			@Override
			public void startDrag(DragGestureEvent trigger, Cursor cursor, Transferable transferable,
					DragSourceListener listener) {
				carried[0] = transferable;
			}
		};
		java.lang.reflect.Field field = HierarchicTree.class.getDeclaredField("dragSource");
		field.setAccessible(true);
		field.set(from, source);
		from.setSelectionPath(new TreePath(child(from, what).getPath()));
		DragGestureEvent gesture = new DragGestureEvent(
				source.createDefaultDragGestureRecognizer(new javax.swing.JPanel(), DnDConstants.ACTION_MOVE, from),
				DnDConstants.ACTION_MOVE, new Point(), Collections.singletonList(
						new MouseEvent(from, MouseEvent.MOUSE_DRAGGED, 0, 0, 0, 0, 1, false)));
		from.dragGestureRecognized(gesture);

		// on the folder's row, or below all rows: the top of the tree
		Rectangle row = folder == null ? new Rectangle(0, 10000, 0, 0)
				: to.getPathBounds(new TreePath(child(to, folder).getPath()));
		class Target extends DropTarget {
			DropTargetContext context() {
				return createDropTargetContext();
			}
		}
		to.drop(new DropTargetDropEvent(new Target().context(),
				new Point(row.x + 1, row.y + 1), DnDConstants.ACTION_MOVE, DnDConstants.ACTION_MOVE) {
			@Override
			public Transferable getTransferable() {
				return carried[0];
			}

			@Override
			public boolean isDataFlavorSupported(DataFlavor flavor) {
				return carried[0].isDataFlavorSupported(flavor);
			}
		});

		from.dragDropEnd(new DragSourceDropEvent(new DragSourceContext(gesture, null, null, new Point(), carried[0],
				from), DnDConstants.ACTION_MOVE, true));
	}

	/** A saved and reopened file has the groups that are on the screen, after Undo and after Redo. */
	@Test
	public void aSavedAndReopenedFileHasTheGroupsOnTheScreen() throws Throwable {
		PropertiesUndoTest.inAsia("classic", (window, net) -> {
			HierarchicDefinitionPane groups = window.getHierarchicDefinitionPanel();
			groups.addFolder(null, "A");
			groups.addFolder(null, "B");
			window.getGraphPane().undo();
			assertEquals(picture(net), picture(reopened(net)));
			window.getGraphPane().redo();
			assertEquals(picture(net), picture(reopened(net)));
		});
	}

	private static ProbabilisticNetwork reopened(ProbabilisticNetwork net) throws Exception {
		java.io.File file = java.io.File.createTempFile("groups", ".net");
		file.deleteOnExit();
		new unbbayes.io.NetIO().save(file, net);
		return (ProbabilisticNetwork) new unbbayes.io.NetIO().load(file);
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

	private static String picture(ProbabilisticNetwork net) {
		StringBuilder picture = new StringBuilder();
		groups(picture, net.getNodeHierarchy().getRoot());
		for (Node node : net.getNodes()) {
			picture.append('\n').append(node.getDescription()).append('|').append(node.getInformationType());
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
}
