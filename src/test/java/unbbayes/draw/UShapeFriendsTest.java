package unbbayes.draw;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.Test;

/**
 * {@link UShape#sendMessageToFriends(String)} while friends change (issue #1289). The CI flake was a
 * {@code ConcurrentModificationException} from iterating the friends list while it changed; the
 * list is now copy-on-write, so the message goes to the friends there were when it started.
 */
public class UShapeFriendsTest {

	/** A shape that counts messages and, if given, runs something when one arrives. */
	private static class Friend extends UShape {
		private static final long serialVersionUID = 1L;
		final AtomicInteger received = new AtomicInteger();
		Runnable onMessage;

		Friend() {
			super(null, null, 0, 0, 10, 10);
		}

		@Override
		public void receiveMessage(String msg) {
			received.incrementAndGet();
			if (onMessage != null) {
				onMessage.run();
			}
		}
	}

	/**
	 * A friend that adds and removes friends of the sender while it is being told: before the fix the
	 * next step of the iteration threw {@code ConcurrentModificationException}.
	 */
	@Test
	public void aFriendChangingTheListDuringTheMessageIsSafe() {
		final Friend sender = new Friend();
		final Friend first = new Friend(), second = new Friend(), added = new Friend();
		sender.addFriend(first);
		sender.addFriend(second);
		first.onMessage = new Runnable() {
			public void run() {
				sender.addFriend(added);
				sender.removeFriend(second);
			}
		};

		sender.sendMessageToFriends(UShape.STATE_MOVE);

		assertEquals(1, first.received.get());
		assertEquals("the snapshot still had the removed friend", 1, second.received.get());
		assertEquals("a friend added meanwhile waits for the next message", 0, added.received.get());
		sender.sendMessageToFriends(UShape.STATE_MOVE);
		assertEquals(1, added.received.get());
		assertEquals("the removed friend got nothing more", 1, second.received.get());
	}

	/**
	 * One thread tells the friends a shape moved (what {@code setNewSize} does, the frame in the CI
	 * failure) while another adds and removes friends. It calls {@code sendMessageToFriends}
	 * directly: {@code setNewSize} also moves the component, and the AWT events that sends need a
	 * canvas this test doesn't have.
	 */
	@Test(timeout = 30000)
	public void tellingFriendsWhileAnotherThreadChangesThemIsSafe() throws Exception {
		final Friend shape = new Friend();
		for (int i = 0; i < 20; i++) {
			shape.addFriend(new Friend());
		}
		final List<Throwable> errors = Collections.synchronizedList(new ArrayList<Throwable>());
		final CountDownLatch start = new CountDownLatch(1);
		Thread resizer = new Thread(new Runnable() {
			public void run() {
				try {
					start.await();
					for (int i = 0; i < 2000; i++) {
						shape.sendMessageToFriends(UShape.STATE_MOVE);
					}
				} catch (Throwable t) {
					errors.add(t);
				}
			}
		});
		Thread linker = new Thread(new Runnable() {
			public void run() {
				try {
					start.await();
					for (int i = 0; i < 2000; i++) {
						Friend f = new Friend();
						shape.addFriend(f);
						shape.removeFriend(f);
					}
				} catch (Throwable t) {
					errors.add(t);
				}
			}
		});
		resizer.start();
		linker.start();
		start.countDown();
		resizer.join(TimeUnit.SECONDS.toMillis(25));
		linker.join(TimeUnit.SECONDS.toMillis(25));
		assertTrue("errors: " + errors, errors.isEmpty());
		assertEquals("the 20 friends are still there", 20, shape.getFriends().size());
	}
}
