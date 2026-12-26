package unbbayes.prs.mebn.ssbn;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.TreeMap;

import org.junit.Test;

import unbbayes.prs.Edge;
import unbbayes.prs.bn.ImpossibleEvidenceException;
import unbbayes.prs.bn.JunctionTreeAlgorithm;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.bn.numeric.AnswerPrecision;
import unbbayes.prs.bn.numeric.BinEdges;
import unbbayes.prs.bn.numeric.Comparison;
import unbbayes.prs.bn.numeric.NumericEvidence;
import unbbayes.prs.bn.numeric.NumericFinding;
import unbbayes.prs.bn.numeric.NumericParser;
import unbbayes.prs.bn.numeric.NumericPart;
import unbbayes.prs.bn.numeric.NumericSummary;
import unbbayes.prs.bn.numeric.NumericTables;
import unbbayes.prs.bn.numeric.NumericType;
import unbbayes.prs.bn.numeric.ParentTypes;
import unbbayes.prs.mebn.NodeNumber;
import unbbayes.prs.mebn.ssbn.HeadlessMebn.Answer;
import unbbayes.prs.mebn.ssbn.HeadlessMebn.Options;
import unbbayes.prs.mebn.ssbn.HeadlessMebn.Question;
import unbbayes.prs.mebn.ssbn.HeadlessMebn.Result;

/**
 * The main test of numbers in networks (#2595, part C). It asks random models twice: as MEBN does it, and with a network of the core where every
 * node has all its numbers as parents, observed or not, and each set is written out by this test. The two must give the same answers and labels.
 */
public class NumbersAgainstPlainNetworksTest extends NumberTestModel {

	private static final String[] THINGS = { "T1", "T2", "T3" };
	/** no automatic steps, only the edges that are asked for: see {@link #edges} */
	private static final int STEPS = 1;

	/** A script twice: for MEBN, and for the core with the members of each set, given which things are active. */
	private interface Piece {
		String mebn();

		String core(Set<String> active);
	}

	private static Piece piece(String mebn, java.util.function.Function<Set<String>, String> core) {
		return new Piece() {
			@Override
			public String mebn() {
				return mebn;
			}

			@Override
			public String core(Set<String> active) {
				return core.apply(active);
			}
		};
	}

	/** One node of the plain network. */
	private static final class Plain {
		final NodeNumber number;
		final String text;
		final List<String> parents;
		List<String> states = Arrays.asList("true", "false");

		Plain(NodeNumber number, String text, String... parents) {
			this.number = number;
			this.text = text;
			this.parents = new ArrayList<String>(Arrays.asList(parents));
		}
	}

	private Random random;
	/**
	 * The edges of the levels: some that are always there, and every one that a comparison needs. The core puts automatic edges where a number is likely
	 * before anything is observed, and MEBN's network already has the observed values in it. So automatic steps would differ, and with them what is approximate.
	 */
	private final Set<Double> edges = new java.util.TreeSet<Double>();
	private boolean whole;
	private final Map<String, Plain> plain = new LinkedHashMap<String, Plain>();
	private final Map<String, String> observed = new TreeMap<String, String>();
	private String description;

	// ---- the pieces of a model

	private int constant() {
		return 14 + random.nextInt(13);
	}

	private String pick(String... choices) {
		return choices[random.nextInt(choices.length)];
	}

	private static String level(String thing) {
		return "`Level__" + thing + "`";
	}

	private static String join(List<String> parts, String with, String ifNone) {
		return parts.isEmpty() ? ifNone : "(" + String.join(with, parts) + ")";
	}

	private static List<String> each(Iterable<String> things, String after) {
		List<String> out = new ArrayList<String>();
		for (String thing : things) {
			out.add("(" + level(thing) + after + ")");
		}
		return out;
	}

	private Piece condition() {
		String op = pick("<", "<=", ">", ">=");
		int limit = constant();
		String test = " " + op + " " + limit;
		boolean some = random.nextBoolean();
		String where = some ? " where Active(t)" : "";
		int kind = random.nextInt(7);
		if (kind < 5) {
			edges.addAll(BinEdges.thresholds(NumericType.parse(whole ? "Int" : "Real"), op.equals("<") ? Comparison.LESS : op.equals("<=") ? Comparison.AT_MOST
					: op.equals(">") ? Comparison.MORE : Comparison.AT_LEAST, limit));
		}
		switch (kind) {
		case 0:
			return piece("any { t" + where + " : Level(t)" + test + " }", active -> join(each(some ? active : all(), test), " or ", "1 < 0"));
		case 1:
			return piece("all { t" + where + " : Level(t)" + test + " }", active -> join(each(some ? active : all(), test), " and ", "0 < 1"));
		case 2:
			int least = 1 + random.nextInt(3);
			return piece("count { t" + where + " : Level(t)" + test + " } >= " + least,
					active -> atLeast(new ArrayList<String>(some ? active : all()), test, least));
		case 3:
			boolean upper = op.startsWith(">");
			return piece("max { t : Level(t) }" + test, active -> join(each(all(), test), upper ? " or " : " and ", "1 < 0"));
		case 4:
			boolean lower = op.startsWith("<");
			return piece("min { t : Level(t) }" + test, active -> join(each(all(), test), lower ? " or " : " and ", "1 < 0"));
		case 5:
			int c = constant();
			return piece("mean { t : Level(t) } > " + c, active -> "((`Level__T1` + `Level__T2` + `Level__T3`) / 3 > " + c + ")");
		default:
			return piece("sum { t" + where + " : Level(t) } > 41", active -> join(names(some ? active : all()), " + ", "0") + " > 41");
		}
	}

	private static Set<String> all() {
		return new LinkedHashSet<String>(Arrays.asList(THINGS));
	}

	private static List<String> names(Iterable<String> things) {
		List<String> out = new ArrayList<String>();
		for (String thing : things) {
			out.add(level(thing));
		}
		return out;
	}

	/** At least so many of these: some choice of them holds. */
	private static String atLeast(List<String> things, String test, int least) {
		List<String> choices = new ArrayList<String>();
		for (int mask = 0; mask < 1 << things.size(); mask++) {
			if (Integer.bitCount(mask) == least) {
				List<String> chosen = new ArrayList<String>();
				for (int i = 0; i < things.size(); i++) {
					if ((mask >> i & 1) == 1) {
						chosen.add(things.get(i));
					}
				}
				choices.add(join(each(chosen, test), " and ", "0 < 1"));
			}
		}
		return join(choices, " or ", "1 < 0");
	}

	private Piece number() {
		boolean some = random.nextBoolean();
		String where = some ? " where Active(t)" : "";
		switch (random.nextInt(5)) {
		case 0:
			return piece("mean { t : Level(t) }", active -> "((`Level__T1` + `Level__T2` + `Level__T3`) / 3)");
		case 1:
			return piece("(sum { t" + where + " : Level(t) } / 2)", active -> "(" + join(names(some ? active : all()), " + ", "0") + " / 2)");
		case 2:
			return piece("max { t : Level(t) }", active -> "max(`Level__T1`, `Level__T2`, `Level__T3`)");
		case 3:
			edges.add(whole ? 21. : 20.);
			return piece("(10 + 2 * count { t" + where + " : Level(t) > 20 })",
					active -> some && active.isEmpty() ? "10" : "COUNT" + String.join(",", some ? active : all()) + "#");
		default:
			int c = constant();
			return piece(String.valueOf(c), active -> String.valueOf(c));
		}
	}

	/** Writes a distribution for each number of levels above 20, because the core has no count. */
	private static String withCount(String text) {
		int at = text.indexOf("COUNT");
		if (at < 0) {
			return text;
		}
		int end = text.indexOf('#', at);
		List<String> things = Arrays.asList(text.substring(at + 5, end).split(","));
		StringBuilder out = new StringBuilder("case { ");
		for (int n = things.size(); n >= 0; n--) {
			out.append(n == 0 ? "else" : atLeast(things, " > 20", n)).append(" -> ").append(text, 0, at).append(10 + 2 * n).append(text, end + 1, text.length())
					.append(n == 0 ? " }" : "; ");
		}
		return out.toString();
	}

	private Piece stateRow() {
		if (random.nextInt(3) == 0) {
			Piece mean = number();
			return piece("bernoulli(logistic((" + mean.mebn() + " - 20) / 4))",
					active -> withCount("bernoulli(logistic((" + mean.core(active) + " - 20) / 4))"));
		}
		double p = (1 + random.nextInt(19)) / 20.;
		return piece("{ true: " + p + ", rest }", active -> "bernoulli(" + p + ")");
	}

	private Piece numberRow() {
		Piece mean = number();
		int sd = 2 + random.nextInt(3);
		if (random.nextInt(4) == 0) {
			return piece("uniform(0, 5 + " + mean.mebn() + ")", active -> withCount("uniform(0, 5 + " + mean.core(active) + ")"));
		}
		return piece("normal(mean: " + mean.mebn() + ", sd: " + sd + ")", active -> withCount("normal(" + mean.core(active) + ", " + sd + ")"));
	}

	private Piece script(boolean number) {
		Piece first = number ? numberRow() : stateRow();
		Piece last = number ? numberRow() : stateRow();
		Piece condition = condition();
		return piece("lpd2 case { " + condition.mebn() + " -> " + first.mebn() + "; else -> " + last.mebn() + " }",
				active -> "case { " + condition.core(active) + " -> " + first.core(active) + "; else -> " + last.core(active) + " }");
	}

	/** Writes it for each choice of active things. */
	private static String forEachChoice(Piece script) {
		StringBuilder out = new StringBuilder("case { ");
		for (int mask = 0; mask < 1 << THINGS.length; mask++) {
			Set<String> active = new LinkedHashSet<String>();
			List<String> when = new ArrayList<String>();
			for (int i = 0; i < THINGS.length; i++) {
				if ((mask >> i & 1) == 1) {
					active.add(THINGS[i]);
				}
				when.add("`Active__" + THINGS[i] + "` = " + ((mask >> i & 1) == 1));
			}
			out.append(mask == (1 << THINGS.length) - 1 ? "else" : String.join(" and ", when)).append(" -> ").append(script.core(active))
					.append(mask == (1 << THINGS.length) - 1 ? " }" : "; ");
		}
		return out.toString();
	}

	// ---- one model

	private void build() throws Exception {
		clear();
		edges.clear();
		edges.addAll(Arrays.asList(12., 16., 19., 23., 28.));
		Piece alarm = script(false);
		Piece sum = script(true);
		plain.clear();
		observed.clear();
		type("Item", THINGS);
		type("Crew", "G1");
		NodeNumber level = new NodeNumber(NumericType.parse(whole ? "Int[0..40]" : "Real"), STEPS, edges);
		NodeNumber total = new NodeNumber(NumericType.parse("Real"), STEPS, Arrays.asList(8., 12., 15., 18., 21., 25.));
		MFragOf things = mfrag("Item_MFrag", "t:Item");
		things.bool("Active", "t").setTableFunction("lpd2 { true: .6, false: .4 }");
		String high = whole ? "uniform(12, 40)" : "normal(23, 5)";
		String low = whole ? "uniform(5, 30)" : "normal(18, 3)";
		things.number("Level", level, "t").setTableFunction("lpd2 case { Active(t) -> " + high + "; else -> " + low + " }");
		things.edge(mebn.getDomainResidentNode("Active"), mebn.getDomainResidentNode("Level"));
		for (String thing : THINGS) {
			plain.put("Active__" + thing, new Plain(null, "bernoulli(0.6)"));
			plain.put("Level__" + thing, new Plain(level, "case { `Active__" + thing + "` = true -> " + high + "; else -> " + low + " }", "Active__" + thing));
		}
		MFragOf groups = mfrag("Crew_MFrag", "g:Crew", "t:Item");
		groups.bool("Alarm", "g").setTableFunction(alarm.mebn());
		groups.number("Amount", total, "g").setTableFunction(sum.mebn());
		groups.input("Active", "t");
		groups.input("Level", "t");
		String[] parents = { "Level__T1", "Level__T2", "Level__T3", "Active__T1", "Active__T2", "Active__T3" };
		plain.put("Alarm__G1", new Plain(null, forEachChoice(alarm), parents));
		plain.put("Amount__G1", new Plain(total, forEachChoice(sum), parents));
		description = "Alarm: " + alarm.mebn() + "\nAmount: " + sum.mebn();
	}

	private void observe() {
		for (String thing : THINGS) {
			if (random.nextInt(3) == 0) {
				observe("Level", thing, whole ? String.valueOf(constant()) : String.valueOf(constant() + random.nextInt(10) / 10.));
			}
			if (random.nextInt(4) == 0) {
				observe("Active", thing, String.valueOf(random.nextBoolean()));
			}
		}
		if (random.nextInt(3) == 0) {
			observe("Alarm", "G1", String.valueOf(random.nextBoolean()));
		}
		if (random.nextInt(3) == 0) {
			observe("Amount", "G1", String.valueOf(constant()));
		}
		description += "\nobserved: " + observed;
	}

	private void observe(String node, String entity, String value) {
		find(node, value, entity);
		observed.put(node + "__" + entity, value);
	}

	/** What the plain network says. */
	private final class Reference {
		final NumericEvidence evidence;
		final Map<String, ProbabilisticNode> nodes = new LinkedHashMap<String, ProbabilisticNode>();

		/**
		 * @param inMebn the nodes that MEBN has in its network; the others have no influence, but could add steps
		 * @param finer gets the usual steps, and all other levels finer ones; null if none does
		 */
		Reference(Set<String> inMebn, String finer) throws Exception {
			Set<String> names = new LinkedHashSet<String>(inMebn); // MEBN leaves out parents of an observed node, if they have no influence
			for (String name : inMebn) {
				names.addAll(plain.get(name).parents);
			}
			for (String name : new ArrayList<String>(names)) {
				names.addAll(plain.get(name).parents);
			}
			ProbabilisticNetwork net = new ProbabilisticNetwork("plain");
			for (String name : plain.keySet()) {
				if (names.contains(name)) {
					ProbabilisticNode node = new ProbabilisticNode();
					node.setName(name);
					for (String state : plain.get(name).number != null ? Collections.singletonList("number") : plain.get(name).states) {
						node.appendState(state);
					}
					node.getProbabilityFunction().addVariable(node);
					net.addNode(node);
					nodes.put(name, node);
				}
			}
			for (String name : nodes.keySet()) {
				Plain each = plain.get(name);
				Map<String, NumericType> types = new HashMap<String, NumericType>();
				Map<String, List<String>> states = new HashMap<String, List<String>>();
				for (String parent : each.parents) {
					assertTrue(parent, nodes.containsKey(parent));
					net.addEdge(new Edge(nodes.get(parent), nodes.get(name)));
					if (plain.get(parent).number != null) {
						types.put(parent, plain.get(parent).number.getType());
					} else {
						states.put(parent, plain.get(parent).states);
					}
				}
				ParentTypes parents = ParentTypes.of(types, states);
				nodes.get(name).setNumericPart(each.number == null ? NumericPart.discrete(NumericParser.discrete(each.text, each.states, parents))
						: NumericPart.numeric(each.number.getType(), NumericParser.numeric(each.text, each.number.getType(), parents),
								finer != null && name.startsWith("Level") && !name.equals(finer) ? moreEdges(each.number.getOwnEdges()) : each.number.getOwnEdges(),
								each.number.getWantedBins()));
			}
			NumericTables.compute(net);
			Map<ProbabilisticNode, NumericFinding> values = new LinkedHashMap<ProbabilisticNode, NumericFinding>();
			for (Map.Entry<String, String> each : observed.entrySet()) {
				if (nodes.containsKey(each.getKey()) && plain.get(each.getKey()).number != null) {
					values.put(nodes.get(each.getKey()), NumericFinding.value(Double.parseDouble(each.getValue())));
				}
			}
			evidence = NumericEvidence.of(net, values);
			JunctionTreeAlgorithm algorithm = new JunctionTreeAlgorithm(evidence.getNetwork());
			algorithm.run();
			evidence.enter();
			for (Map.Entry<String, String> each : observed.entrySet()) {
				if (nodes.containsKey(each.getKey()) && plain.get(each.getKey()).number == null) {
					((ProbabilisticNode) evidence.copyOf(nodes.get(each.getKey()))).addFinding(plain.get(each.getKey()).states.indexOf(each.getValue()));
				}
			}
			algorithm.propagate();
			evidence.check(algorithm);
		}
	}

	private static Set<String> modelNodes(Result result) {
		Set<String> names = new LinkedHashSet<String>();
		result.getNodeTables().forEach((name, table) -> {
			if (!table.isHelper()) {
				names.add(name);
			}
		});
		return names;
	}

	private Set<Double> moreEdges(List<Double> edges) {
		Set<Double> more = new java.util.TreeSet<Double>(edges);
		more.addAll(whole ? Arrays.asList(8., 14., 17., 21., 25., 32.) : Arrays.asList(10.5, 14.5, 17.5, 21.5, 25.5, 32.5));
		return more;
	}

	private static List<String> stepsOf(ProbabilisticNode node) {
		List<String> steps = new ArrayList<String>();
		for (int i = 0; i < node.getStatesSize(); i++) {
			steps.add(node.getStateAt(i));
		}
		return steps;
	}

	private int answered;
	private int impossible;
	private int exact;
	/** exact, where the plain network only says approximate */
	private int better;
	private double largest;

	private void compare(String node, String entity) throws Exception {
		String name = node + "__" + entity;
		String about = description + "\nquestion: " + name;
		Result result;
		try {
			result = HeadlessMebn.query(new HeadlessMebn.Model(mebn, null, "", ""), null, findings(), Collections.singletonList(new Question(node, entity)),
					new Options().nodeTables(true));
		} catch (HeadlessMebn.HeadlessMebnException e) {
			assertEquals(about + "\n" + e, HeadlessMebn.ErrorCode.IMPOSSIBLE_EVIDENCE, e.getCode());
			try {
				new Reference(plain.keySet(), null);
			} catch (ImpossibleEvidenceException expected) {
				impossible++;
				return;
			}
			throw new AssertionError(about + "\nonly MEBN finds this impossible", e);
		}
		Answer answer = result.getAnswers().get(0);
		if (plain.get(name).number != null && observed.containsKey(name)) {
			assertEquals(about, Double.parseDouble(observed.get(name)), answer.getAverage(), 0);
			answered++;
			return;
		}
		Reference reference;
		try {
			reference = new Reference(modelNodes(result), null);
		} catch (RuntimeException e) {
			throw new AssertionError(about, e);
		}
		ProbabilisticNode expected = reference.nodes.get(name);
		double[] beliefs = reference.evidence.beliefs(expected);
		assertEquals(about, beliefs.length, answer.getStates().size());
		for (int i = 0; i < beliefs.length; i++) {
			double found;
			if (plain.get(name).number == null) {
				found = answer.getMarginal(expected.getStateAt(i));
			} else {
				found = answer.getMarginals()[i];
				String[] ends = expected.getStateAt(i).split("\\.\\.");
				String[] foundEnds = answer.getStates().get(i).split("\\.\\.");
				for (int j = 0; j < ends.length; j++) { // the last digit depends on the order of a sum
					if (!ends[j].equals(foundEnds[j])) {
						assertEquals(about + "\nsteps " + answer.getStates() + "\nand " + stepsOf(expected),
								Double.parseDouble(ends[j]), Double.parseDouble(foundEnds[j]), 1e-9);
					}
				}
			}
			largest = Math.max(largest, Math.abs(beliefs[i] - found));
			assertEquals(about + "\nstate " + expected.getStateAt(i), beliefs[i], found, 2e-5);
		}
		AnswerPrecision label = reference.evidence.precision(expected);
		if (plain.get(name).number != null) {
			NumericSummary summary = reference.evidence.summary(expected);
			label = summary.getPrecision();
			assertEquals(about, summary.average(), answer.getAverage(), 2e-3);
			assertEquals(about, summary.between(.9)[0].getValue(), answer.getNineOfTen()[0], 5e-3);
		}
		boolean exactly = !"approximate".equals(answer.getLabel()); // null in a network without a number
		assertEquals(about, exactly, answer.getLabelReason() == null);
		if (label.isExact()) {
			assertTrue(about + "\n" + answer.getLabelReason(), exactly);
		} else if (exactly) {
			// an observed number has decided what the plain network still calculates with the steps of another one: finer steps change nothing
			Reference fine = new Reference(modelNodes(result), name);
			double[] finer = fine.evidence.beliefs(fine.nodes.get(name));
			assertArrayEquals(about + "\n" + label, beliefs, finer, 2e-5);
			better++;
		}
		answered++;
		exact += exactly ? 1 : 0;
	}

	@Test
	public void sameAnswersAsWithAllNumbersAsParents() throws Exception {
		int models = Integer.getInteger("unbbayes.test.models", Boolean.getBoolean("unbbayes.test.full") ? 300 : 60); // all of them at night;
		for (int seed = 0; seed < models; seed++) {
			random = new Random(seed);
			whole = random.nextBoolean();
			build();
			description = "seed " + seed + "\n" + description;
			if (seed % 5 > 0) {
				observe();
			}
			compare("Alarm", "G1");
			compare("Amount", "G1");
			compare("Level", "T1");
			compare("Active", "T2");
		}
		System.out.println(answered + " answers (" + exact + " exact, " + better + " of them only in MEBN), " + impossible + " impossible, largest difference " + largest);
		assertTrue(answered + ", " + exact, answered > 3 * models && exact > models / 4 && answered - exact > models / 4);
	}
}
