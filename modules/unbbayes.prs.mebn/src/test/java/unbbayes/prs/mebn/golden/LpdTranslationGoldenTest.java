package unbbayes.prs.mebn.golden;

import static org.junit.Assert.assertEquals;

import java.io.File;
import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.junit.runners.Parameterized;
import org.junit.runners.Parameterized.Parameters;

import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.compiler.Compiler;
import unbbayes.prs.mebn.compiler.lpd.LpdTranslation;
import unbbayes.prs.mebn.ssbn.HeadlessMebn;
import unbbayes.prs.mebn.ssbn.HeadlessMebn.HeadlessMebnException;

/**
 * The shipped examples' scripts, translated to LPD 2, give the same tables for the examples' questions (#3164). A question about a node
 * whose script was compared before, in this model or in another version of it, isn't asked, to keep the build short;
 * {@code -Dgolden.translateAll=true} asks all of them.
 */
@RunWith(Parameterized.class)
public class LpdTranslationGoldenTest {

	/** node and script of the ones that were compared */
	private static final Set<String> COMPARED = new HashSet<String>();

	private final JSONObject golden;

	/** @param id the case id, for the test name; @param golden the case entry */
	public LpdTranslationGoldenTest(String id, JSONObject golden) {
		this.golden = golden;
	}

	/** @return one {id, case} pair per case of the list */
	@Parameters(name = "{0}")
	public static Collection<Object[]> cases() throws Exception {
		return MebnExampleGoldenTest.cases();
	}

	/** Every table that a question of the case needs is the same with the translated scripts. */
	@Test
	public void theTranslationGivesTheSameTables() throws Exception {
		long start = System.nanoTime();
		File kb = golden.isNull("kb") || !golden.has("kb") ? null : new File(GoldenCases.REPO, golden.getString("kb"));
		HeadlessMebn.Model model = HeadlessMebn.load(new File(GoldenCases.REPO, golden.getString("model")), kb);
		Map<String, List<String>> entities = GoldenCases.entities(golden);
		Set<String> kept = new TreeSet<String>();
		int tables = 0;
		for (String[] q : GoldenCases.questions(model.getMebn(), kb, entities, golden.optInt("perNode", GoldenCases.DEFAULT_PER_NODE),
				golden.optInt("maxQueries", GoldenCases.DEFAULT_MAX_QUERIES))) {
			if (COMPARED.contains(key(model.getMebn().getDomainResidentNode(q[0]))) && !Boolean.getBoolean("golden.translateAll")) {
				continue;
			}
			List<LpdTranslation.Item> items;
			try {
				items = LpdTranslation.translate(model, entities, null,
						Collections.singletonList(new HeadlessMebn.Question(q[0], java.util.Arrays.copyOfRange(q, 1, q.length))),
						GoldenCases.withoutFindingsCheck(new HeadlessMebn.Options().timeoutMillis(GoldenCases.QUERY_TIMEOUT_MS).maxCells(golden.optLong("maxCells", 0L))));
			} catch (HeadlessMebnException e) {
				continue; // the example's own error, which its golden file has
			}
			for (LpdTranslation.Item item : items) {
				tables += item.getTables();
				if (item.getTables() > 0) {
					COMPARED.add(key(item.getNode()));
				}
				if (item.getScript() == null && compiles(item.getNode())) {
					kept.add(item.getNode().getName() + ": " + item.getReason());
				}
			}
		}
		System.out.println("translated case " + golden.getString("id") + ": " + tables + " tables in " + (System.nanoTime() - start) / 1000000L + " ms");
		assertEquals("valid scripts that stay", "", String.join("\n", kept));
	}

	private static String key(ResidentNode node) {
		return node.getName() + " " + node.getTableFunction();
	}

	/** ShippedScriptsTest names the examples' scripts that don't. */
	private static boolean compiles(ResidentNode node) {
		try {
			((Compiler) Compiler.getInstance(node)).parse(node.getTableFunction());
			return true;
		} catch (Exception e) {
			return false;
		}
	}
}
