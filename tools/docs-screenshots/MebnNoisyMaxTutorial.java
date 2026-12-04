import java.io.File;
import java.util.List;

import javax.swing.AbstractButton;
import javax.swing.JDialog;
import javax.swing.JInternalFrame;

import unbbayes.gui.UnBBayesFrame;

/**
 * Screenshots for the Noisy-MAX part of "A first MEBN model and query" ({@code docs/tutorials/mebn.md}), issue
 * #420 (#443). Run it with the MEBN Noisy-MAX plug-in installed ({@code UNBBAYES_HOME}, see {@code capture.sh}).
 * The steps, through the menus, buttons and dialogs a reader uses:
 * <ol>
 * <li>{@code 01-or-default.png}: File &gt; Open, {@code or.ubf}; Execute Query, OR(a), with the default SSBN
 * algorithm;</li>
 * <li>{@code 02-options.png}: Return to edit mode, Open MEBN Options, the SSBN Algorithm tab with
 * "NoisyMaxSSBN" chosen;</li>
 * <li>{@code 03-or-noisy-max.png}: Confirm, then the same query: the same probability, from a network with
 * extra nodes that split the OR into a chain.</li>
 * </ol>
 * Arguments: output folder, the MTheory ({@code or.ubf}). It reuses the helpers of {@link MebnTutorial}.
 */
public final class MebnNoisyMaxTutorial {

	private MebnNoisyMaxTutorial() {
	}

	/**
	 * @param args the output folder and the path of {@code or.ubf}
	 * @throws Exception if a step fails
	 */
	public static void main(String[] args) throws Exception {
		try {
			run(args);
		} catch (Throwable t) {
			// UnBBayes keeps threads alive: end the JVM, or a failed step would hang the capture
			t.printStackTrace();
			System.exit(1);
		}
	}

	/** The steps; see the class comment. */
	private static void run(String[] args) throws Exception {
		File out = new File(args[0]);
		UnBBayesFrame frame = Shots.start();
		JInternalFrame window = MebnTutorial.openMTheory(frame, new File(args[1]));

		// 1. Query OR(a) with the default algorithm
		MebnTutorial.query(frame, window, null, null, null, "OR", "a");
		MebnTutorial.waitForSsbn(window);
		Shots.shoot(frame, out, "01-or-default.png");

		// 2. Return to edit mode, then Open MEBN Options (fifth button of the global tool bar): the SSBN tab
		AbstractButton editMode = (AbstractButton) MebnTutorial.field(
				MebnTutorial.find(window, "SSBNCompilationPane"), "editMode");
		Shots.onEdt(editMode::doClick);
		Shots.settle();
		List<AbstractButton> global = MebnTutorial.buttons(MebnTutorial.find(window, "ToolBarGlobalOptions"));
		Dialogs.clickLater(global.get(4));
		JDialog options = Dialogs.waitForDialogOfClass("OptionsDialog");
		Shots.onEdt(() -> {
			javax.swing.JTabbedPane tabs = Dialogs.component(options, javax.swing.JTabbedPane.class);
			for (int i = 0; i < tabs.getTabCount(); i++) {
				String title = tabs.getTitleAt(i);
				if (title.equals("SSBN Algorithm") || title.equals("Algoritmos de SSBN")) {
					tabs.setSelectedIndex(i);
				}
			}
		});
		Shots.settle();
		AbstractButton noisyMax = Dialogs.button(options, "NoisyMaxSSBN");
		if (noisyMax == null) {
			StringBuilder all = new StringBuilder();
			for (AbstractButton b : MebnTutorial.buttons(options)) {
				all.append(b.getText()).append("; ");
			}
			throw new IllegalStateException("no NoisyMaxSSBN in the options (is the plug-in installed?): " + all);
		}
		Shots.onEdt(noisyMax::doClick);
		Shots.settle();
		Dialogs.shootWithDialog(frame, options, out, "02-options.png");
		AbstractButton confirm = Dialogs.button(options, "Confirm");
		Dialogs.clickLater(confirm != null ? confirm : Dialogs.button(options, "Confirmar"));
		Shots.settle();

		// 3. The same query with Noisy-MAX
		MebnTutorial.query(frame, window, null, null, null, "OR", "a");
		MebnTutorial.waitForSsbn(window);
		Shots.shoot(frame, out, "03-or-noisy-max.png");

		Shots.quit();
	}
}
