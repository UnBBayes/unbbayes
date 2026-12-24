package unbbayes.assistant;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.IOException;
import java.time.OffsetDateTime;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;

/** When UnBBayes unloads a local model, and when it must not (issue #3203), against a small stand-in for Ollama. */
public class LoadedModelsTest {

	/** Loads a model when asked for one and keeps it for five minutes after each use, as Ollama does. */
	private static class Ollama implements Transport {
		/** The models loaded, with the time each is kept until. */
		final Map<String, OffsetDateTime> loaded = new HashMap<String, OffsetDateTime>();
		long keptMinutes = 5;
		int unloads;

		public synchronized Response send(String method, String url, Map<String, String> headers, String body, int timeoutMs)
				throws IOException {
			if (url.endsWith("/api/ps")) {
				JSONArray models = new JSONArray();
				for (Map.Entry<String, OffsetDateTime> each : loaded.entrySet()) {
					models.put(new JSONObject().put("name", each.getKey()).put("context_length", 32768)
							.put("expires_at", String.valueOf(each.getValue())));
				}
				return new Response(200, new JSONObject().put("models", models).toString());
			}
			JSONObject request = new JSONObject(body);
			if (request.has("keep_alive")) {
				unloads++;
				loaded.remove(request.getString("model"));
				return new Response(200, "{\"done\": true, \"done_reason\": \"unload\"}");
			}
			loaded.put(request.getString("model"), OffsetDateTime.now().plusMinutes(keptMinutes));
			return new Response(200, "{\"message\": {\"role\": \"assistant\", \"content\": \"Hi.\"}, \"done\": true}");
		}
	}

	private final Ollama ollama = new Ollama();
	private final LoadedModels models = new LoadedModels();
	private final AssistantSettings settings = AssistantSettings.of(Provider.OLLAMA, null);

	private ChatClient conversation() throws Exception {
		ChatClient ret = new ChatClient(settings, ollama, models);
		ask(ret);
		return ret;
	}

	private static void ask(ChatClient client) throws Exception {
		List<JSONObject> hello = Arrays.asList(new JSONObject().put("role", "user").put("content", "Hello"));
		assertEquals("Hi.", client.complete(hello, null).getText());
	}

	private void end(ChatClient client) {
		client.end();
		models.settle();
	}

	/** Our own model goes when its conversation ends, once; the next conversation loads it again. */
	@Test
	public void unloadsItsOwnModel() throws Exception {
		ChatClient client = conversation();
		ask(client);
		assertFalse(ollama.loaded.isEmpty());
		end(client);
		assertTrue(ollama.loaded.isEmpty());
		end(client);
		assertEquals(1, ollama.unloads);
		end(conversation());
		assertEquals(2, ollama.unloads);
	}

	/** The next conversation waits for the unloading, or it would take the model for somebody else's. */
	@Test
	public void theNextConversationWaitsForTheUnloading() throws Exception {
		for (int i = 0; i < 20; i++) {
			conversation().end();
		}
		models.settle();
		assertEquals(20, ollama.unloads);
	}

	/** A model that was there before is not ours. */
	@Test
	public void leavesAModelThatWasLoadedBefore() throws Exception {
		ollama.loaded.put("qwen3:8b", OffsetDateTime.now().plusMinutes(5));
		end(conversation());
		assertEquals(0, ollama.unloads);
	}

	/** Another program used the model since, which moved the time Ollama keeps it until. */
	@Test
	public void leavesAModelSomebodyElseUses() throws Exception {
		ChatClient client = conversation();
		ollama.loaded.put("qwen3:8b", OffsetDateTime.now().plusMinutes(6));
		end(client);
		assertEquals(0, ollama.unloads);
	}

	/** Another program's use between two of our requests counts too, though our second answer moves the time again. */
	@Test
	public void leavesAModelSomebodyElseUsedBetweenOurRequests() throws Exception {
		ChatClient client = conversation();
		ollama.loaded.put("qwen3:8b", OffsetDateTime.now().plusMinutes(6));
		ask(client);
		end(client);
		assertEquals(0, ollama.unloads);
	}

	/** After a pause Ollama unloaded the model: whoever loads it again owns it. */
	@Test
	public void afterAPauseTheModelBelongsToWhoLoadsItAgain() throws Exception {
		ChatClient client = conversation();
		ollama.loaded.clear();
		ask(client);
		end(client);
		assertEquals("we loaded it again", 1, ollama.unloads);

		client = conversation();
		ollama.loaded.put("qwen3:8b", OffsetDateTime.now().plusMinutes(4)); // another program did
		ask(client);
		end(client);
		assertEquals(1, ollama.unloads);
	}

	/** A second conversation that starts a while after the first one's last answer doesn't look like somebody else. */
	@Test
	public void aSecondConversationAfterAPauseIsStillOurs() throws Exception {
		ChatClient one = conversation();
		Thread.sleep(3500); // longer than the tolerance
		ChatClient two = conversation();
		end(one);
		end(two);
		assertEquals(1, ollama.unloads);
	}

	/** Two conversations at once: the model goes with the last one. */
	@Test
	public void waitsForTheLastConversation() throws Exception {
		ChatClient one = conversation();
		ChatClient two = conversation();
		end(one);
		assertEquals(0, ollama.unloads);
		end(two);
		assertEquals(1, ollama.unloads);
	}

	/** Another model in the settings ends the use of the old one. */
	@Test
	public void unloadsTheOldModelAfterAChange() throws Exception {
		ChatClient client = conversation();
		settings.setModel("qwen3.5:9b");
		ask(client);
		models.settle();
		assertEquals(java.util.Collections.singleton("qwen3.5:9b"), ollama.loaded.keySet());
	}

	/** A user who has Ollama keep its models for good, or an answer without a time: the model stays. */
	@Test
	public void leavesAModelKeptForGoodOrUnclear() throws Exception {
		ollama.keptMinutes = 60L * 24 * 365 * 200;
		end(conversation());
		ollama.loaded.clear();
		Transport silent = (method, url, headers, body, timeoutMs) -> {
			Transport.Response answer = ollama.send(method, url, headers, body, timeoutMs);
			return new Transport.Response(200, answer.getBody().replace("expires_at", "unknown"));
		};
		ollama.keptMinutes = 5;
		ChatClient client = new ChatClient(settings, silent, models);
		ask(client);
		end(client);
		assertEquals(0, ollama.unloads);
	}

	/** Only an Ollama on this computer. */
	@Test
	public void leavesAnotherComputerAlone() throws Exception {
		settings.setBaseUrl("http://192.168.1.20:11434/v1");
		end(conversation());
		assertEquals(0, ollama.unloads);
		assertTrue(LoadedModels.isThisComputer("http://127.0.0.1:11434"));
		assertTrue(LoadedModels.isThisComputer("http://[::1]:11434"));
	}

	/** Closing UnBBayes unloads what is ours, and doesn't wait for an Ollama that doesn't answer. */
	@Test
	public void closingUnloadsWithoutWaitingLong() throws Exception {
		conversation();
		models.closing();
		assertEquals(1, ollama.unloads);

		boolean[] stuck = new boolean[1];
		ChatClient client = new ChatClient(settings, (method, url, headers, body, timeoutMs) -> {
			if (stuck[0]) {
				try {
					Thread.sleep(20000);
				} catch (InterruptedException e) {
					throw new IOException(e);
				}
			}
			return ollama.send(method, url, headers, body, timeoutMs);
		}, models);
		ask(client);
		stuck[0] = true;
		long start = System.nanoTime();
		models.closing();
		long ms = (System.nanoTime() - start) / 1000000;
		assertTrue(ms + " ms", ms < LoadedModels.CLOSING_MS + 1000);
	}
}
