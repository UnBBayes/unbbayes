package unbbayes.io.mebn;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.TimeUnit;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;
import org.junit.rules.Timeout;

import unbbayes.prs.mebn.MultiEntityBayesianNetwork;

/** A .ubf file whose last line isn't finished, by a text editor or a broken copy, opens or fails, and never hangs (#3499). */
public class UbfCutOffTest {

	private static final File EXAMPLES = new File("../../examples/mebn/StarTrek");

	@Rule
	public TemporaryFolder folder = new TemporaryFolder();

	/** A loop that never ends fails here instead of stopping the whole Build. */
	@Rule
	public Timeout limit = new Timeout(60, TimeUnit.SECONDS);

	private String text;

	@Before
	public void copyTheExample() throws IOException {
		Files.copy(new File(EXAMPLES, "StarTrek.owl").toPath(), new File(folder.getRoot(), "StarTrek.owl").toPath());
		text = new String(Files.readAllBytes(new File(EXAMPLES, "StarTrek.ubf").toPath()), StandardCharsets.ISO_8859_1);
	}

	private MultiEntityBayesianNetwork open(String ubf) throws Exception {
		File file = new File(folder.getRoot(), "Cut.ubf");
		Files.write(file.toPath(), ubf.getBytes(StandardCharsets.ISO_8859_1));
		return UbfIO.getInstance().loadMebn(file);
	}

	/** @return the .ubf that the model is saved as */
	private byte[] saved(MultiEntityBayesianNetwork model) throws Exception {
		File file = new File(folder.getRoot(), "Saved.ubf");
		UbfIO.getInstance().saveMebn(file, model);
		return Files.readAllBytes(file.toPath());
	}

	@Test
	public void aFileWithoutItsLastLineBreakIsTheSameModel() throws Exception {
		String without = text.replaceAll("\\s+$", "");
		assertTrue("the last line has the steps: " + without, without.endsWith("Instances=T0,T1,T2,T3"));
		assertArrayEquals(saved(open(without + "\n")), saved(open(without)));
	}

	/** The first line of each kind, cut after its word, after the sign, inside the value and before the line break. */
	@Test
	public void aFileThatEndsInsideAnyLineOpensOrFails() throws Exception {
		Set<String> words = new LinkedHashSet<String>();
		Set<Integer> cuts = new TreeSet<Integer>();
		cuts.add(0);
		int at = 0;
		for (String line : text.split("(?<=\n)")) {
			int sign = line.indexOf('=');
			if (sign > 0 && words.add(line.substring(0, sign))) {
				int end = line.replaceAll("[\r\n]+$", "").length();
				cuts.add(at + sign);
				cuts.add(at + sign + 1);
				cuts.add(at + (sign + 1 + end) / 2);
				cuts.add(at + end);
			}
			at += line.length();
		}
		assertTrue("kinds of lines: " + words, words.contains("Color") && words.contains("Instances") && words.contains("NextEntity"));
		for (int cut : cuts) {
			try {
				assertNotNull(open(text.substring(0, cut)));
			} catch (IOException e) {
				assertNotNull("cut at " + cut, e.getMessage());
			}
		}
	}
}
