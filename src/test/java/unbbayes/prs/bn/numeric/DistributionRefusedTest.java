package unbbayes.prs.bn.numeric;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.File;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import unbbayes.example.TextModeRunner;
import unbbayes.io.NetIO;
import unbbayes.prs.Edge;
import unbbayes.prs.Node;
import unbbayes.prs.bn.EqualWeightHeuristicsJunctionTreeAlgorithm;
import unbbayes.prs.bn.JunctionTreeAlgorithm;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.hybridbn.GaussianMixture;
import unbbayes.util.extension.bn.inference.IInferenceAlgorithm;

/** Only the junction tree itself calculates a network with a distribution (#3847). */
public class DistributionRefusedTest {

	/** An algorithm that a plug-in makes from the junction tree. It says nothing about distributions, like those of today. */
	public static class PlugIn extends JunctionTreeAlgorithm {
		private String name = "Plug-in's own";

		@Override
		public String getName() {
			return name;
		}
	}

	private Locale before;

	@Before
	public void english() {
		before = Locale.getDefault();
		Locale.setDefault(Locale.ENGLISH);
	}

	@After
	public void locale() {
		Locale.setDefault(before);
	}

	/** Temperature is a number; Alarm, which comes first in the list, has states that come from a comparison with it. */
	public static ProbabilisticNetwork oven() throws Exception {
		NumericType celsius = NumericType.parse("Real");
		List<String> states = Arrays.asList("true", "false");
		ProbabilisticNetwork net = new ProbabilisticNetwork("oven");
		ProbabilisticNode alarm = add(net, "Alarm", "true", "false");
		ProbabilisticNode temperature = add(net, "Temperature", "not calculated yet");
		net.addEdge(new Edge(temperature, alarm));
		Map<String, NumericType> number = Collections.singletonMap("Temperature", celsius);
		Map<String, List<String>> none = Collections.emptyMap();
		temperature.setNumericPart(NumericPart.numeric(celsius, NumericParser.numeric("normal(60, 5)", celsius,
				ParentTypes.of(Collections.<String, NumericType>emptyMap(), none)), Collections.<Double>emptyList(), 8));
		alarm.setNumericPart(NumericPart.discrete(NumericParser.discrete(
				"case { Temperature >= 65 -> true; else -> false }", states, ParentTypes.of(number, none))));
		NumericTables.compute(net);
		return net;
	}

	private static ProbabilisticNode add(ProbabilisticNetwork net, String name, String... states) {
		ProbabilisticNode node = new ProbabilisticNode();
		node.setName(name);
		for (String state : states) {
			node.appendState(state);
		}
		node.getProbabilityFunction().addVariable(node);
		net.addNode(node);
		return node;
	}

	private static String refusal(ProbabilisticNetwork net, IInferenceAlgorithm algorithm) {
		try {
			DistributionRefusedException.check(net, algorithm);
			return null;
		} catch (DistributionRefusedException e) {
			return e.getMessage();
		}
	}

	@Test
	public void onlyTheJunctionTreeItselfCan() throws Exception {
		assertTrue(new JunctionTreeAlgorithm().canCalculateDistributions());
		for (IInferenceAlgorithm other : Arrays.<IInferenceAlgorithm>asList(new PlugIn(), new JunctionTreeAlgorithm() { },
				new EqualWeightHeuristicsJunctionTreeAlgorithm(), new GaussianMixture())) {
			assertFalse(other.getClass().getName(), other.canCalculateDistributions());
			assertTrue(other.getClass().getName(), refusal(oven(), other).contains("Temperature"));
		}
		assertEquals(null, refusal(oven(), new JunctionTreeAlgorithm()));
	}

	@Test
	public void aNetworkWithoutADistributionIsNotRefused() throws Exception {
		ProbabilisticNetwork asia = (ProbabilisticNetwork) new NetIO().load(new File("examples/bn/net/asia.net"));
		assertEquals(null, refusal(asia, new PlugIn()));
		assertEquals(null, refusal(asia, new GaussianMixture()));
		assertEquals(null, refusal(null, new PlugIn()));
		assertEquals(null, refusal(oven(), null));
	}

	/** It names the number and not Alarm. */
	@Test
	public void theMessage() throws Exception {
		assertEquals("\"Plug-in's own\" can't calculate this network, because the table of Temperature comes from a distribution."
				+ " Only \"Junction tree\" can do that.", refusal(oven(), new PlugIn()));
		PlugIn unnamed = new PlugIn();
		unnamed.name = null;
		assertEquals("The chosen algorithm can't calculate this network, because the table of Temperature comes from a"
				+ " distribution. Only \"Junction tree\" can do that.", refusal(oven(), unnamed));
		Locale.setDefault(new Locale("pt"));
		assertEquals("\"Plug-in's own\" não consegue calcular esta rede, porque a tabela de Temperature vem de uma distribuição."
				+ " Só \"Árvore de Junção\" consegue fazer isso.", refusal(oven(), new PlugIn()));
	}

	/** A node with states whose table comes from a distribution is enough. */
	@Test
	public void aDistributionOverStates() throws Exception {
		ProbabilisticNetwork net = new ProbabilisticNetwork("coin");
		ProbabilisticNode coin = add(net, "Coin", "true", "false");
		coin.setNumericPart(NumericPart.discrete(NumericParser.discrete("bernoulli(0.3)", Arrays.asList("true", "false"),
				ParentTypes.of(Collections.<String, NumericType>emptyMap(), Collections.<String, List<String>>emptyMap()))));
		NumericTables.compute(net);
		assertTrue(refusal(net, new PlugIn()).contains("the table of Coin comes from a distribution"));
	}

	@Test
	public void theTextModeRefusesToo() throws Exception {
		class Runner extends TextModeRunner {
			IInferenceAlgorithm compile(ProbabilisticNetwork net) {
				return compileNet(net);
			}
		}
		Runner runner = new Runner();
		runner.setConfiguration(new HashMap<String, String>(Collections.singletonMap(TextModeRunner.ALGORITHM_ARGUMENT,
				EqualWeightHeuristicsJunctionTreeAlgorithm.class.getName())));
		try {
			runner.compile(oven());
			fail("it must not calculate");
		} catch (DistributionRefusedException e) {
			assertEquals("Temperature", e.getNodeName());
		}
		runner.setConfiguration(new HashMap<String, String>());
		ProbabilisticNetwork net = oven();
		runner.compile(net);
		Node alarm = net.getNode("Alarm");
		assertEquals(0.1587, ((ProbabilisticNode) alarm).getMarginalAt(0), 0.05);
	}
}
