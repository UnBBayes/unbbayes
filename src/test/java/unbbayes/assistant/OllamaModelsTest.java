package unbbayes.assistant;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.Arrays;

import org.junit.Test;

/** Where Ollama's models run, by its list (issue #3479). */
public class OllamaModelsTest {

	/** The second entry as Ollama 0.40.25 listed a model that runs on another server. */
	private static final String TAGS = "{\"models\": [{\"name\": \"my-cloud:latest\", \"size\": 5200000000},"
			+ "{\"name\":\"gpt-oss:120b-cloud\",\"model\":\"gpt-oss:120b-cloud\",\"remote_model\":\"gpt-oss:120b\","
			+ "\"remote_host\":\"https://ollama.com:443\",\"size\":160},"
			+ "{\"name\": \"plain-name:latest\", \"remote_host\": \"https://ollama.com:443\"}]}";

	/** By the fields, not by the name. */
	@Test
	public void theListSaysWhereAModelRuns() {
		OllamaModels models = new OllamaModels(TAGS);
		assertEquals(OllamaModels.Place.WITH_OLLAMA, models.place("my-cloud"));
		assertEquals(OllamaModels.Place.OLLAMAS_SERVERS, models.place("GPT-OSS:120b-cloud"));
		assertEquals(OllamaModels.Place.OLLAMAS_SERVERS, models.place("plain-name"));
		for (String other : new String[] { "", "gpt-oss", "gpt-oss:20b", "qwen3.5:397b-cloud" }) {
			assertEquals(other, OllamaModels.Place.UNKNOWN, models.place(other));
		}
		assertEquals(3, models.names().size());
	}

	@Test
	public void onlyModelsOnTheComputerCanBePicked() {
		assertEquals(Arrays.asList("my-cloud:latest"), new OllamaModels(TAGS).installed());
		assertTrue(new OllamaModels("{}").names().isEmpty());
	}
}
