package unbbayes.prs;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotSame;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import java.util.Arrays;

import org.junit.Test;

import unbbayes.prs.bn.ProbabilisticNode;

/**
 * Unit tests of {@link NodeHierarchy} (issue #66).
 */
public class NodeHierarchyTest {

	private static ProbabilisticNode node(String name, String description) {
		ProbabilisticNode node = new ProbabilisticNode();
		node.setName(name);
		node.setDescription(description);
		return node;
	}

	@Test
	public void testNewHierarchyIsEmpty() {
		NodeHierarchy hierarchy = new NodeHierarchy();
		assertTrue(hierarchy.isEmpty());
		assertEquals(NodeHierarchy.DEFAULT_ROOT_LABEL, hierarchy.getRoot().getLabel());
		assertEquals("root", hierarchy.toString());
	}

	@Test
	public void testEditing() {
		NodeHierarchy hierarchy = new NodeHierarchy("R");
		NodeHierarchy.Entry a = hierarchy.getRoot().add("A");
		NodeHierarchy.Entry b = a.add("B");
		hierarchy.getRoot().add("C");
		assertEquals("R(A(B),C)", hierarchy.toString());
		assertSame(a, b.getParent());

		// moving an entry removes it from its old parent
		hierarchy.getRoot().insert(b, 0);
		assertEquals("R(B,A,C)", hierarchy.toString());
		assertTrue(a.isLeaf());

		assertTrue(hierarchy.getRoot().remove(a));
		assertNull(a.getParent());
		assertEquals("R(B,C)", hierarchy.toString());

		b.setLabel(null);
		assertEquals("", b.getLabel());
	}

	@Test(expected = IllegalArgumentException.class)
	public void testCannotAddAncestor() {
		NodeHierarchy hierarchy = new NodeHierarchy();
		NodeHierarchy.Entry a = hierarchy.getRoot().add("A");
		a.add("B").add(a);
	}

	@Test
	public void testFindIsBreadthFirstAndIncludesRoot() {
		NodeHierarchy hierarchy = new NodeHierarchy("R");
		NodeHierarchy.Entry deep = hierarchy.getRoot().add("A").add("X");
		NodeHierarchy.Entry shallow = hierarchy.getRoot().add("X");
		assertSame(shallow, hierarchy.find("X"));
		assertNotSame(deep, hierarchy.find("X"));
		assertSame(hierarchy.getRoot(), hierarchy.find("R"));
		assertNull(hierarchy.find("missing"));
	}

	/**
	 * attachNodes links entries by description and adds missing nodes at the top level,
	 * as the GUI did before #66.
	 */
	@Test
	public void testAttachNodes() {
		NodeHierarchy hierarchy = new NodeHierarchy("R");
		NodeHierarchy.Entry folder = hierarchy.getRoot().add("Folder");
		NodeHierarchy.Entry entryOfA = folder.add("Description of A");
		ProbabilisticNode a = node("A", "Description of A");
		ProbabilisticNode b = node("B", "Description of B");
		int before = hierarchy.getModificationCount();

		hierarchy.attachNodes(Arrays.asList(a, b));
		assertEquals("R(Folder(Description of A),Description of B)", hierarchy.toString());
		assertSame(a, entryOfA.getNode());
		assertSame(b, hierarchy.find("Description of B").getNode());
		assertSame(entryOfA, hierarchy.findEntryOf(a));
		assertNull(folder.getNode());
		assertEquals(Arrays.asList(b, a), hierarchy.getNodes());
		assertTrue(hierarchy.getModificationCount() != before);

		// attaching again changes nothing, and links are recomputed
		int afterFirst = hierarchy.getModificationCount();
		hierarchy.attachNodes(Arrays.asList(a));
		assertEquals(afterFirst, hierarchy.getModificationCount());
		assertNull(hierarchy.find("Description of B").getNode());
	}

	@Test
	public void testCopyIsDeep() {
		NodeHierarchy hierarchy = new NodeHierarchy("R");
		hierarchy.getRoot().add("A").add("B");
		NodeHierarchy copy = hierarchy.copy();
		copy.find("A").add("C");
		assertEquals("R(A(B))", hierarchy.toString());
		assertEquals("R(A(B,C))", copy.toString());
	}

	@Test
	public void testSetRoot() {
		NodeHierarchy hierarchy = new NodeHierarchy();
		int before = hierarchy.getModificationCount();
		NodeHierarchy.Entry root = new NodeHierarchy.Entry("New");
		root.add("A");
		hierarchy.setRoot(root);
		assertEquals("New(A)", hierarchy.toString());
		assertTrue(hierarchy.getModificationCount() != before);
		hierarchy.setRoot(null);
		assertEquals("root", hierarchy.toString());
	}
}
