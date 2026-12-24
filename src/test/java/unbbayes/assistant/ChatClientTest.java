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

	/**
	 * Gemini's OpenAI-compatible route wraps its error in an array; its message is read, cut to the first
	 * line, and a 429 on the daily quota says so (#1057). A 503 reads as busy.
	 */
	@Test
	public void geminiErrorsInAnArray() throws Exception {
		String daily = "[{\"error\": {\"code\": 429, \"message\": \"You exceeded your current quota.\\n* Quota exceeded "
				+ "for metric: generate_content_free_tier_requests, limit: 500\", \"status\": \"RESOURCE_EXHAUSTED\", "
				+ "\"details\": [{\"quotaId\": \"GenerateRequestsPerDayPerProjectPerModel-FreeTier\"}]}}]";
		String minute = "[{\"error\": {\"code\": 429, \"message\": \"Resource has been exhausted.\", "
				+ "\"details\": [{\"quotaId\": \"GenerateRequestsPerMinutePerProjectPerModel-FreeTier\"}]}}]";
		String busy = "[{\"error\": {\"code\": 503, \"message\": \"The model is overloaded. Please try again later.\"}}]";
		ChatClient client = new ChatClient(AssistantSettings.of(Provider.GEMINI, "k"),
				new FakeTransport().reply(429, daily).reply(429, minute).reply(503, busy).reply(500, "{\"error\": \"boom\"}"));
		String[] expected = {
				"generativelanguage.googleapis.com: " + ChatClient.DAILY_LIMIT + " (You exceeded your current quota.)",
				"generativelanguage.googleapis.com: too many requests (a rate or free-tier limit) (Resource has been exhausted.)",
				"generativelanguage.googleapis.com: " + ChatClient.BUSY + " (The model is overloaded. Please try again later.)",
				"generativelanguage.googleapis.com: error 500 (boom)" }; // the bare-object shape still reads
		for (String e : expected) {
			try {
				client.complete(hello(), null);
				fail();
			} catch (ChatClient.ChatException x) {
				assertEquals(e, x.getMessage());
			}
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

	// ---------------------------------------------------------------------------------------
	// streaming (issue #723)

	/** Server-sent events: each chunk (single quotes for double) as a {@code data:} line, then [DONE]. */
	private static String sse(String... chunks) {
		StringBuilder ret = new StringBuilder(": a comment line\n");
		for (String chunk : chunks) {
			ret.append("data: ").append(chunk.replace('\'', '"')).append("\n\n");
		}
		return ret.append("data: [DONE]\n\n").toString();
	}

	private static ChatClient streaming(FakeTransport transport) {
		ChatClient client = new ChatClient(AssistantSettings.of(Provider.OLLAMA, null), transport);
		client.setStreaming(true);
		return client;
	}

	@Test
	public void streamsTextToTheProgress() throws Exception {
		FakeTransport transport = new FakeTransport()
				.reply(200, sse("{'choices': [{'index': 0, 'delta': {'role': 'assistant', 'content': ''}}]}",
						"{'choices': [{'index': 0, 'delta': {'content': 'The '}}]}",
						"{'choices': [{'index': 0, 'delta': {'content': 'answer.'}, 'finish_reason': 'stop'}]}"));
		final List<String> seen = new ArrayList<String>();
		ChatClient.Reply reply = streaming(transport).complete(hello(), null, new ChatClient.Progress() {
			public void text(String soFar) {
				seen.add(soFar);
			}

			public boolean isCancelled() {
				return false;
			}
		});
		assertEquals("The answer.", reply.getText());
		assertEquals(Arrays.asList("The ", "The answer."), seen);
		assertTrue(transport.requests.get(0).json().getBoolean("stream"));
		assertEquals("assistant", reply.getMessage().getString("role"));
		assertFalse(reply.getMessage().has("tool_calls"));
	}

	/** OpenAI sends a call's id and name first, then its arguments in pieces, by index. */
	@Test
	public void putsToolCallsTogetherFromPieces() throws Exception {
		FakeTransport transport = new FakeTransport().reply(200, sse(
				"{'choices': [{'delta': {'content': 'Adding.', 'tool_calls': [{'index': 0, 'id': 'call_a', 'type': "
						+ "'function', 'function': {'name': 'add_node', 'arguments': ''}}]}}]}",
				"{'choices': [{'delta': {'tool_calls': [{'index': 0, 'function': {'arguments': '{\\'name\\': '}}]}}]}",
				"{'choices': [{'delta': {'tool_calls': [{'index': 0, 'function': {'arguments': '\\'Fever\\'}'}}]}}]}",
				"{'choices': [{'delta': {'tool_calls': [{'index': 1, 'id': 'call_b', 'function': {'name': 'query', "
						+ "'arguments': '{}'}}]}}]}"));
		ChatClient.Reply reply = streaming(transport).complete(hello(), new JSONArray());
		assertEquals("Adding.", reply.getText());
		assertEquals(2, reply.getToolCalls().size());
		assertEquals("call_a", reply.getToolCalls().get(0).getId());
		assertEquals("add_node", reply.getToolCalls().get(0).getName());
		assertEquals("Fever", reply.getToolCalls().get(0).getArguments().getString("name"));
		assertEquals("query", reply.getToolCalls().get(1).getName());
		// the history keeps the calls in the API's form, arguments as a string
		JSONArray kept = reply.getMessage().getJSONArray("tool_calls");
		assertEquals("{\"name\": \"Fever\"}", kept.getJSONObject(0).getJSONObject("function").getString("arguments"));
	}

	/**
	 * A server that numbers calls per chunk sends two whole calls, both with index 0: two calls,
	 * not one merged (review of #767).
	 */
	@Test
	public void keepsWholeCallsApartWhenTheyShareAnIndex() throws Exception {
		FakeTransport transport = new FakeTransport().reply(200, sse(
				"{'choices': [{'delta': {'tool_calls': [{'index': 0, 'id': 'call_a', 'function': {'name': 'add_node', "
						+ "'arguments': '{\\'name\\': \\'Fever\\'}'}}]}}]}",
				"{'choices': [{'delta': {'tool_calls': [{'index': 0, 'id': 'call_b', 'function': {'name': 'add_edge', "
						+ "'arguments': '{\\'from\\': \\'B\\', \\'to\\': \\'Fever\\'}'}}]}}]}"));
		ChatClient.Reply reply = streaming(transport).complete(hello(), new JSONArray());
		assertEquals(2, reply.getToolCalls().size());
		assertEquals("add_node", reply.getToolCalls().get(0).getName());
		assertEquals("Fever", reply.getToolCalls().get(0).getArguments().getString("name"));
		assertEquals("call_b", reply.getToolCalls().get(1).getId());
		assertEquals("add_edge", reply.getToolCalls().get(1).getName());
		assertEquals("B", reply.getToolCalls().get(1).getArguments().getString("from"));
	}

	/** Some servers (Ollama, Gemini) send whole calls, possibly without an index. */
	@Test
	public void readsWholeToolCallsWithoutAnIndex() throws Exception {
		FakeTransport transport = new FakeTransport().reply(200, sse(
				"{'choices': [{'delta': {'tool_calls': [{'id': 'x', 'function': {'name': 'query', 'arguments': '{}'}}, "
						+ "{'id': 'y', 'function': {'name': 'get_cpt', 'arguments': {'node': 'A'}}}]}}]}"));
		ChatClient.Reply reply = streaming(transport).complete(hello(), new JSONArray());
		assertEquals(2, reply.getToolCalls().size());
		assertEquals("y", reply.getToolCalls().get(1).getId());
		assertEquals("A", reply.getToolCalls().get(1).getArguments().getString("node"));
	}

	/** A thinking model that writes its answer in the reasoning only (#698), streamed. */
	@Test
	public void streamedReasoningIsTheAnswerWhenThereIsNoContent() throws Exception {
		FakeTransport transport = new FakeTransport().reply(200,
				sse("{'choices': [{'delta': {'reasoning': 'The answer '}}]}",
						"{'choices': [{'delta': {'reasoning': 'is here.'}}]}"));
		assertEquals("The answer is here.", streaming(transport).complete(hello(), null).getText());
	}

	@Test
	public void cancellingAStreamThrowsCancelled() throws Exception {
		FakeTransport transport = new FakeTransport().reply(200,
				sse("{'choices': [{'delta': {'content': 'one'}}]}", "{'choices': [{'delta': {'content': 'two'}}]}"));
		final List<String> seen = new ArrayList<String>();
		try {
			streaming(transport).complete(hello(), null, new ChatClient.Progress() {
				public void text(String soFar) {
					seen.add(soFar);
				}

				public boolean isCancelled() {
					return !seen.isEmpty();
				}
			});
			fail();
		} catch (ChatClient.CancelledException e) {
			assertEquals(Arrays.asList("one"), seen);
		}
	}

	@Test
	public void anErrorInTheStreamIsAChatException() throws Exception {
		FakeTransport transport = new FakeTransport().reply(200, sse("{'error': {'message': 'model overloaded'}}"));
		try {
			streaming(transport).complete(hello(), null);
			fail();
		} catch (ChatClient.ChatException e) {
			assertTrue(e.getMessage(), e.getMessage().contains("model overloaded"));
			assertFalse(e instanceof ChatClient.CancelledException);
		}
	}

	/** A server that refuses streaming is asked again without it, and not asked to stream again. */
	@Test
	public void aRefusedStreamFallsBackToOneReply() throws Exception {
		FakeTransport transport = new FakeTransport().reply(400, "{\"error\": {\"message\": \"stream not supported\"}}")
				.text("Hi.").text("Again.");
		ChatClient client = streaming(transport);
		assertEquals("Hi.", client.complete(hello(), null).getText());
		assertFalse(client.isStreaming());
		assertTrue(transport.requests.get(0).json().getBoolean("stream"));
		assertFalse(transport.requests.get(1).json().has("stream"));
		assertEquals("Again.", client.complete(hello(), null).getText());
		assertFalse(transport.requests.get(2).json().has("stream"));
	}

	/**
	 * A 400 that is not about streaming (a context too long) fails again without it: the error is
	 * reported and streaming stays on for the next request (review of #767).
	 */
	@Test
	public void anOtherBadRequestKeepsStreaming() throws Exception {
		FakeTransport transport = new FakeTransport().reply(400, "{\"error\": {\"message\": \"context too long\"}}")
				.reply(400, "{\"error\": {\"message\": \"context too long\"}}");
		ChatClient client = streaming(transport);
		try {
			client.complete(hello(), null);
			fail("expected the error");
		} catch (ChatClient.ChatException e) {
			assertEquals(400, e.getStatus());
		}
		assertTrue("still streaming", client.isStreaming());
		assertEquals(2, transport.requests.size());
	}

	/** A refused key is not a streaming problem: no second request. */
	@Test
	public void aRefusedKeyIsNotRetried() throws Exception {
		FakeTransport transport = new FakeTransport().reply(401, "{\"error\": \"bad key\"}");
		try {
			streaming(transport).complete(hello(), null);
			fail();
		} catch (ChatClient.ChatException e) {
			assertEquals(401, e.getStatus());
		}
		assertEquals(1, transport.requests.size());
	}

	/** A server that answers a streamed request with one JSON reply (no events) still works. */
	@Test
	public void aStreamedRequestMayGetAPlainReply() throws Exception {
		FakeTransport transport = new FakeTransport().text("Plain.");
		assertEquals("Plain.", streaming(transport).complete(hello(), null).getText());
	}

	// ---------------------------------------------------------------------------------------
	// issue #913: truncated streams, Stop on a request that is not streamed

	/** Server-sent events without the closing [DONE]. */
	private static String sseCut(String... chunks) {
		String ret = sse(chunks);
		return ret.substring(0, ret.indexOf("data: [DONE]"));
	}

	/** A stream that closes mid-answer, with no [DONE] and no finish_reason, is an error. */
	@Test
	public void aStreamCutOffMidAnswerIsAnError() throws Exception {
		FakeTransport transport = new FakeTransport().reply(200, sseCut(
				"{'choices': [{'delta': {'content': 'The answer is '}}]}",
				"{'choices': [{'delta': {'tool_calls': [{'index': 0, 'id': 'a', 'function': {'name': 'query', "
						+ "'arguments': '{\\'targ'}}]}}]}"));
		try {
			streaming(transport).complete(hello(), new JSONArray());
			fail("a cut-off stream was taken as a whole answer");
		} catch (ChatClient.ChatException e) {
			assertTrue(e.getMessage(), e.getMessage().contains("cut off"));
			assertFalse(e instanceof ChatClient.CancelledException);
		}
	}

	/** A finish_reason ends a stream even without [DONE] (some servers close right after it). */
	@Test
	public void aFinishReasonWithoutDoneIsComplete() throws Exception {
		FakeTransport transport = new FakeTransport().reply(200, sseCut(
				"{'choices': [{'delta': {'content': 'Done.'}, 'finish_reason': 'stop'}]}"));
		assertEquals("Done.", streaming(transport).complete(hello(), null).getText());
	}

	/** A null finish_reason, as OpenAI sends on every chunk but the last, does not end a stream. */
	@Test
	public void aNullFinishReasonDoesNotEndAStream() throws Exception {
		FakeTransport transport = new FakeTransport().reply(200, sseCut(
				"{'choices': [{'delta': {'content': 'Half'}, 'finish_reason': null}]}"));
		try {
			streaming(transport).complete(hello(), null);
			fail();
		} catch (ChatClient.ChatException e) {
			assertTrue(e.getMessage(), e.getMessage().contains("cut off"));
		}
	}

	/** A progress that is cancelled after {@code ms} milliseconds. */
	private static ChatClient.Progress cancelAfter(final long ms) {
		final long at = System.currentTimeMillis() + ms;
		return new ChatClient.Progress() {
			public void text(String soFar) {
			}

			public boolean isCancelled() {
				return System.currentTimeMillis() >= at;
			}
		};
	}

	/** Stop drops a request that is not streamed, within about a second, and aborts it. */
	@Test(timeout = 10000)
	public void stopCancelsARequestThatIsNotStreamed() throws Exception {
		HangingTransport transport = new HangingTransport(false);
		ChatClient client = new ChatClient(AssistantSettings.of(Provider.OLLAMA, null), transport);
		long start = System.currentTimeMillis();
		try {
			client.complete(hello(), null, cancelAfter(200));
			fail();
		} catch (ChatClient.CancelledException e) {
			long took = System.currentTimeMillis() - start;
			assertTrue("took " + took + " ms", took < 1000);
		}
		assertTrue("the request was aborted", transport.aborted.await(1, java.util.concurrent.TimeUnit.SECONDS));
	}

	/** Stop also drops a stream whose first line has not come yet (the model is still reading). */
	@Test(timeout = 10000)
	public void stopCancelsAStreamBeforeItsFirstLine() throws Exception {
		HangingTransport transport = new HangingTransport(false);
		ChatClient client = new ChatClient(AssistantSettings.of(Provider.OLLAMA, null), transport);
		client.setStreaming(true);
		try {
			client.complete(hello(), null, cancelAfter(200));
			fail();
		} catch (ChatClient.CancelledException e) {
			assertTrue(transport.aborted.await(1, java.util.concurrent.TimeUnit.SECONDS));
		}
		assertTrue("a cancel is not a refused stream", client.isStreaming());
	}

	/** A transport that can't drop a request: Stop still returns at once; the request is left behind. */
	@Test(timeout = 10000)
	public void stopReturnsEvenIfTheTransportCannotAbort() throws Exception {
		HangingTransport transport = new HangingTransport(true);
		ChatClient client = new ChatClient(AssistantSettings.of(Provider.OLLAMA, null), transport);
		long start = System.currentTimeMillis();
		try {
			client.complete(hello(), null, cancelAfter(200));
			fail();
		} catch (ChatClient.CancelledException e) {
			assertTrue(System.currentTimeMillis() - start < 1000);
		}
	}

	/** Cancelled before it starts: no request is sent. */
	@Test
	public void cancelledBeforeSendingSendsNothing() throws Exception {
		FakeTransport transport = new FakeTransport();
		try {
			new ChatClient(AssistantSettings.of(Provider.OLLAMA, null), transport).complete(hello(), null,
					cancelAfter(0));
			fail();
		} catch (ChatClient.CancelledException e) {
			assertTrue(transport.requests.isEmpty());
		}
	}

	/** A failure to connect on the worker thread is still a ChatException with the cause. */
	@Test
	public void aFailureOnTheWorkerIsAChatException() throws Exception {
		FakeTransport transport = new FakeTransport().fail("refused");
		try {
			new ChatClient(AssistantSettings.of(Provider.OLLAMA, null), transport).complete(hello(), null,
					cancelAfter(60000));
			fail();
		} catch (ChatClient.ChatException e) {
			assertFalse(e instanceof ChatClient.CancelledException);
			assertTrue(e.getMessage(), e.getMessage().contains("refused"));
			assertEquals(0, e.getStatus());
		}
	}

	/** Ollama's refusal of a model's malformed tool call, as seen in the alpha 2 evaluation (#1458). */
	private static final String MALFORMED = "{\"error\": {\"message\": \"XML syntax error on line 12: "
			+ "element <function> closed by </parameter>\"}}";

	/** One refusal of a malformed tool call, then success: the request is sent again once (#1458). */
	@Test
	public void malformedToolCallIsRetriedOnce() throws Exception {
		FakeTransport transport = new FakeTransport().reply(500, MALFORMED).text("Done.");
		ChatClient client = new ChatClient(AssistantSettings.of(Provider.OLLAMA, null), transport);
		assertEquals("Done.", client.complete(hello(), new JSONArray()).getText());
		assertEquals(2, transport.requests.size());
		assertEquals("the same request", transport.requests.get(0).body, transport.requests.get(1).body);
		assertEquals(1, client.getMalformedRetries());
	}

	/** Two refusals in a row: no second retry, the turn ends with the error as before (#1458). */
	@Test
	public void secondMalformedRefusalEndsTheTurn() throws Exception {
		FakeTransport transport = new FakeTransport().reply(500, MALFORMED).reply(500, MALFORMED).text("never");
		ChatClient client = new ChatClient(AssistantSettings.of(Provider.OLLAMA, null), transport);
		try {
			client.complete(hello(), new JSONArray());
			fail();
		} catch (ChatClient.ChatException e) {
			assertEquals(500, e.getStatus());
			assertTrue(e.getMessage(), e.getMessage().startsWith("The model wrote a step that Ollama could not read"));
			assertTrue(e.getMessage(), e.getMessage().contains("XML syntax error"));
		}
		assertEquals(2, transport.requests.size());
		assertEquals(1, client.getMalformedRetries());
	}

	/**
	 * Any other failure is not retried (#1458): an unrelated 500 from Ollama, and the same
	 * malformed-call text from another provider.
	 */
	@Test
	public void otherFailuresAreNotRetried() throws Exception {
		FakeTransport ollama = new FakeTransport()
				.reply(500, "{\"error\": {\"message\": \"model requires more system memory\"}}").text("never");
		ChatClient client = new ChatClient(AssistantSettings.of(Provider.OLLAMA, null), ollama);
		try {
			client.complete(hello(), new JSONArray());
			fail();
		} catch (ChatClient.ChatException e) {
			assertEquals(500, e.getStatus());
		}
		assertEquals(1, ollama.requests.size());
		assertEquals(0, client.getMalformedRetries());

		FakeTransport gemini = new FakeTransport().reply(500, MALFORMED).text("never");
		try {
			new ChatClient(AssistantSettings.of(Provider.GEMINI, "k"), gemini).complete(hello(), new JSONArray());
			fail();
		} catch (ChatClient.ChatException e) {
			assertEquals(500, e.getStatus());
		}
		assertEquals(1, gemini.requests.size());
	}

	// issue #3154: a server that reads only part of the request

	private static ChatClient client(Provider provider, FakeTransport transport, boolean stream) {
		ChatClient client = new ChatClient(AssistantSettings.of(provider, provider.needsKey() ? "made-up" : null), transport);
		client.setStreaming(stream);
		return client;
	}

	/** 33,069 characters in all, the size of the first request measured in #3154. */
	private static java.util.List<JSONObject> request33069() {
		char[] text = new char[33069];
		java.util.Arrays.fill(text, 'x');
		return java.util.Collections.singletonList(new JSONObject().put("role", "user").put("content", new String(text)));
	}

	private static String answer(int promptTokens) {
		return "{\"choices\": [{\"message\": {\"role\": \"assistant\", \"content\": \"Hi.\"}}], \"usage\": {\"prompt_tokens\": "
				+ promptTokens + "}}";
	}

	/** The numbers measured in #3154: 4,096 tokens of context left 2,050 of 7,363; an 8,192 one would leave 4,098. */
	@Test
	public void aCutRequestIsAnError() throws Exception {
		for (int read : new int[] { 2050, 4098 }) {
			try {
				client(Provider.OLLAMA, new FakeTransport().reply(200, answer(read)), false).complete(request33069(), null);
				fail("the answer to a cut request was taken: " + read);
			} catch (ChatClient.CutRequestException e) {
				assertEquals(read, e.getRead());
				assertEquals(8267, e.getSent());
				assertTrue(e.getMessage(), e.getMessage().contains("32768"));
			}
		}
	}

	/** Whole requests, with both tokenizers measured in #3154; and answers that don't count tokens. */
	@Test
	public void aWholeRequestIsNotTakenForACutOne() throws Exception {
		for (int read : new int[] { 7363, 8631, 0 }) {
			assertEquals("Hi.", client(Provider.OLLAMA, new FakeTransport().reply(200, answer(read)), false)
					.complete(request33069(), null).getText());
		}
		assertEquals("Hi.", client(Provider.OLLAMA, new FakeTransport().text("Hi."), false).complete(request33069(), null).getText());
	}

	/** Only a model on this computer: a hosted one refuses a request that is too long. */
	@Test
	public void aHostedModelIsNotChecked() throws Exception {
		FakeTransport transport = new FakeTransport().reply(200, answer(2050));
		assertEquals("Hi.", client(Provider.GEMINI, transport, true).complete(request33069(), null).getText());
		assertFalse(transport.requests.get(0).json().has("stream_options"));
	}

	/** Streamed, the count comes in a last chunk with no choices, which has to be asked for. */
	@Test
	public void aCutRequestIsAnErrorWhenStreamed() throws Exception {
		FakeTransport transport = new FakeTransport().reply(200, "data: {\"choices\": [{\"delta\": {\"content\": \"Hi.\"}, "
				+ "\"finish_reason\": \"stop\"}]}\n\ndata: {\"choices\": [], \"usage\": {\"prompt_tokens\": 2050}}\n\ndata: [DONE]\n");
		try {
			client(Provider.OLLAMA, transport, true).complete(request33069(), null);
			fail("the answer to a cut request was taken");
		} catch (ChatClient.CutRequestException e) {
			assertEquals(2050, e.getRead());
		}
		assertTrue(transport.requests.get(0).json().getJSONObject("stream_options").getBoolean("include_usage"));
	}

	/**
	 * (#3470) The Llama 3 templates in Ollama leave the tools out after a tool's result: 2,074 tokens, where the same model read
	 * 7,456 with them. That request is whole; the same count with the user's message last is a cut one, and so is a long
	 * conversation of which half a 32,768-token context was read.
	 */
	@Test
	public void toolsLeftOutAfterAToolsResultAreNotACut() throws Exception {
		org.json.JSONArray tools = new org.json.JSONArray().put(new JSONObject().put("description", characters(25519)));
		java.util.List<JSONObject> messages = new java.util.ArrayList<JSONObject>();
		messages.add(new JSONObject().put("role", "system").put("content", characters(7450)));
		messages.add(new JSONObject().put("role", "user").put("content", characters(100)));
		assertCut(messages, tools, 2074);
		messages.add(new JSONObject().put("role", "assistant").put("content", "").put("tool_calls", new org.json.JSONArray()));
		messages.add(new JSONObject().put("role", "tool").put("content", "{\"ok\": true}"));
		assertEquals("Hi.", client(Provider.OLLAMA, new FakeTransport().reply(200, answer(2074)), false)
				.complete(messages, tools).getText());
		messages.add(new JSONObject().put("role", "tool").put("content", characters(100000)));
		assertCut(messages, tools, 16386);
	}

	private static void assertCut(java.util.List<JSONObject> messages, org.json.JSONArray tools, int read) throws Exception {
		try {
			client(Provider.OLLAMA, new FakeTransport().reply(200, answer(read)), false).complete(messages, tools);
			fail("the answer to a cut request was taken: " + read);
		} catch (ChatClient.CutRequestException e) {
			assertEquals(read, e.getRead());
		}
	}

	private static String characters(int n) {
		char[] text = new char[n];
		java.util.Arrays.fill(text, 'x');
		return new String(text);
	}

	/** An earlier reply's reasoning isn't counted: the models' templates leave it out. */
	@Test
	public void earlierReasoningIsNotCounted() throws Exception {
		java.util.List<JSONObject> messages = new java.util.ArrayList<JSONObject>(hello());
		messages.add(new JSONObject().put("role", "assistant").put("content", "Hi.")
				.put("reasoning", request33069().get(0).getString("content")));
		assertEquals("Hi.", client(Provider.OLLAMA, new FakeTransport().reply(200, answer(20)), false).complete(messages, null).getText());
	}
}
