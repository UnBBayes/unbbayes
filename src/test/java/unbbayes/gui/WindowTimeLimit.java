package unbbayes.gui;

import java.awt.Dialog;
import java.awt.Window;
import java.util.List;
import java.util.Timer;
import java.util.TimerTask;
import java.util.concurrent.CopyOnWriteArrayList;

import javax.swing.SwingUtilities;

import org.junit.rules.TestRule;
import org.junit.runner.Description;
import org.junit.runners.model.Statement;

/**
 * A time limit for a test that answers real windows (#5119). A test that misses a modal window would wait for it forever:
 * after the limit, this closes every dialog that shows and fails the test with their titles.
 * <p>
 * Use it as {@code @Rule public final WindowTimeLimit windowLimit = new WindowTimeLimit();}. Modules can't: the core's
 * published test jar holds only the tutorial helpers.
 */
public class WindowTimeLimit implements TestRule {

	private final long millis;

	/** Two minutes: far more than such a test takes, also on a slow build machine. */
	public WindowTimeLimit() {
		this(120000);
	}

	public WindowTimeLimit(long millis) {
		this.millis = millis;
	}

	@Override
	public Statement apply(final Statement base, final Description description) {
		return new Statement() {
			@Override
			public void evaluate() throws Throwable {
				List<String> closed = new CopyOnWriteArrayList<String>();
				Timer watch = new Timer("window time limit", true);
				// again each second: closing one window may let the test open the next
				watch.schedule(new TimerTask() {
					@Override
					public void run() {
						SwingUtilities.invokeLater(() -> closeDialogs(closed));
					}
				}, millis, 1000);
				Throwable failure = null;
				try {
					base.evaluate();
				} catch (Throwable thrown) {
					failure = thrown;
				} finally {
					watch.cancel();
				}
				if (!closed.isEmpty()) {
					AssertionError late = new AssertionError(description.getDisplayName() + ": still open after " + millis
							+ " ms, so closed: " + closed);
					if (failure != null) {
						late.initCause(failure);
					}
					throw late;
				}
				if (failure != null) {
					throw failure;
				}
			}
		};
	}

	private static void closeDialogs(List<String> closed) {
		for (Window window : Window.getWindows()) {
			if (window instanceof Dialog && window.isShowing()) {
				closed.add("\"" + ((Dialog) window).getTitle() + "\"");
				window.dispose();
			}
		}
	}
}
