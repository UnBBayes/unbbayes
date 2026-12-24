package unbbayes.prs.bn;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.junit.Test;

import unbbayes.prs.Edge;
import unbbayes.prs.bn.numeric.BinEdges;
import unbbayes.prs.bn.numeric.NodeDistribution;
import unbbayes.prs.bn.numeric.NumericModelException;
import unbbayes.prs.bn.numeric.NumericParser;
import unbbayes.prs.bn.numeric.NumericPart;
import unbbayes.prs.bn.numeric.NumericType;
import unbbayes.prs.bn.numeric.ParentTypes;

/** The field of a node that says what its table is computed from (#2803): the copies of a node keep it, and nothing acts on it. */
public class ProbabilisticNodeNumericPartTest {

	private static final NumericType TEMPERATURE = NumericType.real(0, 200).withUnit("C");
	private static final List<Double> NONE = Collections.emptyList();

	private static ParentTypes parents() {
		Map<String, NumericType> numeric = new LinkedHashMap<String, NumericType>();
		numeric.put("Load", NumericType.REAL);
		return ParentTypes.of(numeric, Collections.singletonMap("IsFaulty", Arrays.asList("true", "false")));
	}

	/** Two bins, [0, 90) and [90, 200]. */
	private static NumericPart temperature() {
		NodeDistribution distribution = NumericParser.numeric("case { IsFaulty = true -> truncate(normal(85, 10), 0, 200); "
				+ "else -> truncate(normal(60 + 0.5 * Load, 5), 0, 200) }", TEMPERATURE, parents());
		return NumericPart.numeric(TEMPERATURE, distribution, Arrays.asList(90.0), 2)
				.withEdges(BinEdges.of(TEMPERATURE, NONE, Arrays.asList(90.0), NONE));
	}

	private static ProbabilisticNode node(String name, String... states) {
		ProbabilisticNode node = new ProbabilisticNode();
		node.setName(name);
		for (String state : states) {
			node.appendState(state);
		}
		node.getProbabilityFunction().addVariable(node);
		return node;
	}

	private static float[] numbers(ProbabilisticNode node) {
		return Arrays.copyOf(node.getProbabilityFunction().getValues(), node.getProbabilityFunction().tableSize());
	}

	private static void setNumbers(ProbabilisticNode node, float... values) {
		for (int i = 0; i < values.length; i++) {
			node.getProbabilityFunction().setValue(i, values[i]);
		}
	}

	private static void add(ProbabilisticNetwork net, ProbabilisticNode parent, ProbabilisticNode child) throws Exception {
		net.addEdge(new Edge(parent, child));
	}

	/** IsFaulty -> Temperature, whose table is not the one its distribution gives. */
	private static ProbabilisticNetwork network() throws Exception {
		ProbabilisticNetwork net = new ProbabilisticNetwork("engine");
		ProbabilisticNode faulty = node("IsFaulty", "true", "false");
		ProbabilisticNode temperature = node("Temperature", "low", "high");
		net.addNode(faulty);
		net.addNode(temperature);
		add(net, faulty, temperature);
		setNumbers(faulty, .25f, .75f);
		setNumbers(temperature, .125f, .875f, .5f, .5f);
		temperature.setNumericPart(temperature());
		return net;
	}

	@Test
	public void everyCopyMethodKeepsIt() {
		ProbabilisticNode original = node("Temperature", "low", "high");
		NumericPart part = temperature();
		original.setNumericPart(part);
		assertSame(part, ((ProbabilisticNode) original.clone()).getNumericPart());
		assertSame(part, original.clone(10.0).getNumericPart());
		assertSame(part, original.getClone().getNumericPart());
		assertSame(part, original.basicClone().getNumericPart());

		ProbabilisticNode copy = original.basicClone();
		copy.setNumericPart(null);
		assertSame("a copy is changed by itself", part, original.getNumericPart());
	}

	@Test
	public void anOrdinaryNodeAndItsCopiesHaveNone() {
		ProbabilisticNode original = node("Rain", "yes", "no");
		assertNull(original.getNumericPart());
		assertNull(((ProbabilisticNode) original.clone()).getNumericPart());
		assertNull(original.clone(10.0).getNumericPart());
		assertNull(original.getClone().getNumericPart());
		assertNull(original.basicClone().getNumericPart());
	}

	/** The engines copy a whole network with basicClone, then add the arcs and copy the numbers. */
	@Test
	public void theCopyOfANetworkKeepsItAndItsNumbers() throws Exception {
		ProbabilisticNetwork net = network();
		ProbabilisticNode original = (ProbabilisticNode) net.getNode("Temperature");
		ProbabilisticNetwork copy = new JunctionTreeAlgorithm(net).cloneProbabilisticNetwork(net);
		ProbabilisticNode copied = (ProbabilisticNode) copy.getNode("Temperature");
		assertTrue(copied != original);
		assertSame(original.getNumericPart(), copied.getNumericPart());
		assertArrayEquals(new float[] { .125f, .875f, .5f, .5f }, numbers(copied), 0);
		assertNull(((ProbabilisticNode) copy.getNode("IsFaulty")).getNumericPart());
	}

	/** An engine may add a state to every node for a while, and a copy gets its arcs after its numeric part. */
	@Test
	public void changingArcsOrStatesDoesNotComputeATable() throws Exception {
		ProbabilisticNetwork net = network();
		ProbabilisticNode temperature = (ProbabilisticNode) net.getNode("Temperature");
		NumericPart part = temperature.getNumericPart();
		float[] before = numbers(temperature);
		temperature.appendState("uncertainty");
		temperature.removeLastState();
		assertArrayEquals(before, numbers(temperature), 0);
		assertSame(part, temperature.getNumericPart());

		// the numbers are repeated for the new parent, as in any node
		ProbabilisticNode load = node("Load", "small", "large");
		net.addNode(load);
		add(net, load, temperature);
		assertArrayEquals(new float[] { .125f, .875f, .5f, .5f, .125f, .875f, .5f, .5f }, numbers(temperature), 0);
		assertSame(part, temperature.getNumericPart());
	}

	@Test
	public void theAnswersDoNotDependOnIt() throws Exception {
		float[][] answers = new float[2][];
		for (int i = 0; i < 2; i++) {
			ProbabilisticNetwork net = network();
			ProbabilisticNode temperature = (ProbabilisticNode) net.getNode("Temperature");
			temperature.setNumericPart(i == 0 ? null : temperature());
			new JunctionTreeAlgorithm(net).run();
			answers[i] = new float[] { temperature.getMarginalAt(0), temperature.getMarginalAt(1) };
		}
		assertArrayEquals(answers[0], answers[1], 0);
	}

	private static void refused(String message, Runnable action) {
		try {
			action.run();
		} catch (NumericModelException e) {
			assertTrue(e.getMessage(), e.getMessage().contains(message));
			return;
		}
		fail("not refused: " + message);
	}

	@Test
	public void aPartThatFitsNoNodeIsRefused() {
		NodeDistribution normal = NumericParser.numeric("normal(0, 1)", NumericType.REAL, parents());
		refused("needs a type", () -> NumericPart.numeric(null, normal, NONE, 32));
		refused("needs a type and a distribution", () -> NumericPart.numeric(NumericType.REAL, null, NONE, 32));
		refused("at least 1 bin", () -> NumericPart.numeric(NumericType.REAL, normal, NONE, 0));
		refused("250 can't be an edge", () -> NumericPart.numeric(TEMPERATURE, normal, Arrays.asList(250.0), 32));
		refused("needs a distribution", () -> NumericPart.discrete(null));
		BinEdges edges = BinEdges.of(NumericType.INT, NONE, NONE, NONE);
		refused("a node of type", () -> NumericPart.numeric(NumericType.REAL, normal, NONE, 32).withEdges(edges));
		NodeDistribution coin = NumericParser.discrete("bernoulli(0.5)", Arrays.asList("true", "false"), parents());
		refused("a node with states", () -> NumericPart.discrete(coin).withEdges(edges));
	}
}
