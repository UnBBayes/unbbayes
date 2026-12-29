package unbbayes.mcp;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.util.LinkedHashMap;
import java.util.Map;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;

import unbbayes.io.BaseIO;
import unbbayes.io.DneIO;
import unbbayes.io.NetIO;
import unbbayes.io.XMLBIFIO;
import unbbayes.prs.Node;
import unbbayes.prs.bn.JunctionTreeAlgorithm;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.TreeVariable;
import unbbayes.prs.id.DecisionNode;
import unbbayes.prs.id.UtilityNode;

/**
 * "Same numbers as the desktop" as a test (#1018). Each example network is opened through the
 * MCP tools (open_network, set_evidence, query, expected_utilities) and, separately, loaded
 * and propagated the way the desktop does it: the file reader, a {@link JunctionTreeAlgorithm},
 * {@link TreeVariable#addFinding(int)} and {@code propagate()}. Every chance node's belief and
 * every decision's expected utilities must match, to float precision, for the same evidence.
 */
public class BeliefParityTest {

	/** Relative tolerance: floats summed in another order differ by a few ulps (1e-7 relative). */
	private static final double RELATIVE = 1e-6;

	private final McpTools tools = Fixtures.tools(ServerConfig.of(Fixtures.root()));

	@Test
	public void testAsia() throws Exception {
		compare("asia.net", evidence(), evidence("A", "yes", "X", "yes"), evidence("S", "no"));
	}

	@Test
	public void testAlarmXmlbif() throws Exception {
		compare("alarm.xml", evidence(), evidence("HRBP", "Low"));
	}

	@Test
	public void testThreatAssessmentDne() throws Exception {
		compare("Threat_Assessment.dne", evidence(), evidence("Speed", "High", "IFF", "Mode4"));
	}

	/** Influence diagram: beliefs and expected utilities, with and without a decision fixed. */
	@Test
	public void testCarBuyer() throws Exception {
		compare("car_buyer.net", evidence(), evidence("C7", "peach"), evidence("D1", "steering"),
				evidence("D1", "steering", "C5", "one defect"));
	}

	/** Influence diagram in Netica's format. */
	@Test
	public void testOilWildcatter() throws Exception {
		compare("oil-wildcatter.dne", evidence(), evidence("Seismic", "open"), evidence("Test", "yes"));
	}

	/**
	 * A node without children is removed after a query, with its own evidence entered before: the next answers are those of
	 * the whole network without evidence on that node (#4464).
	 */
	@Test
	public void testAfterRemovingANode() throws Exception {
		JSONObject question = new JSONObject().put("targets", new JSONArray().put("L")).put("evidence", new JSONObject().put("D", "yes"));
		tools.call("open_network", new JSONObject().put("path", Fixtures.path("asia.net")));
		double expected = probability(tools.call("query", question));
		tools.call("set_evidence", new JSONObject().put("evidence", new JSONObject().put("X", "yes")));
		assertTrue("X counts while it is there", Math.abs(probability(tools.call("query", question)) - expected) > 0.1);
		JSONObject removed = tools.call("remove_node", new JSONObject().put("name", "X"));
		assertTrue(removed.toString(), removed.getBoolean("ok"));
		assertEquals(expected, probability(tools.call("query", question)), 1e-6);
	}

	/** The first probability of a query's only target. */
	private static double probability(JSONObject answer) {
		assertTrue(answer.toString(), answer.getBoolean("ok"));
		return answer.getJSONObject("data").getJSONArray("posteriors").getJSONObject(0).getJSONArray("probabilities").getDouble(0);
	}

	private static Map<String, String> evidence(String... pairs) {
		Map<String, String> ret = new LinkedHashMap<String, String>();
		for (int i = 0; i < pairs.length; i += 2) {
			ret.put(pairs[i], pairs[i + 1]);
		}
		return ret;
	}

	/** One MCP session against one desktop-style propagation per evidence case. */
	@SuppressWarnings("unchecked")
	private void compare(String network, Map<String, String>... cases) throws Exception {
		JSONObject opened = tools.call("open_network", new JSONObject().put("path", Fixtures.path(network)));
		assertTrue(opened.toString(), opened.getBoolean("ok"));
		for (Map<String, String> findings : cases) {
			String label = network + " " + findings;
			// the desktop side: a fresh network and tree each time, so nothing is shared
			ProbabilisticNetwork net = load(new File(Fixtures.path(network)));
			JunctionTreeAlgorithm algorithm = new JunctionTreeAlgorithm(net);
			algorithm.run();
			for (Map.Entry<String, String> finding : findings.entrySet()) {
				Node node = net.getNode(finding.getKey());
				assertNotNull(label + ": no node " + finding.getKey(), node);
				int state = -1;
				for (int i = 0; i < node.getStatesSize(); i++) {
					if (node.getStateAt(i).equals(finding.getValue())) {
						state = i;
					}
				}
				assertTrue(label + ": no state " + finding.getValue(), state >= 0);
				((TreeVariable) node).addFinding(state);
			}
			algorithm.propagate();

			// the MCP side: the same findings, as a fresh session's evidence
			JSONObject cleared = tools.call("clear_evidence", new JSONObject());
			assertTrue(cleared.toString(), cleared.getBoolean("ok"));
			if (!findings.isEmpty()) {
				JSONObject set = tools.call("set_evidence", new JSONObject().put("evidence", new JSONObject(findings)));
				assertTrue(set.toString(), set.getBoolean("ok"));
			}
			JSONObject query = tools.call("query", new JSONObject());
			assertTrue(query.toString(), query.getBoolean("ok"));
			JSONArray posteriors = query.getJSONObject("data").getJSONArray("posteriors");
			int chance = 0;
			for (Node node : net.getNodes()) {
				if (!(node instanceof DecisionNode) && !(node instanceof UtilityNode)) {
					chance++;
				}
			}
			assertEquals(label + ": one posterior per chance node", chance, posteriors.length());
			for (int p = 0; p < posteriors.length(); p++) {
				JSONObject posterior = posteriors.getJSONObject(p);
				TreeVariable node = (TreeVariable) net.getNode(posterior.getString("node"));
				JSONArray values = posterior.getJSONArray("probabilities");
				assertEquals(label, node.getStatesSize(), values.length());
				for (int i = 0; i < values.length(); i++) {
					assertEquals(label + " " + node.getName() + " state " + i,
							Double.parseDouble(Float.toString(node.getMarginalAt(i))), values.getDouble(i), tolerance(node.getMarginalAt(i)));
				}
			}

			// expected utilities of each decision (influence diagrams only)
			boolean diagram = false;
			for (Node node : net.getNodes()) {
				diagram |= node instanceof DecisionNode;
			}
			if (diagram) {
				JSONObject eu = tools.call("expected_utilities", new JSONObject());
				assertTrue(eu.toString(), eu.getBoolean("ok"));
				JSONArray decisions = eu.getJSONObject("data").getJSONArray("decisions");
				assertTrue(label, decisions.length() > 0);
				for (int d = 0; d < decisions.length(); d++) {
					JSONObject decision = decisions.getJSONObject(d);
					TreeVariable node = (TreeVariable) net.getNode(decision.getString("node"));
					JSONArray values = decision.getJSONArray("expectedUtilities");
					assertEquals(label, node.getStatesSize(), values.length());
					for (int i = 0; i < values.length(); i++) {
						assertEquals(label + " EU of " + node.getName() + " option " + i,
								Double.parseDouble(Float.toString(node.getMarginalAt(i))), values.getDouble(i), tolerance(node.getMarginalAt(i)));
					}
				}
			}
		}
	}

	/** The allowed difference for a value: {@link #RELATIVE} of it, at least of 1. */
	private static double tolerance(double value) {
		return RELATIVE * Math.max(1.0, Math.abs(value));
	}

	/** The file reader the desktop picks by extension. */
	private static ProbabilisticNetwork load(File file) throws Exception {
		String name = file.getName().toLowerCase();
		BaseIO io = name.endsWith(".net") ? new NetIO() : name.endsWith(".dne") ? new DneIO() : new XMLBIFIO();
		return (ProbabilisticNetwork) io.load(file);
	}
}
