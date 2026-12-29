package unbbayes.prs.bn.inference.extension;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

import unbbayes.prs.Edge;
import unbbayes.prs.Graph;
import unbbayes.prs.Node;
import unbbayes.prs.bn.Clique;
import unbbayes.prs.bn.IJunctionTree;
import unbbayes.prs.bn.IJunctionTreeBuilder;
import unbbayes.prs.bn.JunctionTreeAlgorithm;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.id.DecisionNode;
import unbbayes.prs.id.UtilityNode;

/**
 * {@link MinProductJunctionTreeComplement} in an influence diagram. The table of a utility node has the node itself, which is in no
 * clique, so the sum of the tables has to say that this node is left out; else it is an error (issue #37).
 * <p>
 * The core's builder takes its own tree for every influence diagram, so only a program with a builder of its own gets here.
 */
public class MinProductComplementUtilityTest {

	/** Weather and Umbrella are the parents of the utility node: their clique gets its four numbers. */
	@Test
	public void theCliqueGetsTheUtilities() throws Exception {
		ProbabilisticNetwork net = new ProbabilisticNetwork("umbrella");
		ProbabilisticNode weather = new ProbabilisticNode();
		weather.setName("Weather");
		weather.appendState("rain");
		weather.appendState("sun");
		weather.getProbabilityFunction().addVariable(weather);
		weather.getProbabilityFunction().setValue(0, 0.3f);
		weather.getProbabilityFunction().setValue(1, 0.7f);
		net.addNode(weather);
		DecisionNode umbrella = new DecisionNode();
		umbrella.setName("Umbrella");
		umbrella.appendState("take");
		umbrella.appendState("leave");
		net.addNode(umbrella);
		UtilityNode utility = new UtilityNode();
		utility.setName("Utility");
		utility.getProbabilityFunction().addVariable(utility);
		net.addNode(utility);
		net.addEdge(new Edge(weather, utility));
		net.addEdge(new Edge(umbrella, utility));
		PotentialTable utilities = utility.getProbabilityFunction();
		for (int i = 0; i < 4; i++) {
			utilities.setValue(i, 10 * (i + 1));
		}

		JunctionTreeAlgorithm algorithm = new JunctionTreeAlgorithm(net);
		algorithm.setJunctionTreeBuilder(new IJunctionTreeBuilder() {
			@Override
			public IJunctionTree buildJunctionTree(Graph network) {
				return new MinProductJunctionTreeComplement();
			}
		});
		algorithm.run();

		assertEquals(MinProductJunctionTreeComplement.class, net.getJunctionTree().getClass());
		assertEquals("cliques", 1, net.getJunctionTree().getCliques().size());
		Clique clique = net.getJunctionTree().getCliques().get(0);
		PotentialTable found = clique.getUtilityTable();
		assertEquals("numbers", 4, found.tableSize());
		for (int i = 0; i < 4; i++) {
			int[] states = found.getMultidimensionalCoord(i);
			int cell = 0;
			for (int parent = 1, factor = 1; parent < utilities.getVariablesSize(); parent++, factor *= 2) {
				Node variable = (Node) utilities.getVariableAt(parent);
				cell += factor * states[found.getVariableIndex(variable)];
			}
			assertEquals("cell " + i, utilities.getValue(cell), found.getValue(i), 0f);
		}
	}
}
