import java.awt.Component;
import java.awt.Container;
import java.awt.Window;
import java.io.File;
import java.util.ArrayList;
import java.util.List;

import javax.swing.AbstractButton;
import javax.swing.JDialog;
import javax.swing.JInternalFrame;
import javax.swing.JTabbedPane;
import javax.swing.JTextArea;
import javax.swing.JTree;

import unbbayes.gui.UnBBayesFrame;

/**
 * Screenshots for "Try Markov logic networks" ({@code docs/tutorials/mln.md}), an experimental plug-in, issues
 * #503 and #443. Run it with the MLN plug-in installed (see {@code capture.sh}, {@code UNBBAYES_HOME}). Each step
 * is the one the page describes, through the same menus, buttons and file choosers a reader uses:
 * <ol>
 * <li>{@code 01-window.png}: Tools &gt; MLN, the empty MLN window;</li>
 * <li>{@code 02-loaded.png}: the program, the evidence and the query of the smoke example loaded with the three
 * Load buttons; on the left the tree of predicates, formulas and evidence, opened; on the right the MLN tab with
 * the program's text;</li>
 * <li>{@code 03-no-database.png}: Infer without a PostgreSQL server: the message that says what is needed and
 * where the settings are (#511);</li>
 * <li>{@code 04-infer.png}: Infer with a server (#511): the Inference tab with the MAP answer and the marginals.</li>
 * </ol>
 * Steps 3 and 4 need different machines, so the scenario runs twice, chosen by the environment variable
 * {@code MLN_SHOTS}:
 * <ul>
 * <li>{@code MLN_SHOTS=no-database} (the default): shots 1 to 3, with <b>no</b> PostgreSQL server running and the
 * plug-in's settings file as shipped;</li>
 * <li>{@code MLN_SHOTS=infer}: shot 4 only, with a server set up as the page says and its settings in the
 * plug-in's {@code configuration.properties} of {@code UNBBAYES_HOME} (a local copy; never commit a password).</li>
 * </ul>
 * {@code capture.sh} empties the output folder, so give each run its own folder and copy {@code 04-infer.png} next
 * to the others. To keep the machine's paths and user name out of the pictures, put {@code UNBBAYES_HOME} in a
 * neutral folder (e.g. {@code /Users/Shared/UnBBayes}); the scenario sets {@code user.home} to {@value #READER_HOME},
 * which has no {@code .unbbayes/mln.properties}, so the plug-in reads its own settings file.
 * The plug-in reads its {@code parameters.txt} from {@code plugins/} under the working folder; when UnBBayes is
 * started elsewhere (as here, from the repository) it shows an error first (#509). The scenario closes that error,
 * as a reader would.
 * <p>
 * Arguments: output folder, the folder of the example ({@code samples/smoke} of the plug-in).
 */
public final class MlnTutorial {

	/** The home folder the scenario pretends to have: the message of step 3 names the per-user file in it. */
	static final String READER_HOME = "/Users/you";

	/** Size of the main window in the pictures, in points: that of the first MLN screenshots (#503). */
	static final int WIDTH = 1716, HEIGHT = 970;

	private MlnTutorial() {
	}

	/**
	 * @param args the output folder and the folder with {@code prog.mln}, {@code evidence.db}, {@code query.db}
	 * @throws Exception if a step fails
	 */
	public static void main(String[] args) throws Exception {
		File out = new File(args[0]);
		File samples = new File(args[1]);
		boolean infer = "infer".equals(System.getenv("MLN_SHOTS"));
		UnBBayesFrame frame = Shots.start();
		// after the start: UnBBayes keeps reading its own settings from the real home folder
		System.setProperty("user.home", READER_HOME);

		// 1. Tools > MLN opens the window (after the parameters.txt error, when started outside the UnBBayes folder)
		Dialogs.clickLater(Dialogs.menuItem(frame, "MLN"));
		closeErrorIfShown();
		JInternalFrame window = waitForMlnWindow(frame);
		// the same size on every screen (UnBBayes maximizes itself, so a wide screen gave very wide pictures)
		Shots.onEdt(() -> {
			frame.setExtendedState(java.awt.Frame.NORMAL);
			frame.setBounds(40, 40, WIDTH, HEIGHT);
			frame.validate();
		});
		Shots.settle();
		if (!infer) {
			Shots.shoot(frame, out, "01-window.png");
		}

		// 2. The three Load buttons: program, evidence, query
		List<AbstractButton> load = buttons(window, "Load", "Abrir"); // the window follows the language (#512)
		String[] files = { "prog.mln", "evidence.db", "query.db" };
		for (int i = 0; i < files.length; i++) {
			Dialogs.clickLater(load.get(i));
			Dialogs.chooseFile(Dialogs.waitForFileChooser(), new File(samples, files[i]));
			Shots.settle();
		}
		// open the three branches of the tree, as double-clicks do
		Shots.onEdt(() -> {
			JTree tree = Dialogs.component(window, JTree.class);
			for (int row = tree.getRowCount() - 1; row >= 0; row--) {
				tree.expandRow(row);
			}
		});

		// and the MLN tab on the right shows the program's text on the right shows the program's text
		Shots.onEdt(() -> {
			for (JTabbedPane tabs : components(window, JTabbedPane.class)) {
				int index = tabs.indexOfTab("MLN");
				if (index >= 0) {
					tabs.setSelectedIndex(index);
				}
			}
		});
		if (!infer) {
			Shots.shoot(frame, out, "02-loaded.png");

			// 3. Infer needs PostgreSQL: without a server, a message that says so and where the settings are
			Dialogs.click(window, "Infer", "Inferir");
			JDialog error = waitForMlnMessage();
			Dialogs.shootWithDialog(frame, error, out, "03-no-database.png");
			Dialogs.click(error, "OK");
			Shots.settle();
		} else {
			// 4. With a server: Infer (Dual) fills the Inference tab; Tuffy runs on the event thread
			Shots.onEdt(() -> {
				for (JTabbedPane tabs : components(window, JTabbedPane.class)) {
					int index = Math.max(tabs.indexOfTab("Inference"), tabs.indexOfTab("Inferência"));
					if (index >= 0) {
						tabs.setSelectedIndex(index);
					}
				}
			});
			Dialogs.click(window, "Infer", "Inferir");
			waitForAnswer(window);
			Shots.shoot(frame, out, "04-infer.png");
		}

		Shots.quit();
	}

	/** Waits for the plug-in's database message; its title starts with "MLN:" in every language (#511). */
	private static JDialog waitForMlnMessage() throws Exception {
		for (int i = 0; i < 300; i++) {
			JDialog[] found = new JDialog[1];
			Shots.onEdt(() -> {
				for (Window w : Window.getWindows()) {
					if (w instanceof JDialog && w.isShowing() && ((JDialog) w).getTitle() != null
							&& ((JDialog) w).getTitle().startsWith("MLN:")) {
						found[0] = (JDialog) w;
					}
				}
			});
			if (found[0] != null) {
				Shots.settle();
				return found[0];
			}
			Thread.sleep(200);
		}
		throw new IllegalStateException("no MLN message after Infer");
	}

	/** Waits until the Inference tab shows Tuffy's answer (the marginals come last). */
	private static void waitForAnswer(JInternalFrame window) throws Exception {
		for (int i = 0; i < 600; i++) {
			boolean[] done = new boolean[1];
			Shots.onEdt(() -> {
				for (JTextArea area : components(window, JTextArea.class)) {
					if (area.getText().contains("Marginal:")) {
						done[0] = true;
					}
				}
			});
			if (done[0]) {
				Shots.settle();
				return;
			}
			Thread.sleep(200);
		}
		throw new IllegalStateException("Infer gave no answer: is the PostgreSQL server running?");
	}

	/** Closes the "MLN Plugin Directory not found" error, if it appears within a few seconds (#509). */
	/**
	 * Whether a dialog title is the plug-in's error title: "Operation Error" before #512, then "Operation error"
	 * in English and "Erro na operação" in Portuguese.
	 *
	 * @param title a dialog's title, or {@code null}
	 * @return {@code true} for the error title in any of its forms
	 */
	static boolean isErrorTitle(String title) {
		return "Operation Error".equalsIgnoreCase(title) || "Erro na operação".equals(title);
	}

	private static void closeErrorIfShown() throws Exception {
		for (int i = 0; i < 25; i++) {
			JDialog[] found = new JDialog[1];
			Shots.onEdt(() -> {
				for (Window w : Window.getWindows()) {
					if (w instanceof JDialog && w.isShowing() && isErrorTitle(((JDialog) w).getTitle())) {
						found[0] = (JDialog) w;
					}
				}
			});
			if (found[0] != null) {
				Dialogs.click(found[0], "OK");
				Shots.settle();
				return;
			}
			Thread.sleep(200);
		}
	}

	/** Waits for the MLN window (its title is MLN since #512, Tuffy-UnBBayes before) and maximizes it. */
	private static JInternalFrame waitForMlnWindow(UnBBayesFrame frame) throws Exception {
		for (int i = 0; i < 300; i++) {
			JInternalFrame[] found = new JInternalFrame[1];
			Shots.onEdt(() -> {
				for (JInternalFrame f : components(frame.getContentPane(), JInternalFrame.class)) {
					if ("MLN".equals(f.getTitle()) || "Tuffy-UnBBayes".equals(f.getTitle())) {
						found[0] = f;
					}
				}
			});
			if (found[0] != null) {
				Shots.onEdt(() -> {
					try {
						found[0].setMaximum(true);
					} catch (java.beans.PropertyVetoException e) {
						throw new RuntimeException(e);
					}
				});
				Shots.settle();
				return found[0];
			}
			Thread.sleep(200);
		}
		throw new IllegalStateException("the MLN window did not open");
	}

	/**
	 * @param root where to look
	 * @param text the buttons' text
	 * @return every button with that text, in the order of the component tree
	 */
	private static List<AbstractButton> buttons(Container root, String... texts) {
		List<AbstractButton> found = new ArrayList<AbstractButton>();
		for (AbstractButton b : components(root, AbstractButton.class)) {
			if (java.util.Arrays.asList(texts).contains(b.getText())) {
				found.add(b);
			}
		}
		return found;
	}

	/**
	 * @param root where to look
	 * @param type the component class
	 * @return every component of that class under root, depth first
	 */
	private static <T> List<T> components(Container root, Class<T> type) {
		List<T> found = new ArrayList<T>();
		for (Component c : root.getComponents()) {
			if (type.isInstance(c)) {
				found.add(type.cast(c));
			}
			if (c instanceof Container) {
				found.addAll(components((Container) c, type));
			}
		}
		return found;
	}
}
