package unbbayes.controller;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import unbbayes.prs.Node;
import unbbayes.prs.bn.JunctionTreeAlgorithm;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;

/** Issue #202: a compile failure from an unsupported node type reads as plain words, not as a raw ClassCastException. */
public class CompilationErrorMessageTest {

	/** A node type no algorithm knows. */
	private static class StrangeNode extends Node {
		private static final long serialVersionUID = 1L;
		@Override
		public int getType() { return 99; }
	}

	private static ProbabilisticNetwork networkWithAStrangeNode() {
		ProbabilisticNetwork net = new ProbabilisticNetwork("odd");
		ProbabilisticNode ok = new ProbabilisticNode();
		ok.setName("A");
		ok.appendState("yes");
		ok.appendState("no");
		net.addNode(ok);
		StrangeNode odd = new StrangeNode();
		odd.setName("S");
		net.addNode(odd);
		return net;
	}

	@Test
	public void aClassCastIsExplainedAndNamesTheOddNodeTypes() {
		ClassCastException raw = new ClassCastException("class X cannot be cast to class Y (X and Y are in unnamed module of loader 'app')");
		String msg = SENController.compilationErrorMessage(raw, networkWithAStrangeNode(), new JunctionTreeAlgorithm());
		assertFalse("the raw JVM text is gone", msg.contains("cannot be cast"));
		assertTrue(msg, msg.contains("cannot compile this network"));
		assertTrue("names the unsupported type: " + msg, msg.contains("StrangeNode"));
		assertFalse("ordinary nodes are not listed", msg.contains("ProbabilisticNode"));
		assertTrue("names the algorithm: " + msg, msg.contains(new JunctionTreeAlgorithm().getName()));
	}

	@Test
	public void aNullPointerWithoutMessageIsExplainedToo() {
		String msg = SENController.compilationErrorMessage(new NullPointerException(), networkWithAStrangeNode(), null);
		assertTrue(msg, msg.contains("cannot compile this network"));
	}

	@Test
	public void otherFailuresKeepTheirOwnMessage() {
		assertEquals("the network has a cycle",
				SENController.compilationErrorMessage(new IllegalStateException("the network has a cycle"), null, null));
		assertEquals("java.lang.RuntimeException",
				SENController.compilationErrorMessage(new RuntimeException(), null, null));
	}

	@Test
	public void aNetworkOfOrdinaryNodesListsNoTypes() {
		ProbabilisticNetwork net = new ProbabilisticNetwork("plain");
		ProbabilisticNode a = new ProbabilisticNode();
		a.setName("A");
		a.appendState("yes");
		net.addNode(a);
		String msg = SENController.compilationErrorMessage(new ClassCastException("x"), net, null);
		assertFalse(msg, msg.contains("Node types it does not support"));
	}
}
