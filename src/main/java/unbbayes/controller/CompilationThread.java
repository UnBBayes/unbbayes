package unbbayes.controller;

import javax.swing.SwingUtilities;

import unbbayes.gui.NetworkWindow;
import unbbayes.gui.util.SwingThreads;

/**
 * Compiles a network on a background thread (named "progress"), so the window stays
 * responsive, and shows the result in the window.
 * <p>
 * Only the inference runs on the background thread. Every step that touches Swing (wait
 * cursor, evidence tree, error dialog, status bar, switch to the compiled pane) runs on the
 * event dispatch thread (EDT) through {@link SwingUtilities#invokeAndWait(Runnable)}, as
 * Swing requires (issue #117). The thread waits for each of those steps, so when it ends the
 * window shows the compiled network (or the error has been reported).
 * <p>
 * From the start until the end of the compilation, successful or not, the window is marked
 * as compiling ({@link NetworkWindow#setCompiling(boolean)}): the network cannot be compiled
 * again or edited meanwhile (issue #121).
 */
public class CompilationThread implements Runnable {

	private NetworkController controller;
	private NetworkWindow netWindow;
	/** The thread of the latest compilation started. */
	public static Thread t;

	/**
	 * Starts compiling. Call on the event dispatch thread.
	 */
	public CompilationThread(NetworkController controller, NetworkWindow netWindow) {
		this.controller=controller;
		this.netWindow=netWindow;
		netWindow.setCompiling(true);
		t = new Thread(this,"progress");
		t.start();
	}

	// TODO - Rommel - It would be better to have a controller that had the code below and we just had to delegate
	// responsability to this controller.
	public void run() {
		try {
			compile();
		} finally {
			SwingThreads.runAndWait(new Runnable() {
				public void run() {
					netWindow.setCompiling(false);
				}
			});
		}
	}

	private void compile() {
		final SENController sen = controller.getSENController();
		if (sen == null) {
			return; // nothing to compile, as in NetworkController.compileNetwork()
		}
		final long ini = System.currentTimeMillis();
		try {
			SwingThreads.runAndWait(new Runnable() {
				public void run() {
					sen.prepareCompilation();
				}
			});
			sen.runCompilation();
		} catch (final Exception e) {
			SwingThreads.runAndWait(new Runnable() {
				public void run() {
					sen.compilationFailed(e);
				}
			});
			return;
		}
		SwingThreads.runAndWait(new Runnable() {
			public void run() {
				sen.compilationSucceeded(ini);
				netWindow.changeToPNCompilationPane();
			}
		});
	}


}
