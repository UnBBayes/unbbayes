package unbbayes.mcp;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.File;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;

import unbbayes.io.CountCompatibleNetIO;
import unbbayes.io.DneIO;
import unbbayes.io.FileExtensionIODelegator;
import unbbayes.io.XMLBIFIO;
import unbbayes.mcp.NetworkFacade.CptInfo;
import unbbayes.mcp.NetworkFacade.CptRow;
import unbbayes.mcp.NetworkFacade.ExpectedUtilityResult;
import unbbayes.mcp.NetworkFacade.Finding;
import unbbayes.mcp.NetworkFacade.QueryResult;
import unbbayes.prs.Edge;
import unbbayes.prs.Node;
import unbbayes.prs.bn.JunctionTreeAlgorithm;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.bn.TreeVariable;
import unbbayes.prs.id.DecisionNode;
import unbbayes.prs.id.UtilityNode;

/** get_cpt (#186, step 2.3 of #138): the tables as loaded, checked by a round trip. */
public class CptTest {

	private static final String[] FIXTURES = {"asia.net", "alarm.xml", "Threat_Assessment.dne", "car_buyer.net",
			"oil-wildcatter.dne"};

	private final NetworkFacade facade = new NetworkFacade(ServerConfig.of(Fixtures.root()));
	private final McpTools tools = new McpTools(facade);

	/** The table of D | B E as written in asia.net (Hugin: first parent slowest, the node's states last). */
	@Test
	public void testAsiaTableAsInFile() throws Exception {
		String id = facade.open(Fixtures.path("asia.net")).id();
		CptInfo d = facade.getCpt(id, "D");
		assertEquals("chance", d.type());
		assertEquals(List.of("yes", "no"), d.states());
		assertEquals(List.of("B", "E"), d.parents());
		assertEquals(List.of("yes", "no"), d.parentStates().get("B"));
		assertEquals(4, d.rows().size());
		double[][] file = {{0.9, 0.1}, {0.8, 0.2}, {0.7, 0.3}, {0.1, 0.9}};
		String[][] parents = {{"yes", "yes"}, {"yes", "no"}, {"no", "yes"}, {"no", "no"}};
		for (int r = 0; r < 4; r++) {
			CptRow row = d.rows().get(r);
			assertEquals(Map.of("B", parents[r][0], "E", parents[r][1]), row.parents());
			assertEquals(file[r][0], row.values().get(0), 0);
			assertEquals(file[r][1], row.values().get(1), 0);
		}
		CptInfo a = facade.getCpt(id, "A");
		assertEquals(List.of(), a.parents());
		assertEquals(1, a.rows().size());
		assertEquals(List.of(0.01, 0.99), a.rows().get(0).values());
		assertEquals(Map.of(), a.rows().get(0).parents());
	}

	/** Utility tables: one value per configuration of the parents. */
	@Test
	public void testUtilityTable() throws Exception {
		String id = facade.open(Fixtures.path("oil-wildcatter.dne")).id();
		CptInfo payoff = facade.getCpt(id, "Payoff");
		assertEquals("utility", payoff.type());
		assertEquals(List.of(), payoff.states());
		assertEquals(List.of("Drill", "Oil"), payoff.parents());
		assertEquals(6, payoff.rows().size());
		double[] file = {-70, 50, 200, 0, 0, 0};
		for (int r = 0; r < 6; r++) {
			assertEquals(List.of(file[r]), payoff.rows().get(r).values());
		}
		assertEquals(Map.of("Drill", "yes", "Oil", "soaking"), payoff.rows().get(2).parents());
	}

	@Test
	public void testErrors() throws Exception {
		String id = facade.open(Fixtures.path("car_buyer.net")).id();
		assertFails(ToolException.UNSUPPORTED_NODE, () -> facade.getCpt(id, "D1"));
		assertFails(ToolException.UNKNOWN_NODE, () -> facade.getCpt(id, "Nope"));
		assertFails(ToolException.UNKNOWN_NETWORK, () -> facade.getCpt("net-999", "C7"));
		assertFails(ToolException.INVALID_ARGUMENTS, () -> tools.call(McpTools.GET_CPT, new JSONObject().put("id", id)));
	}

	/**
	 * Round trip 1: every entry of every table, loaded again from the file with the same readers and
	 * compiled, is found in the get_cpt JSON (through the tool layer) at its parent configuration and
	 * state, as the same float. Without compiling, the values agree within 1e-6: compiling renormalises
	 * rows whose float sum is not exactly 1 (16 of the 752 entries of alarm.xml change in the last digit).
	 */
	@Test
	public void testRoundTripAgainstLoadedTables() throws Exception {
		for (String fixture : FIXTURES) {
			roundTrip(fixture, true);
			roundTrip(fixture, false);
		}
	}

	private void roundTrip(String fixture, boolean compile) throws Exception {
		String id = facade.open(Fixtures.path(fixture)).id();
		ProbabilisticNetwork loaded = load(fixture);
		if (compile) {
			new JunctionTreeAlgorithm(loaded).run();
		}
		int entries = 0;
		for (Node node : loaded.getNodes()) {
			PotentialTable table = node instanceof ProbabilisticNode ? ((ProbabilisticNode) node).getProbabilityFunction()
					: node instanceof UtilityNode ? ((UtilityNode) node).getProbabilityFunction() : null;
			if (table == null) {
				continue;
			}
			JSONObject cpt = tools.call(McpTools.GET_CPT, new JSONObject().put("id", id).put("node", node.getName()));
			JSONArray rows = cpt.getJSONArray("rows");
			int ownStates = table.getVariableAt(0).getStatesSize();
			assertEquals(fixture + " " + node.getName(), table.tableSize(), rows.length() * ownStates);
			for (int i = 0; i < table.tableSize(); i++) {
				int[] coord = table.getMultidimensionalCoord(i);
				JSONObject row = null;
				for (int r = 0; r < rows.length() && row == null; r++) {
					JSONObject parents = rows.getJSONObject(r).getJSONObject("parents");
					boolean match = true;
					for (int v = 1; v < table.getVariablesSize(); v++) {
						match &= table.getVariableAt(v).getStateAt(coord[v])
								.equals(parents.getString(table.getVariableAt(v).getName()));
					}
					if (match) {
						row = rows.getJSONObject(r);
					}
				}
				assertTrue(fixture + " " + node.getName() + " entry " + i, row != null);
				assertEquals(fixture + " " + node.getName() + " entry " + i, table.getValue(i),
						(float) row.getJSONArray("values").getDouble(coord[0]), compile ? 0f : 1e-6f);
				entries++;
			}
		}
		assertTrue(fixture, entries > 0);
	}

	/**
	 * Round trip 2: a network rebuilt only from list_nodes and get_cpt gives the same posteriors
	 * (and, for the influence diagram, the same expected utilities) as the network that was loaded.
	 */
	@Test
	public void testRebuiltNetworkGivesSameResults() throws Exception {
		compareRebuilt("asia.net", "X", "yes", "S", "no");
		compareRebuilt("alarm.xml", "HRBP", "High", "BP", "Low");
		compareRebuilt("Threat_Assessment.dne", "Speed", "High", "IFF", "Mode4");
		compareRebuilt("oil-wildcatter.dne", "Seismic", "closed");
	}

	private void compareRebuilt(String fixture, String... findings) throws Exception {
		String id = facade.open(Fixtures.path(fixture)).id();
		ProbabilisticNetwork rebuilt = rebuild(id);
		JunctionTreeAlgorithm algorithm = new JunctionTreeAlgorithm(rebuilt);
		algorithm.run();
		Map<String, Finding> evidence = new LinkedHashMap<String, Finding>();
		for (int i = 0; i < findings.length; i += 2) {
			evidence.put(findings[i], Finding.state(findings[i + 1]));
			TreeVariable node = (TreeVariable) rebuilt.getNode(findings[i]);
			for (int s = 0; s < node.getStatesSize(); s++) {
				if (node.getStateAt(s).equals(findings[i + 1])) {
					node.addFinding(s);
				}
			}
		}
		algorithm.propagate();
		boolean influenceDiagram = rebuilt.getNodes().stream().anyMatch(n -> n instanceof DecisionNode);
		if (influenceDiagram) {
			ExpectedUtilityResult expected = facade.expectedUtilities(id, evidence);
			expected.decisions().forEach(decision -> {
				DecisionNode node = (DecisionNode) rebuilt.getNode(decision.name());
				int s = 0;
				for (double value : decision.expectedUtilities().values()) {
					assertEquals(fixture + " " + decision.name(), (float) value, node.getMarginalAt(s++), 1e-4f);
				}
			});
			return;
		}
		QueryResult expected = facade.query(id, evidence, null);
		for (Map.Entry<String, Map<String, Double>> entry : expected.posteriors().entrySet()) {
			TreeVariable node = (TreeVariable) rebuilt.getNode(entry.getKey());
			int s = 0;
			for (double value : entry.getValue().values()) {
				assertEquals(fixture + " " + entry.getKey(), (float) value, node.getMarginalAt(s++), 1e-6f);
			}
		}
	}

	/** A network built from the JSON of list_nodes and get_cpt only. */
	private ProbabilisticNetwork rebuild(String id) throws Exception {
		ProbabilisticNetwork net = new ProbabilisticNetwork("rebuilt");
		JSONArray nodes = tools.call(McpTools.LIST_NODES, new JSONObject().put("id", id)).getJSONArray("nodes");
		Map<String, JSONObject> tables = new HashMap<String, JSONObject>();
		for (int i = 0; i < nodes.length(); i++) {
			JSONObject info = nodes.getJSONObject(i);
			String name = info.getString("name");
			String type = info.getString("type");
			Node node;
			if (type.equals("decision")) {
				node = new DecisionNode();
			} else if (type.equals("utility")) {
				node = new UtilityNode();
			} else {
				node = new ProbabilisticNode();
			}
			node.setName(name);
			JSONArray states = info.getJSONArray("states");
			for (int s = 0; s < states.length(); s++) {
				node.appendState(states.getString(s));
			}
			if (node instanceof ProbabilisticNode) {
				((ProbabilisticNode) node).getProbabilityFunction().addVariable(node);
			} else if (node instanceof UtilityNode) {
				((UtilityNode) node).getProbabilityFunction().addVariable(node);
			}
			net.addNode(node);
			if (!type.equals("decision")) {
				tables.put(name, tools.call(McpTools.GET_CPT, new JSONObject().put("id", id).put("node", name)));
			}
		}
		for (int i = 0; i < nodes.length(); i++) {
			JSONObject info = nodes.getJSONObject(i);
			Node node = net.getNode(info.getString("name"));
			// the table's parent order for tabled nodes, the listed order for decisions
			JSONArray parents = tables.containsKey(node.getName()) ? tables.get(node.getName()).getJSONArray("parents")
					: info.getJSONArray("parents");
			for (int p = 0; p < parents.length(); p++) {
				net.addEdge(new Edge(net.getNode(parents.getString(p)), node));
			}
		}
		for (Map.Entry<String, JSONObject> entry : tables.entrySet()) {
			Node node = net.getNode(entry.getKey());
			PotentialTable table = node instanceof UtilityNode ? ((UtilityNode) node).getProbabilityFunction()
					: ((ProbabilisticNode) node).getProbabilityFunction();
			JSONArray rows = entry.getValue().getJSONArray("rows");
			for (int r = 0; r < rows.length(); r++) {
				JSONObject row = rows.getJSONObject(r);
				int[] coord = new int[table.getVariablesSize()];
				for (int v = 1; v < coord.length; v++) {
					Node parent = (Node) table.getVariableAt(v);
					coord[v] = indexOf(parent, row.getJSONObject("parents").getString(parent.getName()));
				}
				JSONArray values = row.getJSONArray("values");
				for (int s = 0; s < values.length(); s++) {
					coord[0] = s;
					table.setValue(coord, (float) values.getDouble(s));
				}
			}
		}
		return net;
	}

	private static int indexOf(Node node, String state) {
		for (int i = 0; i < node.getStatesSize(); i++) {
			if (node.getStateAt(i).equals(state)) {
				return i;
			}
		}
		throw new IllegalArgumentException(node.getName() + " has no state " + state);
	}

	/** The fixture, loaded with the readers of {@link NetworkFacade}. */
	private static ProbabilisticNetwork load(String fixture) throws Exception {
		FileExtensionIODelegator io = FileExtensionIODelegator.newInstance();
		io.getDelegators().add(new CountCompatibleNetIO());
		io.getDelegators().add(new DneIO());
		io.getDelegators().add(new XMLBIFIO());
		return (ProbabilisticNetwork) io.load(new File(Fixtures.path(fixture)));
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
