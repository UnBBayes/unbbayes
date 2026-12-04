package unbbayes.mcp;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.LinkedHashMap;
import java.util.Map;

import org.junit.Test;

import unbbayes.io.BaseIO;
import unbbayes.io.DneIO;
import unbbayes.io.NetIO;
import unbbayes.mcp.NetworkFacade.DecisionInfo;
import unbbayes.mcp.NetworkFacade.ExpectedUtilityResult;
import unbbayes.mcp.NetworkFacade.Finding;
import unbbayes.prs.Node;
import unbbayes.prs.bn.JunctionTreeAlgorithm;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.TreeVariable;
import unbbayes.prs.id.DecisionNode;

/**
 * expected_utilities (#186, step 2.1 of #138): the values the GUI shows for decision nodes, on
 * car_buyer.net and on the .dne influence diagram of #90 (oil-wildcatter.dne).
 */
public class ExpectedUtilitiesTest {

	/** The GUI shows two decimals; the floats of the JTA are compared much closer than that. */
	private static final double DELTA = 1e-4;

	/** release copy of the example; the fixture under networks/ must be the same file */
	private static final Path EXAMPLE_CAR_BUYER = Paths.get("..", "examples", "bn", "net", "car_buyer.net");

	private final NetworkFacade facade = new NetworkFacade(ServerConfig.of(Fixtures.root()));

	/**
	 * The expected utilities as the GUI computes them, with the same core calls and without Swing:
	 * the .net/.dne plug-ins (NetIO, DneIO) load the file; SENController.compileNetwork() calls
	 * resetNodesCopy(), resetEvidences(), setNetwork() and run() on the JunctionTreeAlgorithm;
	 * SENController.propagate() calls propagate() after addFinding(); EvidenceTree.updateTree() shows
	 * getMarginalAt(i) of each decision node (not multiplied by 100, unlike chance nodes).
	 * @param findings node name, state name pairs
	 */
	static Map<String, float[]> guiExpectedUtilities(BaseIO io, File file, String... findings) throws Exception {
		ProbabilisticNetwork net = (ProbabilisticNetwork) io.load(file);
		net.resetNodesCopy();
		net.resetEvidences();
		JunctionTreeAlgorithm algorithm = new JunctionTreeAlgorithm();
		algorithm.setNetwork(net);
		algorithm.run();
		if (findings.length > 0) {
			for (int i = 0; i < findings.length; i += 2) {
				TreeVariable node = (TreeVariable) net.getNode(findings[i]);
				int state = -1;
				for (int s = 0; s < node.getStatesSize(); s++) {
					if (node.getStateAt(s).equals(findings[i + 1])) {
						state = s;
					}
				}
				node.addFinding(state);
			}
			algorithm.propagate();
		}
		Map<String, float[]> ret = new LinkedHashMap<String, float[]>();
		for (Node node : net.getNodes()) {
			if (node instanceof DecisionNode) {
				float[] values = new float[node.getStatesSize()];
				for (int i = 0; i < values.length; i++) {
					values[i] = ((DecisionNode) node).getMarginalAt(i);
				}
				ret.put(node.getName(), values);
			}
		}
		return ret;
	}

	private static Map<String, Finding> evidence(String... nodeStatePairs) {
		Map<String, Finding> ret = new LinkedHashMap<String, Finding>();
		for (int i = 0; i < nodeStatePairs.length; i += 2) {
			ret.put(nodeStatePairs[i], Finding.state(nodeStatePairs[i + 1]));
		}
		return ret;
	}

	private static float[] values(ExpectedUtilityResult result, String decision) {
		DecisionInfo info = result.decisions().stream().filter(d -> d.name().equals(decision)).findFirst().get();
		float[] ret = new float[info.expectedUtilities().size()];
		int i = 0;
		for (double value : info.expectedUtilities().values()) {
			ret[i++] = (float) value;
		}
		return ret;
	}

	private static DecisionInfo decision(ExpectedUtilityResult result, String name) {
		return result.decisions().stream().filter(d -> d.name().equals(name)).findFirst().get();
	}

	/** The tool returns exactly the floats of the GUI computation, for every decision node. */
	private void assertSameAsGui(BaseIO io, String fixture, File guiFile, String... findings) throws Exception {
		String id = facade.open(Fixtures.path(fixture)).id();
		ExpectedUtilityResult result = facade.expectedUtilities(id, evidence(findings));
		Map<String, float[]> gui = guiExpectedUtilities(io, guiFile, findings);
		assertEquals(gui.keySet().toString(), gui.size(), result.decisions().size());
		for (Map.Entry<String, float[]> entry : gui.entrySet()) {
			assertArrayEquals(fixture + " " + entry.getKey() + " given " + String.join(",", findings),
					entry.getValue(), values(result, entry.getKey()), 0f);
		}
	}

	/** Acceptance criterion of #138 step 2.1: the GUI values on car_buyer.net. */
	@Test
	public void testCarBuyerMatchesGui() throws Exception {
		File example = EXAMPLE_CAR_BUYER.toFile();
		assertArrayEquals("the fixture is a copy of examples/bn/net/car_buyer.net",
				Files.readAllBytes(example.toPath()), Files.readAllBytes(Fixtures.root().resolve("car_buyer.net")));

		// the reference values (what the GUI shows after compiling, rounded to 2 decimals there)
		Map<String, float[]> gui = guiExpectedUtilities(new NetIO(), example);
		assertArrayEquals(new float[] {28f, 32.6f, 32.866722f, 42.8f}, gui.get("D1"), 1e-4f);
		assertArrayEquals(new float[] {34.8f, 38.8f}, gui.get("D2"), 1e-4f);
		// by hand: P(peach) = 0.8; buy: 0.8 * 60 + 0.2 * (-100) = 28; buy guaranteed: 0.8 * 20 + 0.2 * 40 = 24
		assertArrayEquals(new float[] {0f, 28f, 24f}, gui.get("D3"), 1e-4f);

		assertSameAsGui(new NetIO(), "car_buyer.net", example);
		assertSameAsGui(new NetIO(), "car_buyer.net", example, "C7", "peach");
		assertSameAsGui(new NetIO(), "car_buyer.net", example, "D1", "steering");
		assertSameAsGui(new NetIO(), "car_buyer.net", example, "D1", "transmission", "C5", "one defect");

		String id = facade.open(Fixtures.path("car_buyer.net")).id();
		ExpectedUtilityResult prior = facade.expectedUtilities(id, null);
		assertEquals("transmission", decision(prior, "D1").best());
		assertEquals(42.8, decision(prior, "D1").expectedUtilities().get("transmission"), DELTA);
		assertEquals("buy", decision(prior, "D3").best());
		assertFalse(decision(prior, "D1").fixedByEvidence());
		assertEquals(NetworkFacade.ALGORITHM, prior.algorithm());

		// a fixed decision: its other options are 0, as in the GUI, and best is the fixed option
		ExpectedUtilityResult steering = facade.expectedUtilities(id, evidence("D1", "steering"));
		DecisionInfo d1 = decision(steering, "D1");
		assertTrue(d1.fixedByEvidence());
		assertEquals("steering", d1.best());
		assertEquals(32.6, d1.expectedUtilities().get("steering"), DELTA);
		assertEquals(0.0, d1.expectedUtilities().get("transmission"), 0);

		// stateless: the evidence of the previous call is gone
		assertEquals(prior, facade.expectedUtilities(id, null));
	}

	/**
	 * Acceptance criterion of #138 step 2.1: a .dne influence diagram from #90. oil-wildcatter.dne
	 * is Jensen's oil wildcatter ("Bayesian Networks and Decision Graphs"). By hand:
	 * <ul>
	 * <li>no test: EU(drill) = 0.5 * -70 + 0.3 * 50 + 0.2 * 200 = 20 > 0, so EU(Test = no) = 20;</li>
	 * <li>test: P(Oil, Seismic) for closed = (0.05, 0.09, 0.10), open = (0.15, 0.12, 0.08),
	 * diffuse = (0.30, 0.09, 0.02). Drilling gives -3.5 + 4.5 + 20 = 21 (closed), -10.5 + 6 + 16 = 11.5
	 * (open) and -21 + 4.5 + 4 = -12.5 (diffuse: do not drill, 0). EU(Test = yes) = 21 + 11.5 - 10 = 22.5;</li>
	 * <li>given Seismic = closed: P(Oil | closed) = (0.05, 0.09, 0.10) / 0.24, EU(drill) = 21 / 0.24 = 87.5,
	 * so EU(Test = yes) = 87.5 - 10 = 77.5, while without the test the result says nothing: 20.</li>
	 * </ul>
	 */
	@Test
	public void testOilWildcatterDneMatchesGuiAndHandComputation() throws Exception {
		File fixture = Fixtures.root().resolve("oil-wildcatter.dne").toFile();
		assertSameAsGui(new DneIO(), "oil-wildcatter.dne", fixture);
		assertSameAsGui(new DneIO(), "oil-wildcatter.dne", fixture, "Seismic", "closed");
		assertSameAsGui(new DneIO(), "oil-wildcatter.dne", fixture, "Test", "no");

		String id = facade.open(Fixtures.path("oil-wildcatter.dne")).id();
		ExpectedUtilityResult prior = facade.expectedUtilities(id, null);
		assertEquals(22.5, decision(prior, "Test").expectedUtilities().get("yes"), DELTA);
		assertEquals(20.0, decision(prior, "Test").expectedUtilities().get("no"), DELTA);
		assertEquals("yes", decision(prior, "Test").best());
		assertEquals(20.0, decision(prior, "Drill").expectedUtilities().get("yes"), DELTA);
		assertEquals(0.0, decision(prior, "Drill").expectedUtilities().get("no"), DELTA);

		ExpectedUtilityResult closed = facade.expectedUtilities(id, evidence("Seismic", "closed"));
		assertEquals(77.5, decision(closed, "Test").expectedUtilities().get("yes"), DELTA);
		assertEquals(20.0, decision(closed, "Test").expectedUtilities().get("no"), DELTA);
	}

	/** expected_utilities needs decision nodes. */
	@Test
	public void testNotAnInfluenceDiagram() throws Exception {
		String asia = facade.open(Fixtures.path("asia.net")).id();
		assertFails(ToolException.NOT_AN_INFLUENCE_DIAGRAM, () -> facade.expectedUtilities(asia, null));
	}

	@Test
	public void testInvalidEvidence() throws Exception {
		String id = facade.open(Fixtures.path("car_buyer.net")).id();
		assertFails(ToolException.UNKNOWN_NETWORK, () -> facade.expectedUtilities("net-999", null));
		assertFails(ToolException.UNKNOWN_NODE, () -> facade.expectedUtilities(id, evidence("Nope", "yes")));
		assertFails(ToolException.UNKNOWN_STATE, () -> facade.expectedUtilities(id, evidence("C7", "banana")));
		assertFails(ToolException.UNKNOWN_STATE, () -> facade.expectedUtilities(id, evidence("D1", "maybe")));
		assertFails(ToolException.UNSUPPORTED_NODE, () -> facade.expectedUtilities(id, evidence("U4", "x")));
		Map<String, Finding> notDecision = new LinkedHashMap<String, Finding>();
		notDecision.put("D1", Finding.notState("steering"));
		assertFails(ToolException.INVALID_EVIDENCE, () -> facade.expectedUtilities(id, notDecision));
		Map<String, Finding> likelihood = new LinkedHashMap<String, Finding>();
		likelihood.put("D2", Finding.likelihood(1, 1));
		assertFails(ToolException.INVALID_EVIDENCE, () -> facade.expectedUtilities(id, likelihood));
		// the network still works
		assertEquals(28.0, decision(facade.expectedUtilities(id, null), "D3").expectedUtilities().get("buy"), DELTA);
	}

	/**
	 * Contradicting findings are refused as in query: without a test (D1 = no test) test 1 has no
	 * result (P(C5 = no result | D1 = no test) = 1), so C5 = one defect cannot happen. Nothing is left
	 * behind.
	 */
	@Test
	public void testImpossibleEvidence() throws Exception {
		String id = facade.open(Fixtures.path("car_buyer.net")).id();
		ExpectedUtilityResult prior = facade.expectedUtilities(id, null);
		assertFails(ToolException.IMPOSSIBLE_EVIDENCE,
				() -> facade.expectedUtilities(id, evidence("D1", "no test", "C5", "one defect")));
		assertEquals(prior, facade.expectedUtilities(id, null));
	}

	private static void assertFails(String code, NetworkFacadeTest.ThrowingRunnable call) {
		try {
			call.run();
			fail("expected " + code);
		} catch (ToolException e) {
			assertEquals(e.getMessage(), code, e.getCode());
		}
	}
}
