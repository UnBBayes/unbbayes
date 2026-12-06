package unbbayes.assistant;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;

/** Tests {@link ChatClient} against a scripted transport (issue #488). */
public class ChatClientTest {

	private static List<JSONObject> hello() {
		return new ArrayList<JSONObject>(
				Collections.singletonList(new JSONObject().put("role", "user").put("content", "hello")));
	}

	@Test
	public void sendsModelMessagesToolsAndKey() throws Exception {
		FakeTransport transport = new FakeTransport().text("Hi.");
		ChatClient client = new ChatClient(AssistantSettings.of(Provider.OPENAI, " sk-test "), transport);
		JSONArray tools = new JSONArray().put(new JSONObject().put("type", "function"));
		ChatClient.Reply reply = client.complete(hello(), tools);

		assertEquals("Hi.", reply.getText());
		assertTrue(reply.getToolCalls().isEmpty());
		FakeTransport.Request request = transport.requests.get(0);
		assertEquals("POST", request.method);
		assertEquals("https://api.openai.com/v1/chat/completions", request.url);
		assertEquals("Bearer sk-test", request.headers.get("Authorization"));
		JSONObject body = request.json();
		assertEquals(Provider.OPENAI.getDefaultModel(), body.getString("model"));
		assertEquals("hello", body.getJSONArray("messages").getJSONObject(0).getString("content"));
		assertEquals(1, body.getJSONArray("tools").length());
	}

	@Test
	public void noKeyNoHeaderAndNoEmptyTools() throws Exception {
		FakeTransport transport = new FakeTransport().text("ok");
		new ChatClient(AssistantSettings.of(Provider.OLLAMA, null), transport).complete(hello(), new JSONArray());
		assertFalse(transport.requests.get(0).headers.containsKey("Authorization"));
		assertFalse(transport.requests.get(0).json().has("tools"));
		assertEquals("http://localhost:11434/v1/chat/completions", transport.requests.get(0).url);
		assertFalse("the model's default unless set", transport.requests.get(0).json().has("reasoning_effort"));
	}

	/** A reasoning effort in the settings is sent, e.g. "none" to stop qwen3's slow thinking. */
	@Test
	public void sendsTheReasoningEffort() throws Exception {
		FakeTransport transport = new FakeTransport().text("ok");
		AssistantSettings settings = AssistantSettings.of(Provider.OLLAMA, null);
		settings.setReasoningEffort("none");
		new ChatClient(settings, transport).complete(hello(), null);
		assertEquals("none", transport.requests.get(0).json().getString("reasoning_effort"));
		settings.setReasoningEffort("  ");
		assertEquals(null, settings.getReasoningEffort());
	}

	@Test
	public void readsToolCallsWithTextOrObjectArguments() throws Exception {
		JSONObject message = new JSONObject().put("role", "assistant").put("content", JSONObject.NULL).put("tool_calls",
				new JSONArray()
						.put(new JSONObject().put("id", "a").put("function",
								new JSONObject().put("name", "query").put("arguments", "{\"targets\":[\"Disease\"]}")))
						.put(new JSONObject().put("function", new JSONObject().put("name", "describe_network")
								.put("arguments", new JSONObject().put("x", 1)))));
		FakeTransport transport = new FakeTransport().reply(200, new JSONObject()
				.put("choices", new JSONArray().put(new JSONObject().put("message", message))).toString());
		ChatClient.Reply reply = new ChatClient(AssistantSettings.of(Provider.OLLAMA, null), transport)
				.complete(hello(), null);

		assertEquals("", reply.getText());
		assertEquals(2, reply.getToolCalls().size());
		assertEquals("a", reply.getToolCalls().get(0).getId());
		assertEquals("Disease", reply.getToolCalls().get(0).getArguments().getJSONArray("targets").getString(0));
		assertEquals("call_1", reply.getToolCalls().get(1).getId()); // made up when missing
		assertEquals(1, reply.getToolCalls().get(1).getArguments().getInt("x"));
		// the kept message can be sent back as history
		assertEquals("assistant", reply.getMessage().getString("role"));
		assertEquals(2, reply.getMessage().getJSONArray("tool_calls").length());
	}

	/** A reply as qwen3.5 on Ollama sends it with thinking on: the answer only in reasoning (#698). */
	private static ChatClient.Reply replyWith(JSONObject message) throws Exception {
		FakeTransport transport = new FakeTransport().reply(200, new JSONObject()
				.put("choices", new JSONArray().put(new JSONObject().put("message", message))).toString());
		return new ChatClient(AssistantSettings.of(Provider.OLLAMA, null), transport).complete(hello(), null);
	}

	@Test
	public void anAnswerLeftInTheReasoningIsTheAnswer() throws Exception {
		ChatClient.Reply reply = replyWith(new JSONObject().put("role", "assistant").put("content", "")
				.put("reasoning", " P(L = yes | X = yes) is about 0.4887. "));
		assertEquals("P(L = yes | X = yes) is about 0.4887.", reply.getText());
		// kept in the history as the answer, so the model sees what it said
		assertEquals("P(L = yes | X = yes) is about 0.4887.", reply.getMessage().getString("content"));
		assertEquals("reasoning_content, as DeepSeek and vLLM name it", "Yes.",
				replyWith(new JSONObject().put("role", "assistant").put("content", JSONObject.NULL)
						.put("reasoning_content", "Yes.")).getText());
	}

	/** Thinking is never shown when there is an answer, or when the reply calls tools. */
	@Test
	public void reasoningStaysHiddenOtherwise() throws Exception {
		assertEquals("The answer.", replyWith(new JSONObject().put("role", "assistant").put("content", "The answer.")
				.put("reasoning", "Let me think...")).getText());
		JSONObject withCall = new JSONObject().put("role", "assistant").put("content", "")
				.put("reasoning", "I should query.").put("tool_calls", new JSONArray().put(new JSONObject().put("id", "a")
						.put("function", new JSONObject().put("name", "query").put("arguments", "{}"))));
		ChatClient.Reply reply = replyWith(withCall);
		assertEquals("", reply.getText());
		assertEquals(1, reply.getToolCalls().size());
		assertEquals("", replyWith(new JSONObject().put("role", "assistant").put("content", "")).getText());
	}

	@Test
	public void refusedKeyIsReportedWithoutTheKey() throws Exception {
		FakeTransport transport = new FakeTransport().reply(401,
				"{\"error\": {\"message\": \"Incorrect API key provided\"}}");
		try {
			new ChatClient(AssistantSettings.of(Provider.OPENAI, "sk-secret-123"), transport).complete(hello(), null);
			fail();
		} catch (ChatClient.ChatException e) {
			assertEquals(401, e.getStatus());
			assertTrue(e.getMessage(), e.getMessage().contains("the key was refused"));
			assertTrue(e.getMessage(), e.getMessage().contains("Incorrect API key provided"));
			assertTrue(e.getMessage(), e.getMessage().startsWith("api.openai.com"));
			assertFalse(e.getMessage().contains("sk-secret-123"));
		}
	}

	@Test
	public void rateLimitAndBadReplies() throws Exception {
		ChatClient client = new ChatClient(AssistantSettings.of(Provider.GEMINI, "k"),
				new FakeTransport().reply(429, "not json").reply(200, "{\"choices\": []}").fail("Connection refused"));
		try {
			client.complete(hello(), null);
			fail();
		} catch (ChatClient.ChatException e) {
			assertTrue(e.getMessage(), e.getMessage().contains("too many requests"));
		}
		try {
			client.complete(hello(), null);
			fail();
		} catch (ChatClient.ChatException e) {
			assertTrue(e.getMessage(), e.getMessage().contains("could not read the reply"));
		}
		try {
			client.complete(hello(), null);
			fail();
		} catch (ChatClient.ChatException e) {
			assertEquals(0, e.getStatus());
			assertTrue(e.getMessage(), e.getMessage().contains("no answer from generativelanguage.googleapis.com"));
		}
	}

	@Test
	public void detectsOllamaModels() {
		FakeTransport transport = new FakeTransport()
				.reply(200, "{\"models\": [{\"name\": \"llama3.2:latest\"}, {\"name\": \"qwen2.5:7b\"}]}")
				.reply(200, "{\"models\": []}").fail("Connection refused").reply(404, "");
		assertEquals(Arrays.asList("llama3.2:latest", "qwen2.5:7b"),
				ChatClient.detectOllamaModels(transport, "http://localhost:11434/v1"));
		assertEquals("http://localhost:11434/api/tags", transport.requests.get(0).url);
		assertEquals("GET", transport.requests.get(0).method);
		assertTrue(ChatClient.detectOllamaModels(transport, "http://localhost:11434").isEmpty());
		assertNull(ChatClient.detectOllamaModels(transport, "http://localhost:11434/v1/"));
		assertNull(ChatClient.detectOllamaModels(transport, "http://localhost:11434/v1"));
	}
}
