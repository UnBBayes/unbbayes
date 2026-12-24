package edu.gmu.ace.scicast;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import unbbayes.prs.Edge;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.bn.numeric.NumericParser;
import unbbayes.prs.bn.numeric.NumericPart;
import unbbayes.prs.bn.numeric.NumericType;
import unbbayes.prs.bn.numeric.ParentTypes;

/** Importing a network copies its nodes into the engine's own network (#2803). */
public class ImportedNetworkNumericPartTest {

	/** The copies keep the numeric part. The engine gives them uniform tables on purpose, and nothing may compute them again. */
	@Test
	public void theCopiesKeepTheNumericPartAndTheTablesOfTheEngine() throws Exception {
		NumericPart part = NumericPart.discrete(NumericParser.discrete("bernoulli(0.5)", java.util.Arrays.asList("true", "false"),
				ParentTypes.of(java.util.Collections.<String, NumericType>emptyMap(),
						java.util.Collections.<String, java.util.List<String>>emptyMap())));
		ProbabilisticNetwork imported = new ProbabilisticNetwork("imported");
		for (String name : new String[] { "1", "2" }) {
			ProbabilisticNode node = new ProbabilisticNode();
			node.setName(name); // the engine's questions are numbers
			node.appendState("true");
			node.appendState("false");
			node.getProbabilityFunction().addVariable(node);
			node.setNumericPart(part);
			imported.addNode(node);
		}
		imported.addEdge(new Edge(imported.getNode("1"), imported.getNode("2")));
		for (int i = 0; i < 2; i++) {
			ProbabilisticNode node = (ProbabilisticNode) imported.getNodeAt(i);
			for (int cell = 0; cell < node.getProbabilityFunction().tableSize(); cell++) {
				node.getProbabilityFunction().setValue(cell, 0.5f);
			}
		}
		MarkovEngineImpl engine = (MarkovEngineImpl) MarkovEngineImpl.getInstance();
		engine.initialize();
		engine.setToTraceHistory(true);
		engine.new ImportNetworkAction(1L, 1L, imported).execute();

		for (String name : new String[] { "1", "2" }) {
			ProbabilisticNode copy = (ProbabilisticNode) engine.getProbabilisticNetwork().getNode(name);
			assertTrue(copy != imported.getNode(name));
			assertSame(part, copy.getNumericPart());
			for (int cell = 0; cell < copy.getProbabilityFunction().tableSize(); cell++) {
				assertEquals(0.5f, copy.getProbabilityFunction().getValue(cell), 0f);
			}
		}
	}
}
