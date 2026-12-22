import java.io.File;
import java.lang.management.ManagementFactory;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;

import javax.swing.AbstractButton;
import javax.swing.JComboBox;
import javax.swing.JDialog;
import javax.swing.JInternalFrame;

import unbbayes.gui.UnBBayesFrame;

/**
 * Times the steps of the MEBN quick start ({@code docs/get-started/mebn-quick-start.md}), issue #1212: from
 * starting UnBBayes to the answer of the first query on the Starship example. It is the baseline that the
 * headless queries of #358 are measured against.
 * <p>
 * It does the steps of the page through the same menus, buttons and dialogs a reader uses (the helpers of
 * {@link MebnTutorial}), and measures how long <em>the program</em> takes at each one: from the moment the reader
 * has finished their part (chosen the file, clicked Execute Query) until the result is on the screen. The
 * reader's own time (reading, finding the button, choosing the file) is not measured here; the page counts their
 * actions instead. The steps:
 * <ol>
 * <li>{@code start}: from the start of the Java virtual machine until the main window shows;</li>
 * <li>{@code open}: File &gt; Open, {@code StarTrek.ubf}, until the MTheory's window is the selected one;</li>
 * <li>{@code load-kb}: Load Knowledge Base, {@code KnowledgeBase_Situation1.plm}, until the message that it
 * loaded;</li>
 * <li>{@code query}: Execute Query, DangerToSelf(ST0, T0), until the SSBN is built, compiled and shown.</li>
 * </ol>
 * It prints one line per step, {@code step <name> <milliseconds>}, and {@code answer DangerToSelf__ST0_T0 Un <p>}
 * so that a run that gives a wrong answer is not counted. {@code time-mebn-quick-start.sh} runs it on a release
 * download and sums the lines up.
 * <p>
 * Run it with the MEBN plug-in installed (see {@code capture.sh}, {@code UNBBAYES_HOME}). Arguments, as for the
 * other scenarios: an output folder (unused: it takes no pictures) and the MTheory ({@code StarTrek.ubf}); the
 * knowledge base is {@code KnowledgeBase_Situation1.plm} in the same folder.
 */
public final class MebnQuickStart {

	/** How often the waits look at the screen, in milliseconds: the timings are this precise. */
	private static final int POLL = 20;

	/** How long a step may take before the run fails, in milliseconds. */
	private static final long TIMEOUT = 120_000;

	private MebnQuickStart() {
	}

	/**
	 * @param args the output folder (unused) and the path of {@code StarTrek.ubf}
	 * @throws Exception if a step fails
	 */
	public static void main(String[] args) throws Exception {
		try {
			run(new File(args[1]));
		} catch (Throwable t) {
			// UnBBayes keeps threads alive: end the JVM, or a failed step would hang the run
			t.printStackTrace();
			System.exit(1);
		}
	}

	/** The steps; see the class comment. */
	private static void run(File mtheory) throws Exception {
		File kb = new File(mtheory.getParentFile(), "KnowledgeBase_Situation1.plm");

		// 1. start: from the JVM's own start time, so class loading and the plug-in scan count too
		long jvmStart = ManagementFactory.getRuntimeMXBean().getStartTime();
		Shots.failFast();
		unbbayes.Main.main(new String[] { "-gui" });
		UnBBayesFrame frame = waitFor("the main window", () -> {
			UnBBayesFrame f = (UnBBayesFrame) UnBBayesFrame.getIUnBBayes();
			return f != null && f.isShowing() ? f : null;
		});
		report("start", System.currentTimeMillis() - jvmStart);
		Shots.settle();

		// 2. File > Open, StarTrek.ubf: the clock starts when the reader clicks Open in the file chooser
		Dialogs.clickLater(Dialogs.menuItem(frame, "Open...", "Abrir..."));
		JDialog chooser = Dialogs.waitForFileChooser();
		long t0 = System.currentTimeMillis();
		Dialogs.chooseFile(chooser, mtheory);
		JInternalFrame window = waitFor("the MTheory's window", () -> {
			JInternalFrame w = frame.getSelectedWindow();
			return w != null && w.getClass().getSimpleName().equals("MEBNNetworkWindow") ? w : null;
		});
		report("open", System.currentTimeMillis() - t0);
		Shots.settle();

		// 3. Load Knowledge Base (first button of the KB tool bar), the situation file, until the message
		Dialogs.clickLater(MebnTutorial.buttons(MebnTutorial.find(window, "DefaultKBToolBar")).get(0));
		chooser = Dialogs.waitForFileChooser();
		t0 = System.currentTimeMillis();
		Dialogs.chooseFile(chooser, kb);
		JDialog loaded = waitFor("the message that the knowledge base loaded",
				() -> showingDialogWith("Knowledge Base was successfully loaded",
						"Base de conhecimento carregado com sucesso"));
		report("load-kb", System.currentTimeMillis() - t0);
		Shots.settle();
		Dialogs.click(loaded, "OK");
		Shots.settle();

		// 4. Execute Query (first button of the global tool bar), DangerToSelf, ST0 and T0, as
		// MebnTutorial.query does; the clock starts when the reader clicks Execute on the second page
		Dialogs.clickLater(MebnTutorial.buttons(MebnTutorial.find(window, "ToolBarGlobalOptions")).get(0));
		JDialog dialog = Dialogs.waitForDialogOfClass("QueryPanel");
		MebnTutorial.selectInList(dialog, "DangerToSelf");
		// first page's tool bar: an empty label, Close, Next
		List<AbstractButton> first = MebnTutorial.buttons(MebnTutorial.ownToolBar(dialog.getContentPane()));
		Shots.onEdt(() -> first.get(first.size() - 1).doClick());
		Shots.settle();
		List<JComboBox<?>> combos = MebnTutorial.combos(dialog);
		Shots.onEdt(() -> {
			MebnTutorial.selectItem(combos.get(0), "ST0");
			MebnTutorial.selectItem(combos.get(1), "T0");
		});
		Shots.settle();
		// second page's tool bar: an empty label, Back, Close, Execute
		List<AbstractButton> second = MebnTutorial.buttons(MebnTutorial.ownToolBar(dialog.getContentPane()));
		t0 = System.currentTimeMillis();
		Dialogs.clickLater(second.get(second.size() - 1));
		waitFor("the SSBN", () -> ssbnShown(window) ? Boolean.TRUE : null);
		report("query", System.currentTimeMillis() - t0);
		Shots.settle();

		// the answer, so that a run that ends on a wrong SSBN is not taken for a timing
		System.out.println("answer DangerToSelf__ST0_T0 Un " + answer(window));
		System.out.flush();
		Shots.quit();
	}

	/**
	 * Prints one timing line.
	 *
	 * @param step the step's name
	 * @param millis how long the program took, in milliseconds
	 */
	private static void report(String step, long millis) {
		System.out.println("step " + step + " " + millis);
		System.out.flush();
	}

	/**
	 * Looks at the screen on the event thread every {@link #POLL} milliseconds until {@code check} returns
	 * something. Unlike the waits of {@link Dialogs} and {@link MebnTutorial}, it does not wait for the screen to
	 * settle once it has found it, so the time it returns at is the time the result appeared.
	 *
	 * @param what what it waits for, for the error message
	 * @param check returns the result, or null while it is not there
	 * @param <T> the type of the result
	 * @return the result
	 * @throws Exception if it does not appear within {@link #TIMEOUT}
	 */
	private static <T> T waitFor(String what, Callable<T> check) throws Exception {
		long end = System.currentTimeMillis() + TIMEOUT;
		while (System.currentTimeMillis() < end) {
			List<T> found = new ArrayList<>(1);
			Shots.onEdt(() -> {
				try {
					T value = check.call();
					if (value != null) {
						found.add(value);
					}
				} catch (Exception e) {
					throw new IllegalStateException(e);
				}
			});
			if (!found.isEmpty()) {
				return found.get(0);
			}
			Thread.sleep(POLL);
		}
		throw new IllegalStateException(what + " did not appear within " + TIMEOUT / 1000 + " s");
	}

	/**
	 * Called on the event thread.
	 *
	 * @param texts the message in each language
	 * @return the showing dialog that contains one of the texts, or null
	 */
	private static JDialog showingDialogWith(String... texts) {
		for (java.awt.Window w : java.awt.Window.getWindows()) {
			if (w instanceof JDialog && w.isShowing()) {
				for (String text : texts) {
					if (Dialogs.button((JDialog) w, "OK") != null && contains(w, text)) {
						return (JDialog) w;
					}
				}
			}
		}
		return null;
	}

	/** @return whether a component or one of its children shows the text, in a label or a text area */
	private static boolean contains(java.awt.Component c, String text) {
		if (c instanceof javax.swing.JLabel && text.equals(((javax.swing.JLabel) c).getText())) {
			return true;
		}
		if (c instanceof javax.swing.text.JTextComponent
				&& text.equals(((javax.swing.text.JTextComponent) c).getText())) {
			return true;
		}
		if (c instanceof java.awt.Container) {
			for (java.awt.Component child : ((java.awt.Container) c).getComponents()) {
				if (contains(child, text)) {
					return true;
				}
			}
		}
		return false;
	}

	/**
	 * Called on the event thread; the same test as {@link MebnTutorial#waitForSsbn}.
	 *
	 * @param window the MTheory's window
	 * @return whether the SSBN's compilation pane shows and the query dialog is gone
	 */
	private static boolean ssbnShown(JInternalFrame window) {
		java.awt.Container ssbn;
		try {
			ssbn = MebnTutorial.find(window, "SSBNCompilationPane");
		} catch (IllegalStateException notYet) {
			return false;
		}
		for (java.awt.Window w : java.awt.Window.getWindows()) {
			if (w.isShowing() && w.getClass().getSimpleName().equals("QueryPanel")) {
				return false;
			}
		}
		return ssbn.isShowing();
	}

	/**
	 * Reads the probability of Un for the query node from the compiled SSBN, through the network the window
	 * shows (classes of the core only).
	 *
	 * @param window the MTheory's window, showing the SSBN
	 * @return the probability, e.g. {@code 0.7458}
	 * @throws Exception if the node is not there
	 */
	private static String answer(JInternalFrame window) throws Exception {
		String[] value = new String[1];
		Shots.onEdt(() -> {
			// the MEBN window's controller (MEBNController) keeps the SSBN apart from the MTheory
			Object controller = invoke(window, "getController");
			Object network = invoke(controller, "getSpecificSituationBayesianNetwork");
			unbbayes.prs.bn.ProbabilisticNetwork net = (unbbayes.prs.bn.ProbabilisticNetwork) network;
			unbbayes.prs.bn.ProbabilisticNode node = (unbbayes.prs.bn.ProbabilisticNode) net
					.getNode("DangerToSelf__ST0_T0");
			for (int i = 0; i < node.getStatesSize(); i++) {
				if ("Un".equals(node.getStateAt(i))) {
					value[0] = String.format(java.util.Locale.ROOT, "%.4f", node.getMarginalAt(i));
				}
			}
		});
		if (value[0] == null) {
			throw new IllegalStateException("no state Un in DangerToSelf__ST0_T0");
		}
		return value[0];
	}

	/**
	 * Finds a public method with no arguments in a class or its superclasses: plug-in classes are not public API
	 * here, so they are reached by name.
	 */
	private static java.lang.reflect.Method findMethod(Class<?> type, String name) throws NoSuchMethodException {
		java.lang.reflect.Method m = type.getMethod(name);
		m.setAccessible(true);
		return m;
	}

	/** Calls a public method with no arguments, looked up by name, for plug-in classes. */
	private static Object invoke(Object owner, String name) {
		try {
			return findMethod(owner.getClass(), name).invoke(owner);
		} catch (ReflectiveOperationException e) {
			throw new IllegalStateException("no method " + name + " in " + owner.getClass().getName(), e);
		}
	}
}
