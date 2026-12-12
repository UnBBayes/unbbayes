import java.io.File;

import javax.swing.AbstractButton;
import javax.swing.JDialog;
import javax.swing.JTabbedPane;

import unbbayes.gui.NetworkWindow;
import unbbayes.gui.UnBBayesFrame;

/**
 * Screenshots for "Choose the incremental junction tree" ({@code docs/tutorials/incremental-junction-tree.md}),
 * issues #419 and #443. Run it with the incrementalJT plug-in installed (see {@code capture.sh},
 * {@code UNBBAYES_HOME}). Each step is the one the page describes:
 * <ol>
 * <li>{@code 01-algorithm.png}: {@code Pathfinder.net} opened with File &gt; Open, the Global Option dialog with
 * Junction tree (incremental) chosen;</li>
 * <li>{@code 02-compiled.png}: after Confirm and Compile.</li>
 * </ol>
 * Arguments: output folder, network file ({@code Pathfinder.net}).
 */
public final class IncrementalJunctionTreeTutorial {

	/** The plug-in's radio button, in English and in Portuguese. */
	static final String[] ALGORITHM = { "Junction tree (incremental)", "Árvore de Junção (incremental)" };

	private IncrementalJunctionTreeTutorial() {
	}

	/**
	 * @param args the output folder and the path of {@code Pathfinder.net}
	 * @throws Exception if a step fails
	 */
	public static void main(String[] args) throws Exception {
		File out = new File(args[0]);
		UnBBayesFrame frame = Shots.start();

		// 1. File > Open
		Dialogs.clickLater(Dialogs.menuItem(frame, "Open...", "Abrir..."));
		Dialogs.chooseFile(Dialogs.waitForFileChooser(), new File(args[1]));
		NetworkWindow window = waitForNetworkWindow(frame);

		// 2. Global Option: choose the incremental junction tree
		Dialogs.clickLater(window.getNetWindowEdition().getBtnGlobalOption());
		JDialog options = Dialogs.waitForDialogOfClass("GlobalOptionsDialog");
		Shots.onEdt(() -> {
			Dialogs.component(options, JTabbedPane.class).setSelectedIndex(0);
			AbstractButton radio = null;
			for (String name : ALGORITHM) {
				radio = radio != null ? radio : Dialogs.button(options, name);
			}
			if (radio == null) {
				throw new IllegalStateException("no incremental junction tree; is the plug-in installed?");
			}
			radio.doClick();
		});
		Dialogs.shootWithDialog(frame, options, out, "01-algorithm.png");
		Dialogs.click(options, text("confirmLabel"));
		Shots.settle();

		// 3. Compile
		Shots.onEdt(() -> window.getNetWindowEdition().getBtnCompile().doClick());
		Shots.settle();
		Shots.shoot(frame, out, "02-compiled.png");

		Shots.quit();
	}

	/**
	 * @param key a key of the core's GUI resources
	 * @return its text in the language UnBBayes runs in
	 */
	private static String text(String key) {
		return unbbayes.util.ResourceController.newInstance()
				.getBundle(unbbayes.gui.resources.GuiResources.class.getName()).getString(key);
	}

	/** Waits for the window of the opened network and maximizes it. */
	private static NetworkWindow waitForNetworkWindow(UnBBayesFrame frame) throws Exception {
		for (int i = 0; i < 300; i++) {
			Object[] selected = new Object[1];
			Shots.onEdt(() -> selected[0] = frame.getSelectedWindow());
			if (selected[0] instanceof NetworkWindow) {
				NetworkWindow window = (NetworkWindow) selected[0];
				Shots.onEdt(() -> {
					try {
						window.setMaximum(true);
					} catch (java.beans.PropertyVetoException e) {
						throw new RuntimeException(e);
					}
				});
				Shots.settle();
				return window;
			}
			Thread.sleep(200);
		}
		throw new IllegalStateException("the network did not open");
	}
}
