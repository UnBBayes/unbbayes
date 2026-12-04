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
import javax.swing.JTree;

import unbbayes.gui.UnBBayesFrame;

/**
 * Screenshots for "Try Markov logic networks" ({@code docs/tutorials/mln.md}), an experimental plug-in, issues
 * #503 and #443. Run it with the MLN plug-in installed (see {@code capture.sh}, {@code UNBBAYES_HOME}). Each step
 * is the one the page describes, through the same menus, buttons and file choosers a reader uses:
 * <ol>
 * <li>{@code 01-window.png}: Tools &gt; MLN, the empty Tuffy-UnBBayes window;</li>
 * <li>{@code 02-loaded.png}: the program, the evidence and the query of the smoke example loaded with the three
 * Load buttons; on the left the tree of predicates, formulas and evidence, opened; on the right the MLN tab with
 * the program's text;</li>
 * <li>{@code 03-infer.png}: Infer, which needs a PostgreSQL server: without one, an error (#511).</li>
 * </ol>
 * The plug-in reads its {@code parameters.txt} from {@code plugins/} under the working folder; when UnBBayes is
 * started elsewhere (as here, from the repository) it shows an error first (#509). The scenario closes that error,
 * as a reader would.
 * <p>
 * Arguments: output folder, the folder of the example ({@code samples/smoke} of the plug-in).
 */
public final class MlnTutorial {

	private MlnTutorial() {
	}

	/**
	 * @param args the output folder and the folder with {@code prog.mln}, {@code evidence.db}, {@code query.db}
	 * @throws Exception if a step fails
	 */
	public static void main(String[] args) throws Exception {
		File out = new File(args[0]);
		File samples = new File(args[1]);
		UnBBayesFrame frame = Shots.start();

		// 1. Tools > MLN opens the window (after the parameters.txt error, when started outside the UnBBayes folder)
		Dialogs.clickLater(Dialogs.menuItem(frame, "MLN"));
		closeErrorIfShown();
		JInternalFrame window = waitForMlnWindow(frame);
		Shots.shoot(frame, out, "01-window.png");

		// 2. The three Load buttons: program, evidence, query
		List<AbstractButton> load = buttons(window, "Load");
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
		Shots.shoot(frame, out, "02-loaded.png");

		// 3. Infer needs PostgreSQL: without a server, an error
		Dialogs.click(window, "Infer");
		JDialog error = Dialogs.waitForDialog("Operation Error");
		Dialogs.shootWithDialog(frame, error, out, "03-infer.png");
		Dialogs.click(error, "OK");
		Shots.settle();

		Shots.quit();
	}

	/** Closes the "MLN Plugin Directory not found" error, if it appears within a few seconds (#509). */
	private static void closeErrorIfShown() throws Exception {
		for (int i = 0; i < 25; i++) {
			JDialog[] found = new JDialog[1];
			Shots.onEdt(() -> {
				for (Window w : Window.getWindows()) {
					if (w instanceof JDialog && w.isShowing() && "Operation Error".equals(((JDialog) w).getTitle())) {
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

	/** Waits for the MLN window (its title is Tuffy-UnBBayes) and maximizes it. */
	private static JInternalFrame waitForMlnWindow(UnBBayesFrame frame) throws Exception {
		for (int i = 0; i < 300; i++) {
			JInternalFrame[] found = new JInternalFrame[1];
			Shots.onEdt(() -> {
				for (JInternalFrame f : components(frame.getContentPane(), JInternalFrame.class)) {
					if ("Tuffy-UnBBayes".equals(f.getTitle())) {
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
	private static List<AbstractButton> buttons(Container root, String text) {
		List<AbstractButton> found = new ArrayList<AbstractButton>();
		for (AbstractButton b : components(root, AbstractButton.class)) {
			if (text.equals(b.getText())) {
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
