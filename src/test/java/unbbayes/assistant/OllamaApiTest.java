package unbbayes.assistant;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;

/**
 * {@link ChatClient} at Ollama's own chat address (issue #3154): how much context it asks for, the
 * translation both ways, and what has to keep working there. The answers are in the form Ollama
 * 0.40.25 gives.
 */
public class OllamaApiTest {

	private static final String DONE = "{\"message\": {\"role\": \"assistant\", \"content\": \"\"}, \"done\": true, "
			+ "\"done_reason\": \"stop\", \"prompt_eval_count\": 20}\n";
	private static final String HI = "{\"message\": {\"role\": \"assistant\", \"content\": \"Hi.\"}, \"done\": false}\n" + DONE;
	private static final String MISSING = "{\"error\": \"model 'qwen3:8b' not found\"}";
	private static final String NO_MEMORY = "{\"error\": \"llama-server process has terminated: ggml: failed to allocate buffer\"}";

	private final FakeTransport transport = new FakeTransport();

	private ChatClient client(boolean stream, String effort) {
		transport.ollama = true;
		AssistantSettings settings = AssistantSettings.of(Provider.OLLAMA, null);
		settings.setReasoningEffort(effort);
		ChatClient ret = new ChatClient(settings, transport);
		ret.setStreaming(stream);
		return ret;
	}

	private static List<JSONObject> hello() {
		return new ArrayList<JSONObject>(Arrays.asList(new JSONObject().put("role", "user").put("content", "Hello")));
	}

	/** Queues the answer of /api/ps: the default model, loaded with this context; 0 for no model loaded. */
	private FakeTransport loaded(int context) {
		JSONArray models = new JSONArray();
		if (context > 0) {
			models.put(new JSONObject().put("name", "qwen3:8b").put("context_length", context));
		}
		return transport.reply(200, new JSONObject().put("models", models).toString());
	}

	private JSONObject sent(int i) {
		return transport.requests.get(i).json();
	}

	private List<String> paths() {
		List<String> ret = new ArrayList<String>();
		for (FakeTransport.Request request : transport.requests) {
			ret.add(request.url.replace("http://localhost:11434", ""));
		}
		return ret;
	}

	/** The case of the issue: Ollama's default is 4,096 tokens. The app asks for 32,768, and looks only once. */
	@Test
	public void asksForTheContextItNeeds() throws Exception {
		ChatClient client = client(false, null);
		loaded(4096).reply(200, HI).reply(200, HI);
		assertEquals("Hi.", client.complete(hello(), null).getText());
		assertEquals("Hi.", client.complete(hello(), null).getText());
		assertEquals(Arrays.asList("/api/ps", "/api/chat", "/api/chat"), paths());
		assertEquals(32768, sent(1).getJSONObject("options").getInt("num_ctx"));
		assertEquals(32768, sent(2).getJSONObject("options").getInt("num_ctx"));
		assertFalse("a cut is refused, where Ollama can", sent(1).getBoolean("truncate"));
	}

	/** A user's larger setting stays. It is sent, because a request without a context goes back to the default. */
	@Test
	public void keepsALargerContext() throws Exception {
		ChatClient client = client(false, null);
		loaded(65536).reply(200, HI);
		client.complete(hello(), null);
		assertEquals(65536, sent(1).getJSONObject("options").getInt("num_ctx"));
	}

	/** Ollama loads the model with its own choice first, so that its fallback for little memory works. */
	@Test
	public void loadsTheModelWithoutAContextFirst() throws Exception {
		ChatClient client = client(false, null);
		loaded(0).reply(200, "{\"done\": true, \"done_reason\": \"load\"}");
		loaded(131072).reply(200, HI);
		client.complete(hello(), null);
		assertEquals(Arrays.asList("/api/ps", "/api/generate", "/api/ps", "/api/chat"), paths());
		assertFalse(sent(1).has("options"));
		assertEquals(131072, sent(3).getJSONObject("options").getInt("num_ctx"));
	}

	/** Too little memory, at either load, says what to do; and the next message looks again. */
	@Test
	public void saysThatTheModelDoesNotFit() throws Exception {
		ChatClient client = client(true, null);
		loaded(0).reply(500, NO_MEMORY); // with Ollama's own choice, which may be the user's larger one ...
		loaded(0).reply(500, NO_MEMORY); // ... and with the context asked for
		loaded(4096).reply(500, NO_MEMORY); // with the context asked for
		loaded(4096).reply(200, "{\"error\": \"failed to allocate compute buffers\"}\n"); // in a stream
		for (int i = 0; i < 3; i++) {
			try {
				client.complete(hello(), null);
				fail("no error " + i);
			} catch (ChatClient.ModelTooLargeException e) {
				assertEquals("qwen3:8b", e.getModel());
				assertEquals(32768, e.getContext());
				org.junit.Assert.assertNull("this computer", e.getComputer());
			}
		}
		loaded(32768).reply(200, HI);
		assertEquals("Hi.", client.complete(hello(), null).getText());
	}

	/** A larger context that no longer fits: once with 32,768, which stays; if that fails too, it is said. */
	@Test
	public void triesOnceWithTheContextItNeeds() throws Exception {
		ChatClient client = client(true, null);
		loaded(131072).reply(500, NO_MEMORY).reply(200, HI).reply(200, HI);
		assertEquals("Hi.", client.complete(hello(), null).getText());
		client.complete(hello(), null);
		assertEquals(131072, sent(1).getJSONObject("options").getInt("num_ctx"));
		assertEquals(32768, sent(2).getJSONObject("options").getInt("num_ctx"));
		assertEquals(32768, sent(3).getJSONObject("options").getInt("num_ctx"));

		transport.requests.clear();
		loaded(131072).reply(200, NO_MEMORY + "\n").reply(500, NO_MEMORY); // the first one inside a stream
		try {
			client(true, null).complete(hello(), null);
			fail("no error");
		} catch (ChatClient.ModelTooLargeException e) {
			assertEquals(32768, e.getContext());
		}
		assertEquals(3, transport.requests.size());
	}

	/** Out of time, with part of the model outside graphics memory: too large. While loading: slow to load. Else, just out of time. */
	@Test
	public void aModelTooSlowForLackOfMemoryIsTooLarge() throws Exception {
		String ps = "{\"models\": [{\"name\": \"qwen3:8b\", \"context_length\": 32768, \"size\": 100, \"size_vram\": %d}]}";
		for (int inside : new int[] { 60, 100 }) {
			ChatClient client = client(true, null);
			loaded(32768).timeout().reply(200, String.format(ps, inside));
			try {
				client.complete(hello(), null);
				fail("no error");
			} catch (ChatClient.ChatException e) {
				assertEquals(inside == 60, e instanceof ChatClient.ModelTooLargeException);
			}
		}
		loaded(0).timeout();
		try {
			client(true, null).complete(hello(), null);
			fail("no error");
		} catch (ChatClient.SlowLoadException e) {
			assertEquals("qwen3:8b", e.getModel());
		}
	}

	/** The second load, with the context asked for, can be the slow one: the model isn't loaded when time is up. */
	@Test
	public void aSlowSecondLoadIsSaid() throws Exception {
		ChatClient client = client(true, null);
		loaded(4096).timeout();
		loaded(0);
		try {
			client.complete(hello(), null);
			fail("no error");
		} catch (ChatClient.SlowLoadException e) {
			assertEquals("qwen3:8b", e.getModel());
		}
	}

	/** The user's own larger context doesn't fit, 32,768 does: the model is used, not called too large. */
	@Test
	public void aModelThatFitsWithTheContextItNeedsIsUsed() throws Exception {
		ChatClient client = client(false, null);
		loaded(0).reply(500, NO_MEMORY);
		loaded(0).reply(200, HI);
		assertEquals("Hi.", client.complete(hello(), null).getText());
		assertEquals(32768, sent(3).getJSONObject("options").getInt("num_ctx"));
	}

	/** A model that isn't there is said as before, and isn't taken for a missing address. */
	@Test
	public void aMissingModelIsSaid() throws Exception {
		ChatClient client = client(false, null);
		loaded(0).reply(404, MISSING);
		loaded(0).reply(404, MISSING);
		try {
			client.complete(hello(), null);
			fail("no error");
		} catch (ChatClient.ChatException e) {
			assertEquals(404, e.getStatus());
			assertTrue(e.getMessage(), e.getMessage().contains("not found"));
		}
		assertEquals("/api/chat", paths().get(3));
	}

	/** An Ollama without /api/chat, or another server at the address, gets the OpenAI-style request. */
	@Test
	public void fallsBackToTheOpenAiAddress() throws Exception {
		ChatClient client = client(false, null);
		loaded(4096).reply(404, "404 page not found").text("Hi.").text("Hi.");
		client.complete(hello(), null);
		client.complete(hello(), null);
		assertEquals(Arrays.asList("/api/ps", "/api/chat", "/v1/chat/completions", "/v1/chat/completions"), paths());
		for (String notOllama : new String[] { "{\"error\": \"Unexpected endpoint\"}", "<html>",
				"{\"models\": [\"a\"]}" }) {
			transport.requests.clear();
			transport.reply(200, notOllama).text("Hi.");
			client(false, null).complete(hello(), null);
			assertEquals(Arrays.asList("/api/ps", "/v1/chat/completions"), paths());
		}
	}

	/** Several calls in one line and over lines, with and without ids; kept in the history in today's form. */
	@Test
	public void toolCallsAndTheirResultsAreMatched() throws Exception {
		ChatClient client = client(true, null);
		loaded(32768).reply(200, "{\"message\": {\"role\": \"assistant\", \"content\": \"\", \"thinking\": \"Two nodes.\", "
				+ "\"tool_calls\": [{\"id\": \"call_a\", \"function\": {\"index\": 0, \"name\": \"add_node\", \"arguments\": {\"name\": \"A\"}}}, "
				+ "{\"id\": \"call_b\", \"function\": {\"index\": 1, \"name\": \"add_node\", \"arguments\": {\"name\": \"B\"}}}]}, \"done\": false}\n"
				+ "{\"message\": {\"role\": \"assistant\", \"content\": \"\", \"tool_calls\": [{\"function\": {\"name\": "
				+ "\"describe_network\", \"arguments\": {}}}]}, \"done\": false}\n" + DONE).reply(200, HI.replace("20", "80"));
		List<JSONObject> messages = hello();
		ChatClient.Reply reply = client.complete(messages, null);
		assertEquals(3, reply.getToolCalls().size());
		assertEquals("A", reply.getToolCalls().get(0).getArguments().getString("name"));
		assertEquals("B", reply.getToolCalls().get(1).getArguments().getString("name"));
		assertEquals("call_2", reply.getToolCalls().get(2).getId());
		JSONObject kept = reply.getMessage().getJSONArray("tool_calls").getJSONObject(1);
		assertEquals("a string, for a change of service", "{\"name\":\"B\"}", kept.getJSONObject("function").get("arguments"));

		messages.add(reply.getMessage());
		messages.add(new JSONObject().put("role", "tool").put("tool_call_id", "call_b").put("name", "add_node").put("content", "ok"));
		client.complete(messages, null);
		JSONArray again = sent(2).getJSONArray("messages");
		JSONObject call = again.getJSONObject(1).getJSONArray("tool_calls").getJSONObject(1);
		assertEquals("call_b", call.getString("id"));
		assertEquals("an object, as Ollama wants", "B", call.getJSONObject("function").getJSONObject("arguments").getString("name"));
		assertEquals("call_b", again.getJSONObject(2).getString("tool_call_id"));
		assertEquals("add_node", again.getJSONObject(2).getString("tool_name"));
	}

	/** An unreadable tool call (#1458) comes as a line after status 200 when streamed: asked again, once. */
	@Test
	public void anUnreadableToolCallIsAskedAgain() throws Exception {
		ChatClient client = client(true, null);
		loaded(32768).reply(200, "{\"error\": \"XML syntax error on line 12: element <function> closed by </parameter>\"}\n")
				.reply(200, HI);
		assertEquals("Hi.", client.complete(hello(), null).getText());
		assertEquals(1, client.getMalformedRetries());
	}

	/** A stream that closes before "done" is an error, not a short answer (#913). */
	@Test
	public void aStreamCutOffIsAnError() throws Exception {
		ChatClient client = client(true, null);
		loaded(32768).reply(200, "{\"message\": {\"role\": \"assistant\", \"content\": \"Hal\"}, \"done\": false}\n");
		try {
			client.complete(hello(), null);
			fail("half an answer was taken");
		} catch (ChatClient.ChatException e) {
			assertTrue(e.getMessage(), e.getMessage().contains("cut off"));
		}
	}

	/** An answer written only in the thinking is shown (#698). */
	@Test
	public void anAnswerInTheThinkingIsShown() throws Exception {
		ChatClient client = client(true, null);
		loaded(32768).reply(200, "{\"message\": {\"role\": \"assistant\", \"content\": \"\", \"thinking\": \"It is 5%.\"}, \"done\": false}\n" + DONE);
		assertEquals("It is 5%.", client.complete(hello(), null).getText());
	}

	/** The Thinking setting: levels only for a model that has them (gpt-oss), else on or off (qwen3). */
	@Test
	public void theThinkingSettingIsTranslated() throws Exception {
		String[][] cases = { { "none", null, "false" }, { "low", "[false, true]", "true" },
				{ "high", "[\"low\", \"medium\", \"high\"]", "high" }, { "medium", "", "medium" } };
		for (String[] c : cases) {
			transport.requests.clear();
			ChatClient client = client(false, c[0]);
			loaded(32768);
			if (c[1] != null) {
				transport.reply(200, c[1].isEmpty() ? "{}" : "{\"thinking\": {\"values\": " + c[1] + "}}");
			}
			transport.reply(200, HI);
			client.complete(hello(), null);
			assertEquals(c[0], c[2], sent(transport.requests.size() - 1).get("think").toString());
		}
		transport.requests.clear();
		ChatClient client = client(false, null);
		loaded(32768).reply(200, HI);
		client.complete(hello(), null);
		assertFalse("the model's default", sent(1).has("think"));
	}

	/** Stop ends a streamed answer after the text so far. */
	@Test
	public void stopEndsTheAnswer() throws Exception {
		ChatClient client = client(true, null);
		loaded(32768).reply(200, HI + HI);
		final StringBuilder heard = new StringBuilder();
		try {
			client.complete(hello(), null, new ChatClient.Progress() {
				public void text(String soFar) {
					heard.append(soFar);
				}

				public boolean isCancelled() {
					return heard.length() > 0;
				}
			});
			fail("not stopped");
		} catch (ChatClient.CancelledException e) {
			assertEquals("Hi.", heard.toString());
		}
	}

	/** Ollama's refusal of a request that is too long gives the cut request's message, and isn't sent twice. */
	@Test
	public void aRefusedLongRequestIsSaidLikeACutOne() throws Exception {
		ChatClient client = client(true, null);
		loaded(32768).reply(400, "{\"error\": \"request (40100 tokens) exceeds the available context size (32768 tokens), try increasing it\"}");
		try {
			client.complete(hello(), null);
			fail("no error");
		} catch (ChatClient.CutRequestException e) {
			assertEquals(32768, e.getRead());
			assertEquals(40100, e.getSent());
			assertEquals("more than it already has", 65536, e.getNeeded());
		}
		assertEquals(2, transport.requests.size());
	}

	private static final String LLAMA3 = "{{ if .System }}{{ .System }}{{- end }}{{- if .Tools }}You have tools.{{- end }}"
			+ "{{- range $i, $_ := .Messages }}{{- $last := eq (len (slice $.Messages $i)) 1 }}"
			+ "{{- if and $.Tools $last }}{{ range $.Tools }}{{- . }}{{ end }}{{- end }}{{- end }}";
	private static final String QWEN3 = "{{- if or .System .Tools }}{{- range .Tools }}{{ . }}{{- end }}{{- end }}"
			+ "{{- range $i, $_ := .Messages }}{{- $last := eq (len (slice $.Messages $i)) 1 -}}{{ .Content }}{{- end }}";

	private static String characters(int n) {
		char[] text = new char[n];
		Arrays.fill(text, 'x');
		return new String(text);
	}

	private static String read(int tokens) {
		return HI.replace("\"prompt_eval_count\": 20", "\"prompt_eval_count\": " + tokens);
	}

	/**
	 * A request of the sizes measured in #3470: 25,519 characters of tools, and about 7,600 of messages.
	 *
	 * @param template the model's, as /api/show gives it; null if it isn't asked
	 * @return null if the answer was taken, else the error
	 */
	private ChatClient.CutRequestException cut(int tokens, String template, int resultLength) throws Exception {
		JSONArray tools = new JSONArray().put(new JSONObject().put("description", characters(25519)));
		List<JSONObject> messages = hello();
		messages.add(0, new JSONObject().put("role", "system").put("content", characters(7500)));
		if (resultLength > 0) {
			messages.add(new JSONObject().put("role", "assistant").put("content", ""));
			messages.add(new JSONObject().put("role", "tool").put("content", characters(resultLength)));
		}
		ChatClient client = client(true, null);
		transport.requests.clear();
		loaded(32768).reply(200, read(tokens));
		if (template != null) {
			transport.reply(200, new JSONObject().put("template", template).toString());
		}
		try {
			assertEquals("Hi.", client.complete(messages, tools).getText());
			return null;
		} catch (ChatClient.CutRequestException e) {
			return e;
		} finally {
			assertEquals("asked for the template only when in doubt", template == null ? 2 : 3, transport.requests.size());
		}
	}

	/** Llama 3 isn't shown the tools after a tool's result: 2,074 tokens, all of the request (#3470). */
	@Test
	public void toolsLeftOutAfterAToolsResultAreNotACut() throws Exception {
		org.junit.Assert.assertNull(cut(2074, LLAMA3, 80));
	}

	/** A model that keeps the tools: the same request, cut to half of an 8,192 or a 4,096-token context (#3470). */
	@Test
	public void aCutAfterAToolsResultIsStillAnError() throws Exception {
		assertEquals(4098, cut(4098, QWEN3, 80).getRead());
		assertEquals(2050, cut(2050, QWEN3, 80).getRead());
		assertEquals("its own engine has no template", 4098, cut(4098, "{{ .Prompt }}", 80).getRead());
		assertEquals("another variable", 4098, cut(4098, "{{ if and .Tools (gt $lastUserIdx 0) }}{{ .Tools }}{{ end }}", 80).getRead());
		assertEquals("no template in the answer", 4098, cut(4098, "", 80).getRead());
	}

	/** Llama 3 again: a long conversation, of which half the 32,768-token context was read (#3470). */
	@Test
	public void aLongConversationCutWithoutTheToolsIsAnErrorToo() throws Exception {
		assertEquals(16386, cut(16386, LLAMA3, 125000).getRead());
	}

	/** With the user's message last the tools are there, whatever the model: no question about the template (#3470). */
	@Test
	public void aCutWithTheUsersMessageLastIsAnErrorAsBefore() throws Exception {
		assertEquals(2050, cut(2050, null, 0).getRead());
		org.junit.Assert.assertNull(cut(7456, null, 0));
		org.junit.Assert.assertNull("whole, with the tools", cut(8300, null, 80));
	}

	/** Where Ollama cuts all the same, the token count tells (its own engine on a Mac takes no truncate). */
	@Test
	public void aCutRequestIsAnErrorHereToo() throws Exception {
		ChatClient client = client(true, null);
		loaded(32768).reply(200, HI);
		StringBuilder big = new StringBuilder();
		for (int i = 0; i < 1000; i++) {
			big.append("Bayesian ");
		}
		try {
			client.complete(Arrays.asList(new JSONObject().put("role", "user").put("content", big.toString())), null);
			fail("the answer to a cut request was taken");
		} catch (ChatClient.CutRequestException e) {
			assertEquals(20, e.getRead());
		}
	}
}
