package unbbayes.learning.gui.extension;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.fail;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import unbbayes.learning.api.LearningData;
import unbbayes.learning.io.LearningDataSetIO;
import unbbayes.learning.gui.page.LearnChoices;
import unbbayes.learning.api.LearningScore;
import unbbayes.learning.api.LearningMethod;
import unbbayes.learning.StructureConstraints;
import unbbayes.learning.api.LearningRequest;
import unbbayes.learning.api.LearningSettings;

/** A damaged or hand-edited settings file is refused before anything changes (#3137). */
public class DamagedSettingsTest {

	@Rule
	public final TemporaryFolder folder = new TemporaryFolder();

	@Test
	public void aDamagedFileIsRefused() throws Exception {
		File rows = folder.newFile("rows.txt");
		Files.write(rows.toPath(), Arrays.asList("a b c", "x x x", "y y y"), StandardCharsets.UTF_8);
		LearningData data = LearningData.read(rows);
		File file = folder.newFile("s" + LearningSettings.EXTENSION);
		LearningSettings.write(file, LearningRequest.of(data).mostParents(3).build(), "rows.txt", "2.0.0");
		List<String> whole = Files.readAllLines(file.toPath(), StandardCharsets.ISO_8859_1);
		LearningSettings.read(file).on(data); // as written it is fine

		String[][] changes = { { "method=", "method=FOO" }, { "method=", null }, { "set.MOST_PARENTS=", "set.MOST_PARENTS=many" },
				{ "set.MOST_PARENTS=", "set.MOST_PARENTS=-1" }, { "learning=", null }, { "data=", null },
				{ "variable.1=", null }, { "set.MOST_PARENTS=", "set.MOST_PARENT=1" }, { "variable.2=", null },
				{ "end=", "require.0.from=z\nrequire.0.to=a\nend=yes" } };
		for (String[] change : changes) {
			List<String> lines = new ArrayList<String>();
			for (String line : whole) {
				if (!line.startsWith(change[0])) {
					lines.add(line);
				} else if (change[1] != null) {
					lines.add(change[1]);
				}
			}
			Files.write(file.toPath(), lines, StandardCharsets.ISO_8859_1);
			try {
				LearningSettings.read(file).on(data);
				fail(Arrays.toString(change));
			} catch (IOException | RuntimeException e) {
				// refused
			}
		}
	}

	@Test
	public void dataWithoutTheCountColumnSayWhichColumnIsMissing() throws Exception {
		File counted = folder.newFile("counted.txt");
		Files.write(counted.toPath(), Arrays.asList("a b n", "x x 2", "y y 3"), StandardCharsets.UTF_8);
		File file = folder.newFile("c" + LearningSettings.EXTENSION);
		LearningSettings.write(file,
				LearningRequest.of(LearningData.from(counted).countColumn("n").read()).build(), "counted.txt", "2.0.0");
		File other = folder.newFile("other.txt");
		Files.write(other.toPath(), Arrays.asList("a b", "x x", "y y"), StandardCharsets.UTF_8);

		assertEquals("n", LearningPageModule.missingColumn(LearningSettings.read(file), other));
		assertNull(LearningPageModule.missingColumn(LearningSettings.read(file), counted));
	}

	@Test
	public void aColumnThatOnlyTheKnowledgeNamesIsMissed() throws Exception {
		File rows = folder.newFile("rows.txt");
		Files.write(rows.toPath(), Arrays.asList("a b c", "x x x", "y y y"), StandardCharsets.UTF_8);
		File file = folder.newFile("k" + LearningSettings.EXTENSION);
		LearningSettings.write(file, LearningRequest.of(LearningData.read(rows)).variables(Arrays.asList("a", "b"))
				.knowledge(new StructureConstraints().forbid("c", "a")).build(), "rows.txt", "2.0.0");
		File other = folder.newFile("other.txt");
		Files.write(other.toPath(), Arrays.asList("a b", "x x", "y y"), StandardCharsets.UTF_8);

		assertEquals("c", LearningPageModule.missingColumn(LearningSettings.read(file), other));
	}

	@Test
	public void whatTheWindowCannotShowIsKnown() throws Exception {
		File rows = folder.newFile("rows.txt");
		Files.write(rows.toPath(), Arrays.asList("a b", "x x", "y y"), StandardCharsets.UTF_8);
		LearningData data = LearningData.read(rows);

		assertTrue(LearnChoices.canShow(LearningRequest.of(data).build()));
		assertFalse(LearnChoices.canShow(LearningRequest.of(data).mostParents("a", 1).build()));
		assertFalse(LearnChoices.canShow(
				LearningRequest.of(data).method(LearningMethod.K2).score(LearningScore.K2).build()));
	}

	@Test
	public void theClassicWindowDoesNotTakeASettingsFile() throws Exception {
		File file = folder.newFile("s" + LearningSettings.EXTENSION);
		String before = System.getProperty("unbbayes.window");
		try {
			System.setProperty("unbbayes.window", "classic");
			assertFalse(new LearningDataSetIO().supports(file, true));
		} finally {
			if (before == null) {
				System.clearProperty("unbbayes.window");
			} else {
				System.setProperty("unbbayes.window", before);
			}
		}
	}
}
