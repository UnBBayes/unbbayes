package unbbayes.web.editing;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.TimeUnit;
import java.util.function.BooleanSupplier;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketMessage;
import org.springframework.web.socket.WebSocketSession;

/** Long messages in pieces, and what may wait behind them (#3809). */
class OutboxTest {

	/** What the client was sent: the text of each message, or "ping". */
	private final List<String> sent = new CopyOnWriteArrayList<>();
	private final CompletableFuture<CloseStatus> closed = new CompletableFuture<>();
	private Outbox out;
	/** How long the client's connection takes for each message. */
	private volatile long writeMillis;

	private Outbox open(boolean inPieces, int limit, long confirmMillis) throws Exception {
		return open(inPieces, limit, confirmMillis, 10_000);
	}

	private Outbox open(boolean inPieces, int limit, long confirmMillis, int writeLimitMillis) throws Exception {
		WebSocketSession session = mock(WebSocketSession.class);
		Map<String, Object> attributes = new ConcurrentHashMap<>();
		when(session.getAttributes()).thenReturn(attributes);
		when(session.isOpen()).thenReturn(true);
		doAnswer(call -> {
			WebSocketMessage<?> message = call.getArgument(0);
			sent.add(message instanceof TextMessage text ? text.getPayload() : "ping");
			Thread.sleep(writeMillis);
			return null;
		}).when(session).sendMessage(any());
		doAnswer(call -> closed.complete(call.getArgument(0))).when(session).close(any());
		out = new Outbox(session, writeLimitMillis, limit, inPieces, confirmMillis);
		return out;
	}

	@AfterEach
	void stop() {
		if (out != null) {
			out.dispose();
		}
	}

	private static void await(BooleanSupplier condition) throws InterruptedException {
		long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(10);
		while (!condition.getAsBoolean()) {
			assertTrue(System.nanoTime() < deadline, "it never came");
			Thread.sleep(5);
		}
	}

	/** Waits until {@code count} messages were sent, and a little longer to see that no more come. */
	private void sentExactly(int count) throws InterruptedException {
		await(() -> sent.size() >= count);
		Thread.sleep(100);
		assertEquals(count, sent.size());
	}

	private static String text(int length) {
		return "{" + "x".repeat(length - 1);
	}

	@Test
	void aLongMessageGoesInPiecesAndOnlyEightAreOnTheirWay() throws Exception {
		open(true, 1000, 60_000);
		String state = text(10 * Outbox.PIECE + 5);
		out.send(state, Outbox.Kind.STATE);
		out.send("{after}");
		sentExactly(8);
		out.confirmed();
		sentExactly(9);
		out.confirmed();
		out.confirmed();
		sentExactly(12); // the tenth, the last with 5 characters, and what came after it, which needs no confirmation
		StringBuilder whole = new StringBuilder();
		for (int i = 0; i < 11; i++) {
			assertEquals(i < 10 ? Outbox.MORE : Outbox.LAST, sent.get(i).charAt(0));
			whole.append(sent.get(i), 1, sent.get(i).length());
		}
		assertEquals(state, whole.toString());
		assertEquals("{after}", sent.get(11));
	}

	@Test
	void aClientThatDoesNotAskGetsItWhole() throws Exception {
		open(false, 1000, 60_000);
		String state = text(3 * Outbox.PIECE);
		out.send(state, Outbox.Kind.STATE);
		sentExactly(1);
		assertEquals(state, sent.get(0));
	}

	@Test
	void aMessageOfExactlyOnePieceStaysWhole() throws Exception {
		open(true, 1 << 20, 60_000);
		out.send(text(Outbox.PIECE));
		out.send(text(Outbox.PIECE + 1));
		sentExactly(3);
		assertEquals('{', sent.get(0).charAt(0));
		assertEquals(Outbox.MORE, sent.get(1).charAt(0));
		assertEquals(Outbox.LAST + "x", sent.get(2));
	}

	/** The size is that on the wire, and a character of two halves is never cut: a half alone would arrive as a question mark. */
	@Test
	void piecesAreMeasuredInBytesAndNeverSplitACharacter() {
		String text = "aé€😀".repeat(40_000); // 1 + 2 + 3 + 4 bytes
		List<String> pieces = new ArrayList<>();
		for (int at = 0; at < text.length();) {
			int end = Outbox.endOfPiece(text, at);
			pieces.add(text.substring(at, end));
			at = end;
		}
		assertEquals(7, pieces.size());
		StringBuilder whole = new StringBuilder();
		for (String piece : pieces) {
			byte[] bytes = piece.getBytes(StandardCharsets.UTF_8);
			assertTrue(bytes.length <= Outbox.PIECE);
			whole.append(new String(bytes, StandardCharsets.UTF_8));
		}
		assertEquals(text, whole.toString());
	}

	@Test
	void aPingGoesBeforeThePiecesThatWait() throws Exception {
		open(true, 1000, 60_000);
		out.send(text(20 * Outbox.PIECE), Outbox.Kind.STATE);
		sentExactly(8);
		out.ping();
		sentExactly(9);
		assertEquals("ping", sent.get(8));
	}

	/** A browser answers pings by itself, so without this a page that has stopped would keep its network waiting for ever. */
	@Test
	void aClientThatConfirmsNothingIsDisconnected() throws Exception {
		open(true, 1000, 300);
		out.send(text(3 * Outbox.PIECE), Outbox.Kind.STATE); // fewer than may be on their way, so nothing waits either
		assertEquals(CloseStatus.SESSION_NOT_RELIABLE.getCode(), closed.get(10, TimeUnit.SECONDS).getCode());
		assertTrue(out.isOver());
	}

	@Test
	void eachConfirmationGivesItMoreTimeAndAnIdleClientHasAllTheTime() throws Exception {
		open(true, 1000, 1_000);
		out.send(text(3 * Outbox.PIECE), Outbox.Kind.STATE);
		sentExactly(3);
		for (int i = 0; i < 3; i++) {
			Thread.sleep(500);
			out.confirmed();
		}
		Thread.sleep(1_300);
		assertFalse(out.isOver());
		out.send(text(2 * Outbox.PIECE), Outbox.Kind.STATE);
		sentExactly(5);
		assertFalse(out.isOver(), "the time before the first piece doesn't count");
	}

	@Test
	void onlyTheNewestBeliefsWaitAndTheyAreNotCounted() throws Exception {
		open(true, 1000, 60_000);
		out.send(text(9 * Outbox.PIECE), Outbox.Kind.STATE);
		sentExactly(8);
		out.send("{op 1}");
		out.send("{old" + "b".repeat(5_000), Outbox.Kind.BELIEFS);
		out.send("{op 2}");
		out.send("{new" + "b".repeat(5_000), Outbox.Kind.BELIEFS);
		out.confirmed();
		sentExactly(12);
		assertEquals(List.of("{op 1}", "{op 2}"), sent.subList(9, 11));
		assertTrue(sent.get(11).startsWith("{new"));
	}

	@Test
	void beliefsThatHaveBegunAreFinished() throws Exception {
		open(true, 1000, 60_000);
		out.send("{" + "a".repeat(9 * Outbox.PIECE), Outbox.Kind.BELIEFS);
		sentExactly(8);
		out.send("{newer}", Outbox.Kind.BELIEFS);
		out.confirmed();
		out.confirmed();
		sentExactly(11);
		assertEquals(Outbox.LAST, sent.get(9).charAt(0));
		assertEquals("{newer}", sent.get(10));
	}

	@Test
	void tooManyEditsBehindALoadingNetworkDisconnect() throws Exception {
		open(true, 1000, 60_000);
		out.send(text(20 * Outbox.PIECE), Outbox.Kind.STATE);
		sentExactly(8);
		out.send(text(600));
		assertFalse(out.isOver());
		out.send(text(600));
		closed.get(10, TimeUnit.SECONDS);
		sentExactly(8);
	}

	@Test
	void theSmallMessageGoesBeforeThePiecesThatWait() throws Exception {
		open(true, 1000, 60_000);
		out.send(text(20 * Outbox.PIECE), Outbox.Kind.STATE);
		sentExactly(8);
		out.alive();
		sentExactly(9);
		assertEquals(Outbox.ALIVE, sent.get(8));
	}

	@Test
	void theSmallMessageNeverClosesAConnectionWhoseWriteTakesLong() throws Exception {
		writeMillis = 1_000;
		open(true, 1000, 60_000, 200);
		out.send("{first}");
		sentExactly(1);
		Thread.sleep(300);
		out.alive();
		assertFalse(out.isOver());
		sentExactly(2);
		assertEquals(Outbox.ALIVE, sent.get(1));
	}

	/** The limit is for what waits, not for all that a connection ever gets. */
	@Test
	void whatIsWrittenNoLongerCounts() throws Exception {
		open(true, 1000, 60_000);
		for (int i = 1; i <= 5; i++) {
			out.send(text(600));
			sentExactly(i);
		}
		assertFalse(out.isOver());
	}

	@Test
	void aWriteThatTakesLongerThanTheLimitDisconnects() throws Exception {
		writeMillis = 5_000;
		open(true, 1000, 60_000, 200);
		out.send("{first}");
		sentExactly(1);
		out.send("{within the limit}");
		assertFalse(out.isOver());
		Thread.sleep(300);
		out.send("{after it}");
		assertEquals(CloseStatus.SESSION_NOT_RELIABLE.getCode(), closed.get(3, TimeUnit.SECONDS).getCode());
	}

	@Test
	void moreConfirmationsThanPiecesChangeNothing() throws Exception {
		open(true, 1000, 60_000);
		for (int i = 0; i < 50; i++) {
			out.confirmed();
		}
		out.send(text(20 * Outbox.PIECE), Outbox.Kind.STATE);
		sentExactly(8);
	}
}
