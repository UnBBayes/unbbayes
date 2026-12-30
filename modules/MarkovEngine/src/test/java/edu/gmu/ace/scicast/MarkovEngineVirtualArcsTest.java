package edu.gmu.ace.scicast;

import static org.junit.Assert.assertEquals;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;

import org.junit.Test;

import unbbayes.prs.Edge;
import unbbayes.prs.INode;
import unbbayes.prs.Node;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;

/**
 * Virtual arcs kept from before the net was rebuilt join other node objects than the new net holds (#37).
 */
public class MarkovEngineVirtualArcsTest {

	private final MarkovEngineImpl engine = (MarkovEngineImpl) MarkovEngineImpl.getInstance();

	/** An arc that is already virtual is not added again after a rebuild. A virtual arc runs from the target to the assumption. */
	@Test
	public void theSameArcIsKeptOnce() throws Exception {
		engine.setVirtualArcs(new ArrayList<Edge>(Collections.singletonList(new Edge(node("2"), node("1")))));
		ProbabilisticNetwork rebuilt = new ProbabilisticNetwork("rebuilt");
		Node parent = node("1");
		Node child = node("2");
		rebuilt.addNode(parent);
		rebuilt.addNode(child);

		engine.simpleAddEdge(Collections.singletonList(parent), child, rebuilt, true);

		assertEquals(engine.getVirtualArcs().toString(), 1, engine.getVirtualArcs().size());
	}

	/** Arcs from before and after a rebuild that end in one question give it one list of parents. */
	@Test
	public void theParentsOfAChildAreInOneList() {
		Map<INode, List<INode>> parents = engine.convertArcsToParentMapping(
				Arrays.asList(new Edge(node("1"), node("3")), new Edge(node("2"), node("3"))));

		assertEquals(parents.toString(), 1, parents.size());
		assertEquals(2, parents.values().iterator().next().size());
	}

	private Node node(String name) {
		ProbabilisticNode node = new ProbabilisticNode();
		node.setName(name);
		node.appendState("x");
		node.appendState("y");
		return node;
	}
}
