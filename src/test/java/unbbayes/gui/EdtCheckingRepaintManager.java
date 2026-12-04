package unbbayes.gui;

import java.awt.Component;
import java.awt.Window;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.util.ArrayList;
import java.util.List;

import javax.swing.JComponent;
import javax.swing.RepaintManager;
import javax.swing.SwingUtilities;

/**
 * Test-only {@link RepaintManager} that records every repaint or revalidation requested
 * from a thread other than the event dispatch thread (EDT), with the stack trace of the
 * call (issue #117). Swing asks the current repaint manager for both whenever a component
 * changes (a new text, a tree model event, a card switch, a component added), so a
 * background thread that touches Swing shows up here.
 * <p>
 * Usage: {@link #install()} before the code under test, {@link #uninstall()} in a
 * {@code finally} or {@code @After}, then assert that {@link #getViolations()} is empty;
 * {@link #describeViolations()} gives the stack traces for the failure message.
 * <p>
 * Limits: it only sees calls that end in a repaint or revalidation. Reading Swing state
 * off the EDT, or a change that does not repaint (e.g. a cursor change), is not seen.
 */
public final class EdtCheckingRepaintManager extends RepaintManager {

	private final List<Throwable> violations = new ArrayList<Throwable>();

	private RepaintManager previous;

	private EdtCheckingRepaintManager() {
	}

	/** Makes a new checking manager the current one and returns it. */
	public static EdtCheckingRepaintManager install() {
		EdtCheckingRepaintManager manager = new EdtCheckingRepaintManager();
		manager.previous = RepaintManager.currentManager((Component) null);
		RepaintManager.setCurrentManager(manager);
		return manager;
	}

	/** Puts back the manager that was current before {@link #install()}. */
	public void uninstall() {
		RepaintManager.setCurrentManager(previous);
	}

	@Override
	public void addInvalidComponent(JComponent invalidComponent) {
		check(invalidComponent);
		super.addInvalidComponent(invalidComponent);
	}

	@Override
	public void addDirtyRegion(JComponent c, int x, int y, int w, int h) {
		check(c);
		super.addDirtyRegion(c, x, y, w, h);
	}

	@Override
	public void addDirtyRegion(Window window, int x, int y, int w, int h) {
		check(window);
		super.addDirtyRegion(window, x, y, w, h);
	}

	private void check(Component c) {
		if (SwingUtilities.isEventDispatchThread()) {
			return;
		}
		Throwable where = new Throwable("Swing used off the EDT, on thread '"
				+ Thread.currentThread().getName() + "', by "
				+ (c == null ? "null" : c.getClass().getName()));
		synchronized (violations) {
			violations.add(where);
		}
	}

	/** The calls made off the EDT so far, each with its stack trace. */
	public List<Throwable> getViolations() {
		synchronized (violations) {
			return new ArrayList<Throwable>(violations);
		}
	}

	/** Count and stack traces of the violations (at most the first five), for a message. */
	public String describeViolations() {
		List<Throwable> all = getViolations();
		StringWriter out = new StringWriter();
		PrintWriter writer = new PrintWriter(out);
		writer.println(all.size() + " Swing call(s) off the EDT");
		for (int i = 0; i < all.size() && i < 5; i++) {
			all.get(i).printStackTrace(writer);
		}
		writer.flush();
		return out.toString();
	}
}
