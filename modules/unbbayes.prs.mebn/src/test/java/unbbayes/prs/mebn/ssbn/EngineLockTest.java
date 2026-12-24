package unbbayes.prs.mebn.ssbn;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import javax.swing.SwingUtilities;

import org.junit.After;
import org.junit.Test;

/** The engine's lock (#2959), on locks of the test's own; "another" is always another thread. */
public class EngineLockTest {

	private final EngineLock lock = new EngineLock();
	private final ExecutorService another = Executors.newSingleThreadExecutor();

	@After
	public void stopTheOtherThread() {
		another.shutdownNow();
	}

	@Test
	public void anotherThreadLearnsWhoHasTheEngineWithoutWaiting() throws Exception {
		EngineLock.Hold hold = lock.acquireNow("window one");
		try {
			another.submit(() -> lock.acquireNow("window two")).get(10, TimeUnit.SECONDS);
			fail("Two threads had the engine");
		} catch (ExecutionException e) {
			EngineBusyException busy = (EngineBusyException) e.getCause();
			assertEquals("window one", busy.getHolder());
			assertTrue(busy.getMessage(), busy.getMessage().contains("window one"));
		}
		hold.close();
		assertNull(lock.getHolder());
		another.submit(() -> lock.acquireNow("window two")).get(10, TimeUnit.SECONDS);
		assertEquals("window two", lock.getHolder());
	}

	@Test
	public void theSameThreadCanTakeItAgainAndKeepsItUntilTheFirstHoldCloses() {
		EngineLock.Hold outer = lock.acquireNow("a query");
		EngineLock.Hold inner = lock.acquire("its knowledge base");
		assertEquals("a query", lock.getHolder());
		inner.close();
		inner.close(); // a second close does nothing: the outer hold stays
		assertEquals("a query", lock.getHolder());
		outer.close();
		assertNull(lock.getHolder());
	}

	@Test
	public void acquireWaitsForTheEngine() throws Exception {
		EngineLock.Hold hold = lock.acquireNow("window one");
		Thread waiter = new Thread(() -> lock.acquire("a script").close());
		waiter.start();
		long end = System.nanoTime() + TimeUnit.SECONDS.toNanos(10);
		while (waiter.getState() != Thread.State.WAITING && System.nanoTime() < end) {
			Thread.sleep(1);
		}
		assertEquals(Thread.State.WAITING, waiter.getState());
		hold.close();
		waiter.join(10000);
		assertFalse(waiter.isAlive());
		assertNull(lock.getHolder());
	}

	@Test
	public void onlyTheHoldersThreadReleasesIt() throws Exception {
		EngineLock.Hold hold = lock.acquireNow("window one");
		try {
			another.submit(hold::close).get(10, TimeUnit.SECONDS);
			fail("Another thread released the engine");
		} catch (ExecutionException e) {
			assertTrue(e.getCause() instanceof IllegalMonitorStateException);
		}
		assertEquals("window one", lock.getHolder());
		hold.close();
		assertNull(lock.getHolder());
	}

	@Test(expected = IllegalArgumentException.class)
	public void theHolderHasAName() {
		lock.acquireNow(" ");
	}

	/** @return what acquire prints on standard error */
	private String warningOfAcquire(boolean onInterfaceThread) throws Exception {
		PrintStream original = System.err;
		ByteArrayOutputStream printed = new ByteArrayOutputStream();
		System.setErr(new PrintStream(printed, true));
		try {
			if (onInterfaceThread) {
				SwingUtilities.invokeAndWait(() -> lock.acquire("a script").close());
			} else {
				lock.acquire("a script").close();
			}
		} finally {
			System.setErr(original);
		}
		return printed.toString();
	}

	@Test
	public void waitingOnTheInterfaceThreadPrintsAWarning() throws Exception {
		assertFalse(warningOfAcquire(false).contains("[EngineLock]"));
		String warning = warningOfAcquire(true);
		assertTrue(warning, warning.contains("[EngineLock]") && warning.contains("a script"));
	}

	@Test
	public void theWarningNamesThePluginAndNotTheEngine() {
		StackTraceElement plugin = new StackTraceElement("org.example.QueryButton", "actionPerformed", "Q.java", 7);
		assertEquals(plugin, EngineLock.findCaller(new StackTraceElement[] {
				new StackTraceElement(EngineLock.class.getName(), "acquire", "EngineLock.java", 1),
				new StackTraceElement(HeadlessMebn.class.getName(), "query", "HeadlessMebn.java", 1),
				new StackTraceElement("java.lang.reflect.Method", "invoke", "Method.java", 1),
				plugin,
				new StackTraceElement("javax.swing.AbstractButton", "doClick", "AbstractButton.java", 1)}));
	}
}
