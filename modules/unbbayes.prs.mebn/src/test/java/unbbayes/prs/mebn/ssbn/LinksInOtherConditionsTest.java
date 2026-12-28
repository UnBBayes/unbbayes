package unbbayes.prs.mebn.ssbn;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Random;
import java.util.function.BiPredicate;

import org.junit.Test;

import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.ssbn.HeadlessMebn.Options;
import unbbayes.prs.mebn.ssbn.HeadlessMebn.Question;
import unbbayes.prs.mebn.ssbn.HeadlessMebn.Result;

/**
 * Unknown links together with other conditions, inside "and", "or" and "not", two at a time and one behind the other (#4173): random models are
 * asked, and each answer is compared with a sum over all cases, which this test does without MEBN.
 */
public class LinksInOtherConditionsTest extends NumberTestModel {

	private static final int AIRPORTS = 3;
	private static final String[] KINDS = { "a = Goal(f), Big(a)", "a = Goal(f), not Big(a)", "a = Goal(f) and Big(a)", "a = Goal(f) or a = Alt(f)", "a = Goal(f) or Big(a)",
			"not a = Goal(f)", "a = Goal(f), b = Alt(f)", "a = Goal(f), c = City(a)" };

	private Random random;
	/** for each node except Delay the probabilities of its states */
	private final Map<String, double[]> plain = new LinkedHashMap<String, double[]>();
	private double windy, calm, nowhere;

	private double probability() {
		return (1 + random.nextInt(9)) / 10.;
	}

	private String row(double yes) {
		return "{ true: " + yes + ", rest }";
	}

	private void bool(ResidentNode node, String... entities) throws Exception {
		double yes = probability();
		node.setTableFunction("lpd2 " + row(yes));
		for (String entity : entities) {
			plain.put(node.getName() + "__" + entity, new double[] { yes, 1 - yes });
		}
	}

	private void link(ResidentNode node, String[] states, String... entities) throws Exception {
		double[] row = new double[states.length];
		int left = 10 - states.length;
		StringBuilder table = new StringBuilder();
		for (int i = 0; i < row.length; i++) {
			int more = i == row.length - 1 ? left : random.nextInt(left + 1);
			left -= more;
			row[i] = (1 + more) / 10.;
			table.append(i == 0 ? "lpd2 { " : ", ").append(states[i]).append(": ").append(row[i]);
		}
		node.setTableFunction(table + " }");
		for (String entity : entities) {
			plain.put(node.getName() + "__" + entity, row);
		}
	}

	private String build(int kind) throws Exception {
		clear();
		plain.clear();
		String[] airports = { "A1", "A2", "A3" }, cities = { "C1", "C2" };
		type("Airport", airports);
		type("City", cities);
		type("Flight", "F1");
		bool(mfrag("Airport_MFrag", "p:Airport").bool("Windy", "p"), airports);
		bool(mfrag("Big_MFrag", "h:Airport").bool("Big", "h"), airports);
		bool(mfrag("Rain_MFrag", "r:City").bool("Rain", "r"), cities);
		link(mfrag("Goal_MFrag", "g:Flight").entity("Goal", "Airport", "g"), airports, "F1");
		link(mfrag("Alt_MFrag", "g:Flight").entity("Alt", "Airport", "g"), airports, "F1");
		link(mfrag("City_MFrag", "q:Airport").entity("City", "City", "q"), cities, airports);
		windy = probability();
		calm = probability();
		nowhere = probability();
		MFragOf flight = kind == 6 ? mfrag("Flight_MFrag", "f:Flight", "a:Airport", "b:Airport") : kind == 7 ? mfrag("Flight_MFrag", "f:Flight", "a:Airport", "c:City")
				: mfrag("Flight_MFrag", "f:Flight", "a:Airport");
		ResidentNode delay = flight.bool("Delay", "f");
		String variable = kind == 7 ? "c" : "a", cause = kind == 7 ? "Rain" : "Windy";
		flight.input(cause, variable);
		String table;
		if (kind == 6) {
			flight.input("Windy", "b");
			table = "lpd2 case { any { a : Windy(a) } -> " + row(windy) + "; any { b : Windy(b) } -> " + row(calm) + "; else -> " + row(nowhere) + " }";
		} else if (random.nextBoolean()) {
			table = "lpd2 case { any { " + variable + " : " + cause + "(" + variable + ") } -> " + row(windy) + "; any { " + variable + " : not " + cause + "(" + variable + ") } -> "
					+ row(calm) + "; else -> " + row(nowhere) + " }";
		} else {
			table = "if any " + variable + " have ( " + cause + " = true ) " + old(windy) + " else if any " + variable + " have ( " + cause + " = false ) " + old(calm) + " else "
					+ old(nowhere);
		}
		delay.setTableFunction(table);
		switch (kind) {
		case 0:
			flight.link("a", "Goal", "f");
			flight.holds("Big", "a");
			break;
		case 1:
			flight.condition(flight.not(flight.isTrue("Big", "a")));
			flight.linkReversed("a", "Goal", "f");
			break;
		case 2:
			flight.condition(flight.and(flight.isLink("a", "Goal", "f"), flight.isTrue("Big", "a")));
			break;
		case 3:
			flight.condition(flight.or(flight.isLink("a", "Goal", "f"), flight.isLink("a", "Alt", "f")));
			break;
		case 4:
			flight.condition(flight.or(flight.isLink("a", "Goal", "f"), flight.isTrue("Big", "a")));
			break;
		case 5:
			flight.condition(flight.not(flight.isLink("a", "Goal", "f")));
			break;
		case 6:
			flight.link("a", "Goal", "f");
			flight.link("b", "Alt", "f");
			break;
		default:
			flight.link("c", "City", "a");
			flight.link("a", "Goal", "f");
		}
		return table;
	}

	private static String old(double yes) {
		return "[ true = " + yes + ", false = 1 - true ]";
	}

	/** @return the probability of a delay, given all other nodes */
	private double delay(int kind, Map<String, Integer> all) {
		int goal = all.get("Goal__F1"), alt = all.get("Alt__F1");
		if (kind == 6) {
			return all.get("Windy__A" + (goal + 1)) == 0 ? windy : all.get("Windy__A" + (alt + 1)) == 0 ? calm : nowhere;
		}
		if (kind == 7) {
			return all.get("Rain__C" + (all.get("City__A" + (goal + 1)) + 1)) == 0 ? windy : calm;
		}
		BiPredicate<Integer, Boolean> fits = (a, big) -> kind == 0 || kind == 2 ? a == goal && big : kind == 1 ? a == goal && !big : kind == 3 ? a == goal || a == alt
				: kind == 4 ? a == goal || big : a != goal;
		boolean anyWindy = false, any = false;
		for (int a = 0; a < AIRPORTS; a++) {
			if (fits.test(a, all.get("Big__A" + (a + 1)) == 0)) {
				any = true;
				anyWindy |= all.get("Windy__A" + (a + 1)) == 0;
			}
		}
		return anyWindy ? windy : any ? calm : nowhere;
	}

	/** @return the probability of the first state of each node, given the findings */
	private Map<String, Double> sum(int kind, Map<String, Integer> observed) {
		Map<String, Double> out = new LinkedHashMap<String, Double>();
		double total = add(kind, observed, plain.keySet().toArray(new String[0]), 0, new LinkedHashMap<String, Integer>(), 1, out);
		out.replaceAll((node, weight) -> weight / total);
		return out;
	}

	private double add(int kind, Map<String, Integer> observed, String[] names, int next, Map<String, Integer> all, double weight, Map<String, Double> out) {
		double total = 0;
		if (next == names.length) {
			double yes = delay(kind, all);
			total = weight * (!observed.containsKey("Delay__F1") ? 1 : observed.get("Delay__F1") == 0 ? yes : 1 - yes);
			out.merge("Delay__F1", !observed.containsKey("Delay__F1") || observed.get("Delay__F1") == 0 ? weight * yes : 0, Double::sum);
			for (String name : names) {
				out.merge(name, all.get(name) == 0 ? total : 0, Double::sum);
			}
			return total;
		}
		double[] row = plain.get(names[next]);
		for (int state = 0; state < row.length; state++) {
			if (!observed.containsKey(names[next]) || observed.get(names[next]) == state) {
				all.put(names[next], state);
				total += add(kind, observed, names, next + 1, all, weight * row[state], out);
			}
		}
		return total;
	}

	@Test
	public void eachAnswerIsRight() throws Exception {
		int models = Integer.getInteger("unbbayes.test.models", Boolean.getBoolean("unbbayes.test.full") ? 400 : 40), answers = 0, different = 0;
		for (int seed = 0; seed < models; seed++) {
			random = new Random(seed);
			int kind = seed % KINDS.length;
			String table = build(kind);
			Map<String, Integer> observed = new LinkedHashMap<String, Integer>();
			for (String name : plain.keySet()) {
				boolean link = name.startsWith("Goal") || name.startsWith("Alt") || name.startsWith("City");
				// MEBN counts a condition such as Big(a) as false if nobody observed it, so here everybody knows which airports are big
				if (name.startsWith("Big") || random.nextInt(link ? 6 : 3) == 0) {
					int state = random.nextInt(plain.get(name).length);
					observed.put(name, state);
					String[] parts = name.split("__");
					find(parts[0], link ? (name.startsWith("City") ? "C" : "A") + (state + 1) : state == 0 ? "true" : "false", parts[1]);
				}
			}
			if (random.nextInt(3) == 0) {
				int state = random.nextInt(2);
				observed.put("Delay__F1", state);
				find("Delay", state == 0 ? "true" : "false", "F1");
			}
			Map<String, Double> right = sum(kind, observed);
			for (String name : new String[] { "Delay__F1", "Goal__F1", "Alt__F1", "Windy__A1", "Windy__A2", "City__A1", "Rain__C1" }) {
				if (observed.containsKey(name)) {
					continue;
				}
				String[] parts = name.split("__");
				for (boolean prune : new boolean[] { true, false }) {
					Result result = HeadlessMebn.query(new HeadlessMebn.Model(mebn, null, "", ""), null, findings(),
							Collections.singletonList(new Question(parts[0], parts[1])), new Options().prune(prune));
					double answer = result.getAnswers().get(0).getMarginal(parts[0].equals("City") ? "C1" : parts[0].equals("Goal") || parts[0].equals("Alt") ? "A1" : "true");
					assertEquals("seed " + seed + ", " + KINDS[kind] + (prune ? "" : ", not pruned") + "\n" + table + "\nfindings " + observed + "\nquestion " + name,
							right.get(name), answer, 1e-5);
					answers++;
					different += name.equals("Delay__F1") && Math.abs(right.get(name) - nowhere) > .01 ? 1 : 0;
				}
			}
		}
		assertTrue(answers + ", " + different, answers > 4 * models && different > models / 2);
	}
}
