package unbbayes.learning.gui.page;

import static org.junit.Assert.assertEquals;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Arrays;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import unbbayes.learning.api.LearningData;
import unbbayes.learning.api.LearningListener;
import unbbayes.learning.api.LearningProgress;
import unbbayes.learning.api.LearningRequest;
import unbbayes.learning.api.LearningResult;
import unbbayes.learning.api.LearningRun;

/** What <i>Save the settings\u2026</i> writes after <i>Stop here</i> (#3137). */
public class StoppedRunSettingsTest {

	@Rule
	public final TemporaryFolder folder = new TemporaryFolder();

	@Test
	public void theFileAsksForTheResamplesThatWereDone() throws Exception {
		File file = folder.newFile("rows.txt");
		Files.write(file.toPath(), Arrays.asList("a b", "x x", "y y", "x x", "y y", "x y"), StandardCharsets.UTF_8);
		LearningRun run = new LearningRun(LearningRequest.of(LearningData.read(file)).resamples(50).build());
		run.setListener(new LearningListener() {
			@Override
			public void progress(LearningProgress progress) {
				if (progress.getResamplesDone() == 3) {
					run.stopAndKeep();
				}
			}
		});

		LearningResult result = run.learn();

		assertEquals(3, result.getResamplesUsed());
		assertEquals(3, LearnStep.asDone(result).getResamples());
	}
}
