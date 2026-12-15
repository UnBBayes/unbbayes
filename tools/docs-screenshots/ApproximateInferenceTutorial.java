import java.io.File;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Locale;
import java.util.Random;

import javax.swing.AbstractButton;
import javax.swing.JDialog;
import javax.swing.JTextField;

import unbbayes.gui.NetworkWindow;
import unbbayes.gui.UnBBayesFrame;
import unbbayes.prs.Node;
import unbbayes.prs.bn.TreeVariable;
import unbbayes.util.extension.bn.inference.IInferenceAlgorithm;

/**
 * Screenshots for "Approximate inference" ({@code docs/tutorials/approximate-inference.md}), issues #416 and
 * #443. Run it with the Logic Sampling, Likelihood Weighting and Gibbs plug-ins installed (see
 * {@code capture.sh}, {@code UNBBAYES_HOME}). Each step is the one the page describes, through the same menus
 * and dialogs a reader uses:
 * <ol>
 * <li>{@code 01-sample-size.png}: Sampling &gt; Logic Sampling, {@code asia.net} chosen, the sample size;</li>
 * <li>{@code 02-saved.png}: the samples saved to a text file;</li>
 * <li>{@code 03-options-lw.png}: the Global Option dialog with Likelihood weighting chosen;</li>
 * <li>{@code 04-lw.png}: compiled with likelihood weighting, X (Positive X-ray?) = yes propagated;</li>
 * <li>{@code 05-options-gibbs.png}: the Global Option dialog with Gibbs chosen;</li>
 * <li>{@code 06-gibbs.png}: compiled with Gibbs, the same evidence propagated.</li>
 * </ol>
 * The GUI has no seed option (#416), so every run would show other numbers. To keep the screenshots the same
 * from run to run, and equal to the page, the scenario gives each sampler a {@link Random} with the seed
 * {@link #SEED} through reflection, after the dialogs and before sampling; {@code ApproximateInferencePageTest}
 * does the same through the API. Nothing else is skipped.
 * <p>
 * Arguments: output folder, network file ({@code asia.net}). The samples are written to
 * {@code target/approximate-inference/samples.txt}. The marginals shown are printed, to copy into the page.
 */
public final class ApproximateInferenceTutorial {

	/** The seed of every sampler, the same as in the page test. */
	static final long SEED = 417L;

	private ApproximateInferenceTutorial() {
	}

	/**
	 * @param args the output folder and the path of the network file
	 * @throws Exception if a step fails
	 */
	public static void main(String[] args) throws Exception {
		try {
			run(args);
		} catch (Throwable t) {
			// UnBBayes keeps threads alive: end the JVM, so a failed step does not hang capture.sh
			t.printStackTrace();
			System.exit(1);
		}
	}

	/**
	 * The steps of the page.
	 *
	 * @param args the output folder and the path of the network file
	 * @throws Exception if a step fails
	 */
	private static void run(String[] args) throws Exception {
		File out = new File(args[0]);
		File net = new File(args[1]);
		File samples = new File("target/approximate-inference/samples.txt").getAbsoluteFile();
		samples.getParentFile().mkdirs();
		samples.delete();
		UnBBayesFrame frame = Shots.start();

		// 1. Sampling > Logic Sampling: choose the network, then the sample size
		Dialogs.clickLater(Dialogs.menuItem(frame, "Logic Sampling", "Amostragem lógica", "Amostragem Lógica"));
		Dialogs.chooseFile(Dialogs.waitForFileChooser(), net);
		// a modal dialog owned by the main window since #552 (it was a JFrame)
		JDialog parameters = Dialogs.waitForDialogOfClass("MCParametersPane");
		JTextField size = Dialogs.component(parameters, JTextField.class);
		Shots.onEdt(() -> size.setText("10000"));
		Dialogs.shootWithDialog(frame, parameters, out, "01-sample-size.png");
		AbstractButton ok = Dialogs.component(parameters, AbstractButton.class);
		seedController(ok);
		Dialogs.clickLater(ok);

		// 2. Save the samples, then the confirmation
		Dialogs.chooseFile(Dialogs.waitForFileChooser(), samples);
		JDialog saved = Dialogs.waitForMessage(); // not waitForDialog("OK"): the sample size dialog has OK too
		Dialogs.shootWithDialog(frame, saved, out, "02-saved.png");
		Dialogs.click(saved, "OK"); // the sample size dialog closes itself after saving (#552)
		System.out.println("samples in " + samples + ": " + (samples.isFile() ? samples.length() : -1) + " bytes");

		// 3. Open asia.net, choose likelihood weighting in the Global Option dialog, compile, enter evidence
		NetworkWindow window = Shots.open(frame, net);
		chooseAlgorithm(frame, window, out, "03-options-lw.png", "Likelihood weighting",
				"Pondera\u00e7\u00e3o pela verossimilhan\u00e7a", "Likelihood");
		compileAndPropagate(frame, window, out, "04-lw.png");

		// 4. The same with Gibbs, from edit mode
		Shots.onEdt(() -> window.getNetWindowCompilation().getEditMode().doClick());
		Shots.settle();
		chooseAlgorithm(frame, window, out, "05-options-gibbs.png", "Gibbs", "Gibbs");
		compileAndPropagate(frame, window, out, "06-gibbs.png");

		Shots.quit();
	}

	/** Opens the Global Option dialog, chooses an inference algorithm, shoots it and confirms. */
	private static void chooseAlgorithm(UnBBayesFrame frame, NetworkWindow window, File out, String name,
			String... algorithm) throws Exception {
		Dialogs.clickLater(window.getNetWindowEdition().getBtnGlobalOption());
		JDialog options = Dialogs.waitForDialogOfClass("GlobalOptionsDialog");
		AbstractButton radio = null;
		for (String text : algorithm) {
			radio = radio != null ? radio : Dialogs.button(options, text);
		}
		AbstractButton chosen = radio;
		Shots.onEdt(chosen::doClick);
		Dialogs.shootWithDialog(frame, options, out, name);
		Dialogs.click(options, Dialogs.button(options, "Confirm") != null ? "Confirm" : "Confirmar");
		Shots.settle();
	}

	/** Seeds the algorithm, compiles, enters X (Positive X-ray?) = yes, propagates and shoots. */
	private static void compileAndPropagate(UnBBayesFrame frame, NetworkWindow window, File out, String name)
			throws Exception {
		seed(window.getController().getInferenceAlgorithm());
		Shots.onEdt(() -> window.getNetworkController().unselectAll());
		Shots.onEdt(() -> window.getNetWindowEdition().getBtnCompile().doClick());
		Shots.settle();
		Shots.onEdt(() -> window.getEvidenceTree().selectTreeItemByState(window.getNet().getNode("X"), "yes"));
		Shots.settle();
		Shots.onEdt(() -> window.getNetWindowCompilation().getPropagate().doClick());
		Shots.shoot(frame, out, name);
		print(name, window);
	}

	/** Prints every marginal shown, in percent, to copy into the page. */
	private static void print(String name, NetworkWindow window) {
		StringBuilder line = new StringBuilder(name).append(':');
		for (Node node : window.getNet().getNodes()) {
			line.append(' ').append(node.getName()).append('=').append(
					String.format(Locale.ROOT, "%.2f", 100 * ((TreeVariable) node).getMarginalAt(0)));
		}
		System.out.println(line);
	}

	/**
	 * Gives the sampler of the Logic Sampling dialog a seeded generator. The dialog's OK button listener is an
	 * inner object of its controller, which holds the sampler.
	 */
	private static void seedController(AbstractButton ok) throws Exception {
		Object listener = ok.getActionListeners()[0];
		Object controller = field(listener, "this$0");
		seed(field(controller, "mc"));
	}

	/** Calls {@code setRandom(new Random(SEED))} on a sampler, or on the sampler of a likelihood weighting. */
	private static void seed(Object sampler) throws Exception {
		if (sampler instanceof IInferenceAlgorithm
				&& sampler.getClass().getSimpleName().equals("LikelihoodWeightingInference")) {
			sampler = sampler.getClass().getMethod("getLikelihoodWeightingSampler").invoke(sampler);
		}
		Method setRandom = sampler.getClass().getMethod("setRandom", Random.class);
		setRandom.invoke(sampler, new Random(SEED));
	}

	private static Object field(Object owner, String name) throws Exception {
		for (Class<?> c = owner.getClass(); c != null; c = c.getSuperclass()) {
			try {
				Field f = c.getDeclaredField(name);
				f.setAccessible(true);
				return f.get(owner);
			} catch (NoSuchFieldException e) {
				// look in the superclass
			}
		}
		throw new NoSuchFieldException(name + " in " + owner.getClass());
	}
}
