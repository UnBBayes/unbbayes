package unbbayes.prs.mebn.golden;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;

/**
 * The golden test list is the example list (#1771): every MEBN example file shipped with UnBBayes has a golden case, or
 * an exclusion that names the issue that will give it one, so a new example without a test fails the build.
 *
 * <p>An example file is a UBF model ({@code *.ubf}) or a PowerLoom knowledge base ({@code *.plm}) under one of the
 * {@code roots} of {@code golden/cases.json}. A PR-OWL 2 model is shipped as a UBF next to its PR-OWL 2 ontology, so it is
 * found the same way.</p>
 */
public class MebnExampleListTest {

	/**
	 * The golden classes split the cases into parts (#2689): together the parts hold every case of {@code cases.json}, each
	 * exactly once, so splitting the class runs no case twice and drops none.
	 */
	@Test
	public void theGoldenPartsHoldEveryCaseExactlyOnce() throws Exception {
		List<String> all = new ArrayList<String>();
		JSONArray cases = GoldenCases.list().getJSONArray("cases");
		for (int i = 0; i < cases.length(); i++) {
			all.add(cases.getJSONObject(i).getString("id"));
		}
		List<String> inParts = new ArrayList<String>();
		for (int k = 1; k <= MebnExampleGoldenTest.PARTS; k++) {
			List<Object[]> part = MebnExampleGoldenTest.part(k);
			assertTrue("part " + k + " is empty", !part.isEmpty());
			for (Object[] c : part) {
				inParts.add((String) c[0]);
			}
		}
		assertEquals("every case once", all.size(), inParts.size());
		assertEquals("the same cases", new TreeSet<String>(all), new TreeSet<String>(inParts));
		assertEquals("no case twice", all.size(), new TreeSet<String>(inParts).size());
		assertEquals(MebnExampleGoldenTest.cases().size(), MebnExampleGoldenTest.part(1).size());
		assertEquals(MebnExampleGoldenPart2Test.cases().size(), MebnExampleGoldenTest.part(2).size());
	}

	/** Every example file under the roots is a case's model or knowledge base, or excluded with a reason and an issue. */
	@Test
	public void everyExampleHasACaseOrANamedExclusion() throws Exception {
		JSONObject list = GoldenCases.list();
		Set<String> found = new TreeSet<String>();
		JSONArray roots = list.getJSONArray("roots");
		for (int i = 0; i < roots.length(); i++) {
			File root = new File(GoldenCases.REPO, roots.getString(i));
			assertTrue("cases.json names the root " + root + ", which is not a folder", root.isDirectory());
			scan(root, roots.getString(i), found);
		}
		Set<String> covered = new TreeSet<String>();
		JSONArray cases = list.getJSONArray("cases");
		for (int i = 0; i < cases.length(); i++) {
			JSONObject c = cases.getJSONObject(i);
			covered.add(c.getString("model"));
			if (c.has("kb") && !c.isNull("kb")) {
				covered.add(c.getString("kb"));
			}
		}
		JSONArray excluded = list.getJSONArray("excluded");
		for (int i = 0; i < excluded.length(); i++) {
			JSONObject x = excluded.getJSONObject(i);
			assertTrue("The exclusion of " + x.getString("file") + " needs a reason and an issue (#n)",
					!x.optString("reason").isEmpty() && x.optString("issue").matches("#\\d+"));
			covered.add(x.getString("file"));
		}
		List<String> missing = new ArrayList<String>();
		for (String f : found) {
			if (!covered.contains(f)) {
				missing.add(f);
			}
		}
		assertEquals("Example files with no golden case and no exclusion in golden/cases.json"
				+ " (add a case, run with -Dgolden.regenerate=true, see docs/developer/mebn-golden-tests.md)",
				new ArrayList<String>(), missing);
		List<String> stale = new ArrayList<String>();
		for (String f : covered) {
			if (!new File(GoldenCases.REPO, f).isFile()) {
				stale.add(f);
			}
		}
		assertEquals("golden/cases.json names files that do not exist", new ArrayList<String>(), stale);
	}

	/** Every case has its expected file, every expected file has its case, and case ids are unique. */
	@Test
	public void expectedFilesMatchTheCases() throws Exception {
		Set<String> ids = new TreeSet<String>();
		JSONArray cases = GoldenCases.list().getJSONArray("cases");
		for (int i = 0; i < cases.length(); i++) {
			String id = cases.getJSONObject(i).getString("id");
			assertTrue("Case id " + id + " is used twice", ids.add(id));
		}
		Set<String> files = new TreeSet<String>();
		File[] list = GoldenCases.EXPECTED.listFiles();
		for (File f : list == null ? new File[0] : list) {
			if (f.getName().endsWith(".json")) {
				files.add(f.getName().substring(0, f.getName().length() - ".json".length()));
			}
		}
		assertEquals("Expected files (golden/expected/<id>.json) and case ids differ", ids, files);
	}

	/** Adds the repository-relative paths of the example files under a folder. */
	private static void scan(File dir, String path, Set<String> out) {
		File[] children = dir.listFiles();
		if (children == null) {
			return;
		}
		for (File f : children) {
			String p = path + "/" + f.getName();
			if (f.isDirectory()) {
				scan(f, p, out);
			} else if (f.getName().endsWith(".ubf") || f.getName().endsWith(".plm")) {
				out.add(p);
			}
		}
	}
}
