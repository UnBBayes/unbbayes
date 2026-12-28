package unbbayes.prs.mebn.kb.powerloom;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;
import static org.junit.Assume.assumeTrue;

import java.io.File;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.TreeSet;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import edu.isi.powerloom.PLI;
import edu.isi.stella.Module;
import unbbayes.controller.mebn.ModelController;
import unbbayes.io.mebn.UbfIO;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;

/** Saving a knowledge base leaves the old file as it was if it fails, and says so (#3865). PowerLoom emptied it, without an error. */
public class SaveKnowledgeBaseTest {

	private static final File REPO = new File("../..");

	@Rule
	public final TemporaryFolder folder = new TemporaryFolder();

	private static ModelController open(File model, File kb) throws Exception {
		MultiEntityBayesianNetwork mebn = UbfIO.getInstance().loadMebn(model);
		ModelController controller = new ModelController(mebn);
		if (kb != null) {
			controller.loadFindings(controller.readFindings(kb), null); // it leaves out a line that PowerLoom refuses
		}
		return controller;
	}

	/** What the program writes is what PowerLoom writes, for every example model, with its situation and without. */
	@Test
	public void theFilesAreTheOnesThatPowerLoomWrites() throws Exception {
		JSONArray cases = new JSONObject(new String(Files.readAllBytes(new File("src/test/resources/golden/cases.json").toPath()),
				StandardCharsets.UTF_8)).getJSONArray("cases");
		TreeSet<String> done = new TreeSet<String>();
		for (int i = 0; i < cases.length(); i++) {
			JSONObject example = cases.getJSONObject(i);
			String model = example.getString("model"), kb = example.isNull("kb") ? null : example.getString("kb");
			for (String situation : kb == null ? new String[] {null} : new String[] {null, kb}) {
				if (!done.add(model + " " + situation)) {
					continue;
				}
				ModelController controller = open(new File(REPO, model), situation == null ? null : new File(REPO, situation));
				File theory = new File(folder.getRoot(), "theory.plm"), findings = new File(folder.getRoot(), "findings.plm");
				controller.saveFindings(findings); // it fills the knowledge base, too
				controller.saveGenerativeMTheory(theory);
				PowerLoomKB base = (PowerLoomKB) controller.getKnowledgeBase();
				for (boolean generative : new boolean[] {true, false}) {
					Module module = base.getModule(generative);
					File expected = new File(folder.getRoot(), "expected.plm");
					PLI.saveModule(module, expected.getAbsolutePath(), "REPLACE", null);
					String wanted = text(expected), got = text(generative ? theory : findings).replaceAll("(?s)\\R; UnBBayes name: .*", "");
					assertTrue(model, wanted.length() > 50);
					assertEquals(model + ", " + situation, wanted.trim(), got.trim());
				}
				base.destroy();
			}
		}
		assertTrue(done.toString(), done.size() > 20);
	}

	private static String text(File file) throws Exception {
		return new String(Files.readAllBytes(file.toPath()), StandardCharsets.ISO_8859_1);
	}

	/** The folder allows no new file, so the save can't be completed. */
	@Test
	public void aSaveThatFailsLeavesTheOldFileAndSaysWhy() throws Exception {
		File examples = new File("examples/mebn/StarTrek");
		ModelController controller = open(new File(examples, "StarTrek.ubf"), new File(examples, "KnowledgeBase_Situation1.plm"));
		File place = folder.newFolder("full"), old = new File(place, "mine.plm");
		byte[] before = "; what the user had\n".getBytes(StandardCharsets.UTF_8);
		Files.write(old.toPath(), before);
		assumeTrue(place.setWritable(false) && !place.canWrite()); // Windows and root can write anyway
		try {
			for (boolean generative : new boolean[] {true, false}) {
				try {
					if (generative) {
						controller.saveGenerativeMTheory(old);
					} else {
						controller.saveFindings(old);
					}
					fail("no error");
				} catch (UncheckedIOException e) {
					assertTrue(e.getMessage(), e.getMessage().contains("mine.plm"));
				}
				assertArrayEquals(before, Files.readAllBytes(old.toPath()));
				assertEquals("nothing is left beside it", 1, place.list().length);
			}
		} finally {
			place.setWritable(true);
			((PowerLoomKB) controller.getKnowledgeBase()).destroy();
		}
	}
}
