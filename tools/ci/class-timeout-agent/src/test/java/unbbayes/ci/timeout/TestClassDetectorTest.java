package unbbayes.ci.timeout;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.Test;
import org.junit.runner.JUnitCore;

import junit.framework.TestCase;

/** Naming the running test class from a stack sample (UnBBayes#2611). */
public class TestClassDetectorTest {

	/** A test class that blocks until released; run by JUnitCore, not by Surefire (nested). */
	public static class Blocking {
		static CountDownLatch started;
		static CountDownLatch release;

		@Test
		public void waits() throws Exception {
			started.countDown();
			Helper.await(release);
		}
	}

	/** Not a test class; frames of it sit inside the test frame. */
	static final class Helper {
		static void await(CountDownLatch l) throws InterruptedException {
			l.await();
		}
	}

	/** A JUnit 3 test class. */
	public static class Old extends TestCase {
		public void testNothing() {
		}
	}

	private static StackTraceElement frame(String cls) {
		return new StackTraceElement(cls, "m", null, -1);
	}

	@Test
	public void namesTheClassTheRunnerInvokedFromARealStack() throws Exception {
		Blocking.started = new CountDownLatch(1);
		Blocking.release = new CountDownLatch(1);
		final AtomicReference<Thread> runner = new AtomicReference<Thread>();
		Thread t = new Thread() {
			@Override
			public void run() {
				runner.set(this);
				JUnitCore.runClasses(Blocking.class);
			}
		};
		t.start();
		Blocking.started.await();
		try {
			String name = new TestClassDetector().detect(t.getStackTrace(), getClass().getClassLoader());
			assertEquals(Blocking.class.getName(), name);
		} finally {
			Blocking.release.countDown();
			t.join();
		}
	}

	@Test
	public void helpersAndInnerTestClassesDoNotChangeTheAnswer() {
		StackTraceElement[] stack = { // innermost first
				frame(Helper.class.getName()), frame(Old.class.getName()), // a test class used as a helper
				frame(Blocking.class.getName()), frame("sun.reflect.NativeMethodAccessorImpl"),
				frame("org.junit.runners.model.FrameworkMethod$1"), frame("org.junit.runners.ParentRunner"),
				frame("org.apache.maven.surefire.junit4.JUnit4Provider"),
				frame("org.apache.maven.surefire.booter.ForkedBooter") };
		assertEquals(Blocking.class.getName(), new TestClassDetector().detect(stack, getClass().getClassLoader()));
	}

	@Test
	public void unknownWhenRunningTestsButNoTestClassIsOnTheStack() {
		StackTraceElement[] stack = { frame("no.such.Clazz"), frame("org.junit.runners.ParentRunner"),
				frame("org.apache.maven.surefire.booter.ForkedBooter") };
		assertEquals(TestClassDetector.UNKNOWN, new TestClassDetector().detect(stack, getClass().getClassLoader()));
	}

	@Test
	public void nullWhenNotRunningTests() {
		StackTraceElement[] stack = { frame("java.io.FileInputStream"),
				frame("org.apache.maven.surefire.booter.ForkedBooter") };
		assertNull(new TestClassDetector().detect(stack, getClass().getClassLoader()));
	}

	@Test
	public void recognisesJUnit3AndJUnit4TestClasses() {
		assertTrue(TestClassDetector.isTestClass(Old.class));
		assertTrue(TestClassDetector.isTestClass(Blocking.class));
		assertFalse(TestClassDetector.isTestClass(Helper.class));
		assertFalse(TestClassDetector.isTestClass(String.class));
	}
}
