package unbbayes.learning;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import javax.swing.JComponent;
import javax.swing.RepaintManager;
import javax.swing.SwingUtilities;

/**
 * A {@link RepaintManager} for GUI tests that records each Swing component asked to repaint or to lay itself out
 * from a thread other than the event thread (#1924). Building or showing a window off the event thread makes such
 * calls, so a test that asserts {@link #calls()} is empty catches the mistake every time, instead of now and then
 * through the race it causes (in #1924, a {@code ClassCastException} in Swing's focus traversal on CI).
 * <p>
 * Swing has one repaint manager per application context: {@link #install()} replaces it and {@link #uninstall()}
 * puts the previous one back. It otherwise works as Swing's own manager, so the windows paint as usual.
 */
final class OffTheEventThread extends RepaintManager {

	private final RepaintManager previous;
	private final List<String> calls = Collections.synchronizedList(new ArrayList<String>());

	private OffTheEventThread(RepaintManager previous) {
		this.previous = previous;
	}

	/**
	 * Starts recording; call {@link #uninstall()} when the test ends.
	 *
	 * @return the manager now in place
	 */
	static OffTheEventThread install() throws Exception {
		return OrdenationWindowBootstrapGuiTest.onEdt(new java.util.concurrent.Callable<OffTheEventThread>() {
			public OffTheEventThread call() {
				OffTheEventThread manager = new OffTheEventThread(RepaintManager.currentManager(null));
				RepaintManager.setCurrentManager(manager);
				return manager;
			}
		});
	}

	/** Puts back the repaint manager that was in place before {@link #install()}. */
	void uninstall() throws Exception {
		OrdenationWindowBootstrapGuiTest.onEdt(new java.util.concurrent.Callable<Void>() {
			public Void call() {
				RepaintManager.setCurrentManager(previous);
				return null;
			}
		});
	}

	/**
	 * @return one entry per call made off the event thread, "thread: Component class"; a copy, in the order
	 *         they came
	 */
	List<String> calls() {
		synchronized (calls) {
			return new ArrayList<String>(calls);
		}
	}

	private void check(JComponent component) {
		if (!SwingUtilities.isEventDispatchThread()) {
			calls.add(Thread.currentThread().getName() + ": " + component.getClass().getName());
		}
	}

	@Override
	public synchronized void addInvalidComponent(JComponent invalidComponent) {
		check(invalidComponent);
		super.addInvalidComponent(invalidComponent);
	}

	@Override
	public void addDirtyRegion(JComponent c, int x, int y, int w, int h) {
		check(c);
		super.addDirtyRegion(c, x, y, w, h);
	}
}
