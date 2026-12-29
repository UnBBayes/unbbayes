package unbbayes.web.editing;

import java.io.IOException;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.locks.Condition;
import java.util.concurrent.locks.ReentrantLock;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.PingMessage;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketMessage;
import org.springframework.web.socket.WebSocketSession;

/**
 * One client's outbound queue, drained by its own (virtual) thread, so that no other thread
 * ever writes to the client's socket. A client that stops reading blocks only its own thread;
 * once more than {@code bufferSizeLimit} characters wait (see {@link Kind} for what isn't counted), or one write has taken
 * longer than {@code sendTimeLimitMillis}, the client is disconnected and catches up on reconnect.
 * <p>
 * To a client that asked for it, a message of more than {@link #PIECE} bytes goes in pieces (#3809), so that a large network
 * also gets through a slow connection: the limit on a write then counts for one piece, and the client can see that something
 * comes. A piece is a text message of its own: {@link #MORE} or {@link #LAST}, then its part of the text. No other message
 * starts with one of these characters. The client confirms every piece, and at most {@link #UNDER_WAY} are on their way, so
 * that they don't pile up somewhere between the two. A client that has confirmed none for {@code confirmLimitMillis} is
 * disconnected: a browser answers pings by itself, also when its page has stopped.
 * <p>
 * Only a ping and the small message {@link #ALIVE} overtake what waits. Everything else keeps its order.
 */
final class Outbox {

	/** The most bytes of text in one piece, in UTF-8. */
	static final int PIECE = 1 << 16;
	/** How many pieces may be on their way without a confirmation. */
	static final int UNDER_WAY = 8;
	/** Starts a piece that is followed by more of the same message. */
	static final char MORE = '+';
	/** Starts the last piece of a message. */
	static final char LAST = '.';

	/** Says to the page that the connection works, which can't see a ping (#3809). */
	static final String ALIVE = "{\"type\":\"alive\"}";

	/** What a message is, which decides how it waits. */
	enum Kind {
		/** Counts towards the limit. */
		ORDINARY,
		/** The network, which a client gets first. It may be larger than the limit on its own, so it isn't counted. */
		STATE,
		/** Takes the place of beliefs that still wait, which nobody needs any more. So at most one waits, and it isn't counted. */
		BELIEFS
	}

	private static final Logger log = LoggerFactory.getLogger(Outbox.class);

	/** A message that waits; {@code sent} characters of it are on their way in pieces. */
	private static final class Waiting {
		final String text;
		final Kind kind;
		int sent;

		Waiting(String text, Kind kind) {
			this.text = text;
			this.kind = kind;
		}

		long counted() {
			return kind == Kind.ORDINARY ? text.length() : 0;
		}
	}

	private final WebSocketSession session;
	private final long sendTimeLimitNanos;
	private final long bufferSizeLimit;
	private final boolean inPieces;
	private final long confirmLimitNanos;
	private final Thread sender;
	/** When the write in progress started, or 0 when none is. */
	private final AtomicLong writingSince = new AtomicLong();
	private final AtomicBoolean closed = new AtomicBoolean();

	/** Guards everything below. */
	private final ReentrantLock lock = new ReentrantLock();
	private final Condition changed = lock.newCondition();
	private final Deque<Waiting> waiting = new ArrayDeque<>();
	private long queued;
	private boolean pingWaits;
	private boolean aliveWaits;
	private int underWay;
	/** When the client last confirmed a piece, or got one while none was on its way. */
	private long confirmedAt;

	/**
	 * @param inPieces           whether the client asked for long messages in pieces
	 * @param confirmLimitMillis how long it may confirm none while some are on their way
	 */
	Outbox(WebSocketSession session, int sendTimeLimitMillis, int bufferSizeLimit, boolean inPieces, long confirmLimitMillis) {
		this.session = session;
		this.sendTimeLimitNanos = sendTimeLimitMillis * 1_000_000L;
		this.bufferSizeLimit = bufferSizeLimit;
		this.inPieces = inPieces;
		this.confirmLimitNanos = confirmLimitMillis * 1_000_000L;
		this.sender = Thread.ofVirtual().name("ws-out").unstarted(this::drain);
		sender.start();
	}

	WebSocketSession session() {
		return session;
	}

	/** Queues a message; never blocks. */
	void send(String text) {
		send(text, Kind.ORDINARY);
	}

	/** Queues a message; never blocks. */
	void send(String text, Kind kind) {
		if (isOver()) {
			return;
		}
		long since = writingSince.get();
		if (since != 0 && System.nanoTime() - since > sendTimeLimitNanos) {
			close("a write took longer than the limit");
			return;
		}
		Waiting message = new Waiting(text, kind);
		boolean tooMany;
		lock.lock();
		try {
			tooMany = queued + message.counted() > bufferSizeLimit;
			if (!tooMany) {
				if (kind == Kind.BELIEFS) {
					waiting.removeIf(w -> w.kind == Kind.BELIEFS && w.sent == 0);
				}
				queued += message.counted();
				waiting.add(message);
				changed.signal();
			}
		} finally {
			lock.unlock();
		}
		if (tooMany) {
			close("too many messages waiting");
		}
	}

	/** Asks the client whether it is there; its pong comes back by itself. It goes before everything that waits. Never blocks. */
	void ping() {
		lock.lock();
		try {
			pingWaits = true;
			changed.signal();
		} finally {
			lock.unlock();
		}
	}

	/**
	 * Tells the page that the connection works. Like a ping it goes before everything that waits, and never closes the
	 * connection, however long a write takes (#3809). Never blocks.
	 */
	void alive() {
		lock.lock();
		try {
			aliveWaits = true;
			changed.signal();
		} finally {
			lock.unlock();
		}
	}

	/** The client has got one more piece. */
	void confirmed() {
		lock.lock();
		try {
			if (underWay > 0) {
				underWay--;
				confirmedAt = System.nanoTime();
				changed.signal();
			}
		} finally {
			lock.unlock();
		}
	}

	/** The sender's thread: writes one message or piece after the other, and waits in between. */
	private void drain() {
		try {
			while (!closed.get()) {
				WebSocketMessage<?> next = next();
				if (next == null) {
					close("no piece was confirmed for too long");
					return;
				}
				if (isOver() || !session.isOpen()) {
					return;
				}
				writingSince.set(System.nanoTime());
				session.sendMessage(next);
				writingSince.set(0);
				written();
			}
		} catch (InterruptedException e) {
			// closed meanwhile
		} catch (IOException | RuntimeException e) {
			close("send failed: " + e);
		}
	}

	/** Waits for what to write next. Null if the client has confirmed no piece for too long. */
	private WebSocketMessage<?> next() throws InterruptedException {
		lock.lockInterruptibly();
		try {
			while (true) {
				if (underWay > 0 && System.nanoTime() - confirmedAt > confirmLimitNanos) {
					return null;
				}
				if (pingWaits) {
					pingWaits = false;
					return new PingMessage();
				}
				if (aliveWaits) {
					aliveWaits = false;
					return new TextMessage(ALIVE);
				}
				Waiting first = waiting.peek();
				if (first != null) {
					int end = inPieces ? endOfPiece(first.text, first.sent) : first.text.length();
					if (first.sent == 0 && end == first.text.length()) {
						first.sent = end;
						return new TextMessage(first.text);
					}
					if (underWay < UNDER_WAY) {
						String piece = (end == first.text.length() ? LAST : MORE) + first.text.substring(first.sent, end);
						first.sent = end;
						if (underWay++ == 0) {
							confirmedAt = System.nanoTime();
						}
						return new TextMessage(piece);
					}
				}
				if (underWay > 0) {
					changed.awaitNanos(confirmLimitNanos - (System.nanoTime() - confirmedAt) + 1);
				} else {
					changed.await();
				}
			}
		} finally {
			lock.unlock();
		}
	}

	/** Takes a message out once all of it is written; until then it counts. */
	private void written() {
		lock.lock();
		try {
			Waiting first = waiting.peek();
			if (first != null && first.sent == first.text.length()) {
				waiting.remove();
				queued -= first.counted();
			}
		} finally {
			lock.unlock();
		}
	}

	/** Where the piece that starts at {@code start} ends: at {@link #PIECE} bytes, and never inside a character. */
	static int endOfPiece(String text, int start) {
		int bytes = 0;
		int i = start;
		while (i < text.length()) {
			int c = text.codePointAt(i);
			bytes += c < 0x80 ? 1 : c < 0x800 ? 2 : c < 0x10000 ? 3 : 4;
			if (bytes > PIECE) {
				return i;
			}
			i += Character.charCount(c);
		}
		return i;
	}

	/**
	 * Disconnects the client and drops what waits. The close runs on a thread of its own, since
	 * closing a socket nobody reads can block too.
	 */
	void close(String why) {
		if (closed.compareAndSet(false, true)) {
			log.debug("disconnecting a client: {}", why);
			drop();
			Thread.ofVirtual().name("ws-close").start(() -> {
				try {
					session.close(CloseStatus.SESSION_NOT_RELIABLE);
				} catch (IOException | RuntimeException ignored) {
					// it is gone already
				}
			});
		}
	}

	/** Whether nothing more may be sent: the client went away or was disconnected, or its sign-in ended (#1349). */
	boolean isOver() {
		return closed.get() || SignedInSockets.ended(session);
	}

	/** Stops the sender after the client went away. */
	void dispose() {
		closed.set(true);
		drop();
	}

	private void drop() {
		sender.interrupt();
		lock.lock();
		try {
			waiting.clear();
			queued = 0;
		} finally {
			lock.unlock();
		}
	}
}
