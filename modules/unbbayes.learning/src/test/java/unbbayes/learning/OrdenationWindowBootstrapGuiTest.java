package unbbayes.learning;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import java.awt.GraphicsEnvironment;
import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import javax.swing.SwingUtilities;

import org.junit.After;
import org.junit.Assume;
import org.junit.Before;
import org.junit.Test;

import unbbayes.learning.bench.Dag;
import unbbayes.learning.bench.Dataset;
import unbbayes.learning.bench.StructureLearner;
import unbbayes.learning.bootstrap.BootstrapArcStrength;
import unbbayes.prs.Node;

/**
 * The algorithm window offers bootstrap averaging for Tabu and HillClimbing only, runs it with the window's
 * options, shows the progress and can cancel it (issue #1863); a cancelled run that finishes late is ignored
 * (#1087). The window is built but not shown (it is modal) and driven through its components on the event thread;
 * needs a display (e.g. Xvfb), skipped when headless.
 */
public class OrdenationWindowBootstrapGuiTest {

	private OrdenationWindow window;
	private final List<String> errors = new ArrayList<String>();

	@Before
	public void setUp() throws Exception {
		Assume.assumeFalse("needs a display", GraphicsEnvironment.isHeadless());
		window = onEdt(new Callable<OrdenationWindow>() {
			public OrdenationWindow call() {
				// on the event thread too (#1924): reading the data sets the main window's cursor when one is open
				// (another GUI test of this JVM may have left it registered)
				final ConstructionController chest = new ConstructionController(new File("examples/Chest_Clinic.txt"));
				assertTrue(chest.isLoaded());
				OrdenationWindow w = new OrdenationWindow(chest.getVariables(), chest.getMatrix(), chest.getVector(),
						chest.getCaseNumber(), chest.isCompacted(), false);
				w.getController().setErrorPrompt(new OrdenationInterationController.ErrorPrompt() {
					public void show(String message) {
						errors.add(message);
					}
				});
				return w;
			}
		});
	}

	@After
	public void tearDown() throws Exception {
		if (window != null) {
			onEdt(new Callable<Void>() {
				public Void call() {
					window.getController().cancelBootstrap();
					window.dispose();
					return null;
				}
			});
		}
	}

	/**
	 * Runs {@code task} on the event thread and waits for it; shared by the Learning GUI tests. Don't call it from
	 * the event thread, and don't pass a task that opens a modal dialog: it would wait until the dialog closes
	 * (see {@code StructureStepGuiTest#startOnTheEventThread} for that case, #1924).
	 *
	 * @param task what to run
	 * @return the task's result
	 * @throws Exception the task's exception; an {@link Error} (a failed assertion) comes back as the
	 *         {@code InvocationTargetException} of {@code invokeAndWait}
	 */
	static <T> T onEdt(Callable<T> task) throws Exception {
		final AtomicReference<T> result = new AtomicReference<T>();
		final AtomicReference<Exception> failure = new AtomicReference<Exception>();
		SwingUtilities.invokeAndWait(new Runnable() {
			public void run() {
				try {
					result.set(task.call());
				} catch (Exception e) {
					failure.set(e);
				}
			}
		});
		if (failure.get() != null) {
			throw failure.get();
		}
		return result.get();
	}

	/** Selects a paradigm (0 Scoring, 1 IC) and an algorithm; returns whether the option is enabled. */
	private boolean offeredFor(final int paradigm, final String algorithm) throws Exception {
		return onEdt(new Callable<Boolean>() {
			public Boolean call() {
				window.getParadigmList().setSelectedIndex(paradigm);
				window.getAlgorithmList().setSelectedItem(algorithm);
				assertEquals(algorithm, window.getAlgorithmList().getSelectedItem());
				return window.getBootstrapCheck().isEnabled();
			}
		});
	}

	/** Waits until the window's run ended. */
	private void waitForTheRun() throws Exception {
		for (int i = 0; i < 600; i++) {
			boolean running = onEdt(new Callable<Boolean>() {
				public Boolean call() {
					return window.getController().isBootstrapRunning();
				}
			});
			if (!running) {
				return;
			}
			Thread.sleep(50);
		}
		throw new AssertionError("the run did not end");
	}

	@Test
	public void theOptionIsOfferedForTabuAndHillClimbingOnly() throws Exception {
		assertFalse("the default, GES", offeredFor(0, "GES"));
		assertFalse(offeredFor(0, "K2"));
		assertFalse(offeredFor(0, "B"));
		assertFalse(offeredFor(0, "GES_DAG"));
		assertFalse(offeredFor(0, "MMHC"));
		assertTrue(offeredFor(0, "Tabu"));
		assertTrue(offeredFor(0, "HillClimbing"));
		assertFalse(offeredFor(1, AlgorithmController.INDEPENDENCE_ALGORITHM_PC_STABLE));
		assertFalse(offeredFor(1, AlgorithmController.INDEPENDENCE_ALGORITHM_PC_STABLE_DAG));
	}

	/** The fields have the benchmark's defaults, follow the option, and the option is cleared on K2. */
	@Test
	public void theFieldsFollowTheOption() throws Exception {
		assertTrue(offeredFor(0, "Tabu"));
		onEdt(new Callable<Void>() {
			public Void call() {
				assertEquals("50", window.getResamplesField().getText());
				assertEquals("0.5", window.getThresholdField().getText());
				assertEquals("1", window.getSeedField().getText());
				assertFalse(window.getResamplesField().isEnabled());
				window.getBootstrapCheck().setSelected(true);
				assertTrue(window.getResamplesField().isEnabled());
				assertTrue(window.getThresholdField().isEnabled());
				assertTrue(window.getSeedField().isEnabled());
				window.getAlgorithmList().setSelectedItem("K2");
				assertFalse("cleared, not left ticked and disabled", window.getBootstrapCheck().isSelected());
				assertFalse(window.getResamplesField().isEnabled());
				return null;
			}
		});
	}

	/** Tabu + bootstrap, 3 resamples: Continue learns the averaged network and closes the window. */
	@Test(timeout = 60000)
	public void tabuWithBootstrapLearnsAStructure() throws Exception {
		assertTrue(offeredFor(0, "Tabu"));
		onEdt(new Callable<Void>() {
			public Void call() {
				window.getBootstrapCheck().setSelected(true);
				window.getResamplesField().setText("3");
				window.getContinueButton().doClick();
				assertTrue(window.getController().isBootstrapRunning());
				assertTrue("Cancel shows while it runs", window.getCancelRunButton().isVisible());
				assertFalse("Continue is locked", window.getContinueButton().isEnabled());
				return null;
			}
		});
		waitForTheRun();
		assertEquals(new ArrayList<String>(), errors);
		OrdenationInterationController controller = window.getController();
		assertNotNull(controller.getBootstrapNetwork());
		assertTrue(controller.getBootstrapNetwork().arcCount() > 0);
		assertArrayEquals(new String[] { "Scoring", "Tabu", "BIC", "" }, controller.getPamp());
		assertFalse("the window closed", onEdt(new Callable<Boolean>() {
			public Boolean call() {
				return window.isDisplayable();
			}
		}));
	}

	/** Cancel while it runs: the window stays, unlocked, with no network and no message. */
	@Test(timeout = 60000)
	public void cancelReturnsToTheWindow() throws Exception {
		assertTrue(offeredFor(0, "Tabu"));
		onEdt(new Callable<Void>() {
			public Void call() {
				window.getBootstrapCheck().setSelected(true);
				window.getResamplesField().setText("10000");
				window.getContinueButton().doClick();
				return null;
			}
		});
		// wait for the first resamples to show in the progress label
		for (int i = 0; i < 400; i++) {
			String text = onEdt(new Callable<String>() {
				public String call() {
					return window.label.getText();
				}
			});
			if (!text.startsWith(java.text.MessageFormat.format(LearningWindows.text("bootstrapProgress"), 0, 10000))) {
				break;
			}
			Thread.sleep(50);
		}
		onEdt(new Callable<Void>() {
			public Void call() {
				assertTrue(window.getController().isBootstrapRunning());
				window.getCancelRunButton().doClick();
				return null;
			}
		});
		waitForTheRun();
		onEdt(new Callable<Void>() {
			public Void call() {
				assertTrue("the window is still open", window.isDisplayable());
				assertFalse(window.getCancelRunButton().isVisible());
				assertTrue(window.getContinueButton().isEnabled());
				assertTrue(window.getBootstrapCheck().isSelected());
				assertEquals(0, window.progress.getValue());
				return null;
			}
		});
		assertNull(window.getController().getBootstrapNetwork());
		assertNull(window.getController().getPamp()[1]);
		assertEquals(new ArrayList<String>(), errors);
	}

	/**
	 * A bootstrap run whose {@link #learn} waits for the test, standing for a slow search; it also stands for one
	 * that ignores Cancel and the interrupt (a search between two checks), so it can still finish after the run
	 * was cancelled. Returns {@link #result}.
	 */
	private static final class HeldRunner extends BootstrapStructureRunner {
		final CountDownLatch started = new CountDownLatch(1);
		final CountDownLatch release = new CountDownLatch(1);
		final CountDownLatch finished = new CountDownLatch(1);
		final Dag result;

		HeldRunner(Dag result) {
			super(1, 0.5, 1);
			this.result = result;
		}

		@Override
		public Dag learn(StructureLearner base, Dataset data, CancelFlag cancel,
				BootstrapArcStrength.Progress progress) {
			started.countDown();
			boolean interrupted = false;
			while (true) {
				try {
					release.await();
					break;
				} catch (InterruptedException e) {
					interrupted = true; // Cancel interrupts the worker; this run goes on regardless
				}
			}
			finished.countDown();
			if (interrupted) {
				Thread.currentThread().interrupt();
			}
			return result;
		}
	}

	/**
	 * A stale run is ignored (#1087, follow-up of #1863): the user cancels a run and starts another at once,
	 * then the first run's worker finishes. Its network must not be applied, the window must not close, and the
	 * new run must stay the one in progress (window locked, Cancel shown). Without the
	 * {@code bootstrapWorker != this} check in the worker's {@code done()}, the stale worker would end the new run
	 * as well: it would forget the new worker and unlock the window while the new run still goes on. When the new
	 * run finishes, its own network is applied and the window closes, as usual.
	 */
	@Test(timeout = 60000)
	public void aStaleRunFinishingAfterANewRunStartedIsIgnored() throws Exception {
		final OrdenationInterationController controller = window.getController();
		final String[] names = new String[controller.getVariables().size()];
		for (int i = 0; i < names.length; i++) {
			names[i] = controller.getVariables().get(i).getName();
		}
		final HeldRunner stale = new HeldRunner(new Dag(names).addArc(0, 1));
		final HeldRunner fresh = new HeldRunner(new Dag(names).addArc(2, 3));
		final String[] tabu = { "Scoring", "Tabu", "BIC", "" };

		onEdt(new Callable<Void>() {
			public Void call() {
				controller.continueEvent(tabu[0], tabu[1], tabu[2], tabu[3], stale);
				assertTrue(controller.isBootstrapRunning());
				return null;
			}
		});
		assertTrue("the first run started", stale.started.await(30, TimeUnit.SECONDS));

		// Cancel, then Continue again, in one event: the stale worker's done() can only run after the new run began
		onEdt(new Callable<Void>() {
			public Void call() {
				controller.cancelBootstrap();
				assertFalse(controller.isBootstrapRunning());
				controller.continueEvent(tabu[0], tabu[1], tabu[2], tabu[3], fresh);
				assertTrue(controller.isBootstrapRunning());
				return null;
			}
		});
		assertTrue("the new run started", fresh.started.await(30, TimeUnit.SECONDS));

		// the stale worker now finishes, with a network, after the new run started
		stale.release.countDown();
		assertTrue(stale.finished.await(30, TimeUnit.SECONDS));
		// let every event the stale worker queued (its done(), any progress) run on the event thread
		Thread.sleep(200);
		onEdt(new Callable<Void>() {
			public Void call() {
				assertTrue("the new run is still the one in progress", controller.isBootstrapRunning());
				assertNull("the stale network is not applied", controller.getBootstrapNetwork());
				assertNull("nothing chosen yet", controller.getPamp()[1]);
				assertTrue("the window did not close", window.isDisplayable());
				assertTrue("Cancel still shows for the new run", window.getCancelRunButton().isVisible());
				assertFalse("Continue stays locked", window.getContinueButton().isEnabled());
				return null;
			}
		});

		// the new run finishes: its network is applied and the window closes
		fresh.release.countDown();
		waitForTheRun();
		assertSame(fresh.result, controller.getBootstrapNetwork());
		assertArrayEquals(tabu, controller.getPamp());
		assertFalse("the window closed", onEdt(new Callable<Boolean>() {
			public Boolean call() {
				return window.isDisplayable();
			}
		}));
		assertEquals(new ArrayList<String>(), errors);
	}

	/** An option out of range: its message, and the window stays with nothing run. */
	@Test
	public void anInvalidOptionIsReported() throws Exception {
		assertTrue(offeredFor(0, "HillClimbing"));
		onEdt(new Callable<Void>() {
			public Void call() {
				window.getBootstrapCheck().setSelected(true);
				window.getThresholdField().setText("1");
				window.getContinueButton().doClick();
				assertFalse(window.getController().isBootstrapRunning());
				assertTrue(window.isDisplayable());
				return null;
			}
		});
		assertEquals(1, errors.size());
		assertEquals(LearningWindows.text("bootstrapThresholdError"), errors.get(0));
		assertNull(window.getController().getPamp()[1]);
	}

	/** Opened without the data (TAN, BAN), the window does not offer it. */
	@Test
	public void withoutTheDataTheOptionIsNotOffered() throws Exception {
		OrdenationWindow plain = onEdt(new Callable<OrdenationWindow>() {
			public OrdenationWindow call() {
				return new OrdenationWindow(new ArrayList<Node>(), null, null, 0, false, false);
			}
		});
		try {
			assertFalse(onEdt(new Callable<Boolean>() {
				public Boolean call() {
					plain.getAlgorithmList().setSelectedItem("Tabu");
					return plain.getBootstrapCheck().isEnabled();
				}
			}));
		} finally {
			onEdt(new Callable<Void>() {
				public Void call() {
					plain.dispose();
					return null;
				}
			});
		}
	}
}
