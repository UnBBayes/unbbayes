package unbbayes.actions;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.apache.commons.math3.distribution.NormalDistribution;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;

import unbbayes.prs.Node;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.bn.numeric.NumericParser;
import unbbayes.prs.bn.numeric.NumericPart;
import unbbayes.prs.bn.numeric.NumericTables;
import unbbayes.prs.bn.numeric.NumericType;
import unbbayes.prs.bn.numeric.ParentTypes;

/**
 * The actions with the value or a range of a number as evidence, and their labels <i>exact</i> and <i>approximate</i> (#2803, part
 * 4). No action makes a number yet, so the tests set the distributions themselves.
 */
public class NumericEvidenceActionsTest extends ActionTestSupport {

	private static final List<String> YES_NO = Arrays.asList("yes", "no");

	private ProbabilisticNode node(String name) {
		return (ProbabilisticNode) session.getNetwork().getNode(name);
	}

	/** Makes a node with a distribution; the parents are nodes already. */
	private void number(String name, NumericType type, String text, int bins, String... parents) {
		add(name, parents);
		node(name).setNumericPart(NumericPart.numeric(type, NumericParser.numeric(text, type, types(parents)), Collections.<Double>emptyList(), bins));
		NumericTables.compute(session.getNetwork());
	}

	private void discrete(String name, String text, String... parents) {
		add(name, parents);
		node(name).setNumericPart(NumericPart.discrete(NumericParser.discrete(text, YES_NO, types(parents))));
		NumericTables.compute(session.getNetwork());
	}

	private void add(String name, String... parents) {
		ok("add_node", "{'name': '" + name + "', 'states': ['yes', 'no']}");
		for (String parent : parents) {
			ok("add_edge", "{'from': '" + parent + "', 'to': '" + name + "'}");
		}
	}

	private ParentTypes types(String... parents) {
		Map<String, NumericType> numbers = new LinkedHashMap<String, NumericType>();
		Map<String, List<String>> states = new LinkedHashMap<String, List<String>>();
		for (String parent : parents) {
			Node node = session.getNetwork().getNode(parent);
			if (NumericNodes.isNumber(node)) {
				numbers.put(parent, NumericNodes.part(node).getType());
			} else {
				states.put(parent, NetworkSession.states(node));
			}
		}
		return ParentTypes.of(numbers, states);
	}

	/** Hot (0.3) is above Temp, normal(70, 10) or normal(50, 10); Alarm says whether Temp is above 65. */
	private void alarm() {
		ok("new_network", "{'name': 'Numbers'}");
		add("Hot");
		ok("set_cpt", "{'node': 'Hot', 'probabilities': [0.3, 0.7]}");
		number("Temp", NumericType.REAL, "case { Hot = yes -> normal(70, 10); else -> normal(50, 10) }", 6, "Hot");
		discrete("Alarm", "case { Temp > 65 -> yes; else -> no }", "Temp");
	}

	private static double density(double x, double mean) {
		return new NormalDistribution(mean, 10).density(x);
	}

	/** the probability of low to high under normal(mean, 10) */
	private static double between(double low, double high, double mean) {
		NormalDistribution normal = new NormalDistribution(mean, 10);
		return normal.cumulativeProbability(high) - normal.cumulativeProbability(low);
	}

	private static double share(double a, double b) {
		return a / (a + b);
	}

	private static JSONObject entry(JSONObject query, String node) {
		for (Object each : query.getJSONArray("posteriors")) {
			if (((JSONObject) each).getString("node").equals(node)) {
				return (JSONObject) each;
			}
		}
		throw new AssertionError("no " + node + " in " + query);
	}

	private String tables() {
		StringBuilder all = new StringBuilder();
		for (Node node : session.getNetwork().getNodes()) {
			all.append(node.getName()).append(NetworkSession.states(node));
			PotentialTable table = node instanceof ProbabilisticNode ? node(node.getName()).getProbabilityFunction() : null;
			for (int i = 0; table != null && i < table.tableSize(); i++) {
				all.append(' ').append(table.getValue(i));
			}
		}
		return all.toString();
	}

	/** A value is not its bin: it weighs Hot by the density there, whatever the bins are, and the network doesn't change. */
	@Test
	public void aValue() {
		alarm();
		ok("compile", null);
		String before = ok("query", null).toString();
		String tables = tables();
		JSONObject set = ok("set_evidence", "{'evidence': {'Temp': {'value': 64}}}");
		assertEquals("{\"Temp\":{\"value\":64}}", set.getJSONObject("evidence").toString());
		assertTrue(set.isNull("probabilityOfEvidence"));
		assertTrue(set.toString(), set.getJSONArray("notes").getString(0).contains("a value of Temp"));

		JSONObject query = ok("query", null);
		assertEquals(share(0.3 * density(64, 70), 0.7 * density(64, 50)), posterior(query, "Hot")[0], 1e-6);
		assertArrayEquals(new double[] { 0, 1 }, posterior(query, "Alarm"), 0);
		assertEquals(node("Temp").getStatesSize(), posterior(query, "Temp").length);
		assertEquals(64, entry(query, "Temp").getDouble("average"), 0);
		assertTrue(query.isNull("probabilityOfEvidence"));
		for (Object each : query.getJSONArray("posteriors")) {
			assertEquals("exact", ((JSONObject) each).getString("precision"));
		}
		assertEquals(tables, tables());
		ok("clear_evidence", null);
		assertEquals(before, ok("query", null).toString());
	}

	/** Both ends lie inside a bin. The answer adds the parts up again, so it has the node's own bins. */
	@Test
	public void aRange() {
		alarm();
		String tables = tables();
		double hot = 0.3 * between(61, 72.5, 70);
		double cold = 0.7 * between(61, 72.5, 50);
		JSONObject set = ok("set_evidence", "{'evidence': {'Temp': {'range': [61, 72.5]}}}");
		assertEquals(hot + cold, set.getDouble("probabilityOfEvidence"), 1e-6);
		assertEquals("{\"Temp\":{\"range\":[61,72.5]}}", set.getJSONObject("evidence").toString());
		JSONObject query = ok("query", null);
		assertEquals(share(hot, cold), posterior(query, "Hot")[0], 1e-6);
		assertEquals((0.3 * between(65, 72.5, 70) + 0.7 * between(65, 72.5, 50)) / (hot + cold), posterior(query, "Alarm")[0], 1e-6);
		assertEquals(1, Arrays.stream(posterior(query, "Temp")).sum(), 1e-6);
		assertEquals(node("Temp").getStatesSize(), posterior(query, "Temp").length);
		assertEquals(tables, tables());

		// an end can be open, and evidence for one query replaces the session's
		query = ok("query", "{'evidence': {'Temp': {'range': [null, 61]}}}");
		hot = 0.3 * between(-1000, 61, 70);
		cold = 0.7 * between(-1000, 61, 50);
		assertEquals(share(hot, cold), posterior(query, "Hot")[0], 1e-6);
		assertEquals("{\"Temp\":{\"range\":[null,61]}}", query.getJSONObject("evidence").toString());
		assertEquals("{\"Temp\":{\"range\":[61,72.5]}}", InferenceActions.evidenceJSON(session).toString());
	}

	/** Only a child that uses the value of a number makes an answer approximate, and only if it says something about the target. */
	@Test
	public void labels() {
		alarm();
		number("Reading", NumericType.REAL, "normal(Temp, 2)", 6, "Temp");
		JSONObject query = ok("query", null);
		assertEquals("exact", entry(query, "Hot").getString("precision"));
		assertFalse(entry(query, "Hot").has("approximateBecause"));
		assertEquals("exact", entry(query, "Temp").getString("precision"));
		assertEquals(0.3 * 70 + 0.7 * 50, entry(query, "Temp").getDouble("average"), 1e-4);
		assertEquals("approximate", entry(query, "Reading").getString("precision"));

		ActionResult result = actions.run(session, "query", json("{'targets': ['Hot'], 'evidence': {'Reading': {'value': 64}}}"));
		JSONObject hot = entry(result.getData(), "Hot");
		assertEquals("approximate", hot.getString("precision"));
		assertEquals("Reading uses the value of Temp", hot.getString("approximateBecause"));
		assertTrue(result.getSummary(), result.getSummary().contains("(approximate)"));
		query = ok("query", "{'targets': ['Hot'], 'evidence': {'Reading': {'value': 64}, 'Temp': {'value': 60}}}");
		assertEquals("exact", entry(query, "Hot").getString("precision"));

		// uncertain evidence leaves the node when it is propagated, and still counts
		for (String soft : new String[] { "likelihood", "soft" }) {
			double[] weights = new double[node("Reading").getStatesSize()];
			Arrays.setAll(weights, i -> i + 1);
			query = ok("query", "{'targets': ['Hot'], 'evidence': {'Reading': {'" + soft + "': " + Arrays.toString(weights) + "}}}");
			assertEquals(soft, "approximate", entry(query, "Hot").getString("precision"));
		}
	}

	/**
	 * @param yes the probability of each evidence together with Hot = yes, which is 0.3 in all
	 * @return the mean of the confusion matrix's diagonal: over all evidence, P(Hot | evidence) P(evidence | Hot)
	 */
	private static double pcc(double[] yes, double[] no) {
		double sum = 0;
		for (int i = 0; i < yes.length; i++) {
			sum += (yes[i] * yes[i] / 0.3 + no[i] * no[i] / 0.7) / (yes[i] + no[i]);
		}
		return sum / 2;
	}

	/** evaluate asks about the target and the evidence together, so one table that loses something is enough. */
	@Test
	public void evaluateWithTheExactMethod() {
		alarm();
		number("Reading", NumericType.REAL, "normal(Temp, 2)", 6, "Temp");
		String tables = tables();
		JSONObject data = ok("evaluate", "{'target': 'Hot', 'evidence': ['Alarm'], 'method': 'exact'}");
		assertEquals("exact", data.getString("precision"));
		assertFalse(data.has("approximateBecause"));
		assertEquals(pcc(new double[] { 0.3 * between(65, 1000, 70), 0.3 * between(-1000, 65, 70) },
				new double[] { 0.7 * between(65, 1000, 50), 0.7 * between(-1000, 65, 50) }), data.getDouble("pcc"), 1e-5);

		// as evidence, a number says in which bin it is
		int bins = node("Temp").getStatesSize();
		double[] hot = new double[bins];
		double[] cold = new double[bins];
		for (int i = 0; i < bins; i++) {
			double low = i == 0 ? -1000 : NumericNodes.part(node("Temp")).getEdges().getEdge(i);
			double high = i == bins - 1 ? 1000 : NumericNodes.part(node("Temp")).getEdges().getEdge(i + 1);
			hot[i] = 0.3 * between(low, high, 70);
			cold[i] = 0.7 * between(low, high, 50);
		}
		data = ok("evaluate", "{'target': 'Hot', 'evidence': ['Temp'], 'method': 'exact'}");
		assertEquals("exact", data.getString("precision"));
		assertEquals(pcc(hot, cold), data.getDouble("pcc"), 1e-5);

		// Hot alone is exact, and so is Alarm: only Reading isn't
		for (String asked : new String[] { "'target': 'Hot', 'evidence': ['Alarm', 'Reading']", "'target': 'Reading', 'evidence': ['Alarm']" }) {
			ActionResult result = actions.run(session, "evaluate", json("{" + asked + ", 'method': 'exact'}"));
			assertEquals(asked, "approximate", result.getData().getString("precision"));
			assertEquals("Reading uses the value of Temp", result.getData().getString("approximateBecause"));
			assertTrue(result.getSummary(), result.getSummary().contains("(approximate)"));
		}
		assertEquals(tables, tables());
	}

	/** A number with a gap, as the target (#3803): 1, 2, 5 and 6 come equally often, 3 and 4 never. */
	@Test
	public void evaluateBinsThatCannotHappen() {
		ok("new_network", "{'name': 'n'}");
		add("High");
		ok("set_cpt", "{'node': 'High', 'probabilities': [[0.5, 0.5]]}");
		number("Die", NumericType.parse("Int[1..6]"), "case { High = yes -> uniform(5, 6); else -> uniform(1, 2) }", 6, "High");
		// what a child compares with becomes an edge, so 3 and 4 get a bin of their own
		discrete("Middle", "case { Die >= 3 and Die < 5 -> yes; else -> no }", "Die");
		List<String> impossible = new ArrayList<String>();
		for (int i = 0; i < node("Die").getStatesSize(); i++) {
			if (node("Die").getProbabilityFunction().getValue(new int[] { i, 0 }) == 0
					&& node("Die").getProbabilityFunction().getValue(new int[] { i, 1 }) == 0) {
				impossible.add(node("Die").getStateAt(i));
			}
		}
		assertFalse(NetworkSession.states(node("Die")).toString(), impossible.isEmpty());
		for (String method : new String[] { "'method': 'exact'", "'sampleSize': 1000, 'seed': 1" }) {
			JSONObject data = ok("evaluate", "{'target': 'Die', 'evidence': ['High'], " + method + "}");
			assertEquals(method, impossible, data.getJSONArray("impossibleStates").toList());
			// without evidence, the posterior is the prior: the diagonal adds up to 1
			int possible = node("Die").getStatesSize() - impossible.size();
			assertEquals(method, 1.0 / possible, data.getJSONArray("evidence").getJSONObject(0).getDouble("marginalPcc"), 1e-6);
			// High says in which half the number is: one of the two diagonals that add up to 1
			assertEquals(method, 2.0 / possible, data.getDouble("pcc"), 1e-6);
		}
	}

	/** The sample has an error of its own: more trials make it smaller, and not the one from the bins. */
	@Test
	public void evaluateWithASample() {
		alarm();
		number("Reading", NumericType.REAL, "normal(Temp, 2)", 6, "Temp");
		discrete("High", "case { Reading > 60 -> yes; else -> no }", "Reading");
		for (String name : new String[] { "Bell", "Lamp" }) {
			add(name, "High");
			ok("set_cpt", "{'node': '" + name + "', 'rows': [{'given': {'High': 'yes'}, 'probabilities': [0.9, 0.1]}, "
					+ "{'given': {'High': 'no'}, 'probabilities': [0.2, 0.8]}]}");
		}
		String sample = ", 'sampleSize': 500, 'seed': 1}";
		JSONObject data = ok("evaluate", "{'target': 'Hot', 'evidence': ['Alarm']" + sample);
		assertEquals("approximate", data.getString("precision"));
		assertEquals("the numbers come from a sample; standardError is its error", data.getString("approximateBecause"));
		data = ok("evaluate", "{'target': 'Bell', 'evidence': ['Lamp']" + sample);
		assertTrue(data.toString(), data.getString("approximateBecause").startsWith("Reading uses the value of Temp, and the numbers come from a sample"));
		// once High is known, how it came about says nothing about the two below it
		data = ok("evaluate", "{'target': 'Bell', 'evidence': ['Lamp'], 'conditions': {'High': 'yes'}" + sample);
		assertEquals("the numbers come from a sample; standardError is its error", data.getString("approximateBecause"));
	}

	/** Without a number, evaluate and bounds answer as before. With one, bounds refuses, whatever is asked. */
	@Test
	public void boundsRefuseANumber() {
		ok("new_network", "{'name': 'States'}");
		add("Hot");
		ok("set_cpt", "{'node': 'Hot', 'probabilities': [0.3, 0.7]}");
		discrete("Alarm", "case { Hot = yes -> categorical([0.9, 0.1]); else -> categorical([0.2, 0.8]) }", "Hot");
		assertEquals(0.41, ok("bounds", "{'node': 'Alarm'}").getJSONArray("lower").getDouble(0), 1e-6);
		assertFalse(ok("evaluate", "{'target': 'Hot', 'evidence': ['Alarm'], 'method': 'exact'}").has("precision"));

		number("Temp", NumericType.REAL, "normal(50, 10)", 6);
		for (String asked : new String[] { "Alarm", "Temp" }) {
			ActionException refused = fails(ActionException.UNSUPPORTED_NODE, "bounds", "{'node': '" + asked + "'}");
			assertTrue(refused.getMessage(), refused.getMessage().contains("Temp is one"));
		}
	}

	/** The ends of 9 of 10 have a label each. */
	@Test
	public void nineOfTen() {
		ok("new_network", "{'name': 'One'}");
		number("Temp", NumericType.REAL, "normal(50, 10)", 6);
		add("Other", "Temp");
		JSONArray ends = entry(ok("query", null), "Temp").getJSONArray("nineOfTen");
		NormalDistribution normal = new NormalDistribution(50, 10);
		for (int i = 0; i < 2; i++) {
			assertEquals(normal.inverseCumulativeProbability(i == 0 ? 0.05 : 0.95), ends.getJSONObject(i).getDouble("value"), 1e-4);
			assertEquals("exact", ends.getJSONObject(i).getString("precision"));
		}
	}

	/** Uncertain evidence on other nodes, with a value or a range of a number. */
	@Test
	public void withUncertainEvidence() {
		alarm();
		JSONObject query = ok("query", "{'evidence': {'Temp': {'value': 64}, 'Hot': {'likelihood': [0.2, 0.8]}}}");
		assertEquals(share(0.3 * 0.2 * density(64, 70), 0.7 * 0.8 * density(64, 50)), posterior(query, "Hot")[0], 1e-6);
		// Jeffrey's rule: Hot ends at its target, given the other finding
		for (String temp : new String[] { "{'value': 64}", "{'range': [61, 72.5]}" }) {
			query = ok("query", "{'evidence': {'Hot': {'soft': [0.6, 0.4]}, 'Temp': " + temp + "}}");
			assertArrayEquals(temp, new double[] { 0.6, 0.4 }, posterior(query, "Hot"), 1e-6);
		}
		// two nodes with targets, and a number: both end there (#3494)
		query = ok("query", "{'evidence': {'Hot': {'soft': [0.6, 0.4]}, 'Alarm': {'soft': [0.5, 0.5]}, 'Temp': {'range': [61, 72.5]}}}");
		assertArrayEquals(new double[] { 0.6, 0.4 }, posterior(query, "Hot"), 1e-5);
		assertArrayEquals(new double[] { 0.5, 0.5 }, posterior(query, "Alarm"), 1e-5);
		// Alarm depends on Temp, which has a range: its share is taken after the range
		query = ok("query", "{'evidence': {'Alarm': {'soft': [0.5, 0.5]}, 'Temp': {'range': [61, 72.5]}}}");
		double above = share(0.3 * between(65, 72.5, 70), 0.7 * between(65, 72.5, 50));
		double below = share(0.3 * between(61, 65, 70), 0.7 * between(61, 65, 50));
		assertEquals((above + below) / 2, posterior(query, "Hot")[0], 1e-6);
	}

	/** Weights for each bin of a number: the parts of a split bin, and a value in it, have the weights of the bin. */
	@Test
	public void conditionalOnANumber() {
		alarm();
		List<String> bins = NetworkSession.states(node("Temp"));
		List<Double> edges = new ArrayList<Double>();
		for (int i = 1; i < bins.size(); i++) {
			edges.add(NumericNodes.part(node("Temp")).getEdges().getEdge(i));
		}
		StringBuilder rows = new StringBuilder();
		double hot = 0;
		double cold = 0;
		double hotAt64 = 0;
		for (int i = 0; i < bins.size(); i++) {
			double weight = (i + 1.0) / 10;
			rows.append(i == 0 ? "" : ", ").append("{'given': {'Temp': '").append(bins.get(i)).append("'}, 'weights': [").append(weight)
					.append(", ").append(1 - weight).append("]}");
			double from = Math.max(61, i == 0 ? -1000 : edges.get(i - 1));
			double to = Math.min(72.5, i == bins.size() - 1 ? 1000 : edges.get(i));
			if (from < to) {
				hot += 0.3 * weight * between(from, to, 70);
				cold += 0.7 * (1 - weight) * between(from, to, 50);
			}
			if (from <= 64 && 64 < to) {
				hotAt64 = share(0.3 * weight * density(64, 70), 0.7 * (1 - weight) * density(64, 50));
			}
		}
		String evidence = "'Hot': {'conditional': [" + rows + "]}";
		JSONObject query = ok("query", "{'evidence': {" + evidence + ", 'Temp': {'range': [61, 72.5]}}}");
		assertEquals(share(hot, cold), posterior(query, "Hot")[0], 1e-6);
		query = ok("query", "{'evidence': {" + evidence + ", 'Temp': {'value': 64}}}");
		assertEquals(hotAt64, posterior(query, "Hot")[0], 1e-6);
	}

	/** A value of a whole number has a probability. */
	@Test
	public void aWholeNumber() {
		ok("new_network", "{'name': 'Whole'}");
		add("Loaded");
		ok("set_cpt", "{'node': 'Loaded', 'probabilities': [0.25, 0.75]}");
		number("Die", NumericType.parse("Int[1..6]"), "case { Loaded = yes -> uniform(4, 6); else -> uniform(1, 6) }", 3, "Loaded");
		double loaded = 0.25 / 3;
		double fair = 0.75 / 6;
		JSONObject data = ok("query_scenarios", "{'targets': ['Loaded'], 'scenarios': [{'Die': {'value': 5}}, {'Die': {'range': [5, 5]}}, {}]}");
		for (int i = 0; i < 2; i++) {
			JSONObject row = data.getJSONArray("scenarios").getJSONObject(i);
			assertEquals(loaded + fair, row.getDouble("probabilityOfEvidence"), 1e-7);
			assertEquals(share(loaded, fair), row.getJSONArray("posteriors").getJSONObject(0).getJSONArray("probabilities").getDouble(0), 1e-6);
		}
		assertEquals("exact", data.getJSONArray("scenarios").getJSONObject(2).getJSONArray("posteriors").getJSONObject(0).getString("precision"));
		assertEquals(0, data.getJSONArray("notes").length());
	}

	/** Why a probability changed, also with a value. A value blocks what is behind it; a bin or a range doesn't. */
	@Test
	public void impact() {
		alarm();
		JSONObject data = ok("evidence_impact", "{'target': 'Hot', 'evidence': {'Temp': {'value': 64}, 'Alarm': 'no'}}");
		double with = share(0.3 * density(64, 70), 0.7 * density(64, 50));
		assertEquals(with, data.getDouble("with"), 1e-6);
		assertEquals(0.3, data.getDouble("prior"), 1e-6);
		assertEquals("exact", data.getString("precision"));
		for (Object each : data.getJSONArray("impacts")) {
			JSONObject impact = (JSONObject) each;
			boolean isAlarm = impact.getString("node").equals("Alarm");
			assertEquals(isAlarm, impact.getBoolean("dSeparated"));
			assertEquals(isAlarm ? with : share(0.3 * between(-1000, 65, 70), 0.7 * between(-1000, 65, 50)), impact.getDouble("without"), 1e-6);
		}
		for (String temp : new String[] { "{'range': [61, 64]}", "'" + node("Temp").getStateAt(2) + "'" }) {
			data = ok("evidence_impact", "{'target': 'Hot', 'evidence': {'Temp': " + temp + ", 'Alarm': {'likelihood': [0.4, 0.6]}}}");
			for (Object each : data.getJSONArray("impacts")) {
				assertFalse(temp, ((JSONObject) each).getBoolean("dSeparated"));
			}
		}
		number("Reading", NumericType.REAL, "normal(Temp, 2)", 6, "Temp");
		data = ok("evidence_impact", "{'target': 'Hot', 'evidence': {'Reading': {'value': 64}, 'Alarm': 'no'}}");
		assertEquals("Reading uses the value of Temp", data.getString("approximateBecause"));
		for (Object each : data.getJSONArray("impacts")) {
			assertEquals("approximate", ((JSONObject) each).getString("precision")); // the number with all evidence is
		}
	}

	/**
	 * "Not" one of two bins is the same evidence as the other bin. It blocks only if that bin is a single number: a child that uses
	 * the value still says where in a wide bin it is, and so something about the parents.
	 */
	@Test
	public void notOneOfTwoBins() {
		ok("new_network", "{'name': 'Two bins'}");
		add("Loaded");
		ok("set_cpt", "{'node': 'Loaded', 'probabilities': [0.25, 0.75]}");
		// W is 0 (bin 0..0) or 1 to 9 (bin 1..9): the constant of the child Zero is the edge
		number("W", NumericType.parse("Int[0..9]"), "case { Loaded = yes -> uniform(5, 9); else -> uniform(0, 9) }", 1, "Loaded");
		discrete("Zero", "case { W >= 1 -> no; else -> yes }", "W");
		number("Z", NumericType.REAL, "normal(W, 1)", 6, "W");
		List<String> bins = NetworkSession.states(node("W"));
		assertEquals(bins.toString(), 2, bins.size());
		assertFalse(NumericNodes.isWideBin(node("W"), bins.get(0)));
		assertTrue(NumericNodes.isWideBin(node("W"), bins.get(1)));
		String target = "{'target': 'Loaded', 'evidence': {'Z': {'range': [8.5, null]}, 'W': ";
		for (int left = 0; left < 2; left++) {
			boolean[] separated = new boolean[2];
			String[] same = { "'" + bins.get(left) + "'", "{'not': '" + bins.get(1 - left) + "'}" };
			for (int i = 0; i < 2; i++) {
				for (Object each : ok("evidence_impact", target + same[i] + "}}").getJSONArray("impacts")) {
					JSONObject impact = (JSONObject) each;
					if (impact.getString("node").equals("Z")) {
						separated[i] = impact.getBoolean("dSeparated");
						assertEquals(separated[i], impact.getJSONArray("paths").length() == 0);
					}
				}
			}
			assertEquals("the bin " + bins.get(left), left == 0, separated[0]);
			assertEquals("not the other bin than " + bins.get(left), left == 0, separated[1]);
		}
	}

	/** P(evidence) has a label of its own: a number can be approximate there although the posteriors are exact, and the other way round. */
	@Test
	public void precisionOfTheEvidence() {
		alarm();
		number("Reading", NumericType.REAL, "normal(Temp, 2)", 6, "Temp");
		String exact = "{'evidence': {'Alarm': 'yes', 'Temp': {'range': [61, 72.5]}}}";
		String approximate = "{'evidence': {'Reading': {'range': [60, null]}}}";
		String why = "Reading uses the value of Temp";
		for (String action : new String[] { "query", "set_evidence" }) {
			JSONObject data = ok(action, exact);
			assertEquals(action, "exact", data.getString("probabilityOfEvidencePrecision"));
			assertFalse(data.has("probabilityOfEvidenceApproximateBecause"));
			assertEquals(0, data.getJSONArray("notes").length());
			ok("clear_evidence", null);
			ActionResult result = actions.run(session, action, json(approximate));
			data = result.getData();
			assertEquals(action, "approximate", data.getString("probabilityOfEvidencePrecision"));
			assertEquals(why, data.getString("probabilityOfEvidenceApproximateBecause"));
			assertEquals("P(evidence) is approximate: " + why + ".", data.getJSONArray("notes").getString(0));
			assertTrue(result.getSummary(), result.getSummary().contains("P(evidence) is approximate"));
			ok("clear_evidence", null);
		}
		// Reading is approximate itself, but without evidence on it, it says nothing about the probability of the evidence
		JSONObject query = ok("query", "{'evidence': {'Hot': 'yes'}}");
		assertEquals("approximate", entry(query, "Reading").getString("precision"));
		assertEquals("exact", query.getString("probabilityOfEvidencePrecision"));
		// uncertain evidence counts too
		double[] weights = new double[node("Reading").getStatesSize()];
		Arrays.setAll(weights, i -> i + 1);
		for (String kind : new String[] { "likelihood", "soft" }) {
			query = ok("query", "{'evidence': {'Reading': {'" + kind + "': " + Arrays.toString(weights) + "}}}");
			assertEquals(kind, "approximate", query.getString("probabilityOfEvidencePrecision"));
		}
		// a density is no probability, so it has no label
		query = ok("query", "{'evidence': {'Reading': {'value': 64}}}");
		assertTrue(query.isNull("probabilityOfEvidence"));
		assertFalse(query.has("probabilityOfEvidencePrecision"));

		JSONObject data = ok("query_scenarios", "{'targets': ['Hot'], 'scenarios': [{'Alarm': 'yes'}, {'Reading': {'range': [60, null]}}]}");
		assertEquals("exact", data.getJSONArray("scenarios").getJSONObject(0).getString("probabilityOfEvidencePrecision"));
		assertEquals("approximate", data.getJSONArray("scenarios").getJSONObject(1).getString("probabilityOfEvidencePrecision"));
		assertEquals("[\"Scenario 2: P(evidence) is approximate: " + why + ".\"]", data.getJSONArray("notes").toString());
	}

	/** Other networks have no label. */
	@Test
	public void noLabelWithoutANumber() {
		ok("new_network", "{'name': 'Plain'}");
		add("Hot");
		for (String action : new String[] { "query", "set_evidence" }) {
			assertFalse(ok(action, "{'evidence': {'Hot': 'yes'}}").has("probabilityOfEvidencePrecision"));
		}
	}

	/** Neither a utility nor what is known before a decision changes the probability of the evidence. */
	@Test
	public void precisionOfTheEvidenceWithADecision() {
		alarm();
		number("Reading", NumericType.REAL, "normal(Temp, 2)", 6, "Temp");
		discrete("Seen", "case { Reading > 60 -> yes; else -> no }", "Reading");
		ok("add_node", "{'name': 'Act', 'type': 'decision', 'states': ['yes', 'no']}");
		ok("add_edge", "{'from': 'Seen', 'to': 'Act'}");
		add("Result", "Act");
		ok("add_node", "{'name': 'Cost', 'type': 'utility'}");
		ok("add_edge", "{'from': 'Act', 'to': 'Cost'}");
		ok("add_edge", "{'from': 'Seen', 'to': 'Cost'}");
		assertEquals("approximate", ok("expected_utilities", null).getString("precision"));
		assertEquals("exact", ok("query", "{'evidence': {'Result': 'yes'}}").getString("probabilityOfEvidencePrecision"));
		assertEquals("approximate", ok("query", "{'evidence': {'Seen': 'yes'}}").getString("probabilityOfEvidencePrecision"));
	}

	/** On (a decision) heats unless it is Broken: Heat is normal(60, 2) or normal(20, 2). A broken one costs 50 if on, else 10. */
	private void heater() {
		ok("new_network", "{'name': 'Heater'}");
		ok("add_node", "{'name': 'On', 'type': 'decision', 'states': ['yes', 'no']}");
		add("Broken");
		ok("set_cpt", "{'node': 'Broken', 'probabilities': [0.2, 0.8]}");
		number("Heat", NumericType.REAL, "case { On = yes and Broken = no -> normal(60, 2); else -> normal(20, 2) }", 6, "On", "Broken");
		ok("add_node", "{'name': 'Cost', 'type': 'utility'}");
		ok("add_edge", "{'from': 'Broken', 'to': 'Cost'}");
		ok("set_cpt", "{'node': 'Cost', 'probabilities': [-50, -10]}");
	}

	private static JSONArray utilities(JSONObject data) {
		return data.getJSONArray("decisions").getJSONObject(0).getJSONArray("expectedUtilities");
	}

	/**
	 * A value can be possible under one option only, for a float. The other option's utility would read 0, and look like the best
	 * one (#3467). While the decision is open there is a message, in every action.
	 */
	@Test
	public void anOpenDecision() {
		heater();
		JSONObject data = ok("expected_utilities", "{'evidence': {'Heat': {'value': 21}}}");
		assertEquals(-50, utilities(data).getDouble(0), 1e-4);
		assertEquals(-18, utilities(data).getDouble(1), 1e-4);
		assertEquals("exact", data.getString("precision"));

		// at 46 only the number of one option is lost, at 60 already a part of the calculation
		String[][] messages = { { "46", "These findings are too improbable to compute expected utilities with" },
				{ "60", "The evidence is too improbable to compute an answer while a decision is open." } };
		for (String[] at : messages) {
			String heat = "'evidence': {'Heat': {'value': " + at[0] + "}}";
			String[][] calls = { { "expected_utilities", "{" + heat + "}" }, { "query", "{" + heat + "}" }, { "set_evidence", "{" + heat + "}" },
					{ "evidence_impact", "{'target': 'Broken', " + heat + "}" } };
			for (String[] call : calls) {
				ActionException error = fails(ActionException.IMPOSSIBLE_EVIDENCE, call[0], call[1]);
				assertTrue(call[0] + ": " + error, error.getMessage().startsWith(at[1]));
				assertTrue(error.getHint(), error.getHint().startsWith("Choose an option"));
			}
		}
		assertTrue(session.getEvidence().isEmpty());
		data = ok("query_scenarios", "{'targets': ['Broken'], 'scenarios': [{'Heat': {'value': 46}}, {'Heat': {'value': 60}, 'On': 'yes'}]}");
		assertTrue(data.getJSONArray("scenarios").getJSONObject(0).getString("error").startsWith("These findings are too improbable"));
		assertEquals(0, data.getJSONArray("scenarios").getJSONObject(1).getJSONArray("posteriors").getJSONObject(0)
				.getJSONArray("probabilities").getDouble(0), 1e-6);

		ok("set_evidence", "{'evidence': {'On': 'yes', 'Heat': {'value': 60}}}");
		assertEquals(-10, utilities(ok("expected_utilities", null)).getDouble(0), 1e-4);
	}

	/** The utilities are approximate if a table that they depend on is. The plan has the node's own bins. */
	@Test
	public void utilitiesAndThePlan() {
		heater();
		number("Reading", NumericType.REAL, "normal(Heat, 1)", 6, "Heat");
		JSONObject data = ok("expected_utilities", null);
		assertEquals("exact", data.getString("precision"));
		for (Object each : data.getJSONObject("bestPlan").getJSONArray("nodes")) {
			JSONObject entry = (JSONObject) each;
			assertEquals(entry.toString(), NetworkSession.states(session.getNetwork().getNode(entry.getString("node"))),
					entry.getJSONArray("states").toList());
		}
		ActionResult result = actions.run(session, "expected_utilities", json("{'evidence': {'Reading': {'range': [18, 22]}, 'Heat': {'range': [17, 23]}}}"));
		data = result.getData();
		assertEquals("approximate", data.getString("precision"));
		assertEquals("Reading uses the value of Heat", data.getString("approximateBecause"));
		assertTrue(result.getSummary(), result.getSummary().endsWith("The numbers are approximate: Reading uses the value of Heat."));
		for (Object each : data.getJSONObject("bestPlan").getJSONArray("nodes")) {
			JSONObject entry = (JSONObject) each;
			assertEquals(entry.toString(), NetworkSession.states(session.getNetwork().getNode(entry.getString("node"))),
					entry.getJSONArray("states").toList());
		}
	}

	/** A value stays true when the bins move, and goes with a note when the node isn't a number any more. */
	@Test
	public void editsKeepAValue() {
		alarm();
		ok("set_evidence", "{'evidence': {'Temp': {'value': 64}}}");
		String bins = NetworkSession.states(node("Temp")).toString();
		ok("set_cpt", "{'node': 'Hot', 'probabilities': [0.9, 0.1]}");
		assertFalse(bins.equals(NetworkSession.states(node("Temp")).toString()));
		ok("rename_node", "{'name': 'Temp', 'new_name': 'Heat'}");
		assertEquals("{\"Heat\":{\"value\":64}}", InferenceActions.evidenceJSON(session).toString());
		assertEquals(share(0.9 * density(64, 70), 0.1 * density(64, 50)), posterior(ok("query", null), "Hot")[0], 1e-6);
	}

	@Test
	public void refusals() {
		alarm();
		String[][] wrong = { { "'Hot': {'value': 1}", "Hot isn't a number, so it can't be 1" },
				{ "'Hot': {'range': [1, 2]}", "Hot isn't a number, so it can't be 1..2" },
				{ "'Temp': {'range': [5, 1]}", "Temp: A range goes from" }, { "'Temp': {'range': [5]}", "has 1 numbers" },
				{ "'Temp': {'range': [5, 5]}", "observe the value instead" } };
		for (String[] each : wrong) {
			String message = fails(ActionException.INVALID_EVIDENCE, "set_evidence", "{'evidence': {" + each[0] + "}}").getMessage();
			assertTrue(message, message.contains(each[1]));
			assertTrue(session.getEvidence().isEmpty());
		}
		fails(ActionException.INVALID_ARGUMENTS, "set_evidence", "{'evidence': {'Temp': {'value': 'warm'}}}");
		fails(ActionException.IMPOSSIBLE_EVIDENCE, "set_evidence", "{'evidence': {'Temp': {'value': 64}, 'Alarm': 'yes'}}");
		number("Level", NumericType.REAL, "bins { 0..10: 0.5, 10..20: 0.5 }", 2);
		String message = fails(ActionException.INVALID_EVIDENCE, "query", "{'evidence': {'Level': {'range': [3, 10]}}}").getMessage();
		assertTrue(message, message.startsWith("Level: the range 3..10 ends inside a bin"));
		assertFalse("no average is known in there", entry(ok("query", null), "Level").has("average"));
		message = fails(ActionException.IMPOSSIBLE_EVIDENCE, "query", "{'evidence': {'Level': {'value': 30}}}").getMessage();
		assertEquals("Level can't be 30: its distribution never gives that.", message);
		session.setMaxCliqueEntries(session.getCliqueEntries());
		fails(ActionException.TOO_LARGE, "query", "{'evidence': {'Temp': {'range': [61, 62]}}}");
	}

	/** The copy that check_network and evaluate work on, through a temporary .net file, still has its numbers (part 6). */
	@Test
	public void theCopyThroughAFileKeepsTheNumbers() throws Exception {
		alarm();
		ProbabilisticNetwork copy = CheckActions.CheckNetwork.copyOf((ProbabilisticNetwork) session.getNetwork());
		for (String name : new String[] { "Temp", "Alarm" }) {
			ProbabilisticNode twin = (ProbabilisticNode) copy.getNode(name);
			assertFalse(name, twin.getNumericPart() == null);
			assertEquals(name, node(name).getNumericPart(), twin.getNumericPart());
			assertArrayEquals(name, node(name).getProbabilityFunction().getValues(), twin.getProbabilityFunction().getValues(), 0f);
		}
	}
}
