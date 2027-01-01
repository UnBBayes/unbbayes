package unbbayes.learning.gui.page;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.stream.Collectors;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import unbbayes.learning.StructureConstraints;
import unbbayes.learning.api.LearningData;
import unbbayes.learning.api.LearningMethod;
import unbbayes.learning.api.LearningRequest;
import unbbayes.learning.api.LearningScore;
import unbbayes.learning.api.LearningSetting;
import unbbayes.learning.api.LearningSettings;

/** The choices of a settings file fill the step and come out of it the same (#1304). */
public class SettingsIntoStepsTest {

	@Rule
	public final TemporaryFolder folder = new TemporaryFolder();

	@Test
	public void everyMethodGetsItsChoicesBack() throws Exception {
		File file = folder.newFile("rows.txt");
		Files.write(file.toPath(), Arrays.asList("a b c", "x x x", "y y y", "x y x"), StandardCharsets.UTF_8);
		LearningData data = LearningData.read(file);
		for (LearningMethod method : LearningMethod.values()) {
			LearningRequest.Builder builder = LearningRequest.of(data).method(method).knowledge(
					new StructureConstraints().require("a", "b").forbid("c", "a").comesBefore("b", "c"));
			if (method.getSettings().contains(LearningSetting.SCORE)) {
				builder.score(LearningScore.BIC); // the page always says which score
			}
			if (method.getSettings().contains(LearningSetting.SEED)) {
				builder.seed(7);
			}
			if (method.getSettings().contains(LearningSetting.RESAMPLES)) {
				builder.resamples(13);
			}
			if (method.getSettings().contains(LearningSetting.SHARE_TO_KEEP)) {
				builder.shareToKeep(0.55);
			}
			if (method.getSettings().contains(LearningSetting.SIGNIFICANCE)) {
				builder.significance(0.01);
			}
			if (method.getSettings().contains(LearningSetting.MOST_PARENTS)) {
				builder.mostParents(3);
			}
			if (method.getSettings().contains(LearningSetting.ORDER)) {
				builder.order(Arrays.asList("c", "a", "b")).knowledge(new StructureConstraints());
			}
			LearningRequest made = builder.build();
			LearnChoices choices = new LearnChoices();

			choices.fill(made);
			LearningRequest again = choices.applyTo(LearningRequest.of(data)).build();

			File one = folder.newFile(method.name() + ".a");
			File other = folder.newFile(method.name() + ".b");
			LearningSettings.write(one, made, "rows.txt", "1");
			LearningSettings.write(other, again, "rows.txt", "1");
			assertEquals(method.name(), Files.readAllLines(one.toPath()).stream().filter(line -> !line.startsWith("#"))
					.sorted().collect(Collectors.toList()).toString(), Files.readAllLines(other.toPath()).stream()
					.filter(line -> !line.startsWith("#")).sorted().collect(Collectors.toList()).toString());
			assertTrue(method.name(), LearningSettings.hasSameChoices(made, again));
			assertEquals(method, again.getMethod());
		}
	}
}
