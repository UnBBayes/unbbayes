package unbbayes.gui.undo;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.File;

import javax.swing.undo.CannotUndoException;

import org.junit.Test;

import unbbayes.io.NetIO;
import unbbayes.prs.Node;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;

/** Tests for {@link NodePropertyEdit}: undo and redo of renames and description edits. */
public class NodePropertyEditTest {

	private static ProbabilisticNetwork chestClinic() throws Exception {
		return (ProbabilisticNetwork) new NetIO().load(
				new File(NodePropertyEditTest.class.getResource("/ChestClinic2.net").toURI()));
	}

	/** Undo of a rename restores the name, and the network finds the node by it again. */
	@Test
	public void renameUndoRedoKeepsTheNameIndexCurrent() throws Exception {
		ProbabilisticNetwork net = chestClinic();
		Node asia = net.getNode("Asia");
		asia.setName("Travel");
		NodePropertyEdit edit = new NodePropertyEdit(asia, net, NodePropertyEdit.Property.NAME,
				"Asia", "Travel", "Rename", null);

		edit.undo();
		assertEquals("Asia", asia.getName());
		assertSame(asia, net.getNode("Asia"));
		assertNull(net.getNode("Travel"));

		edit.redo();
		assertSame(asia, net.getNode("Travel"));
		assertNull(net.getNode("Asia"));
	}

	/** Undo of a description edit restores the old text; redo the new one. */
	@Test
	public void descriptionUndoRedo() throws Exception {
		ProbabilisticNetwork net = chestClinic();
		Node asia = net.getNode("Asia");
		String old = asia.getDescription();
		asia.setDescription("Visited Asia recently");
		final int[] refreshed = { 0 };
		NodePropertyEdit edit = new NodePropertyEdit(asia, net,
				NodePropertyEdit.Property.DESCRIPTION, old, "Visited Asia recently", "Edit Description",
				new Runnable() {
					public void run() {
						refreshed[0]++;
					}
				});
		edit.undo();
		assertEquals(old, asia.getDescription());
		edit.redo();
		assertEquals("Visited Asia recently", asia.getDescription());
		assertEquals(2, refreshed[0]);
		assertEquals("Edit Description", edit.getPresentationName());
	}

	/**
	 * If another node took the old name since (an edit undo does not track), undo refuses
	 * and leaves both names as they are.
	 */
	@Test
	public void undoRefusesANameTakenSince() throws Exception {
		ProbabilisticNetwork net = chestClinic();
		Node asia = net.getNode("Asia");
		asia.setName("Travel");
		NodePropertyEdit edit = new NodePropertyEdit(asia, net, NodePropertyEdit.Property.NAME,
				"Asia", "Travel", "Rename", null);
		ProbabilisticNode other = new ProbabilisticNode();
		other.setName("Asia");
		net.addNode(other);
		try {
			edit.undo();
			fail("undo should refuse");
		} catch (CannotUndoException expected) {
			// expected
		}
		assertEquals("Travel", asia.getName());
		assertSame(other, net.getNode("Asia"));
	}

	/** Only real changes are recorded. */
	@Test
	public void isChange() {
		assertFalse(NodePropertyEdit.isChange("A", "A"));
		assertTrue(NodePropertyEdit.isChange("A", "B"));
		assertTrue(NodePropertyEdit.isChange(null, "B"));
		assertFalse(NodePropertyEdit.isChange(null, null));
	}
}
