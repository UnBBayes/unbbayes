package unbbayes.prs.mebn.ssbn;

import static org.junit.Assert.assertEquals;

import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;

import org.junit.Test;

import unbbayes.prs.mebn.ssbn.HeadlessMebn.Finding;
import unbbayes.prs.mebn.ssbn.HeadlessMebn.Model;
import unbbayes.prs.mebn.ssbn.HeadlessMebn.Options;
import unbbayes.prs.mebn.ssbn.HeadlessMebn.Question;
import unbbayes.prs.mebn.ssbn.HeadlessMebn.Result;

/**
 * All links are known, and a question is about a later time step (#4199). The steps before need the parents that the conditions give at their own time.
 * They lost these parents, unless they were asked for too.
 */
public class StepsBeforeTest extends NumberTestModel {

	private static final String LPD2 = "lpd2 case { any { r : Rough(r) } -> { true: 0.8, rest }; any { p : Slow(x, p) } -> { true: 0.6, rest }; else -> { true: 0.1, rest } }";
	private static final String OLD = "if any r have ( Rough = true ) [ true = 0.8, false = 0.2, absurd = 0 ] else if any p have ( Slow = true ) [ true = 0.6, false = 0.4, absurd = 0 ]"
			+ " else [ true = 0.1, false = 0.9, absurd = 0 ]";

	/** Obj1 is in Rgn2 at T0 and in Rgn1 at T1. */
	@Test
	public void theAnswerDoesNotDependOnWhatElseIsAsked() throws Exception {
		String file = "examples/mebn/VehicleIdentification/VehicleIdentification_extended";
		List<Finding> findings = Arrays.asList(new Finding("ReportedObject", new String[] { "Rpt2" }, "Obj1"), new Finding("ReportedRegion", new String[] { "Rpt2" }, "Rgn1"),
				new Finding("Location", new String[] { "Obj2", "T0" }, "Rgn1"), new Finding("Location", new String[] { "Obj2", "T1" }, "Rgn2"));
		Question report = new Question("MTI", "Rpt1", "T1");
		for (List<Question> questions : Arrays.asList(Arrays.asList(report), Arrays.asList(report, new Question("Speed", "Obj1", "T0")), Arrays.asList(report, new Question("MTI", "Rpt1", "T0")))) {
			for (boolean prune : new boolean[] { true, false }) {
				Result result = HeadlessMebn.query(HeadlessMebn.load(new File(file + ".ubf"), new File(file + ".plm")), findings, questions, new Options().prune(prune));
				assertEquals(0.019124, result.getAnswers().get(0).getMarginal("Fast"), 1e-6);
			}
		}
	}

	/** Nothing has to move: ST3 is in Z1 all the time. */
	@Test
	public void everyStepHasTheStarshipInTheZone() throws Exception {
		String directory = "examples/mebn/StarTrek/";
		Result result = HeadlessMebn.query(HeadlessMebn.load(new File(directory + "StarTrek.ubf"), new File(directory + "KnowledgeBase_Situation1.plm")),
				Arrays.asList(new Finding("StarshipZone", new String[] { "ST0" }, "Z0")), Arrays.asList(new Question("ZoneMD", "Z1", "T3")), new Options().nodeTables(true));
		for (int step = 1; step <= 3; step++) {
			assertEquals("[ZoneMD__Z1_T" + step + ", CloakMode__st3, ZoneMD__Z1_T" + (step - 1) + ", ZoneNature__Z1]",
					result.getNodeTables().get("ZoneMD__Z1_T" + step).getVariables().toString());
		}
	}

	private void model(String script, int things, int steps) throws Exception {
		clear();
		type("Region", "R1", "R2");
		type("Thing", things == 1 ? new String[] { "X1" } : new String[] { "X1", "X2" });
		ordered("TimeStep", Arrays.copyOf(new String[] { "T0", "T1", "T2" }, steps));
		mfrag("Rough_MFrag", "q:Region").bool("Rough", "q").setTableFunction("lpd2 { true: 0.3, rest }");
		mfrag("At_MFrag", "y:Thing", "u:TimeStep").entity("At", "Region", "y", "u");
		MFragOf slow = mfrag("Slow_MFrag", "x:Thing", "t:TimeStep", "p:TimeStep", "r:Region");
		slow.bool("Slow", "x", "t").setTableFunction(script);
		slow.input("Rough", "r");
		slow.input("Slow", "x", "p");
		slow.link("r", "At", "x", "t");
		MFragOf seen = mfrag("Seen_MFrag", "z:Thing", "s:TimeStep");
		seen.bool("Seen", "z", "s").setTableFunction("lpd2 case { Slow(z, s) -> { true: 0.9, rest }; else -> { true: 0.2, rest } }");
		seen.input("Slow", "z", "s");
	}

	@Test
	public void likeASumOverAllWorlds() throws Exception {
		Random random = new Random(4199);
		for (int k = 0; k < 60; k++) {
			int things = 1 + random.nextInt(2), steps = 2 + random.nextInt(2);
			model(k % 2 == 0 ? OLD : LPD2, things, steps);
			int[] at = new int[things * steps];
			Integer[] seen = new Integer[things * steps], known = new Integer[2 + things * steps]; // Rough of each region, then Slow; 0 is true
			for (int i = 0; i < at.length; i++) {
				String[] arguments = { "X" + (i / steps + 1), "T" + i % steps };
				find("At", "R" + ((at[i] = random.nextInt(2)) + 1), arguments);
				if (random.nextInt(3) == 0) {
					find("Seen", (seen[i] = random.nextInt(2)) == 0 ? "true" : "false", arguments);
				}
				if (random.nextInt(6) == 0) {
					find("Slow", (known[2 + i] = random.nextInt(2)) == 0 ? "true" : "false", arguments);
				}
			}
			if (random.nextInt(4) == 0) {
				find("Rough", (known[0] = random.nextInt(2)) == 0 ? "true" : "false", "R1");
			}
			double all = 0;
			double[] sums = new double[known.length];
			for (int world = 0; world < 1 << known.length; world++) {
				double p = 1;
				for (int i = 0; i < known.length; i++) {
					double chance = i < 2 ? 0.3 : (world >> at[i - 2] & 1) == 0 ? 0.8 : (i - 2) % steps > 0 && (world >> i - 1 & 1) == 0 ? 0.6 : 0.1;
					int is = world >> i & 1;
					p *= known[i] != null && known[i] != is ? 0 : is == 0 ? chance : 1 - chance;
					if (i >= 2 && seen[i - 2] != null) {
						p *= seen[i - 2] == 0 ? is == 0 ? 0.9 : 0.2 : is == 0 ? 0.1 : 0.8;
					}
				}
				all += p;
				for (int i = 0; i < known.length; i++) {
					sums[i] += (world >> i & 1) == 0 ? p : 0;
				}
			}
			List<Question> questions = new ArrayList<Question>();
			for (int i = 0; i < known.length; i++) {
				questions.add(i < 2 ? new Question("Rough", "R" + (i + 1)) : new Question("Slow", "X" + ((i - 2) / steps + 1), "T" + (i - 2) % steps));
			}
			for (boolean prune : new boolean[] { true, false }) {
				Result together = ask(questions, prune);
				for (int i = 0; i < known.length; i++) {
					String what = k + ", prune " + prune + ", " + questions.get(i) + ", at " + Arrays.toString(at) + ", known " + Arrays.toString(known) + ", seen " + Arrays.toString(seen);
					assertEquals(what + ", alone", sums[i] / all, ask(questions.subList(i, i + 1), prune).getAnswers().get(0).getMarginal("true"), 1e-5);
					assertEquals(what + ", together", sums[i] / all, together.getAnswers().get(i).getMarginal("true"), 1e-5);
				}
			}
		}
	}

	private Result ask(List<Question> questions, boolean prune) throws Exception {
		return HeadlessMebn.query(new Model(mebn, null, "", ""), null, findings(), questions, new Options().prune(prune));
	}
}
