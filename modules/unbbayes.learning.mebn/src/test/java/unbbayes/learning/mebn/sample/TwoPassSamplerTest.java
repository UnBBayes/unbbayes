package unbbayes.learning.mebn.sample;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.concurrent.Callable;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Assume;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import unbbayes.io.mebn.UbfIO;
import unbbayes.prs.INode;
import unbbayes.prs.Node;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.ssbn.HeadlessMebn;

/**
 * {@link TwoPassSampler}: StarTrek's {@code ItExists} drawn before the rest (#2741). The sampler's own distribution, enumerated exactly over both
 * passes, agrees with the UnBBayes engine's posteriors within 1e-6 on a small StarTrek case (the evaluation plan's rule for a sampler, section
 * 2.6), and a model whose context reads a descendant of a variable drawn first is refused.
 */
public class TwoPassSamplerTest {

	@Rule
	public TemporaryFolder tmp = new TemporaryFolder();

	static final File STARTREK = new File("../../examples/mebn/StarTrek/StarTrek.ubf");

	/** Loads a fresh StarTrek. */
	static final Callable<MultiEntityBayesianNetwork> LOAD = () -> UbfIO.getInstance().loadMebn(STARTREK.getCanonicalFile());

	/** A small StarTrek world: our starship and one other in one zone, one sensor report on the other, one time step. ItExists is not given. */
	static Population small() {
		Map<String, List<String>> entities = new LinkedHashMap<String, List<String>>();
		entities.put("SensorReport", Arrays.asList("sr1"));
		entities.put("Starship", Arrays.asList("st0", "st1"));
		entities.put("TimeStep", Arrays.asList("T0"));
		entities.put("Zone", Arrays.asList("z1"));
		List<Population.Relation> relations = new ArrayList<Population.Relation>();
		relations.add(new Population.Relation("StarshipZone", Arrays.asList("st0"), "z1"));
		relations.add(new Population.Relation("StarshipZone", Arrays.asList("st1"), "z1"));
		relations.add(new Population.Relation("IsOwnStarship", Arrays.asList("st0"), "true"));
		relations.add(new Population.Relation("IsOwnStarship", Arrays.asList("st1"), "false"));
		relations.add(new Population.Relation("Subject", Arrays.asList("sr1"), "st1"));
		return new Population(entities, relations);
	}

	@Test
	public void starTrekDrawsItExistsAndItsAncestorsFirst() throws Exception {
		TwoPassSampler.Plan plan = TwoPassSampler.plan(LOAD.call(), small());
		assertNotNull(plan);
		assertEquals(new TreeSet<String>(Arrays.asList("ItExists")), plan.getDrawnFirst());
		assertEquals(new TreeSet<String>(Arrays.asList("ItExists", "ZoneEShips", "ZoneFShips", "ZoneNature")), plan.getFirstPass());
	}

	@Test
	public void aModelWhoseContextsReadOnlyGivenVariablesNeedsOnePass() throws Exception {
		Population withItExists = small();
		List<Population.Relation> relations = new ArrayList<Population.Relation>(withItExists.getRelations());
		relations.add(new Population.Relation("ItExists", Arrays.asList("st0"), "true"));
		relations.add(new Population.Relation("ItExists", Arrays.asList("st1"), "true"));
		assertNull(TwoPassSampler.plan(LOAD.call(), new Population(withItExists.getEntities(), relations)));
	}

	@Test
	public void starTrekSamplesWithoutItExistsGiven() throws Exception {
		Population pop = small();
		TwoPassSampler.Plan plan = TwoPassSampler.plan(LOAD.call(), pop);
		TwoPassSampler.Result a = TwoPassSampler.sample(LOAD, pop, plan, new Random(11));
		TwoPassSampler.Result b = TwoPassSampler.sample(LOAD, pop, plan, new Random(11));
		assertEquals("a seed fixes the world", a.getWorld(), b.getWorld());
		String itExists = null;
		for (Node n : a.getSecond().getNetwork().getNodes()) {
			GroundWorld.Variable v = a.getSecond().variable(n.getName());
			if (v != null && v.getResident().equals("ItExists") && v.getArgs().get(0).equalsIgnoreCase("st1")) {
				itExists = n.getName();
				assertEquals("ItExists keeps its parents in the second pass", 2, n.getParentNodes().size());
			}
		}
		assertNotNull(itExists);
		assertTrue(a.getWorld().containsKey(itExists));
		assertTrue("ItExists is drawn, not given", !a.getGiven().containsKey(itExists));
	}

	/**
	 * The sampler's distribution against the engine's within 1e-6, by the chain rule over the two passes, grouped by the draws of the
	 * context-read variables (the per-PR form, #2786):
	 * <ol>
	 * <li>the first pass's marginals, with only the population as findings;</li>
	 * <li>for each assignment of the {@code ItExists} nodes of positive probability, the marginal of every other variable of the world,
	 * ancestors included, with that assignment added to the findings. The sampler's side is the first-pass draws that agree with the assignment,
	 * weighted by their probability, each with the second pass's marginals given it.</li>
	 * </ol>
	 * The second pass's network depends on the {@code ItExists} draws only, so it is grounded once per assignment (4) and the engine is asked
	 * 5 times, where {@link #theSamplersDistributionAgreesWithTheEngineDrawByDraw} grounds and asks once per first-pass draw (291). This form
	 * does not check the second pass given each ancestor value separately, only averaged over them given {@code ItExists}; the draw-by-draw form
	 * does, at night.
	 */
	@Test
	public void theSamplersDistributionAgreesWithTheEngineWithin1e6() throws Exception {
		Population pop = small();
		TwoPassSampler.Plan plan = TwoPassSampler.plan(LOAD.call(), pop);
		GroundWorld first = TwoPassSampler.firstPass(LOAD, pop, plan);
		Map<String, String> firstGiven = Grounder.givenStates(first, pop);
		HeadlessMebn.Model model = QueryWorld.load(STARTREK);
		double[] largest = { 0 };
		int compared = 0;

		Map<String, Map<String, Double>> firstMarginals = new TreeMap<String, Map<String, Double>>();
		for (Node n : first.getNetwork().getNodes()) {
			if (!firstGiven.containsKey(n.getName())) {
				firstMarginals.put(label(first.variable(n.getName()), pop), marginal((ProbabilisticNode) n, firstGiven));
			}
		}
		compared += compare(model, pop, new ArrayList<HeadlessMebn.Finding>(), firstMarginals, largest);

		// first-pass draws grouped by their ItExists nodes
		List<String> drawnFirstNodes = new ArrayList<String>();
		for (Node n : first.getNetwork().getNodes()) {
			GroundWorld.Variable v = first.variable(n.getName());
			if (v != null && plan.getDrawnFirst().contains(v.getResident())) {
				drawnFirstNodes.add(n.getName());
			}
		}
		java.util.Collections.sort(drawnFirstNodes);
		Map<String, Map<String, Double>> groups = new TreeMap<String, Map<String, Double>>(); // assignment -> draw -> probability
		for (Map.Entry<String, Double> fw : enumerate(first.getNetwork().getNodes(), firstGiven).entrySet()) {
			if (fw.getValue() == 0) {
				continue;
			}
			Map<String, String> drawn = decode(fw.getKey());
			StringBuilder assignment = new StringBuilder();
			for (String n : drawnFirstNodes) {
				assignment.append(n).append('=').append(drawn.get(n)).append('\n');
			}
			if (!groups.containsKey(assignment.toString())) {
				groups.put(assignment.toString(), new LinkedHashMap<String, Double>());
			}
			groups.get(assignment.toString()).put(fw.getKey(), fw.getValue());
		}
		for (Map<String, Double> group : groups.values()) {
			double total = sum(group.values());
			Map<String, String> representative = decode(group.keySet().iterator().next());
			TwoPassSampler.Second second = TwoPassSampler.secondPass(LOAD, pop, plan, first, representative);
			Map<String, String> populationGiven = Grounder.givenStates(second.world, pop);
			List<HeadlessMebn.Finding> findings = new ArrayList<HeadlessMebn.Finding>();
			List<Node> asked = new ArrayList<Node>();
			for (Node n : second.world.getNetwork().getNodes()) {
				if (populationGiven.containsKey(n.getName())) {
					continue;
				}
				GroundWorld.Variable v = second.world.variable(n.getName());
				if (plan.getDrawnFirst().contains(v.getResident())) {
					findings.add(new HeadlessMebn.Finding(v.getResident(), args(v, pop), second.kept.get(n.getName())));
				} else {
					asked.add(n);
				}
			}
			Map<String, Map<String, Double>> mine = new TreeMap<String, Map<String, Double>>();
			for (Map.Entry<String, Double> draw : group.entrySet()) {
				Map<String, String> kept = TwoPassSampler.kept(second.world, pop, plan, first, decode(draw.getKey()));
				for (Node n : asked) {
					String name = label(second.world.variable(n.getName()), pop);
					if (!mine.containsKey(name)) {
						mine.put(name, new TreeMap<String, Double>());
					}
					for (Map.Entry<String, Double> m : marginal((ProbabilisticNode) n, kept).entrySet()) {
						Double before = mine.get(name).get(m.getKey());
						mine.get(name).put(m.getKey(), (before == null ? 0 : before) + draw.getValue() / total * m.getValue());
					}
				}
			}
			compared += compare(model, pop, findings, mine, largest);
		}
		// two ItExists nodes, both values of each drawn at least once: every assignment is compared (the reviewer of #2790)
		assertEquals("ItExists assignments compared, " + groups.keySet(), 4, groups.size());
		assertTrue("both passes compared (" + compared + " probabilities, largest difference " + largest[0] + ")", compared > 100);
	}

	/**
	 * The sampler's distribution against the engine's, by the chain rule over the two passes: the first pass's marginals with only the population
	 * as findings (their contexts read only given relations, so the engine decides them as the sampler does), then, for every first-pass draw of
	 * positive probability, the second pass's marginals with that draw added to the findings. Together they are the whole joint.
	 * <p>
	 * The engine cannot be asked for the joint with {@code ItExists} unknown: PowerLoom decides a context by the closed world, so a context that
	 * reads an unknown {@code ItExists(st1)} is false while the network gives {@code ItExists(st1)} its own probability (CloakMode(st1) came out
	 * 0.9, the default distribution, against 0.891 mixed over ItExists). That answer is not a distribution over worlds, so it is not the target.
	 */
	@Test
	public void theCommandWritesStarTreksTablesWithItExistsSampled() throws Exception {
		JSONObject pop = new JSONObject();
		JSONObject entities = new JSONObject();
		for (Map.Entry<String, List<String>> e : small().getEntities().entrySet()) {
			entities.put(e.getKey(), new JSONArray(e.getValue()));
		}
		pop.put("entities", entities);
		JSONArray relations = new JSONArray();
		for (Population.Relation r : small().getRelations()) {
			relations.put(new JSONObject().put("node", r.getNode()).put("args", new JSONArray(r.getArgs())).put("value", r.getValue()));
		}
		pop.put("relations", relations);
		File popFile = tmp.newFile("startrek.population.json");
		java.nio.file.Files.write(popFile.toPath(), pop.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8));
		File out = new File(tmp.getRoot(), "out");
		assertEquals(0, SampleTables.run(new String[] { STARTREK.getPath(), popFile.getPath(), "5", "2", out.getPath() }));
		JSONObject record = new JSONObject(new String(java.nio.file.Files.readAllBytes(new File(out, "sample.json").toPath()), "UTF-8"));
		assertEquals("[\"ItExists\"]", record.getJSONObject("two_pass").getJSONArray("drawn_first").toString());
		assertEquals(2, record.getJSONObject("two_pass").getJSONArray("ground_nodes_by_world").length());
		List<String> starships = java.nio.file.Files.readAllLines(new File(out, "Starship.csv").toPath());
		assertTrue(starships.get(0), Arrays.asList(starships.get(0).split(",")).contains("ItExists"));
		assertEquals("a header and two starships in each of two worlds", 5, starships.size());
		boolean conditional = false;
		for (String line : java.nio.file.Files.readAllLines(new File(out, "conditionals.jsonl").toPath())) {
			conditional |= line.contains("\"resident\": \"ItExists\"");
		}
		assertTrue("ItExists has conditionals, from its second-pass node with its parents", conditional);
	}

	/** System property that turns on {@link #theSamplersDistributionAgreesWithTheEngineDrawByDraw} (the nightly slow profile, #2786). */
	static final String FULL = "unbbayes.test.full";

	@Test
	public void theSamplersDistributionAgreesWithTheEngineDrawByDraw() throws Exception {
		Assume.assumeTrue("the draw-by-draw comparison runs with -D" + FULL + "=true (nightly, #2786)", Boolean.getBoolean(FULL));
		Population pop = small();
		TwoPassSampler.Plan plan = TwoPassSampler.plan(LOAD.call(), pop);
		GroundWorld first = TwoPassSampler.firstPass(LOAD, pop, plan);
		Map<String, String> firstGiven = Grounder.givenStates(first, pop);
		HeadlessMebn.Model model = QueryWorld.load(STARTREK);
		double[] largest = { 0 };
		int compared = 0;

		Map<String, Map<String, Double>> firstMarginals = new TreeMap<String, Map<String, Double>>();
		for (Node n : first.getNetwork().getNodes()) {
			if (!firstGiven.containsKey(n.getName())) {
				firstMarginals.put(label(first.variable(n.getName()), pop), marginal((ProbabilisticNode) n, firstGiven));
			}
		}
		compared += compare(model, pop, new ArrayList<HeadlessMebn.Finding>(), firstMarginals, largest);

		Map<String, Double> firstWorlds = enumerate(first.getNetwork().getNodes(), firstGiven);
		assertEquals(1.0, sum(firstWorlds.values()), 1e-9);
		int draws = 0;
		for (String key : firstWorlds.keySet()) {
			if (firstWorlds.get(key) == 0) {
				continue;
			}
			draws++;
			Map<String, String> drawn = decode(key);
			TwoPassSampler.Second second = TwoPassSampler.secondPass(LOAD, pop, plan, first, drawn);
			Map<String, String> populationGiven = Grounder.givenStates(second.world, pop);
			Map<String, Map<String, Double>> mine = new TreeMap<String, Map<String, Double>>();
			List<HeadlessMebn.Finding> findings = new ArrayList<HeadlessMebn.Finding>();
			for (Node n : second.world.getNetwork().getNodes()) {
				if (populationGiven.containsKey(n.getName())) {
					continue;
				}
				GroundWorld.Variable v = second.world.variable(n.getName());
				String state = second.kept.get(n.getName());
				if (state != null) {
					findings.add(new HeadlessMebn.Finding(v.getResident(), args(v, pop), state)); // a first-pass draw
				} else {
					mine.put(label(v, pop), marginal((ProbabilisticNode) n, second.kept));
				}
			}
			compared += compare(model, pop, findings, mine, largest);
		}
		assertTrue("both passes compared over " + draws + " first-pass draws (" + compared + " probabilities, largest difference " + largest[0]
				+ ")", draws > 1 && compared > 100);
	}

	/** Asks the engine for every variable of {@code mine} with the population and {@code extra} as findings; asserts agreement within 1e-6. */
	private static int compare(HeadlessMebn.Model model, Population pop, List<HeadlessMebn.Finding> extra, Map<String, Map<String, Double>> mine,
			double[] largest) throws Exception {
		List<HeadlessMebn.Finding> findings = new ArrayList<HeadlessMebn.Finding>();
		for (Population.Relation r : pop.getRelations()) {
			findings.add(new HeadlessMebn.Finding(r.getNode(), r.getArgs().toArray(new String[0]), r.getValue()));
		}
		findings.addAll(extra);
		List<String> names = new ArrayList<String>(mine.keySet());
		List<HeadlessMebn.Question> questions = new ArrayList<HeadlessMebn.Question>();
		for (String name : names) {
			String resident = name.substring(0, name.indexOf('('));
			questions.add(new HeadlessMebn.Question(resident, name.substring(name.indexOf('(') + 1, name.length() - 1).split(",")));
		}
		HeadlessMebn.Result result = HeadlessMebn.query(model, pop.getEntities(), findings, questions,
				new HeadlessMebn.Options().doublePosterior(true));
		int compared = 0;
		for (int i = 0; i < questions.size(); i++) {
			HeadlessMebn.Answer answer = result.getAnswers().get(i);
			double[] engine = answer.getDoubleMarginals() != null ? answer.getDoubleMarginals() : answer.getMarginals();
			for (int s = 0; s < answer.getStates().size(); s++) {
				Double p = mine.get(names.get(i)).get(answer.getStates().get(s));
				double value = p == null ? 0 : p;
				largest[0] = Math.max(largest[0], Math.abs(value - engine[s]));
				assertEquals(names.get(i) + " = " + answer.getStates().get(s) + " given " + extra.size() + " first-pass findings", engine[s], value, 1e-6);
				compared++;
			}
		}
		return compared;
	}

	private static String[] args(GroundWorld.Variable v, Population pop) {
		String l = label(v, pop);
		return l.substring(l.indexOf('(') + 1, l.length() - 1).split(",");
	}

	@Test
	public void aContextReadingADescendantOfAVariableDrawnFirstIsRefused() {
		// StarTrek's shape, with one change: a context of Starship_MFrag also reads SRClass, a descendant of ItExists
		Map<String, Set<String>> parents = new HashMap<String, Set<String>>();
		parents.put("ZoneNature", set());
		parents.put("ZoneEShips", set("ZoneNature"));
		parents.put("ItExists", set("ZoneEShips"));
		parents.put("SRClass", set("ItExists"));
		parents.put("StarshipZone", set());
		Map<String, String> home = new HashMap<String, String>();
		home.put("ZoneNature", "Zone_MFrag");
		home.put("ZoneEShips", "Zone_MFrag");
		home.put("ItExists", "StarshipExistence_MFrag");
		home.put("SRClass", "SensorReport_MFrag");
		Map<String, Map<String, Set<String>>> contexts = new HashMap<String, Map<String, Set<String>>>();
		contexts.put("Zone_MFrag", single("CX6", set("StarshipZone")));
		contexts.put("StarshipExistence_MFrag", single("CX2", set("StarshipZone")));
		contexts.put("Starship_MFrag", single("CX9", set("ItExists", "SRClass")));
		contexts.put("SensorReport_MFrag", new HashMap<String, Set<String>>());
		Set<String> given = set("StarshipZone");
		try {
			TwoPassSampler.plan(parents, contexts, home, given);
			fail("a context reading a descendant of ItExists must be refused");
		} catch (IllegalArgumentException e) {
			assertTrue(e.getMessage(), e.getMessage().contains("Context CX9 of Starship_MFrag reads SRClass, a descendant of ItExists"));
		}
		contexts.put("Starship_MFrag", single("CX9", set("ItExists")));
		assertEquals(set("ItExists"), TwoPassSampler.plan(parents, contexts, home, given).getDrawnFirst());
	}

	@Test
	public void aFirstPassMFragWithAContextOnADrawnVariableIsRefused() {
		Map<String, Set<String>> parents = new HashMap<String, Set<String>>();
		parents.put("A", set());
		parents.put("B", set());
		parents.put("ItExists", set("A"));
		Map<String, String> home = new HashMap<String, String>();
		home.put("A", "A_MFrag");
		home.put("B", "B_MFrag");
		home.put("ItExists", "E_MFrag");
		Map<String, Map<String, Set<String>>> contexts = new HashMap<String, Map<String, Set<String>>>();
		contexts.put("A_MFrag", single("CA", set("B"))); // B is drawn, read by the context of ItExists's ancestor
		contexts.put("E_MFrag", new HashMap<String, Set<String>>());
		contexts.put("Other_MFrag", single("CX", set("ItExists")));
		contexts.put("B_MFrag", new HashMap<String, Set<String>>());
		try {
			TwoPassSampler.plan(parents, contexts, home, set());
			fail("the first pass cannot decide CA");
		} catch (IllegalArgumentException e) {
			assertTrue(e.getMessage(), e.getMessage().contains("context CA of its MFrag A_MFrag reads B, which the population does not give"));
		}
	}

	// ---- exact enumeration over the sampler's own networks ----

	/** Every joint state of {@code nodes} that are not kept, with its probability (the product of their table rows), encoded by {@link #encode}. */
	private static Map<String, Double> enumerate(List<Node> nodes, Map<String, String> kept) {
		List<Node> order = new ArrayList<Node>();
		for (Node n : ForwardSampler.order(netOf(nodes))) {
			order.add(n);
		}
		Map<String, Double> out = new LinkedHashMap<String, Double>();
		walk(order, 0, new LinkedHashMap<String, String>(kept), 1.0, kept, out, null);
		return out;
	}

	/** The marginal of {@code target}, enumerating its ancestors that are not kept. */
	private static Map<String, Double> marginal(ProbabilisticNode target, Map<String, String> kept) {
		Set<Node> ancestors = new HashSet<Node>();
		List<Node> todo = new ArrayList<Node>();
		todo.add(target);
		while (!todo.isEmpty()) {
			Node n = todo.remove(todo.size() - 1);
			if (ancestors.add(n)) {
				for (INode p : n.getParentNodes()) {
					todo.add((Node) p);
				}
			}
		}
		List<Node> order = new ArrayList<Node>();
		for (Node n : ForwardSampler.order(netOf(new ArrayList<Node>(ancestors)))) {
			order.add(n);
		}
		Map<String, Double> out = new TreeMap<String, Double>();
		walk(order, 0, new LinkedHashMap<String, String>(kept), 1.0, kept, null, new Object[] { target, out });
		return out;
	}

	/** Depth-first over the joint states; at the end adds the weight to {@code worlds} (by encoding) or to the target's marginal. */
	private static void walk(List<Node> order, int i, Map<String, String> world, double weight, Map<String, String> kept, Map<String, Double> worlds,
			Object[] target) {
		if (weight == 0) {
			return;
		}
		if (i == order.size()) {
			if (worlds != null) {
				Map<String, String> drawn = new TreeMap<String, String>();
				for (Node n : order) {
					drawn.put(n.getName(), world.get(n.getName()));
				}
				String key = encode(drawn);
				Double before = worlds.get(key);
				worlds.put(key, (before == null ? 0 : before) + weight);
			} else {
				ProbabilisticNode t = (ProbabilisticNode) target[0];
				@SuppressWarnings("unchecked")
				Map<String, Double> out = (Map<String, Double>) target[1];
				String s = world.get(t.getName());
				Double before = out.get(s);
				out.put(s, (before == null ? 0 : before) + weight);
			}
			return;
		}
		ProbabilisticNode n = (ProbabilisticNode) order.get(i);
		if (kept.containsKey(n.getName())) {
			walk(order, i + 1, world, weight, kept, worlds, target); // kept: probability one, as the sampler keeps it
			return;
		}
		double[] row = ForwardSampler.row(n, world);
		double total = sum(row);
		for (int s = 0; s < row.length; s++) {
			world.put(n.getName(), n.getStateAt(s));
			walk(order, i + 1, world, weight * row[s] / total, kept, worlds, target);
		}
		world.remove(n.getName());
	}

	/** A network holding only {@code nodes}' order: {@link ForwardSampler#order} needs a network, so the nodes are put in a view of one. */
	private static unbbayes.prs.bn.ProbabilisticNetwork netOf(List<Node> nodes) {
		unbbayes.prs.bn.ProbabilisticNetwork net = new unbbayes.prs.bn.ProbabilisticNetwork("view") {
			private static final long serialVersionUID = 1L;

			@Override
			public java.util.ArrayList<Node> getNodes() {
				return new java.util.ArrayList<Node>(nodes);
			}
		};
		return net;
	}

	private static String encode(Map<String, String> drawn) {
		StringBuilder b = new StringBuilder();
		for (Map.Entry<String, String> e : drawn.entrySet()) {
			b.append(e.getKey()).append('=').append(e.getValue()).append('\n');
		}
		return b.toString();
	}

	private static Map<String, String> decode(String key) {
		Map<String, String> out = new HashMap<String, String>();
		for (String line : key.split("\n")) {
			if (!line.isEmpty()) {
				out.put(line.substring(0, line.indexOf('=')), line.substring(line.indexOf('=') + 1));
			}
		}
		return out;
	}

	/** {@code Resident(arg1,arg2)}, with the arguments spelled as the population spells them (PowerLoom upper-cases some names). */
	private static String label(GroundWorld.Variable v, Population pop) {
		Map<String, String> spelling = new HashMap<String, String>();
		for (List<String> names : pop.getEntities().values()) {
			for (String name : names) {
				spelling.put(name.toUpperCase(), name);
			}
		}
		List<String> args = new ArrayList<String>();
		for (String a : v.getArgs()) {
			args.add(spelling.containsKey(a.toUpperCase()) ? spelling.get(a.toUpperCase()) : a);
		}
		return v.getResident() + "(" + String.join(",", args) + ")";
	}

	private static double sum(Iterable<Double> values) {
		double s = 0;
		for (double v : values) {
			s += v;
		}
		return s;
	}

	private static double sum(double[] values) {
		double s = 0;
		for (double v : values) {
			s += v;
		}
		return s;
	}

	private static Set<String> set(String... names) {
		return new TreeSet<String>(Arrays.asList(names));
	}

	private static Map<String, Set<String>> single(String context, Set<String> reads) {
		Map<String, Set<String>> m = new HashMap<String, Set<String>>();
		m.put(context, reads);
		return m;
	}
}
