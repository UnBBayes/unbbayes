package unbbayes.prs.mebn.ssbn;

import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.function.ToDoubleFunction;

import org.junit.Test;

import unbbayes.prs.mebn.InputNode;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.ssbn.HeadlessMebn.Options;
import unbbayes.prs.mebn.ssbn.HeadlessMebn.Question;
import unbbayes.prs.mebn.ssbn.HeadlessMebn.Result;

/**
 * No wrong answer without a warning (#4172): random small models with unknown links are asked, and each answer is compared with a sum over all cases,
 * which this test does without MEBN. A warning at a right answer is allowed, but not often.
 */
public class UnknownLinksAgainstAllCasesTest extends NumberTestModel {

	/** For each node, the probability of its first state, given all others. The first states are "true" and A1. */
	private final Map<String, ToDoubleFunction<Map<String, Boolean>>> plain = new LinkedHashMap<String, ToDoubleFunction<Map<String, Boolean>>>();
	private Random random;
	private String[] flights;
	private StringBuilder description;

	private double probability() {
		return (1 + random.nextInt(9)) / 10.;
	}

	private static String row(double yes, String first) {
		return "{ " + first + ": " + yes + ", rest }";
	}

	private void table(ResidentNode node, String table) throws Exception {
		node.setTableFunction(table);
		description.append(node.getName()).append(": ").append(table).append('\n');
	}

	private void build() throws Exception {
		clear();
		plain.clear();
		description = new StringBuilder();
		flights = random.nextBoolean() ? new String[] { "F1" } : new String[] { "F1", "F2" };
		type("Airport", "A1", "A2");
		type("Flight", flights);
		double windy = probability();
		table(mfrag("Airport_MFrag", "p:Airport").bool("Windy", "p"), "lpd2 " + row(windy, "true"));
		plain.put("Windy__A1", all -> windy);
		plain.put("Windy__A2", all -> windy);
		double holiday = probability();
		table(mfrag("Cause_MFrag", "c:Flight").bool("Holiday", "c"), "lpd2 " + row(holiday, "true"));
		int goalTable = random.nextInt(3); // none, one without parents, one with a parent
		double goal = goalTable == 0 ? .5 : probability(), goalElse = goalTable < 2 ? goal : probability();
		MFragOf goals = mfrag("Goal_MFrag", "g:Flight");
		ResidentNode goalNode = goals.entity("Goal", "Airport", "g");
		if (goalTable == 1) {
			table(goalNode, "lpd2 " + row(goal, "A1"));
		} else if (goalTable == 2) {
			goals.input("Holiday", "g");
			table(goalNode, "lpd2 case { Holiday(g) -> " + row(goal, "A1") + "; else -> " + row(goalElse, "A1") + " }");
		}
		for (String flight : flights) {
			plain.put("Holiday__" + flight, all -> holiday);
			plain.put("Goal__" + flight, all -> all.get("Holiday__" + flight) ? goal : goalElse);
		}
		behind("Delay", "Flight_MFrag", random.nextBoolean());
		if (random.nextBoolean()) {
			behind("Expensive", "Cost_MFrag", random.nextBoolean());
		}
		if (random.nextBoolean()) {
			double first = probability(), second = probability();
			MFragOf reports = mfrag("Report_MFrag", "r:Flight");
			ResidentNode report = reports.bool("Report", "r");
			reports.input("Goal", "r");
			table(report, "lpd2 case { Goal(r) = A1 -> " + row(first, "true") + "; else -> " + row(second, "true") + " }");
			for (String flight : flights) {
				plain.put("Report__" + flight, all -> all.get("Goal__" + flight) ? first : second);
			}
		}
	}

	/** A node whose table needs the link, and perhaps also a cause of it. */
	private void behind(String name, String mfrag, boolean withCause) throws Exception {
		double windy = probability(), calm = probability(), onHoliday = probability();
		MFragOf fragment = mfrag(mfrag, "f:Flight", "a:Airport");
		ResidentNode node = fragment.bool(name, "f");
		InputNode wind = fragment.input("Windy", "a");
		assertTrue(wind != null);
		if (withCause) {
			fragment.input("Holiday", "f");
		}
		if (random.nextInt(3) > 0) {
			fragment.link("a", "Goal", "f");
		} else {
			fragment.linkReversed("a", "Goal", "f"); // gets another node in MEBN's network
			description.append("(reversed) ");
		}
		table(node, "lpd2 case { any { a : Windy(a) } -> " + row(windy, "true") + "; " + (withCause ? "Holiday(f) -> " + row(onHoliday, "true") + "; " : "") + "else -> "
				+ row(calm, "true") + " }");
		for (String flight : flights) {
			plain.put(name + "__" + flight, all -> all.get(all.get("Goal__" + flight) ? "Windy__A1" : "Windy__A2") ? windy
					: withCause && all.get("Holiday__" + flight) ? onHoliday : calm);
		}
	}

	/** @return the probability of the first state of each node, given the findings */
	private Map<String, Double> sum(Map<String, Boolean> observed) {
		List<String> names = new ArrayList<String>(plain.keySet());
		Map<String, Double> sums = new LinkedHashMap<String, Double>();
		double total = 0;
		for (int code = 0; code < 1 << names.size(); code++) {
			Map<String, Boolean> all = new LinkedHashMap<String, Boolean>();
			for (int i = 0; i < names.size(); i++) {
				all.put(names.get(i), (code >> i & 1) == 1);
			}
			if (!all.entrySet().containsAll(observed.entrySet())) {
				continue;
			}
			double weight = 1;
			for (String name : names) {
				double first = plain.get(name).applyAsDouble(all);
				weight *= all.get(name) ? first : 1 - first;
			}
			total += weight;
			for (String name : names) {
				if (all.get(name)) {
					sums.merge(name, weight, Double::sum);
				}
			}
		}
		for (String name : names) {
			sums.put(name, sums.getOrDefault(name, 0.) / total);
		}
		return sums;
	}

	@Test
	public void noWrongAnswerWithoutAWarning() throws Exception {
		int models = Integer.getInteger("unbbayes.test.models", Boolean.getBoolean("unbbayes.test.full") ? 600 : 60), wrong = 0, right = 0, tooMany = 0;
		for (int seed = 0; seed < models; seed++) {
			random = new Random(seed);
			build();
			Map<String, Boolean> observed = new LinkedHashMap<String, Boolean>();
			boolean links = random.nextInt(4) == 0;
			for (String name : plain.keySet()) {
				if (random.nextInt(5) < 2 && (links || !name.startsWith("Goal"))) {
					boolean first = random.nextBoolean();
					observed.put(name, first);
					String[] parts = name.split("__");
					find(parts[0], parts[0].equals("Goal") ? first ? "A1" : "A2" : "" + first, parts[1]);
				}
			}
			Map<String, Double> sums = sum(observed);
			for (String name : plain.keySet()) {
				if (observed.containsKey(name)) {
					continue;
				}
				String[] parts = name.split("__");
				for (boolean prune : new boolean[] { true, false }) {
					Result result = HeadlessMebn.query(new HeadlessMebn.Model(mebn, null, "", ""), null, findings(),
							Collections.singletonList(new Question(parts[0], parts[1])), new Options().prune(prune));
					double answer = result.getAnswers().get(0).getMarginal(parts[0].equals("Goal") ? "A1" : "true");
					String about = "seed " + seed + ", " + (prune ? "" : "not ") + "pruned\n" + description + "findings " + observed + "\nquestion " + name + ": " + answer
							+ ", right " + sums.get(name);
					if (Math.abs(answer - sums.get(name)) > 1e-5) {
						assertTrue(about, !result.getWarnings().isEmpty());
						wrong++;
					} else if (result.getWarnings().isEmpty()) {
						right++;
					} else {
						tooMany++;
					}
				}
			}
		}
		System.out.println(wrong + " wrong answers, all with a warning; " + right + " right ones without, " + tooMany + " right ones with a warning");
		assertTrue(wrong + ", " + right, wrong > models && right > models);
		// chance: both airports are alike in the findings, or two rows of a table have the same numbers. A graph can't show that
		assertTrue(tooMany + " right answers with a warning, " + right + " without", tooMany < right);
	}
}
