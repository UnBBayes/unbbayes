import java.awt.Component;
import java.io.File;
import java.lang.reflect.Proxy;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.prefs.Preferences;

import javax.swing.JInternalFrame;
import javax.swing.JLabel;
import javax.swing.JSpinner;

import unbbayes.gui.UnBBayesFrame;

/**
 * The pages <i>Set up</i> and <i>Compare</i> of a check of the learner in the MEBN Learning window (#3024), with the check between them, in an installed plug-in and with the real learning program. Give it a
 * user folder of its own with {@code -Duser.home} (through {@code JAVA_TOOL_OPTIONS}). The user's saved program is put back.
 *
 * <pre>
 * UNBBAYES_HOME=... CHECK=an empty folder tools/docs-screenshots/capture.sh MebnLearningSetup PROGRAM target/setup [en|pt]
 * </pre>
 *
 * It copies the model and the population from this repository, so start it at its root.
 */
public class MebnLearningSetup {

	private static JInternalFrame window;
	private static File out;
	private static File chosen;

	public static void main(String[] args) throws Exception {
		out = new File(args[0]);
		out.mkdirs();
		File dir = new File(System.getenv("CHECK"));
		File model = copy("examples/mebn/VehicleIdentification/VehicleIdentification.ubf", dir);
		copy("examples/mebn/VehicleIdentification/VehicleIdentification.owl", dir);
		File population = copy("modules/unbbayes.learning.mebn/samples/vehicle-identification-60.population.json", dir);
		File more = new File(dir, "vehicle-identification-400.population.json");
		Files.write(more.toPath(), population(60, 400).getBytes("UTF-8"));
		File fewer = new File(dir, "no-links.json");
		String all = new String(Files.readAllBytes(population.toPath()), "UTF-8");
		Files.write(fewer.toPath(), (all.substring(0, all.indexOf("\"relations\"")).replaceFirst(",\\s*$", "") + "}").getBytes("UTF-8"));
		Runnable restore = LearnMTheoryTutorial.keepProgramSetting();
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
			asker();

			choose("chooseMTheory", model);
			shoot("13-setup-no-population");
			choose("changePopulation", population);
			shoot("13-setup");
			press("whyNot");
			shoot("13-setup-why");
			for (String name : new String[] { "changeModel", "whyNot", "changePopulation", "seed", "newSeed", "changeFolder" }) {
				MebnLearningWindow.shootFocused(window, out, "focus-setup-" + name, name);
			}
			choose("changePopulation", fewer);
			shoot("13-setup-no-links");
			choose("changePopulation", model);
			shoot("13-setup-bad-population");
			File works = new File(args[1]), once = new File(dir, "fails-once");
			Files.write(once.toPath(), ("#!/bin/sh\nif [ -f \"$0.done\" ]; then exec \"" + works.getAbsolutePath() + "\" \"$@\"; fi\nexit 137\n").getBytes("UTF-8"));
			once.setExecutable(true);
			Preferences.userRoot().node("unbbayes/learning/mebn/gui").put("mebnLearningProgram", once.getAbsolutePath());
			choose("changeModel", model);
			shoot("13-setup-no-reason");
			Files.createFile(new File(dir, "fails-once.done").toPath());
			press("tryAgain");
			choose("changePopulation", population);
			if (MebnLearningWindow.named(window, "modelProblem") != null) {
				throw new IllegalStateException("Try again didn't work");
			}
			Shots.onEdt(() -> ((JSpinner) MebnLearningWindow.named(window, "seedSpinner")).setValue(7L));
			Shots.settle();
			MebnLearningWindow.press(window, "main");
			MebnLearningWindow.until(window, "cancel", true);
			Thread.sleep(1500);
			shoot("check-learning");
			MebnLearningWindow.until(window, "cancel", false);
			shoot("16-compare");
			Shots.onEdt(() -> {
				javax.swing.JComponent last = (javax.swing.JComponent) MebnLearningWindow.named(window, "compareAnswers");
				last.scrollRectToVisible(new java.awt.Rectangle(0, 0, 1, last.getHeight()));
			});
			Shots.settle();
			shoot("16-compare-below");
			for (String name : new String[] { "compareArcs", "compareProbabilities", "openBoth", "export" }) {
				MebnLearningWindow.shootFocused(window, out, "focus-compare-" + name, name);
			}
			int before = frame.getDesktop().getAllFrames().length;
			MebnLearningWindow.press(window, "openBoth");
			Shots.settle();
			if (frame.getDesktop().getAllFrames().length != before + 2) {
				throw new IllegalStateException("not the two MTheories: " + frame.getDesktop().getAllFrames().length + " windows, " + before + " before");
			}
			Shots.onEdt(() -> frame.getDesktop().getDesktopManager().activateFrame(window));
			press("step.check.review");
			shoot("14-check-review");
			for (String name : new String[] { "asList", "edit" }) {
				MebnLearningWindow.shootFocused(window, out, "focus-review-" + name, name);
			}
			press("asList");
			shoot("14-check-review-list");
			MebnLearningWindow.shootFocused(window, out, "focus-review-checkReviewList", "checkReviewList");
			press("step.check.setup");
			if (MebnLearningWindow.named(window, "modelProblem") != null) {
				shoot("setup-failed");
				throw new IllegalStateException(((JLabel) MebnLearningWindow.named(window, "modelProblemWords")).getText());
			}
			shoot("13-setup-after-a-run");
			choose("changePopulation", more);
			again("13-setup-more-data");
			choose("changePopulation", population);
			Shots.onEdt(() -> ((JSpinner) MebnLearningWindow.named(window, "seedSpinner")).setValue(8L));
			again("13-setup-more-data-seeds");
		} finally {
			restore.run();
		}
		Shots.quit();
	}

	/** A population like the sample with 60 objects, with one report on each object. */
	private static String population(int regions, int objects) {
		StringBuilder relations = new StringBuilder();
		for (int i = 0; i < objects; i++) {
			String object = "o" + (i + 1), report = "p" + (i + 1), region = "r" + (i % regions + 1);
			for (String[] one : new String[][] { { "Location", object, region }, { "ReportedObject", report, object }, { "ReportedRegion", report, region } }) {
				relations.append(relations.length() == 0 ? "" : ",\n").append("{\"node\":\"" + one[0] + "\",\"args\":[\"" + one[1] + "\"],\"value\":\"" + one[2] + "\"}");
			}
		}
		return "{\"entities\": {\"Region\": " + names("r", regions) + ", \"Object\": " + names("o", objects) + ", \"Report\": " + names("p", objects)
				+ ", \"TimeStep\": [\"T0\",\"T1\"]},\n\"relations\": [" + relations + "]}";
	}

	private static String names(String letter, int many) {
		StringBuilder names = new StringBuilder();
		for (int i = 1; i <= many; i++) {
			names.append(i == 1 ? "[\"" : ",\"").append(letter).append(i).append('"');
		}
		return names.append(']').toString();
	}

	/** Runs with what is chosen, and shows <i>What more data buys</i> on the page <i>Set up</i>. */
	private static void again(String name) throws Exception {
		MebnLearningWindow.press(window, "main");
		MebnLearningWindow.until(window, "cancel", true);
		MebnLearningWindow.until(window, "cancel", false);
		press("step.check.setup");
		MebnLearningWindow.until(window, "moreData", true);
		Shots.settle();
		shoot(name);
	}

	private static File copy(String file, File dir) throws Exception {
		File to = new File(dir, new File(file).getName());
		dir.mkdirs();
		Files.copy(new File(file).toPath(), to.toPath(), StandardCopyOption.REPLACE_EXISTING);
		return to;
	}

	private static void shoot(String name) throws Exception {
		MebnLearningWindow.shoot(window, out, name);
	}

	private static void choose(String button, File file) throws Exception {
		chosen = file;
		press(button);
	}

	private static void press(String name) throws Exception {
		MebnLearningWindow.press(window, name);
		for (int i = 0; i < 1200; i++) {
			String[] says = new String[1];
			Shots.onEdt(() -> says[0] = ((JLabel) MebnLearningWindow.named(window, "status")).getText());
			if (!says[0].endsWith("\u2026")) {
				Shots.settle();
				return;
			}
			Thread.sleep(50);
		}
		throw new IllegalStateException("the program is still reading");
	}

	/** Answers for the file dialogs. */
	private static void asker() throws Exception {
		Component start = MebnLearningWindow.named(window, "startStatus");
		while (!start.getClass().getSimpleName().equals("StartPage")) {
			start = start.getParent();
		}
		Class<?> asker = start.getClass().getClassLoader().loadClass("unbbayes.learning.mebn.gui.StartPage$Asker");
		java.lang.reflect.Field field = start.getClass().getDeclaredField("asker");
		field.setAccessible(true);
		field.set(start, Proxy.newProxyInstance(asker.getClassLoader(), new Class<?>[] { asker }, (proxy, method, a) -> chosen));
	}
}
