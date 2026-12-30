package unbbayes.prs.mebn;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;

import unbbayes.controller.mebn.ModelController;
import unbbayes.io.mebn.UbfIO;
import unbbayes.prs.mebn.kb.FindingsLoad;
import unbbayes.prs.mebn.kb.powerloom.PowerLoomKB;

/** The plug-in's {@code examples.json}: the examples <i>File &#8250; Open Example</i> lists, and the evidence that comes with each (#4741). */
public class ExamplesListTest {

	private static final File TOP = new File("examples");

	/** Eight of its nodes have no states, so no question about it can be answered. */
	private static final String NOT_LISTED = "mebn/StarTrek/StarTrek_Simple_TwoSTs.ubf";

	private static JSONArray examples() throws Exception {
		return new JSONObject(new String(Files.readAllBytes(new File(TOP, "examples.json").toPath()),
				StandardCharsets.UTF_8)).getJSONArray("examples");
	}

	/** @return the files under the examples folder with the ending, as the list writes them */
	private static Set<String> files(File folder, String ending) throws Exception {
		try (Stream<java.nio.file.Path> paths = Files.walk(folder.toPath())) {
			return paths.map(path -> TOP.toPath().relativize(path).toString().replace(File.separatorChar, '/'))
					.filter(path -> path.endsWith(ending)).collect(Collectors.toCollection(TreeSet::new));
		}
	}

	private static void assertTexts(JSONObject entry) {
		for (String key : new String[] { "name", "description" }) {
			for (String language : new String[] { "en", "pt" }) {
				assertFalse(entry.getString("file") + " " + key + " " + language,
						entry.getJSONObject(key).getString(language).trim().isEmpty());
			}
		}
	}

	@Test
	public void everyModelIsListed() throws Exception {
		Set<String> listed = new TreeSet<String>();
		JSONArray examples = examples();
		for (int i = 0; i < examples.length(); i++) {
			assertTexts(examples.getJSONObject(i));
			listed.add(examples.getJSONObject(i).getString("file"));
		}
		listed.add(NOT_LISTED);
		assertEquals(files(TOP, ".ubf"), listed);
	}

	@Test
	public void everyEvidenceFileIsListedAndLoadsWhole() throws Exception {
		JSONArray examples = examples();
		Set<String> all = new TreeSet<String>();
		for (int i = 0; i < examples.length(); i++) {
			JSONObject example = examples.getJSONObject(i);
			File model = new File(TOP, example.getString("file"));
			JSONArray sets = example.optJSONArray("evidence");
			for (int j = 0; sets != null && j < sets.length(); j++) {
				assertTexts(sets.getJSONObject(j));
				all.add(sets.getJSONObject(j).getString("file"));
				assertLoadsWhole(model, new File(TOP, sets.getJSONObject(j).getString("file")));
			}
		}
		assertEquals("every evidence file of the examples is listed", files(TOP, ".plm"), all);
	}

	/** Loads the file into the model, as a click on its name does. */
	private static void assertLoadsWhole(File file, File evidence) throws Exception {
		ModelController controller = new ModelController(new UbfIO().loadMebn(file));
		try {
			FindingsLoad load = controller.readFindings(evidence);
			assertTrue(evidence + " has nothing that differs from its model: " + load.getDifferences(),
					load.getDifferences().isEmpty());
			controller.loadFindings(load, null);
			assertEquals(evidence + " leaves no line out", new ArrayList<Object>(),
					load.getProblems().stream().filter(FindingsLoad.Problem::isLeftOut).collect(Collectors.toList()));
			assertTrue(evidence + " is read back whole: " + load.getUnread(), load.getUnread().isEmpty());
		} finally {
			if (controller.getKnowledgeBaseInUse() != null) {
				((PowerLoomKB) controller.getKnowledgeBase()).destroy(); // PowerLoom is one for the whole program
			}
		}
	}
}
