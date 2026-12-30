package unbbayes.prs.mebn.golden;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Map;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.junit.runners.Parameterized;
import org.junit.runners.Parameterized.Parameters;

import unbbayes.prs.mebn.ssbn.CountingChains;
import unbbayes.prs.mebn.ssbn.HeadlessMebn;
import unbbayes.prs.mebn.ssbn.HeadlessMebn.HeadlessMebnException;

/**
 * The shipped examples with counting chains (#2593): every question of a golden case is asked with a chain wherever one exists, and the
 * posterior must be that of the full tables within 1e-6, both from the calculation in logarithms (#2926). Only the cases where some
 * question gets a chain are here; all 56 were compared when the chains were connected.
 */
@RunWith(Parameterized.class)
public class CountingChainsGoldenTest {

	private static final List<String> CASES = Arrays.asList("CGU-FraudInPublicProcurement-v03", "CGU-Licitacao_Indices",
			"CGU-Procurement_Indexes", "CGU-Procurement_Indexes_EvidenceAsParent", "LahoreBombing32", "StarTrek-Situation1",
			"StarTrek-Situation5", "StarTrek_Simple_TwoSTs-HP_ST1_T1", "VehicleIdentification", "WineAndPizza",
			"module-UAVCriticalMaterialTransportation", "module-VehicleIdentification_extended");

	private final JSONObject golden;

	/** @param id the case id, for the test name; @param golden the case entry */
	public CountingChainsGoldenTest(String id, JSONObject golden) {
		this.golden = golden;
	}

	/** @return one {id, case} pair per case with a chain */
	@Parameters(name = "{0}")
	public static Collection<Object[]> cases() throws Exception {
		List<Object[]> out = new ArrayList<Object[]>();
		JSONArray cases = GoldenCases.list().getJSONArray("cases");
		for (int i = 0; i < cases.length(); i++) {
			if (CASES.contains(cases.getJSONObject(i).getString("id"))) {
				out.add(new Object[] { cases.getJSONObject(i).getString("id"), cases.getJSONObject(i) });
			}
		}
		assertEquals("a case was renamed", CASES.size(), out.size());
		return out;
	}

	/** The posteriors with chains are those of the full tables. */
	@Test
	public void chainsGiveThePosteriorsOfTheFullTables() throws Exception {
		File kb = golden.isNull("kb") || !golden.has("kb") ? null : new File(GoldenCases.REPO, golden.getString("kb"));
		HeadlessMebn.Model model = HeadlessMebn.load(new File(GoldenCases.REPO, golden.getString("model")), kb);
		Map<String, List<String>> entities = GoldenCases.entities(golden);
		int withChain = 0;
		for (String[] question : GoldenCases.questions(model.getMebn(), kb, entities, golden.optInt("perNode", GoldenCases.DEFAULT_PER_NODE),
				golden.optInt("maxQueries", GoldenCases.DEFAULT_MAX_QUERIES))) {
			HeadlessMebn.Result chains = ask(model, entities, golden.optLong("maxCells", 0L), question, "always");
			if (chains == null || !hasChain(chains)) {
				continue; // the network is that of the full tables, which MebnExampleGoldenTest checks
			}
			withChain++;
			HeadlessMebn.Result full = ask(model, entities, golden.optLong("maxCells", 0L), question, "off");
			assertTrue("off means off", !hasChain(full));
			HeadlessMebn.Answer expected = full.getAnswers().get(0);
			HeadlessMebn.Answer actual = chains.getAnswers().get(0);
			assertEquals(expected.getStates(), actual.getStates());
			String what = golden.getString("id") + " " + Arrays.toString(question);
			assertClose(what + ", in logarithms", expected.getDoubleMarginals(), actual.getDoubleMarginals());
			assertClose(what + ", in floats", expected.getMarginals(), actual.getMarginals());
		}
		assertTrue(golden.getString("id") + " has no chain any more", withChain > 0);
	}

	private static boolean hasChain(HeadlessMebn.Result result) {
		for (String node : result.getNodeTables().keySet()) {
			if (node.matches(".*__chain\\d+")) {
				return true;
			}
		}
		return false;
	}

	/** @return the result, or null if the engine cannot answer the question; that must not depend on the chains */
	private static HeadlessMebn.Result ask(HeadlessMebn.Model model, Map<String, List<String>> entities, long maxCells, String[] question,
			String mode) throws HeadlessMebnException {
		String before = System.getProperty(CountingChains.MODE_PROPERTY);
		System.setProperty(CountingChains.MODE_PROPERTY, mode);
		try {
			return HeadlessMebn.query(model, entities, null,
					Collections.singletonList(new HeadlessMebn.Question(question[0], Arrays.copyOfRange(question, 1, question.length))),
					GoldenCases.withoutFindingsCheck(new HeadlessMebn.Options().timeoutMillis(GoldenCases.QUERY_TIMEOUT_MS).maxCells(maxCells).nodeTables(true).doublePosterior(true)));
		} catch (HeadlessMebnException e) {
			if (mode.equals("always")) {
				try {
					ask(model, entities, maxCells, question, "off");
				} catch (HeadlessMebnException same) {
					assertEquals(Arrays.toString(question), same.getCode(), e.getCode());
					return null;
				}
			}
			throw e;
		} finally {
			if (before == null) {
				System.clearProperty(CountingChains.MODE_PROPERTY);
			} else {
				System.setProperty(CountingChains.MODE_PROPERTY, before);
			}
		}
	}

	/** Compares two posteriors, each divided by its own sum. */
	private static void assertClose(String what, double[] expected, double[] actual) {
		double expectedSum = 0;
		double actualSum = 0;
		for (int i = 0; i < expected.length; i++) {
			expectedSum += expected[i];
			actualSum += actual[i];
		}
		for (int i = 0; i < expected.length; i++) {
			assertEquals(what + ", state " + i, expected[i] / expectedSum, actual[i] / actualSum, GoldenCases.TOL);
		}
	}
}
