package unbbayes.ci.timeout;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.nio.file.Files;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;
import org.junit.runner.JUnitCore;

/**
 * The watchdog on real JUnit runs in a thread, with tiny budgets and the halt replaced
 * (UnBBayes#2611).
 */
public class WatchdogTest {

	@Rule
	public TemporaryFolder tmp = new TemporaryFolder();

	/** Sleeps until interrupted. */
	public static class Interruptible {
		@Test
		public void sleeps() throws Exception {
			Thread.sleep(60000);
		}
	}

	/** Ignores interrupts until told to stop. */
	public static class Stubborn {
		static volatile boolean stop;

		@Test
		public void spins() {
			while (!stop) {
				try {
					Thread.sleep(20);
				} catch (InterruptedException ignored) {
					// a test that swallows the interrupt: only the halt stops it
				}
			}
		}
	}

	/** Finishes well within its budget. */
	public static class Quick {
		@Test
		public void returns() {
		}
	}

	private static Thread runInThread(final Class<?> test) {
		Thread t = new Thread(new Runnable() {
			@Override
			public void run() {
				JUnitCore.runClasses(test);
			}
		}, "test-" + test.getSimpleName());
		t.start();
		return t;
	}

	private Watchdog dog(Thread t, AtomicInteger haltCode) throws Exception {
		Settings s = Settings.parse("floor=0.3,unknown=5,grace=0.5,period=20,dir=" + tmp.getRoot().getPath());
		final AtomicInteger code = haltCode;
		return new Watchdog(t, s, new Budgets(s), new TestClassDetector(), new Watchdog.Clock() {
			@Override
			public long millis() {
				return System.nanoTime() / 1000000L;
			}
		}, new Watchdog.Exit() {
			@Override
			public void halt(int c) {
				code.set(c);
				Stubborn.stop = true; // let the test thread end, as a real halt would
			}
		});
	}

	private static File onlyDump(File dir) {
		File[] files = dir.listFiles();
		assertNotNull(files);
		assertEquals(1, files.length);
		return files[0];
	}

	@Test(timeout = 20000)
	public void aTestThatStopsOnTheInterruptIsNotHaltedButTheForkIsMarkedFailed() throws Exception {
		AtomicInteger halt = new AtomicInteger(-1);
		Thread t = runInThread(Interruptible.class);
		Watchdog w = dog(t, halt);
		w.run();
		t.join();
		assertEquals("no halt", -1, halt.get());
		assertTrue(w.failed());
		assertEquals(Interruptible.class.getName(), w.failedClass());
		String dump = new String(Files.readAllBytes(onlyDump(tmp.getRoot()).toPath()), "UTF-8");
		assertTrue(dump, dump.startsWith("[class-timeout] " + Interruptible.class.getName() + " exceeded"));
		assertTrue(dump, dump.contains("Full thread dump"));
		assertTrue(dump, dump.contains("\"test-Interruptible\""));
	}

	@Test(timeout = 20000)
	public void aTestThatIgnoresTheInterruptIsHaltedWithTheExitCode() throws Exception {
		Stubborn.stop = false;
		AtomicInteger halt = new AtomicInteger(-1);
		Thread t = runInThread(Stubborn.class);
		Watchdog w = dog(t, halt);
		w.run();
		t.join();
		assertEquals(Watchdog.EXIT_CODE, halt.get());
		assertTrue(onlyDump(tmp.getRoot()).getName().startsWith(Stubborn.class.getName() + "-"));
	}

	@Test(timeout = 20000)
	public void aQuickTestIsLeftAlone() throws Exception {
		AtomicInteger halt = new AtomicInteger(-1);
		Thread t = runInThread(Quick.class);
		Watchdog w = dog(t, halt);
		w.run();
		t.join();
		assertEquals(-1, halt.get());
		assertFalse(w.failed());
		File[] files = tmp.getRoot().listFiles();
		assertEquals(0, files == null ? 0 : files.length);
	}
}
