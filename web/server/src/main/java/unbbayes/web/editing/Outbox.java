package unbbayes.web.editing;

import java.io.IOException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.PingMessage;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;

/**
 * One client's outbound queue, drained by its own (virtual) thread, so that no other thread
 * ever writes to the client's socket. A client that stops reading blocks only its own thread;
 * once more than {@code bufferSizeLimit} characters wait (not counting a joining client's state,
 * which may be bigger on its own), or one write has taken longer than
 * {@code sendTimeLimitMillis}, the client is disconnected and catches up on reconnect.
 */
final class Outbox {

	private static final Logger log = LoggerFactory.getLogger(Outbox.class);

	private final WebSocketSession session;
	private final long sendTimeLimitNanos;
	private final long bufferSizeLimit;
	private final ExecutorService sender = Executors.newSingleThreadExecutor(Thread.ofVirtual().name("ws-out").factory());
	private final AtomicLong queued = new AtomicLong();
	/** When the write in progress started, or 0 when none is. */
	private final AtomicLong writingSince = new AtomicLong();
	private final AtomicBoolean closed = new AtomicBoolean();

	Outbox(WebSocketSession session, int sendTimeLimitMillis, int bufferSizeLimit) {
		this.session = session;
		this.sendTimeLimitNanos = sendTimeLimitMillis * 1_000_000L;
		this.bufferSizeLimit = bufferSizeLimit;
	}

	WebSocketSession session() {
		return session;
	}

	/** Queues a message; never blocks. */
	void send(String text) {
		send(text, false);
	}

	/**
	 * Queues a message; never blocks.
	 *
	 * @param outsideTheLimit true for the one message a join sends first, the network's state,
	 *                        which may be bigger than the limit on its own: it is not counted,
	 *                        so the limit bounds only the messages that follow it
	 */
	void send(String text, boolean outsideTheLimit) {
		if (isOver()) {
			return;
		}
		long since = writingSince.get();
		if (since != 0 && System.nanoTime() - since > sendTimeLimitNanos) {
			close("a write took longer than the limit");
			return;
		}
		long counted = outsideTheLimit ? 0 : text.length();
		if (queued.addAndGet(counted) > bufferSizeLimit) {
			close("too many messages waiting");
			return;
		}
		try {
			sender.execute(() -> {
				try {
					if (!isOver() && session.isOpen()) {
						writingSince.set(System.nanoTime());
						session.sendMessage(new TextMessage(text));
					}
				} catch (IOException | RuntimeException e) {
					close("send failed: " + e);
				} finally {
					writingSince.set(0);
					queued.addAndGet(-counted);
				}
			});
		} catch (RejectedExecutionException e) {
			// closed meanwhile
		}
	}

	/** Asks the client whether it is there; its pong comes back by itself. Never blocks. */
	void ping() {
		if (isOver()) {
			return;
		}
		try {
			sender.execute(() -> {
				try {
					if (!isOver() && session.isOpen()) {
						session.sendMessage(new PingMessage());
					}
				} catch (IOException | RuntimeException e) {
					close("ping failed: " + e);
				}
			});
		} catch (RejectedExecutionException e) {
			// closed meanwhile
		}
	}

	/**
	 * Disconnects the client and drops what waits. The close runs on a thread of its own, since
	 * closing a socket nobody reads can block too.
	 */
	void close(String why) {
		if (closed.compareAndSet(false, true)) {
			log.debug("disconnecting a client: {}", why);
			sender.shutdownNow();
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
		sender.shutdownNow();
	}
}
