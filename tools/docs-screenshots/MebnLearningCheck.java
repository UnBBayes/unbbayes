import java.io.File;
import java.util.prefs.Preferences;

import javax.swing.JComponent;
import javax.swing.JInternalFrame;
import javax.swing.JLabel;
import javax.swing.JSpinner;
import javax.swing.JTable;

import unbbayes.gui.UnBBayesFrame;

/**
 * The tutorial on checking the learner with a model you know (#3024): the vehicle model with 400 objects through the five steps, as a reader does them, then
 * once more with 60 objects, with an installed plug-in and the real learning program. At the end it prints the text of each page (see {@code SCENARIO_LOG}), to
 * check the tutorial's numbers. Give it a user folder of its own with {@code -Duser.home} (through {@code JAVA_TOOL_OPTIONS}). Both folders must be new for each
 * theme, or the pages show the run before. The user's saved program is put back.
 *
 * <pre>
 * THEMES=light UNBBAYES_HOME=... CHECK=an empty folder tools/docs-screenshots/capture.sh MebnLearningCheck PROGRAM docs/assets/tutorials/mebn-learning-gui [en|pt]
 * </pre>
 *
 * It copies the model and the populations from this repository, so start it at its root.
 */
public class MebnLearningCheck {

	private static JInternalFrame window;
	private static File out;
	private static File chosen;

	public static void main(String[] args) throws Exception {
		out = new File(args[0]);
		out.mkdirs();
		File dir = new File(System.getenv("CHECK"));
		File model = MebnLearningSetup.copy("examples/mebn/VehicleIdentification/VehicleIdentification.ubf", dir);
		MebnLearningSetup.copy("examples/mebn/VehicleIdentification/VehicleIdentification.owl", dir);
		File many = MebnLearningSetup.copy("modules/unbbayes.learning.mebn/samples/vehicle-identification-400.population.json", dir);
		File few = MebnLearningSetup.copy("modules/unbbayes.learning.mebn/samples/vehicle-identification-60.population.json", dir);
		Runnable restore = MebnLearningWindow.keepProgramSetting();
		try {
			Preferences.userRoot().node("unbbayes/learning/mebn/gui").put("mebnLearningProgram", new File(args[1]).getAbsolutePath());
			UnBBayesFrame frame = Shots.start();
			Shots.onEdt(() -> frame.setSize(1300, 980));
			Shots.settle();
			String item = "pt".equals(System.getProperty("user.language")) ? "Aprendizado MEBN..." : "MEBN Learning...";
			Shots.onEdt(() -> Dialogs.menuItem(frame, item).doClick(0));
			Shots.settle();
			window = frame.getDesktop().getSelectedFrame();
			MebnLearningWindow.ready(window);
			MebnLearningSetup.asker(window, () -> chosen);

			choose("chooseMTheory", model);
			choose("changePopulation", many);
			Shots.onEdt(() -> ((JSpinner) MebnLearningWindow.named(window, "seedSpinner")).setValue(7L));
			Shots.settle();
			press("whyNot");
			words("02-setup-why");
			press("whyNot");
			shoot("02-setup");
			learn();
			shoot("04-compare");
			press("step.check.learn");
			shoot("03-learn");

			press("step.check.review");
			shoot("05-review");
			press("askAboutIt");
			words("06-ask-before");
			JTable questions = (JTable) MebnLearningWindow.named(window, "askBothQuestions");
			Shots.onEdt(() -> {
				for (int i = 0; i < questions.getRowCount(); i++) {
					if (String.valueOf(questions.getValueAt(i, 0)).startsWith("ObjectType")) {
						questions.setRowSelectionInterval(i, i);
					}
				}
			});
			MebnLearningWindow.press(window, "main");
			MebnLearningWindow.until(window, "cancel", true);
			MebnLearningColumns.read(window);
			for (int i = 0; MebnLearningWindow.named(window, "cancel").isVisible(); i++) {
				if (i == 1200) {
					throw new IllegalStateException("no answer");
				}
				Thread.sleep(100);
			}
			Shots.settle();
			shoot("06-ask");

			press("step.check.setup");
			choose("changePopulation", few);
			learn();
			words("compare-60");
			press("step.check.setup");
			MebnLearningWindow.until(window, "moreData", true);
			Shots.onEdt(() -> {
				JComponent card = (JComponent) MebnLearningWindow.named(window, "moreData");
				card.scrollRectToVisible(new java.awt.Rectangle(0, 0, 1, card.getHeight()));
			});
			Shots.settle();
			shoot("07-more-data");
		} finally {
			System.out.println(MebnLearningOwnData.WORDS);
			restore.run();
		}
		Shots.quit();
	}

	/** Runs with what is chosen, and waits for the result. */
	private static void learn() throws Exception {
		MebnLearningWindow.press(window, "main");
		MebnLearningWindow.until(window, "cancel", true);
		MebnLearningColumns.end(window);
	}

	private static void choose(String button, File file) throws Exception {
		chosen = file;
		press(button);
	}

	private static void press(String name) throws Exception {
		MebnLearningWindow.press(window, name);
		MebnLearningColumns.read(window);
		if (MebnLearningWindow.named(window, "modelProblem") != null) {
			throw new IllegalStateException(((JLabel) MebnLearningWindow.named(window, "modelProblemWords")).getText());
		}
	}

	private static void shoot(String name) throws Exception {
		MebnLearningWindow.shoot(window, out, name);
		words(name);
	}

	private static void words(String name) throws Exception {
		MebnLearningOwnData.WORDS.append("== ").append(name).append('\n');
		Shots.onEdt(() -> MebnLearningOwnData.words(window));
	}
}
