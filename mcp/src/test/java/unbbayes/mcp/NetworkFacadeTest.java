package unbbayes.mcp;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.junit.Test;

import unbbayes.mcp.NetworkFacade.Finding;
import unbbayes.mcp.NetworkFacade.NodeInfo;
import unbbayes.mcp.NetworkFacade.OpenedNetwork;
import unbbayes.mcp.NetworkFacade.QueryResult;
import unbbayes.mcp.NetworkFacade.Warning;

/** open_network, list_nodes and query on the facade (#139, acceptance criteria of #138 step 1). */
public class NetworkFacadeTest {

	private static final double DELTA = 1e-6;

	private final NetworkFacade facade = new NetworkFacade(ServerConfig.of(Fixtures.root()));

	private static Map<String, Finding> evidence(Object... nodeFindingPairs) {
		Map<String, Finding> ret = new LinkedHashMap<String, Finding>();
		for (int i = 0; i < nodeFindingPairs.length; i += 2) {
			Object finding = nodeFindingPairs[i + 1];
			ret.put((String) nodeFindingPairs[i], finding instanceof String ? Finding.state((String) finding) : (Finding) finding);
		}
		return ret;
	}

	private static void assertFails(String code, ThrowingRunnable call) {
		try {
			call.run();
			fail("expected " + code);
		} catch (ToolException e) {
			assertEquals(e.getMessage(), code, e.getCode());
		}
	}

	interface ThrowingRunnable {
		void run() throws ToolException;
	}

	/** The acceptance criterion of #138: P(T=yes | A=yes) = 0.05 on asia.net. */
	@Test
	public void testAsiaTuberculosisGivenVisitToAsia() throws Exception {
		OpenedNetwork asia = facade.open(Fixtures.path("asia.net"));
		assertEquals("net", asia.format());
		assertEquals(8, asia.nodeCount());
		assertEquals(8, asia.edgeCount());
		assertEquals(Collections.emptyList(), asia.warnings());
		assertEquals(64, asia.sha256().length());

		QueryResult result = facade.query(asia.id(), evidence("A", "yes"), Arrays.asList("T"));
		assertEquals(0.05, result.posteriors().get("T").get("yes"), DELTA);
		assertEquals(0.95, result.posteriors().get("T").get("no"), DELTA);
		assertEquals(0.01, result.probabilityOfEvidence(), DELTA);
		assertEquals(NetworkFacade.ALGORITHM, result.algorithm());
		assertEquals(asia.sha256(), result.sha256());
		assertEquals(Collections.singleton("T"), result.posteriors().keySet());
	}

	/** Negative and likelihood findings: the values of the core's TestProbabilisticNetwork. */
	@Test
	public void testNegativeAndLikelihoodEvidence() throws Exception {
		String id = facade.open(Fixtures.path("asia.net")).id();
		Map<String, Finding> evidence = evidence("X", "yes", "D", Finding.notState("yes"),
				"A", Finding.likelihood(99, 1), "S", Finding.likelihood(1, 1));
		QueryResult result = facade.query(id, evidence, Collections.<String>emptyList());
		assertEquals(0.0, result.posteriors().get("D").get("yes"), 1e-4);
		assertEquals(0.1952, result.posteriors().get("B").get("yes"), 1e-4);
		assertEquals(0.2329, result.posteriors().get("L").get("yes"), 1e-4);
		assertEquals(0.1439, result.posteriors().get("T").get("yes"), 1e-4);
		assertEquals(1.0, result.posteriors().get("X").get("yes"), 1e-4);
		assertEquals(0.5052, result.posteriors().get("S").get("yes"), 1e-4);
		assertEquals(8, result.posteriors().size());

		// the same query again gives the same numbers: nothing is left behind (virtual nodes, findings)
		assertEquals(result.posteriors(), facade.query(id, evidence, Collections.<String>emptyList()).posteriors());
		List<NodeInfo> nodes = facade.listNodes(id);
		assertEquals(8, nodes.size());
		for (NodeInfo node : nodes) {
			for (String child : node.children()) {
				assertTrue(node.name() + " has a child that is not in the network: " + child,
						nodes.stream().anyMatch(n -> n.name().equals(child)));
			}
		}
	}

	/** Each query starts from the network without evidence. */
	@Test
	public void testQueriesAreStateless() throws Exception {
		String id = facade.open(Fixtures.path("asia.net")).id();
		QueryResult prior = facade.query(id, null, null);
		assertEquals(0.0104, prior.posteriors().get("T").get("yes"), 1e-4);
		assertEquals(1.0, prior.probabilityOfEvidence(), 1e-5);
		facade.query(id, evidence("X", "yes", "S", "no"), null);
		assertEquals(prior.posteriors(), facade.query(id, null, null).posteriors());
	}

	/** Contradicting findings are a clear error, and the network is still usable afterwards. */
	@Test
	public void testImpossibleEvidence() throws Exception {
		String id = facade.open(Fixtures.path("asia.net")).id();
		// E is "T or L": T=yes and E=no cannot both hold
		assertFails(ToolException.IMPOSSIBLE_EVIDENCE, () -> facade.query(id, evidence("T", "yes", "E", "no"), null));
		assertEquals(0.05, facade.query(id, evidence("A", "yes"), null).posteriors().get("T").get("yes"), DELTA);
	}

	@Test
	public void testInvalidArguments() throws Exception {
		String id = facade.open(Fixtures.path("asia.net")).id();
		assertFails(ToolException.UNKNOWN_NETWORK, () -> facade.query("net-999", null, null));
		assertFails(ToolException.UNKNOWN_NODE, () -> facade.query(id, evidence("Nope", "yes"), null));
		assertFails(ToolException.UNKNOWN_NODE, () -> facade.query(id, null, Arrays.asList("Nope")));
		assertFails(ToolException.UNKNOWN_STATE, () -> facade.query(id, evidence("A", "maybe"), null));
		assertFails(ToolException.INVALID_EVIDENCE, () -> facade.query(id, evidence("A", Finding.likelihood(1)), null));
		assertFails(ToolException.INVALID_EVIDENCE, () -> facade.query(id, evidence("A", Finding.likelihood(0, 0)), null));
		assertFails(ToolException.INVALID_EVIDENCE, () -> facade.query(id, evidence("A", Finding.likelihood(-1, 2)), null));
	}

	@Test
	public void testListNodes() throws Exception {
		String id = facade.open(Fixtures.path("asia.net")).id();
		NodeInfo d = facade.listNodes(id).stream().filter(n -> n.name().equals("D")).findFirst().get();
		assertEquals("chance", d.type());
		assertEquals(Arrays.asList("yes", "no"), d.states());
		assertEquals(Arrays.asList("B", "E"), d.parents());
		assertEquals(Collections.emptyList(), d.children());
		assertEquals("Dyspnoea?", d.description());
	}

	/** Influence diagrams open; decision and utility nodes are typed; EUs are not a query target (phase 2). */
	@Test
	public void testInfluenceDiagram() throws Exception {
		String id = facade.open(Fixtures.path("car_buyer.net")).id();
		List<NodeInfo> nodes = facade.listNodes(id);
		assertTrue(nodes.stream().anyMatch(n -> n.type().equals("decision")));
		assertTrue(nodes.stream().anyMatch(n -> n.type().equals("utility") && n.states().isEmpty()));
		String decision = nodes.stream().filter(n -> n.type().equals("decision")).findFirst().get().name();
		assertFails(ToolException.UNSUPPORTED_NODE, () -> facade.query(id, null, Arrays.asList(decision)));
		QueryResult prior = facade.query(id, null, null);
		for (NodeInfo node : nodes) {
			assertEquals(node.name(), node.type().equals("chance"), prior.posteriors().containsKey(node.name()));
		}
	}

	/** .dne and XMLBIF open, and load warnings come back with code, node and line (#118/#122). */
	@Test
	public void testFormatsAndLoadWarnings() throws Exception {
		assertEquals("dne", facade.open(Fixtures.path("Threat_Assessment.dne")).format());
		OpenedNetwork alarm = facade.open(Fixtures.path("alarm.xml"));
		assertEquals("xmlbif", alarm.format());
		assertEquals(37, alarm.nodeCount());

		OpenedNetwork titles = facade.open(Fixtures.path("netica-statetitles.dne"));
		assertEquals(1, titles.warnings().size());
		Warning warning = titles.warnings().get(0);
		assertEquals("dne.stateTitles.duplicate", warning.code());
		assertEquals("C", warning.node());
		assertTrue("line " + warning.line(), warning.line() > 0);
		assertTrue(warning.message(), warning.message().contains("Same"));
	}

	@Test
	public void testReopenSameFileAndLeastRecentlyUsedEviction() throws Exception {
		NetworkFacade small = new NetworkFacade(ServerConfig.of(Fixtures.root()).withMaxNetworks(2));
		OpenedNetwork asia = small.open(Fixtures.path("asia.net"));
		assertFalse(asia.alreadyOpen());
		OpenedNetwork again = small.open("asia.net"); // relative to the root
		assertTrue(again.alreadyOpen());
		assertEquals(asia.id(), again.id());

		String car = small.open(Fixtures.path("car_buyer.net")).id();
		small.listNodes(asia.id()); // asia is now the most recently used
		small.open(Fixtures.path("alarm.xml"));
		small.listNodes(asia.id());
		assertFails(ToolException.UNKNOWN_NETWORK, () -> small.listNodes(car));
	}

	@Test
	public void testFileSizeLimit() throws Exception {
		NetworkFacade tiny = new NetworkFacade(ServerConfig.of(Fixtures.root()).withMaxFileBytes(100));
		assertFails(ToolException.TOO_LARGE, () -> tiny.open(Fixtures.path("asia.net")));
	}

	@Test
	public void testUnsupportedExtension() throws Exception {
		assertFails(ToolException.UNSUPPORTED_FORMAT, () -> NetworkFacade.formatOf(Fixtures.root().resolve("a.txt")));
	}

	/**
	 * A load or query that takes too long is abandoned. The core is not safe for two inferences at
	 * once, so new calls fail fast while the abandoned one still runs, and work again afterwards.
	 */
	@Test(timeout = 30000)
	public void testTimeout() throws Exception {
		NetworkFacade slow = new NetworkFacade(ServerConfig.of(Fixtures.root()).withTimeoutMillis(300));
		String id = slow.open(Fixtures.path("asia.net")).id();
		// like a long inference: does not stop when interrupted
		slow.beforeWork = () -> {
			long end = System.nanoTime() + 1_500_000_000L;
			while (System.nanoTime() < end) {
				Thread.onSpinWait();
			}
		};
		long start = System.nanoTime();
		assertFails(ToolException.TIMEOUT, () -> slow.query(id, null, null));
		assertTrue("took " + (System.nanoTime() - start) / 1000000 + " ms", (System.nanoTime() - start) < 1_200_000_000L);
		// the network the abandoned query is using is closed
		assertFails(ToolException.UNKNOWN_NETWORK, () -> slow.listNodes(id));
		// busy: refused at once, without waiting for the time limit
		slow.beforeWork = null;
		start = System.nanoTime();
		assertTrue(slow.isBusy());
		assertFails(ToolException.TIMEOUT, () -> slow.open(Fixtures.path("car_buyer.net")));
		assertTrue((System.nanoTime() - start) < 250_000_000L);

		while (slow.isBusy()) {
			Thread.sleep(50);
		}
		String reopened = slow.open(Fixtures.path("asia.net")).id();
		assertNotEquals(id, reopened);
		assertEquals(0.05, slow.query(reopened, evidence("A", "yes"), null).posteriors().get("T").get("yes"), DELTA);
	}
}
