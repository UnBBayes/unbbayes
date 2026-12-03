package unbbayes.controller;

import java.lang.reflect.InvocationTargetException;

import javax.swing.SwingUtilities;

import unbbayes.gui.NetworkWindow;

/**
 * Compiles a network on a background thread (named "progress"), so the window stays
 * responsive, and shows the result in the window.
 * <p>
 * Only the inference runs on the background thread. Every step that touches Swing (wait
 * cursor, evidence tree, error dialog, status bar, switch to the compiled pane) runs on the
 * event dispatch thread (EDT) through {@link SwingUtilities#invokeAndWait(Runnable)}, as
 * Swing requires (issue #117). The thread waits for each of those steps, so when it ends the
 * window shows the compiled network (or the error has been reported).
 */
public class CompilationThread implements Runnable {

	private NetworkController controller;
	private NetworkWindow netWindow;
	/** The thread of the latest compilation started. */
	public static Thread t;

	public CompilationThread(NetworkController controller, NetworkWindow netWindow) {
		this.controller=controller;
		this.netWindow=netWindow;
		t = new Thread(this,"progress");
		t.start();
	}

	// TODO - Rommel - It would be better to have a controller that had the code below and we just had to delegate
	// responsability to this controller.
	public void run() {
		final SENController sen = controller.getSENController();
		if (sen == null) {
			return; // nothing to compile, as in NetworkController.compileNetwork()
		}
		final long ini = System.currentTimeMillis();
		onEdt(new Runnable() {
			public void run() {
				sen.prepareCompilation();
			}
		});
		try {
			sen.runCompilation();
		} catch (final Exception e) {
			onEdt(new Runnable() {
				public void run() {
					sen.compilationFailed(e);
				}
			});
			return;
		}
		onEdt(new Runnable() {
			public void run() {
				sen.compilationSucceeded(ini);
				netWindow.changeToPNCompilationPane();
			}
		});
	}

	/**
	 * Runs {@code step} on the EDT and waits for it; runs it directly if already there (e.g.
	 * when {@link #run()} is called on the EDT instead of on the thread).
	 */
	private static void onEdt(Runnable step) {
		if (SwingUtilities.isEventDispatchThread()) {
			step.run();
			return;
		}
		try {
			SwingUtilities.invokeAndWait(step);
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
			throw new IllegalStateException("Compilation interrupted", e);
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

}
