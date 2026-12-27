import java.awt.Component;
import java.awt.Container;
import java.io.File;
import java.lang.reflect.Method;
import java.util.List;
import java.util.Locale;
import java.util.Random;

import javax.swing.AbstractButton;
import javax.swing.JDialog;
import javax.swing.JInternalFrame;
import javax.swing.JLabel;
import javax.swing.text.JTextComponent;

import unbbayes.gui.UnBBayesFrame;
import unbbayes.prs.Node;
import unbbayes.prs.bn.TreeVariable;

/**
 * Screenshots for the Gibbs sampling part of "A first MEBN model and query" ({@code docs/tutorials/mebn.md}),
 * issue #556. Run it with the MEBN Gibbs plug-in installed ({@code UNBBAYES_HOME}, see {@code capture.sh}).
 * The steps, through the menus, buttons and dialogs a reader uses:
 * <ol>
 * <li>{@code 01-options.png}: File &gt; Open, {@code or.ubf}; Open MEBN Options, the SSBN Algorithm tab with
 * "Grounded Gibbs Sampling" chosen;</li>
 * <li>{@code 02-or-gibbs.png}: Confirm, then Execute Query, OR(a): the sampled probabilities;</li>
 * <li>{@code 03-starship.png}: File &gt; Open, {@code StarTrek.ubf}; Load Knowledge Base, the situation;
 * Grounded Gibbs Sampling again (each MTheory window has its own algorithm); the query DangerToSelf(ST0, T0)
 * and its sampled probabilities. Since #675 Gibbs converges here and shows no warning; the scenario fails if
 * a warning about the sampling appears.</li>
 * </ol>
 * The GUI has no seed option (#551), so every run would show other numbers. To keep the screenshots equal to
 * the page, the scenario gives the sampler a {@link Random} with the seed {@link #SEED} and removes its time
 * limit, through reflection, after the dialogs and before the query; {@code MebnGibbsPageTest} does the same.
 * It prints the sampled probabilities, to compare with the page.
 * <p>
 * Arguments: output folder, the MTheory {@code or.ubf}. The Starship files are read from the repository's
 * {@code modules/unbbayes.prs.mebn/examples/mebn/StarTrek/}. It reuses the helpers of {@link MebnTutorial}.
 */
public final class MebnGibbsTutorial {

	/** The seed of the sampler, the same as in {@code MebnGibbsPageTest}. */
	static final long SEED = 556L;

	/** The Starship MTheory, from the repository folder (the working folder of {@code capture.sh}). */
	static final File STARTREK = new File("modules/unbbayes.prs.mebn/examples/mebn/StarTrek/StarTrek.ubf");

	private MebnGibbsTutorial() {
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

		// 1. or.ubf, MEBN Options, Grounded Gibbs Sampling
		JInternalFrame or = MebnTutorial.openMTheory(frame, new File(args[1]));
		standardSize(frame);
		chooseGibbs(frame, or, out, "01-options.png");

		// 2. Query OR(a)
		MebnTutorial.query(frame, or, null, null, null, "OR", "a");
		MebnTutorial.waitForSsbn(or);
		Shots.shoot(frame, out, "02-or-gibbs.png");
		print("OR(a)", or);

		// 3. The Starship situation, with Gibbs: no warning since #675
		JInternalFrame starship = MebnTutorial.openMTheory(frame, STARTREK);
		standardSize(frame);
		Dialogs.clickLater(MebnTutorial.buttons(MebnTutorial.find(starship, "DefaultKBToolBar")).get(0));
		Dialogs.chooseFile(Dialogs.waitForFileChooser(),
				new File(STARTREK.getParentFile(), "KnowledgeBase_Situation1.plm"));
		JDialog loaded = MebnTutorial.waitForMessage("Knowledge Base was successfully loaded",
				"Base de conhecimento carregado com sucesso");
		Dialogs.click(loaded, "OK");
		Shots.settle();
		chooseGibbs(frame, starship, null, null);
		MebnTutorial.query(frame, starship, null, null, null, "DangerToSelf", "ST0", "T0");
		MebnTutorial.waitForSsbn(starship);
		Shots.settle();
		noWarning();
		Shots.shoot(frame, out, "03-starship.png");
		print("DangerToSelf(ST0, T0)", starship);

		Shots.quit();
	}

	/** @return whether a text below {@code root} has the words "R-hat", which are the same in both languages */
	private static boolean saysRHat(Container root) {
		for (Component each : root.getComponents()) {
			String text = each instanceof JTextComponent ? ((JTextComponent) each).getText()
					: each instanceof JLabel ? ((JLabel) each).getText() : null;
			if (text != null && text.contains("R-hat") || each instanceof Container && saysRHat((Container) each)) {
				return true;
			}
		}
		return false;
	}

	/**
	 * Fails if Gibbs warns that the estimate is not reliable, which the page says it does not (#675). The warning is in the dialog Result (or
	 * Resultado) and gives the R-hat. The same dialog can say that nobody knows where ST0 is, which is right (step 3 of the page).
	 */
	private static void noWarning() throws Exception {
		Shots.onEdt(() -> {
			for (java.awt.Window window : java.awt.Window.getWindows()) {
				if (window instanceof JDialog && window.isShowing() && saysRHat((JDialog) window)) {
					throw new IllegalStateException("a warning about the sampling: " + ((JDialog) window).getTitle());
				}
			}
		});
	}

	/**
	 * Puts the main window back to the size {@link Shots#start()} gives it: on a wide display, opening an
	 * MTheory can grow it to the screen's width, and the pictures would be unreadable.
	 */
	private static void standardSize(UnBBayesFrame frame) throws Exception {
		Shots.onEdt(() -> {
			frame.setExtendedState(javax.swing.JFrame.NORMAL);
			frame.setBounds(40, 40, Shots.WIDTH, Shots.HEIGHT);
			frame.validate();
		});
		Shots.settle();
	}

	/**
	 * Open MEBN Options (fifth button of the global tool bar), the SSBN
	 * Algorithm tab, Grounded Gibbs Sampling, an optional picture, Confirm; then seeds the sampler.
	 */
	private static void chooseGibbs(UnBBayesFrame frame, JInternalFrame window, File out, String shot)
			throws Exception {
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
		AbstractButton gibbs = Dialogs.button(options, "Grounded Gibbs Sampling");
		if (gibbs == null) {
			StringBuilder all = new StringBuilder();
			for (AbstractButton b : MebnTutorial.buttons(options)) {
				all.append(b.getText()).append("; ");
			}
			throw new IllegalStateException("no Grounded Gibbs Sampling in the options (is the plug-in installed?): "
					+ all);
		}
		Shots.onEdt(gibbs::doClick);
		Shots.settle();
		if (shot != null) {
			Dialogs.shootWithDialog(frame, options, out, shot);
		}
		AbstractButton confirm = Dialogs.button(options, "Confirm");
		Dialogs.clickLater(confirm != null ? confirm : Dialogs.button(options, "Confirmar"));
		Shots.settle();
		seed(window);
	}

	/** Seeds the Gibbs sampler of the window's SSBN algorithm and removes its time limit. */
	private static void seed(JInternalFrame window) throws Exception {
		Object controller = window.getClass().getMethod("getController").invoke(window);
		Object generator = controller.getClass().getMethod("getSSBNGenerator").invoke(controller);
		Object sampler = generator.getClass().getMethod("getGibbsSampler").invoke(generator);
		Method setRandom = sampler.getClass().getMethod("setRandom", Random.class);
		setRandom.invoke(sampler, new Random(SEED));
		sampler.getClass().getMethod("setElapsedTimeMillis", long.class).invoke(sampler, Long.MAX_VALUE);
	}

	/** Prints every node's probabilities, in percent, to compare with the page. */
	private static void print(String query, JInternalFrame window) throws Exception {
		Object controller = window.getClass().getMethod("getController").invoke(window);
		Object network = controller.getClass().getMethod("getSpecificSituationBayesianNetwork").invoke(controller);
		@SuppressWarnings("unchecked")
		List<Node> nodes = (List<Node>) network.getClass().getMethod("getNodes").invoke(network);
		StringBuilder line = new StringBuilder(query).append(':');
		for (Node node : nodes) {
			line.append(' ').append(node.getName());
			for (int i = 0; i < node.getStatesSize(); i++) {
				line.append(' ').append(node.getStateAt(i)).append('=').append(
						String.format(Locale.ROOT, "%.2f", 100 * ((TreeVariable) node).getMarginalAt(i)));
			}
		}
		System.out.println(line);
	}
}
