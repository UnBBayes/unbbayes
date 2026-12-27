package unbbayes.prs.mln;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.util.ArrayList;
import java.util.List;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import tuffy.infer.InferBucket;
import tuffy.util.TuffyThrownError;

/** A failure on one of Tuffy's own threads stops the inference, with a message (#654). Needs no database. */
public class NewPartInferTest {

	private final List<Throwable> elsewhere = new ArrayList<Throwable>();
	private final Thread.UncaughtExceptionHandler programs = (thread, error) -> elsewhere.add(error);
	private Thread.UncaughtExceptionHandler saved;

	@Before
	public void setTheProgramsHandler() {
		saved = Thread.getDefaultUncaughtExceptionHandler();
		Thread.setDefaultUncaughtExceptionHandler(programs);
	}

	@After
	public void putTheHandlerBack() {
		Thread.setDefaultUncaughtExceptionHandler(saved);
	}

	/** Starts one of Tuffy's threads, which fails, and waits for it, as Tuffy does. */
	private static double failOnTuffysThread(Error error) {
		return waitFor(new InferBucket.CompWorker(new InferBucket(null)) {
			@Override
			public void run() {
				throw error;
			}
		});
	}

	private static double waitFor(Thread thread) {
		thread.start();
		try {
			thread.join();
		} catch (InterruptedException e) {
			throw new AssertionError(e);
		}
		return 1;
	}

	@Test
	public void aFailureOnTuffysThreadStopsTheInference() {
		for (Error error : new Error[] {new OutOfMemoryError("Java heap space"), new TuffyThrownError("stopped")}) {
			try {
				NewPartInfer.withTuffysThreads(() -> failOnTuffysThread(error));
				fail("an incomplete answer");
			} catch (TuffyThrownError stopped) {
				assertSame(error, stopped.getCause());
				assertTrue(stopped.getMessage(), stopped.getMessage().contains(error.getMessage()));
			}
			assertSame("the program's handler is back", programs, Thread.getDefaultUncaughtExceptionHandler());
		}
		assertEquals(0, elsewhere.size());
	}

	/** Other threads of UnBBayes may fail meanwhile: that is not Tuffy's failure, and the program's handler gets it. */
	@Test
	public void otherThreadsAreLeftAlone() {
		final Error error = new Error("another window");
		assertEquals(1, NewPartInfer.withTuffysThreads(() -> waitFor(new Thread(() -> {
			throw error;
		}))), 0);
		assertEquals(1, elsewhere.size());
		assertSame(error, elsewhere.get(0));
	}

	@Test
	public void theHandlerIsBackAfterAnErrorOfTheWork() {
		try {
			NewPartInfer.withTuffysThreads(() -> {
				throw new IllegalStateException("the work");
			});
			fail();
		} catch (IllegalStateException expected) {
			assertSame(programs, Thread.getDefaultUncaughtExceptionHandler());
		}
	}
}
