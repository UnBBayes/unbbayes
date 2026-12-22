import java.io.File;

import javax.swing.AbstractButton;
import javax.swing.JDialog;
import javax.swing.JTabbedPane;
import javax.swing.UIManager;

import unbbayes.gui.NetworkWindow;
import unbbayes.gui.UnBBayesFrame;

/**
 * Screenshots for "Find the most probable explanation" ({@code docs/tutorials/most-probable-explanation.md}),
 * issues #419 and #443. Run it with the JunctionTreeLPEAlgorithm plug-in installed (see {@code capture.sh},
 * {@code UNBBAYES_HOME}). Each step is the one the page describes, through the menus and dialogs a reader uses:
 * <ol>
 * <li>{@code 01-io-conflict.png}: File &gt; Open of {@code asia.net} asks which reader to use (the plug-in
 * adds a second one for {@code .net} files);</li>
 * <li>{@code 02-algorithm.png}: the Global Option button, Inference Algorithm tab, Maximum a Posteriori chosen,
 * with its list of nodes;</li>
 * <li>{@code 03-mpe.png}: compiled, X = yes double-clicked in the evidence tree, then Propagate evidence;</li>
 * <li>{@code 04-lpe.png}: back in edit mode, Junction Tree Least PE chosen, compiled, X = yes propagated: the
 * least probable explanation in the status bar.</li>
 * </ol>
 * Arguments: output folder, network file ({@code examples/bn/net/asia.net}).
 */
public final class MostProbableExplanationTutorial {

	/** The plug-in's own text bundle (#534); it is on the class path once the plug-in is loaded. */
	private static final String PLUGIN_BUNDLE = "unbbayes.prs.bn.inference.extension.resources.LPEResources";

	/** The radio button of the MPE algorithm, named in the language UnBBayes runs in. */
	static String mpe() {
		return pluginText("mapAlgorithmName");
	}

	/** The radio button of the LPE algorithm, named in the language UnBBayes runs in. */
	static String lpe() {
		return pluginText("lpeAlgorithmName");
	}

	private MostProbableExplanationTutorial() {
	}

	/**
	 * @param args the output folder and the path of {@code asia.net}
	 * @throws Exception if a step fails
	 */
	public static void main(String[] args) throws Exception {
		File out = new File(args[0]);
		UnBBayesFrame frame = Shots.start();

		// 1. File > Open; with the plug-in, two readers handle .net files: keep NET
		Dialogs.clickLater(Dialogs.menuItem(frame, "Open...", "Abrir..."));
		Dialogs.chooseFile(Dialogs.waitForFileChooser(), new File(args[1]));
		JDialog conflict = Dialogs.waitForDialog(text("IOConflictTitle"));
		Dialogs.shootWithDialog(frame, conflict, out, "01-io-conflict.png");
		Dialogs.click(conflict, UIManager.getString("OptionPane.okButtonText"));
		NetworkWindow window = waitForNetworkWindow(frame);

		// 2. The Global Option button: choose Maximum a Posteriori
		chooseAlgorithm(frame, window, mpe(), out, "02-algorithm.png");

		// 3. Compile, then X = yes and Propagate evidence
		Shots.onEdt(() -> window.getNetWindowEdition().getBtnCompile().doClick());
		Shots.settle();
		xrayPositive(window);
		Shots.shoot(frame, out, "03-mpe.png");

		// 4. Back to edit mode, choose Junction Tree Least PE, compile, X = yes again
		Shots.onEdt(() -> window.getNetWindowCompilation().getEditMode().doClick());
		Shots.settle();
		chooseAlgorithm(frame, window, lpe(), null, null);
		Shots.onEdt(() -> window.getNetWindowEdition().getBtnCompile().doClick());
		Shots.settle();
		xrayPositive(window);
		Shots.shoot(frame, out, "04-lpe.png");

		Shots.quit();
	}

	/**
	 * Opens the Global Option dialog from the edit toolbar, chooses an algorithm on its Inference Algorithm tab
	 * and confirms.
	 *
	 * @param shot the image of the dialog with the algorithm chosen, or null for none
	 */
	private static void chooseAlgorithm(UnBBayesFrame frame, NetworkWindow window, String algorithm, File out,
			String shot) throws Exception {
		Dialogs.clickLater(window.getNetWindowEdition().getBtnGlobalOption());
		JDialog options = Dialogs.waitForDialogOfClass("GlobalOptionsDialog");
		Shots.onEdt(() -> {
			Dialogs.component(options, JTabbedPane.class).setSelectedIndex(0);
			AbstractButton radio = Dialogs.button(options, algorithm);
			if (radio == null) {
				throw new IllegalStateException("no algorithm " + algorithm + "; is the plug-in installed?");
			}
			radio.doClick();
		});
		if (shot != null) {
			// The algorithms are listed one under another since the plug-in names became longer (#640), so the node list
			// below them is cut at the dialog's default height; the page shows all the nodes, as a reader sees them after
			// dragging the dialog taller (#1248)
			Shots.onEdt(() -> {
				options.setSize(options.getWidth(), options.getHeight() + 130);
				options.validate();
			});
			Shots.settle();
			Dialogs.shootWithDialog(frame, options, out, shot);
		}
		Dialogs.click(options, text("confirmLabel"));
		Shots.settle();
	}

	/**
	 * @param key a key of the LPE plug-in's resources
	 * @return its text in the language UnBBayes runs in
	 */
	private static String pluginText(String key) {
		return unbbayes.util.ResourceController.newInstance().getBundle(PLUGIN_BUNDLE).getString(key);
	}

	/**
	 * @param key a key of the core's GUI resources
	 * @return its text in the language UnBBayes runs in
	 */
	private static String text(String key) {
		return unbbayes.util.ResourceController.newInstance()
				.getBundle(unbbayes.gui.resources.GuiResources.class.getName()).getString(key);
	}

	/** Double-clicks X = yes in the evidence tree, then Propagate evidence. */
	private static void xrayPositive(NetworkWindow window) throws Exception {
		Shots.onEdt(() -> window.getEvidenceTree().selectTreeItemByState(window.getNet().getNode("X"), "yes"));
		Shots.settle();
		Shots.onEdt(() -> window.getNetWindowCompilation().getPropagate().doClick());
		Shots.settle();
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
