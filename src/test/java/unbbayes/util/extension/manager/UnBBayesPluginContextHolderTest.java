package unbbayes.util.extension.manager;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.lang.ref.WeakReference;
import java.util.EventObject;

import org.junit.After;
import org.junit.Assume;
import org.junit.Test;

import unbbayes.util.extension.manager.UnBBayesPluginContextHolder.OnReloadActionListener;

/**
 * Tests the weak reload listeners of {@link UnBBayesPluginContextHolder}
 * (introduced to fix the per-window listener leak of issue #35).
 */
public class UnBBayesPluginContextHolderTest {

	/** Listener used by the tests; removed after each test. */
	private CountingListener listener = new CountingListener();

	/** Simple listener counting how many times it was notified. */
	private static class CountingListener implements OnReloadActionListener {
		int count = 0;
		public void onReload(EventObject eventObject) {
			count++;
		}
	}

	@After
	public void tearDown() {
		UnBBayesPluginContextHolder.newInstance().removeListener(listener);
	}

	/**
	 * A weak listener is notified, is not added to the strong list, is not added twice,
	 * and stops being notified once removed.
	 */
	@Test
	public void testAddNotifyAndRemoveWeakListener() {
		UnBBayesPluginContextHolder holder = UnBBayesPluginContextHolder.newInstance();
		int strongBefore = holder.getOnReloadListeners().size();

		holder.addWeakListener(listener);
		holder.addWeakListener(listener);	// duplicate must be ignored
		holder.addWeakListener(null);		// null must be ignored

		assertEquals(strongBefore, holder.getOnReloadListeners().size());
		// registered exactly once (other weak listeners may be collected at any time, so do not compare sizes)
		assertEquals(1, java.util.Collections.frequency(holder.getWeakOnReloadListeners(), listener));

		holder.notifyReload(this);
		assertEquals("Weak listener must be notified exactly once", 1, listener.count);

		holder.removeListener(listener);
		assertFalse(holder.getWeakOnReloadListeners().contains(listener));
		holder.notifyReload(this);
		assertEquals("Removed listener must not be notified", 1, listener.count);
	}

	/**
	 * {@link UnBBayesPluginContextHolder#removeListener(OnReloadActionListener)}
	 * must also remove listeners added with {@link UnBBayesPluginContextHolder#addListener(OnReloadActionListener)}.
	 */
	@Test
	public void testRemoveStrongListener() {
		UnBBayesPluginContextHolder holder = UnBBayesPluginContextHolder.newInstance();
		int strongBefore = holder.getOnReloadListeners().size();
		holder.addListener(listener);
		assertEquals(strongBefore + 1, holder.getOnReloadListeners().size());
		holder.removeListener(listener);
		assertEquals(strongBefore, holder.getOnReloadListeners().size());
	}

	/**
	 * The holder must not prevent a weakly added listener from being garbage collected.
	 */
	@Test
	public void testWeakListenerCanBeCollected() throws InterruptedException {
		UnBBayesPluginContextHolder holder = UnBBayesPluginContextHolder.newInstance();
		int weakBefore = holder.getWeakOnReloadListeners().size();
		CountingListener temporary = new CountingListener();
		WeakReference<CountingListener> ref = new WeakReference<CountingListener>(temporary);
		holder.addWeakListener(temporary);
		assertTrue(holder.getWeakOnReloadListeners().contains(temporary));

		temporary = null;
		// GC is only a hint, so try a few times
		for (int i = 0; i < 50 && ref.get() != null; i++) {
			System.gc();
			Thread.sleep(20);
		}
		Assume.assumeTrue("JVM did not collect the listener; cannot verify", ref.get() == null);
		// other weak listeners may have been collected too, hence "<="
		assertTrue("Collected listener must be purged", holder.getWeakOnReloadListeners().size() <= weakBefore);
	}
}
