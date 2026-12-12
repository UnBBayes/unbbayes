package unbbayes.gui.undo;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.util.Collections;

import javax.swing.undo.UndoManager;

import org.junit.Before;
import org.junit.Test;

import unbbayes.io.NetIO;
import unbbayes.prs.Edge;
import unbbayes.prs.Node;
import unbbayes.prs.bn.NodeGroupSnapshot;
import unbbayes.prs.bn.ProbabilisticNetwork;

/**
 * The deprecated names in {@code unbbayes.gui.undo} still compile and behave like the classes
 * that moved to {@code unbbayes.prs.undo} (issue #528). Code written against the old names,
 * as below, must keep working for one release.
 */
@SuppressWarnings("deprecation")
public class DeprecatedNamesTest {

	private ProbabilisticNetwork net;
	private Node smoker;

	@Before
	public void setUp() throws Exception {
		net = (ProbabilisticNetwork) new NetIO().load(new File(getClass().getResource("/ChestClinic2.net").toURI()));
		smoker = net.getNode("Smoker");
		assertNotNull(smoker);
	}

	/** Old-style code: {@code NodeEdit.State}, {@code capture} and {@code between} by the old name. */
	@Test
	public void nodeEditOldNameUndoesARename() {
		NodeEdit.State before = NodeEdit.capture(net, smoker);
		smoker.setName("Smokes");
		NodeEdit edit = NodeEdit.between(before, "Rename", null, null);
		assertNotNull(edit);
		assertTrue("the old name is the new class", edit instanceof unbbayes.prs.undo.NodeEdit);
		assertEquals("Rename", edit.getPresentationName());
		assertSame(smoker, edit.getNode());
		edit.undo();
		assertSame(smoker, net.getNode("Smoker"));
		edit.redo();
		assertSame(smoker, net.getNode("Smokes"));
	}

	/** Nothing changed: still null under the old name. */
	@Test
	public void nodeEditOldNameGivesNullWithoutChange() {
		NodeEdit.State before = NodeEdit.capture(net, smoker);
		assertNull(NodeEdit.between(before, "Rename", null, null));
	}

	/** An old-name edit and a new-name edit with the same burst key coalesce into one step. */
	@Test
	public void oldAndNewNamesCoalesce() {
		Object burst = new Object();
		UndoManager undo = new UndoManager();
		String original = smoker.getDescription();
		NodeEdit.State first = NodeEdit.capture(net, smoker);
		smoker.setDescription("one");
		undo.addEdit(NodeEdit.between(first, "Edit", burst, null));
		unbbayes.prs.undo.NodeEdit.State second = unbbayes.prs.undo.NodeEdit.capture(net, smoker);
		smoker.setDescription("two");
		undo.addEdit(unbbayes.prs.undo.NodeEdit.between(second, "Edit", burst, null));
		undo.undo();
		assertTrue("both edits were one step", !undo.canUndo());
		assertEquals(original, smoker.getDescription());
	}

	/** The old {@code NodeGroupEdit} name removes and restores a node. */
	@Test
	public void nodeGroupEditOldName() {
		NodeGroupSnapshot snapshot = NodeGroupSnapshot.capture(net, Collections.singletonList(smoker),
				Collections.<Edge>emptyList());
		snapshot.removeFrom(net);
		final int[] refreshed = { 0 };
		NodeGroupEdit edit = new NodeGroupEdit(snapshot, net, true, "Delete", new Runnable() {
			public void run() {
				refreshed[0]++;
			}
		});
		assertTrue(edit instanceof unbbayes.prs.undo.NodeGroupEdit);
		assertNull(net.getNode("Smoker"));
		edit.undo();
		assertSame(smoker, net.getNode("Smoker"));
		edit.redo();
		assertNull(net.getNode("Smoker"));
		assertEquals(2, refreshed[0]);
	}
}
