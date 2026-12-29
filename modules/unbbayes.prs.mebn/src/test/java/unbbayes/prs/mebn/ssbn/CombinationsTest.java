package unbbayes.prs.mebn.ssbn;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

import org.junit.Test;

import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.compiler.lpd.Lpd2Compiler;
import unbbayes.prs.mebn.compiler.lpd.LpdDiagnostic;
import unbbayes.prs.mebn.ssbn.HeadlessMebn.Options;
import unbbayes.prs.mebn.ssbn.HeadlessMebn.Question;
import unbbayes.prs.mebn.ssbn.HeadlessMebn.Result;

/** A table that asks about two variables only counts the entities that belong together (#4192): a flight with its own crew. */
public class CombinationsTest extends NumberTestModel {

	private static final double YES = .9, NO = .2;

	private static String lpd2(String condition) {
		return "lpd2 case { " + condition + " -> { true: 0.9, false: 0.1 }; else -> { true: 0.2, false: 0.8 } }";
	}

	private static String old(String condition) {
		return "if " + condition + " [ true = 0.9, false = 0.1 ] else [ true = 0.2, false = 0.8 ]";
	}

	private static String[] names(String letter, int count) {
		String[] out = new String[count];
		for (int i = 0; i < count; i++) {
			out[i] = letter + (i + 1);
		}
		return out;
	}

	/** Busy(a) reads Loaded(f) of the flights to a, and Senior(c) of their crews. */
	private ResidentNode model(String script, int flights, int crews) throws Exception {
		clear();
		type("Airport", "A1", "A2");
		type("Flight", names("F", flights));
		type("Crew", names("C", crews));
		mfrag("Goal_MFrag", "g:Flight").entity("Goal", "Airport", "g");
		mfrag("Team_MFrag", "h:Flight").entity("Team", "Crew", "h");
		mfrag("Loaded_MFrag", "l:Flight").bool("Loaded", "l").setTableFunction("lpd2 { true: 0.5, false: 0.5 }");
		mfrag("Senior_MFrag", "r:Crew").bool("Senior", "r").setTableFunction("lpd2 { true: 0.5, false: 0.5 }");
		MFragOf busy = mfrag("Busy_MFrag", "a:Airport", "f:Flight", "c:Crew");
		ResidentNode node = busy.bool("Busy", "a");
		node.setTableFunction(script);
		busy.input("Loaded", "f");
		busy.input("Senior", "c");
		busy.link("a", "Goal", "f");
		busy.link("c", "Team", "f");
		return node;
	}

	/** F1 is loaded and F2 isn't; C1 is senior and C2 isn't. */
	private double ask(String script, String crewOf1, String crewOf2) throws Exception {
		model(script, 2, 2);
		find("Goal", "A1", "F1");
		find("Goal", "A1", "F2");
		find("Team", crewOf1, "F1");
		find("Team", crewOf2, "F2");
		find("Loaded", "true", "F1");
		find("Loaded", "false", "F2");
		find("Senior", "true", "C1");
		find("Senior", "false", "C2");
		Result result = run("Busy", "A1");
		assertEquals(script, "[]", result.getWarnings().toString());
		return result.getAnswers().get(0).getMarginal("true");
	}

	@Test
	public void theFiveAnswersOfTheDecision() throws Exception {
		for (String any : new String[] { lpd2("any { f, c : Loaded(f) and Senior(c) }"), old("any f.c have ( Loaded = true & Senior = true )") }) {
			assertEquals(any, NO, ask(any, "C2", "C1"), 1e-6);
			assertEquals(any, YES, ask(any, "C1", "C2"), 1e-6);
		}
		assertEquals(YES, ask(lpd2("count { f, c : Loaded(f) or Senior(c) } = 2"), "C2", "C1"), 1e-6);
		assertEquals(.4, ask("if any f.c have ( Loaded = true | Senior = true ) [ true = CARDINALITY(f.c) / 5, false = 1 - CARDINALITY(f.c) / 5 ] else [ true = 1, false = 0 ]",
				"C2", "C1"), 1e-6);
		for (String all : new String[] { lpd2("all { f, c : Loaded(f) or Senior(c) }"), old("all f.c have ( Loaded = true | Senior = true )") }) {
			assertEquals(all, YES, ask(all, "C2", "C1"), 1e-6);
			assertEquals(all, NO, ask(all, "C1", "C2"), 1e-6);
		}
		assertEquals(YES, ask(lpd2("any { f : Loaded(f) } and any { c : Senior(c) }"), "C2", "C1"), 1e-6);
	}

	@Test
	public void aSetInsideASetTakesWhatFitsTheOneAroundIt() throws Exception {
		assertEquals(NO, ask(lpd2("any { f : Loaded(f) and any { c : Senior(c) } }"), "C2", "C1"), 1e-6);
		assertEquals(YES, ask(lpd2("any { f : Loaded(f) and any { c : Senior(c) } }"), "C1", "C2"), 1e-6);
		assertEquals(YES, ask(lpd2("count { f : count { c : Senior(c) } = 1 } = 1"), "C1", "C2"), 1e-6);
	}

	@Test
	public void aCrewOfTwoFlightsIsOneCrewButTwoPairs() throws Exception {
		assertEquals(YES, ask(lpd2("count { c : Senior(c) } = 1"), "C1", "C1"), 1e-6);
		assertEquals(YES, ask(lpd2("count { f, c : Senior(c) } = 2"), "C1", "C1"), 1e-6);
	}

	@Test
	public void aLetIsWorkedOutWhereItStands() throws Exception {
		String script = "lpd2 let n = count { c : Senior(c) }; case { any { f : Loaded(f) and n = 1 } -> { true: 0.9, false: 0.1 }; else -> { true: 0.2, false: 0.8 } }";
		assertEquals("n counts all crews", YES, ask(script, "C2", "C1"), 1e-6);
	}

	@Test
	public void aVariableOfTheScriptHasNoConditionToMeet() throws Exception {
		assertEquals(YES, ask(lpd2("any { f, x in Crew : Loaded(f) and Senior(x) }"), "C2", "C1"), 1e-6);
	}

	/** C3 isn't at this airport, so Senior(C3) isn't a parent. What the guide says about the old meaning has to hold then too. */
	@Test
	public void theOldMeaningCanStillBeWritten() throws Exception {
		for (String script : new String[] { lpd2("any { f, x in Crew : Loaded(f) and Senior(x) }"), lpd2("any { f : Loaded(f) } and any { c : Senior(c) }") }) {
			model(script, 3, 3);
			for (int i = 1; i <= 3; i++) {
				find("Goal", i == 3 ? "A2" : "A1", "F" + i);
				find("Loaded", String.valueOf(i == 1), "F" + i);
				find("Senior", String.valueOf(i == 1), "C" + i);
			}
			find("Team", "C2", "F1");
			find("Team", "C1", "F2");
			find("Team", "C3", "F3");
			Result result = run("Busy", "A1");
			assertEquals(script, YES, result.getAnswers().get(0).getMarginal("true"), 1e-6);
			assertEquals(script, "[]", result.getWarnings().toString());
		}
	}

	/** The MFrag has a third variable, with a parent of its own, and no condition says anything about it. */
	@Test
	public void anotherVariableChangesNothing() throws Exception {
		for (String any : new String[] { lpd2("any { f, c : Loaded(f) and Senior(c) }"), old("any f.c have ( Loaded = true & Senior = true )") }) {
			for (boolean belongs : new boolean[] { false, true }) {
				clear();
				type("Airport", "A1");
				type("Flight", "F1", "F2");
				type("Crew", "C1", "C2");
				type("Weather", "W1", "W2");
				mfrag("Goal_MFrag", "g:Flight").entity("Goal", "Airport", "g");
				mfrag("Team_MFrag", "h:Flight").entity("Team", "Crew", "h");
				mfrag("Loaded_MFrag", "l:Flight").bool("Loaded", "l").setTableFunction("lpd2 { true: 0.5, false: 0.5 }");
				mfrag("Senior_MFrag", "r:Crew").bool("Senior", "r").setTableFunction("lpd2 { true: 0.5, false: 0.5 }");
				mfrag("Bad_MFrag", "v:Weather").bool("Bad", "v").setTableFunction("lpd2 { true: 0.5, false: 0.5 }");
				MFragOf busy = mfrag("Busy_MFrag", "a:Airport", "f:Flight", "c:Crew", "w:Weather");
				busy.bool("Busy", "a").setTableFunction(any);
				busy.input("Loaded", "f");
				busy.input("Senior", "c");
				busy.input("Bad", "w");
				busy.link("a", "Goal", "f");
				busy.link("c", "Team", "f");
				find("Goal", "A1", "F1");
				find("Goal", "A1", "F2");
				find("Team", belongs ? "C1" : "C2", "F1");
				find("Team", belongs ? "C2" : "C1", "F2");
				find("Loaded", "true", "F1");
				find("Loaded", "false", "F2");
				find("Senior", "true", "C1");
				find("Senior", "false", "C2");
				assertEquals(any + belongs, belongs ? YES : NO, ask("Busy", "A1").getMarginal("true"), 1e-6);
			}
		}
	}

	@Test
	public void entitiesAreTheSameInAnyCase() throws Exception {
		for (String any : new String[] { lpd2("any { f, c : Loaded(f) and Senior(c) }"), old("any f.c have ( Loaded = true & Senior = true )") }) {
			assertEquals(any, YES, ask(any, "c1", "c2"), 1e-6);
		}
	}

	@Test
	public void theCheckWarnsOfAVariableThatNoParentHas() throws Exception {
		ResidentNode node = model(lpd2("any { f, c : Senior(c) }"), 2, 2);
		assertTrue(Lpd2Compiler.check(node.getTableFunction(), node).getWarnings().isEmpty());
		node.getParentInputNodesList().get(0).delete(); // Loaded(f)
		List<LpdDiagnostic> warnings = Lpd2Compiler.check(node.getTableFunction(), node).getWarnings();
		assertEquals(warnings.toString(), 1, warnings.size());
		assertEquals(LpdDiagnostic.Code.EMPTY_SET, warnings.get(0).getCode());
		assertTrue(warnings.toString(), warnings.toString().contains("no parent has 'f'"));
		assertTrue(Lpd2Compiler.check(lpd2("any { c : Senior(c) }"), node).getWarnings().isEmpty());
	}

	/** Which crew a flight has depends on the plan, and nobody knows the plan: the parents are the same in both, but not who belongs to whom. */
	@Test
	public void anUnknownLinkStaysIfItOnlyChangesWhoBelongsToWhom() throws Exception {
		String[] scripts = { lpd2("any { f, c : Loaded(f) and Senior(c) }"), old("any f.c have ( Loaded = true & Senior = true )"),
				lpd2("any { f : Loaded(f) } and any { c : Senior(c) }") };
		double[] expected = { .25 * YES + .75 * NO, .25 * YES + .75 * NO, YES };
		for (int i = 0; i < scripts.length; i++) {
			clear();
			type("Flight", "F1", "F2");
			type("Crew", "C1", "C2");
			type("Plan", "P1", "P2");
			type("Day", "D1");
			mfrag("Plan_MFrag", "d:Day").entity("PlanOf", "Plan", "d").setTableFunction("lpd2 { P1: 0.25, P2: 0.75 }");
			mfrag("Team_MFrag", "h:Flight", "q:Plan").entity("Team", "Crew", "h", "q");
			mfrag("Loaded_MFrag", "l:Flight").bool("Loaded", "l").setTableFunction("lpd2 { true: 0.5, false: 0.5 }");
			mfrag("Senior_MFrag", "r:Crew").bool("Senior", "r").setTableFunction("lpd2 { true: 0.5, false: 0.5 }");
			MFragOf busy = mfrag("Busy_MFrag", "s:Day", "p:Plan", "f:Flight", "c:Crew");
			busy.bool("Busy", "s").setTableFunction(scripts[i]);
			busy.input("Loaded", "f");
			busy.input("Senior", "c");
			busy.link("p", "PlanOf", "s");
			busy.link("c", "Team", "f", "p");
			find("Team", "C1", "F1", "P1");
			find("Team", "C2", "F2", "P1");
			find("Team", "C2", "F1", "P2");
			find("Team", "C1", "F2", "P2");
			find("Loaded", "true", "F1");
			find("Loaded", "false", "F2");
			find("Senior", "true", "C1");
			find("Senior", "false", "C2");
			Result result = HeadlessMebn.query(new HeadlessMebn.Model(mebn, null, "", ""), null, findings(), Collections.singletonList(new Question("Busy", "D1")),
					new Options().nodeTables(true));
			assertEquals(scripts[i], expected[i], result.getAnswers().get(0).getMarginal("true"), 1e-6);
			assertEquals("a set with one variable needs no link: " + scripts[i], i < 2,
					result.getNodeTables().containsKey("PlanOf__D1"));
		}
	}

	/** Random flights, crews and scripts, compared with a count that this test does without MEBN. */
	@Test
	public void randomModelsAgreeWithACountWithoutMebn() throws Exception {
		Random random = new Random(4192);
		int differs = 0;
		for (int round = 0; round < 60; round++) {
			int flights = 2 + random.nextInt(3), crews = 2 + random.nextInt(2), limit = random.nextInt(3);
			int[] goal = new int[flights], team = new int[flights];
			boolean[] loaded = new boolean[flights], senior = new boolean[crews];
			for (int i = 0; i < flights; i++) {
				goal[i] = i == 0 ? 0 : random.nextInt(2);
				team[i] = random.nextInt(crews);
				loaded[i] = random.nextBoolean();
			}
			for (int i = 0; i < crews; i++) {
				senior[i] = random.nextBoolean();
			}
			int both = 0, either = 0, here = 0, allPairs = 0;
			boolean[] isCrewHere = new boolean[crews];
			for (int i = 0; i < flights; i++) {
				isCrewHere[team[i]] |= goal[i] == 0;
			}
			for (int i = 0; i < flights; i++) {
				if (goal[i] == 0) {
					here++;
					both += loaded[i] && senior[team[i]] ? 1 : 0;
					either += loaded[i] || senior[team[i]] ? 1 : 0;
					for (int j = 0; j < crews; j++) {
						allPairs += isCrewHere[j] && loaded[i] && senior[j] ? 1 : 0;
					}
				}
			}
			differs += both != allPairs ? 1 : 0;
			Map<String, Boolean> scripts = new LinkedHashMap<String, Boolean>();
			scripts.put(lpd2("any { f, c : Loaded(f) and Senior(c) }"), both > 0);
			scripts.put(lpd2("any { f : Loaded(f) and any { c : Senior(c) } }"), both > 0);
			scripts.put(lpd2("any { c : Senior(c) and any { f : Loaded(f) } }"), both > 0);
			scripts.put(lpd2("all { f, c : Loaded(f) or Senior(c) }"), either == here);
			scripts.put(lpd2("count { f, c : Loaded(f) and Senior(c) } > " + limit), both > limit);
			scripts.put(lpd2("count { f, c : Senior(c) or Loaded(f) } > " + limit), either > limit);
			scripts.put(lpd2("sum { f, c where Loaded(f) and Senior(c) : 1 } > " + limit), both > limit);
			scripts.put(old("any f.c have ( Loaded = true & Senior = true )"), both > 0);
			scripts.put(old("any c.f have ( Senior = true & Loaded = true )"), both > 0);
			scripts.put(old("all f.c have ( Loaded = true | Senior = true )"), either == here);
			for (Map.Entry<String, Boolean> script : scripts.entrySet()) {
				model(script.getKey(), flights, crews);
				List<String> model = new ArrayList<String>();
				for (int i = 0; i < flights; i++) {
					find("Goal", "A" + (goal[i] + 1), "F" + (i + 1));
					find("Team", "C" + (team[i] + 1), "F" + (i + 1));
					find("Loaded", String.valueOf(loaded[i]), "F" + (i + 1));
					model.add("F" + (i + 1) + " to A" + (goal[i] + 1) + " with C" + (team[i] + 1) + (loaded[i] ? " loaded" : ""));
				}
				for (int i = 0; i < crews; i++) {
					find("Senior", String.valueOf(senior[i]), "C" + (i + 1));
					model.add("C" + (i + 1) + (senior[i] ? " senior" : ""));
				}
				assertEquals(round + ": " + script.getKey() + " " + model, script.getValue() ? YES : NO, ask("Busy", "A1").getMarginal("true"), 1e-6);
			}
		}
		assertTrue("models in which the old rule counts something else: " + differs, differs >= 10);
	}
}
