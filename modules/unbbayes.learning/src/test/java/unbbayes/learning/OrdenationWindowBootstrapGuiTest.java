package unbbayes.learning;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.awt.GraphicsEnvironment;
import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.atomic.AtomicReference;

import javax.swing.SwingUtilities;

import org.junit.After;
import org.junit.Assume;
import org.junit.Before;
import org.junit.Test;

import unbbayes.prs.Node;

/**
 * The algorithm window offers bootstrap averaging for Tabu and HillClimbing only, runs it with the window's
 * options, shows the progress and can cancel it (issue #1863). The window is built but not shown (it is modal) and
 * driven through its components on the event thread; needs a display (e.g. Xvfb), skipped when headless.
 */
public class OrdenationWindowBootstrapGuiTest {

	private OrdenationWindow window;
	private final List<String> errors = new ArrayList<String>();

	@Before
	public void setUp() throws Exception {
		Assume.assumeFalse("needs a display", GraphicsEnvironment.isHeadless());
		final ConstructionController chest = new ConstructionController(new File("examples/Chest_Clinic.txt"));
		assertTrue(chest.isLoaded());
		window = onEdt(new Callable<OrdenationWindow>() {
			public OrdenationWindow call() {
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
