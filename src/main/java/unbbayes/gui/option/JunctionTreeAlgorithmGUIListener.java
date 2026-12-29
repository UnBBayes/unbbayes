package unbbayes.gui.option;

import java.lang.reflect.InvocationTargetException;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import java.util.Locale;

import javax.swing.JPanel;
import javax.swing.SwingUtilities;

import unbbayes.controller.BeliefUpdates;
import unbbayes.controller.INetworkMediator;
import unbbayes.controller.LongPropagation;
import unbbayes.gui.NetworkWindow;
import unbbayes.prs.bn.JunctionTreeAlgorithm;
import unbbayes.prs.bn.SingleEntityNetwork;
import unbbayes.prs.bn.SoftEvidenceFit;
import unbbayes.prs.bn.resources.BnResources;
import unbbayes.util.Debug;
import unbbayes.util.ResourceController;
import unbbayes.util.extension.bn.inference.IInferenceAlgorithm;
import unbbayes.util.extension.bn.inference.IInferenceAlgorithmListener;

/**
 * GUI side effects of {@link JunctionTreeAlgorithm}, moved out of the algorithm
 * so that the inference library does not touch Swing (issue #40).
 * <br/>
 * When the algorithm has a mediator (i.e. it was configured from the GUI through an
 * {@link unbbayes.util.extension.bn.inference.InferenceAlgorithmOptionPanel}), this listener:
 * <ul>
 * <li>after {@link JunctionTreeAlgorithm#run()}: makes sure
 * {@link NetworkWindow#getNetWindowCompilation()} is in the window's content pane/card layout
 * (another algorithm plug-in may have replaced it);</li>
 * <li>after {@link JunctionTreeAlgorithm#reset()}: sets the status label to "ready";</li>
 * <li>after {@link JunctionTreeAlgorithm#propagate()}: sets the status label to the probability of evidence.</li>
 * </ul>
 * When the algorithm has no mediator (e.g. it is used as a library or by a server), it does nothing,
 * exactly like the code it replaces.
 * <br/>
 * An option panel registers a listener that asks the panel for the window
 * ({@link #install(IInferenceAlgorithm, Supplier)}). {@link #install(IInferenceAlgorithm)} registers the shared
 * instance, which asks the algorithm. Either way it is inserted as the
 * <b>first</b> listener so that, as before, the GUI is updated before any other listener's
 * "after" method is called.
 *
 * @see JunctionTreeOptionPanel
 * @see unbbayes.controller.SENController#compileNetwork()
 */
public class JunctionTreeAlgorithmGUIListener implements IInferenceAlgorithmListener {

	/** The shared instance. This class has no state, so one instance is enough. */
	private static final JunctionTreeAlgorithmGUIListener INSTANCE = new JunctionTreeAlgorithmGUIListener();

	/** The window, if the option panel installed this listener; null for {@link #getInstance()}. */
	private Supplier<INetworkMediator> window;

	/**
	 * Use {@link #getInstance()} or {@link #install(IInferenceAlgorithm)} instead.
	 * Protected in order to allow subclasses.
	 */
	protected JunctionTreeAlgorithmGUIListener() {
		super();
	}

	/**
	 * @return the shared instance of this listener.
	 */
	public static JunctionTreeAlgorithmGUIListener getInstance() {
		return INSTANCE;
	}

	/**
	 * Registers {@link #getInstance()} as the first listener of the given algorithm,
	 * if it is a {@link JunctionTreeAlgorithm} (including subclasses) and if no
	 * instance of this class is registered yet. Calling this more than once is harmless.
	 * Other algorithms are ignored, because only {@link JunctionTreeAlgorithm} used to have
	 * these GUI side effects.
	 * @param algorithm : algorithm which will notify this listener. May be null.
	 * @return true if the listener was added; false if it was already present or the algorithm is not supported.
	 */
	public static boolean install(IInferenceAlgorithm algorithm) {
		return install(algorithm, getInstance());
	}

	/**
	 * As {@link #install(IInferenceAlgorithm)}, for an option panel: the listener asks {@code window} for the window at each
	 * event, so it does not need {@code IInferenceAlgorithm.getMediator()} (#54). A listener that is there already is
	 * given this way to the window.
	 * @param algorithm : algorithm which will notify the listener. May be null.
	 * @param window : gives the mediator of the window, which may be null
	 * @return true if a listener was added
	 */
	public static boolean install(IInferenceAlgorithm algorithm, Supplier<INetworkMediator> window) {
		JunctionTreeAlgorithmGUIListener listener = new JunctionTreeAlgorithmGUIListener();
		listener.window = window;
		return install(algorithm, listener);
	}

	private static boolean install(IInferenceAlgorithm algorithm, JunctionTreeAlgorithmGUIListener added) {
		if (!(algorithm instanceof JunctionTreeAlgorithm)) {
			return false;
		}
		JunctionTreeAlgorithm junctionTreeAlgorithm = (JunctionTreeAlgorithm) algorithm;
		List<IInferenceAlgorithmListener> listeners = junctionTreeAlgorithm.getInferenceAlgorithmListeners();
		if (listeners == null) {
			listeners = new ArrayList<IInferenceAlgorithmListener>();
			junctionTreeAlgorithm.setInferenceAlgorithmListeners(listeners);
		}
		for (IInferenceAlgorithmListener listener : listeners) {
			if (listener instanceof JunctionTreeAlgorithmGUIListener) {
				if (added.window != null && listener != getInstance()) {
					((JunctionTreeAlgorithmGUIListener) listener).window = added.window;
				}
				return false;	// already installed
			}
		}
		// insert at the beginning: the former inline GUI code ran before any onAfter* listener
		try {
			listeners.add(0, added);
		} catch (UnsupportedOperationException e) {
			// list is not modifiable: replace it with a modifiable copy
			List<IInferenceAlgorithmListener> copy = new ArrayList<IInferenceAlgorithmListener>(listeners);
			copy.add(0, added);
			junctionTreeAlgorithm.setInferenceAlgorithmListeners(copy);
		}
		return true;
	}

	/**
	 * @param algorithm : the algorithm which triggered the event
	 * @return the window of the algorithm's mediator, or null if the algorithm is not attached to the GUI.
	 */
	protected NetworkWindow getScreen(IInferenceAlgorithm algorithm) {
		if (algorithm == null) {
			return null;
		}
		INetworkMediator mediator = getWindow(algorithm);
		return mediator == null ? null : mediator.getScreen();
	}

	private INetworkMediator getWindow(IInferenceAlgorithm algorithm) {
		return window != null ? window.get() : algorithm.getMediator();
	}

	/** Does nothing. */
	public void onBeforeRun(IInferenceAlgorithm algorithm) {
	}

	/**
	 * Makes sure the compilation pane is present in the content pane (and card layout) of the
	 * mediator's window, so that the GUI can switch to it after compilation.
	 * <p>
	 * {@link JunctionTreeAlgorithm#run()} may run on a background thread (e.g.
	 * {@code CompilationThread}, issue #117), but Swing must only be used on the event dispatch
	 * thread, so this step runs there and the caller waits for it (issue #135).
	 * @throws IllegalStateException if the window has no compilation pane
	 * (same exception {@link JunctionTreeAlgorithm#run()} used to throw).
	 */
	public void onAfterRun(final IInferenceAlgorithm algorithm) {
		if (algorithm == null || getWindow(algorithm) == null) {
			return;	// not attached to a GUI: nothing to do
		}
		runOnEventDispatchThread(new Runnable() {
			public void run() {
				ensureCompilationPaneInContentPane(algorithm);
			}
		});
	}

	/**
	 * Makes sure the compilation pane of the algorithm's window is in the window's content
	 * pane (and card layout), adding it if it is missing. Must run on the event dispatch thread.
	 * @throws IllegalStateException if the window has no compilation pane
	 */
	private void ensureCompilationPaneInContentPane(IInferenceAlgorithm algorithm) {
		try {
			NetworkWindow screen = getWindow(algorithm).getScreen();
			JPanel component = screen.getNetWindowCompilation();
			if (component == null) {
				throw new NullPointerException("No compilation pane for "
						+ algorithm.getName() + " could be obtained.");
			}
			// make sure the compiled net window is present in the content pane
			if (screen.getContentPane().getComponentZOrder(component) < 0) {
				// add to the content pane if not present
				screen.getContentPane().add(component, NetworkWindow.PN_PANE_PN_COMPILATION_PANE);
				screen.getCardLayout().addLayoutComponent(component, NetworkWindow.PN_PANE_PN_COMPILATION_PANE);
			}
		} catch (Exception e) {
			// JunctionTreeAlgorithm#run() used to wrap any failure of this code like this
			throw new IllegalStateException(e);
		}
	}

	/**
	 * Runs {@code step} on the event dispatch thread and waits for it; runs it directly when
	 * already there. A runtime exception or error thrown by {@code step} is rethrown unchanged
	 * (issue #135).
	 * @throws IllegalStateException if the calling thread is interrupted while waiting
	 */
	static void runOnEventDispatchThread(Runnable step) {
		if (SwingUtilities.isEventDispatchThread()) {
			step.run();
			return;
		}
		try {
			SwingUtilities.invokeAndWait(step);
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
			throw new IllegalStateException("Interrupted while waiting for the event dispatch thread", e);
		} catch (InvocationTargetException e) {
			Throwable cause = e.getCause();
			if (cause instanceof RuntimeException) {
				throw (RuntimeException) cause;
			}
			if (cause instanceof Error) {
				throw (Error) cause;
			}
			throw new IllegalStateException(cause);
		}
	}

	/** Does nothing. */
	public void onBeforeReset(IInferenceAlgorithm algorithm) {
	}

	/**
	 * Sets the status label of the mediator's window to "ready".
	 * @throws IllegalStateException if the label could not be set
	 * (same exception {@link JunctionTreeAlgorithm#reset()} used to throw).
	 */
	public void onAfterReset(IInferenceAlgorithm algorithm) {
		try {
			NetworkWindow screen = getScreen(algorithm);
			if (screen != null) {
				// if we have access to the controller, update status label
				setStatus(screen, JunctionTreeAlgorithm.getResource().getString("statusReady"));
			}
		} catch (Exception e) {
			throw new IllegalStateException(e);
		}
	}

	/**
	 * For an update on its own thread (#2988) the event thread sets it, later: it may wait for that update just now. Any
	 * other caller finds it set, as before.
	 */
	private static void setStatus(final NetworkWindow screen, final String text) {
		if (LongPropagation.runAfterwards(() -> screen.setStatus(text))) {
			return;
		}
		if (BeliefUpdates.isUpdateThread()) {
			SwingUtilities.invokeLater(() -> screen.setStatus(text));
		} else {
			screen.setStatus(text);
		}
	}

	/** Does nothing. */
	public void onBeforePropagate(IInferenceAlgorithm algorithm) {
	}

	/**
	 * The probability of the evidence as a percentage. One that is too small for a float is written from its logarithm,
	 * such as 1.29E-60%, however small it is (#2916).
	 * @param probability the probability as a float
	 * @param log its natural logarithm, see {@link unbbayes.prs.bn.IJunctionTree#getLogN()}
	 */
	public static String percentText(float probability, double log) {
		if (!(probability < Float.MIN_NORMAL) || Double.isNaN(log) || Double.isInfinite(log)) {
			return (probability * 100.0) + "%";
		}
		double log10 = log / Math.log(10) + 2;	// + 2: a percentage
		long exponent = (long) Math.floor(log10);
		return String.format(Locale.ROOT, "%.2fE%d%%", Math.pow(10, log10 - exponent), exponent);
	}

	/**
	 * Sets the status label of the mediator's window to the probability of evidence
	 * (see {@link unbbayes.prs.bn.SingleEntityNetwork#PET()}). New probabilities (soft evidence) have no probability of their
	 * own, so it is that of the other evidence. If they only just fit together, it says so instead (#3494).
	 * Failures are only logged, as before.
	 */
	public void onAfterPropagate(IInferenceAlgorithm algorithm) {
		try {
			NetworkWindow screen = getScreen(algorithm);
			if (screen != null && algorithm instanceof JunctionTreeAlgorithm) {
				// if we have access to the controller, update status label
				SingleEntityNetwork net = ((JunctionTreeAlgorithm) algorithm).getNet();
				SoftEvidenceFit fit = ((JunctionTreeAlgorithm) algorithm).getSoftEvidenceFit();
				if (fit != null && !fit.isExact()) {
					setStatus(screen, ResourceController.newInstance().getBundle(BnResources.class.getName()).getString("onlyJustFit"));
					return;
				}
				setStatus(screen, JunctionTreeAlgorithm.getResource().getString("statusEvidenceProbabilistic")
						+ percentText(fit != null ? fit.getProbabilityOfEvidence() : net.PET(),
								fit != null ? fit.getLogProbabilityOfEvidence() : net.getJunctionTree().getLogN()));
			}
		} catch (Exception e) {
			Debug.println(getClass(), "Failed to update status label.", e);
		}
	}
}
