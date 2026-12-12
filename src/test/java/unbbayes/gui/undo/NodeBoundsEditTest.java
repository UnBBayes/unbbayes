package unbbayes.gui.undo;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.awt.geom.Rectangle2D;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

import org.junit.Test;

import unbbayes.prs.Node;
import unbbayes.prs.bn.ProbabilisticNode;

/** Tests for {@link NodeBoundsEdit}: one move or resize gesture is one undo step. */
public class NodeBoundsEditTest {

	private static ProbabilisticNode node(String name, double x, double y) {
		ProbabilisticNode node = new ProbabilisticNode();
		node.setName(name);
		node.setPosition(x, y);
		node.setSize(80, 40);
		return node;
	}

	/** A click that moves nothing records nothing. */
	@Test
	public void noChangeGivesNoEdit() {
		List<Node> nodes = Arrays.<Node> asList(node("A", 10, 10), node("B", 100, 10));
		Map<Node, Rectangle2D.Double> before = NodeBoundsEdit.capture(nodes);
		assertNull(NodeBoundsEdit.between(before, nodes, "Move", "Resize", null));
	}

	/** Moving two nodes (many pixels) is one step; undo puts both back, redo moves both again. */
	@Test
	public void moveOfSeveralNodesIsOneStep() {
		Node a = node("A", 10, 10);
		Node b = node("B", 100, 10);
		Node c = node("C", 200, 10);
		List<Node> nodes = Arrays.asList(a, b, c);
		Map<Node, Rectangle2D.Double> before = NodeBoundsEdit.capture(nodes);
		for (int step = 1; step <= 30; step++) { // a drag: many small moves
			a.setPosition(10 + step, 10 + step);
			b.setPosition(100 + step, 10 + step);
		}
		final int[] refreshed = { 0 };
		NodeBoundsEdit edit = NodeBoundsEdit.between(before, nodes, "Move", "Resize",
				new Runnable() {
					public void run() {
						refreshed[0]++;
					}
				});
		assertEquals("Move", edit.getPresentationName());
		assertEquals("only the nodes that moved", 2, edit.getNodes().size());

		edit.undo();
		assertEquals(10, a.getPosition().x, 0);
		assertEquals(100, b.getPosition().x, 0);
		assertEquals(200, c.getPosition().x, 0);
		edit.redo();
		assertEquals(40, a.getPosition().y, 0);
		assertEquals(130, b.getPosition().x, 0);
		assertEquals(2, refreshed[0]);
	}

	/** A size change makes it a "Resize", and undo restores the size and position. */
	@Test
	public void resizeIsNamedAndUndone() {
		Node a = node("A", 10, 10);
		List<Node> nodes = Arrays.asList(a);
		Map<Node, Rectangle2D.Double> before = NodeBoundsEdit.capture(nodes);
		a.setSize(120, 60);
		a.setPosition(5, 5);
		NodeBoundsEdit edit = NodeBoundsEdit.between(before, nodes, "Move", "Resize", null);
		assertEquals("Resize", edit.getPresentationName());
		edit.undo();
		assertEquals(80, a.getWidth(), 0);
		assertEquals(40, a.getHeight(), 0);
		assertEquals(10, a.getPosition().x, 0);
		edit.redo();
		assertEquals(120, a.getWidth(), 0);
	}

	/** Nodes that appear during the gesture (no "before") are ignored, not moved to 0,0. */
	@Test
	public void nodesWithoutABeforeAreIgnored() {
		Node a = node("A", 10, 10);
		Map<Node, Rectangle2D.Double> before = NodeBoundsEdit.capture(Arrays.asList(a));
		Node added = node("New", 300, 300);
		a.setPosition(20, 20);
		NodeBoundsEdit edit = NodeBoundsEdit.between(before, Arrays.asList(a, added), "Move",
				"Resize", null);
		assertEquals(1, edit.getNodes().size());
		assertTrue(edit.getNodes().contains(a));
		edit.undo();
		assertEquals(300, added.getPosition().x, 0);
	}

	/** Same-named nodes are different nodes: keyed by identity, not Node.equals. */
	@Test
	public void sameNamedNodesAreKeptApart() {
		Node a1 = node("A", 10, 10);
		Node a2 = node("A", 50, 50);
		List<Node> nodes = Arrays.asList(a1, a2);
		Map<Node, Rectangle2D.Double> before = NodeBoundsEdit.capture(nodes);
		a2.setPosition(60, 60);
		NodeBoundsEdit edit = NodeBoundsEdit.between(before, nodes, "Move", "Resize", null);
		edit.undo();
		assertEquals(10, a1.getPosition().x, 0);
		assertEquals(50, a2.getPosition().x, 0);
	}
}
