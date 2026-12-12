package unbbayes.assistant;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.util.Arrays;
import java.util.Collections;

import org.junit.Test;

/** The setup screen's choice among installed Ollama models (issue #711). */
public class LocalModelsTest {

	@Test
	public void picksTheBestInstalled() {
		assertEquals("qwen3.5:9b", LocalModels.pick(Arrays.asList("llama3.2:latest", "gemma4:12b", "qwen3.5:9b")));
		assertEquals("gemma4:12b", LocalModels.pick(Arrays.asList("llama3.2:latest", "gemma4:12b")));
		// the hands-on evaluation's best, when installed (#719)
		assertEquals("nemotron-3.5-lightning:30b",
				LocalModels.pick(Arrays.asList("qwen3.5:9b", "nemotron-3.5-lightning:30b")));
	}

	@Test
	public void latestTagAndCaseDoNotMatter() {
		assertEquals("llama3.2:latest", LocalModels.pick(Arrays.asList("mistral:7b", "llama3.2:latest")));
		assertTrue(LocalModels.matches("qwen3.5:9b", "Qwen3.5:9B"));
		assertTrue(LocalModels.matches("llama3.2", "llama3.2:3b"));
		assertTrue("a tagged entry wants that tag", !LocalModels.matches("qwen3.5:9b", "qwen3.5:27b"));
	}

	@Test
	public void unknownModelsFallBackToTheFirstAndNoneToNull() {
		assertEquals("mistral:7b", LocalModels.pick(Arrays.asList("mistral:7b", "phi4:14b")));
		assertNull(LocalModels.pick(Collections.<String>emptyList()));
		assertNull(LocalModels.pick(null));
		assertTrue(LocalModels.PREFERRED.contains(LocalModels.SUGGESTED));
	}
}
