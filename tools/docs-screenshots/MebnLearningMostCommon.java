import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.prefs.Preferences;

import javax.imageio.ImageIO;
import javax.swing.AbstractButton;
import javax.swing.JDialog;
import javax.swing.JFileChooser;
import javax.swing.JTable;

import unbbayes.gui.UnBBayesFrame;

/**
 * The step of the tutorial on your own data about the most common value of linked rows (#3684): the towns of {@code python/mebn-learning/examples/towns}, as a
 * reader does them, and the step that saves the rows with the model (#4121), with an installed plug-in and the real learning program. As with {@link MebnLearningOwnData}, give it new folders for {@code -Duser.home} and
 * {@code UNBBAYES_CONFIG_DIR} for each theme, and a new copy of the tables named {@code towns}. At the end it prints the text of each page (see {@code SCENARIO_LOG}).
 *
 * <pre>
 * THEMES=light UNBBAYES_HOME=... UNBBAYES_CONFIG_DIR=... TABLES=.../towns tools/docs-screenshots/capture.sh MebnLearningMostCommon PROGRAM target/most-common [en|pt]
 * </pre>
 */
public class MebnLearningMostCommon extends MebnLearningOwnData {

	public static void main(String[] args) throws Exception {
		out = new File(args[0]);
		out.mkdirs();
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
			MebnLearningColumns.open(window, new File(System.getenv("TABLES")).getAbsoluteFile());
			for (int i = 0; MebnLearningWindow.named(window, "keysPage") != null; i++) {
				if (i == 2) {
					throw new IllegalStateException("a table needs a key again");
				}
				words("keys-" + (i + 1));
				press("main");
			}
			words("data");
			press("main");
			words("columns-before");
			paintFirst();
			words("columns");
			press("learningSettings");
			shoot("09-settings");
			press("cancelSettings");
			press("main");
			MebnLearningColumns.end(window);
			words("quality");
			press("step.own.review");
			if (MebnLearningWindow.named(window, "asList") != null) {
				press("asList");
			}
			arc("style", "paint");
			if (MebnLearningWindow.named(window, "asPicture") != null) {
				press("asPicture");
			}
			shoot("10-most-common");
			press("step.own.ask");
			ask("style", "t12");
			shoot("11-ask");
			press("step.own.review");
			save(new File(System.getenv("TABLES")).getAbsoluteFile().getParentFile());
			press("step.own.columns");
			press("learningSettings");
			press("mostCommon");
			press("main");
			shoot("columns-without");
			press("main");
			MebnLearningColumns.end(window);
			press("step.own.review");
			words("review-without");
		} finally {
			System.out.println(WORDS);
			restore.run();
		}
		Shots.quit();
	}

	/** <i>Save as…</i> with <i>Also save the data</i>, into {@code folder}, and checks that both files are there. */
	private static void save(File folder) throws Exception {
		Dialogs.clickLater(Dialogs.button(window, "pt".equals(System.getProperty("user.language")) ? "Salvar como\u2026" : "Save as\u2026"));
		JDialog dialog = Dialogs.waitForFileChooser();
		JFileChooser chooser = Dialogs.component(dialog, JFileChooser.class);
		File mine = new File(folder, "MyModels");
		mine.mkdirs();
		Shots.onEdt(() -> {
			chooser.setSelectedFile(new File(mine, "towns.ubf"));
			((AbstractButton) MebnLearningWindow.named(dialog, "alsoSaveData")).doClick(0);
		});
		AbstractButton save = chooser.getUI().getDefaultButton(chooser);
		boolean[] on = new boolean[1];
		for (int i = 0; i < 300 && !on[0]; i++) { // the program counts the rows first
			Thread.sleep(100);
			Shots.onEdt(() -> on[0] = save.isEnabled());
		}
		WORDS.append("== 12-save-data\n");
		Shots.onEdt(() -> words(dialog.getContentPane()));
		BufferedImage image = new BufferedImage(dialog.getRootPane().getWidth() * 2, dialog.getRootPane().getHeight() * 2, BufferedImage.TYPE_INT_RGB);
		Shots.onEdt(() -> { // only the dialog, so that the picture doesn't depend on the size of the screen
			Graphics2D g = image.createGraphics();
			g.scale(2, 2);
			dialog.getRootPane().printAll(g);
			g.dispose();
		});
		File file = new File(out, "12-save-data.png");
		ImageIO.write(image, "png", file);
		System.out.println("wrote " + file);
		Dialogs.clickLater(save);
		File rows = new File(mine, "towns.plm");
		for (int i = 0; i < 300 && !rows.isFile(); i++) {
			Thread.sleep(100);
		}
		if (!rows.isFile() || !new File(mine, "towns.ubf").isFile()) {
			throw new IllegalStateException("not saved in " + mine);
		}
		MebnLearningColumns.read(window);
	}

	/** Moves {@code house.paint} above the towns' columns, with Alt+Up as the keyboard does it. */
	private static void paintFirst() throws Exception {
		for (int i = 0; i < 9; i++) {
			int[] at = { -1 };
			Shots.onEdt(() -> {
				JTable list = (JTable) MebnLearningWindow.named(window, "columns");
				for (int r = 0; r < list.getRowCount(); r++) {
					if ("paint".equals(list.getValueAt(r, 1))) {
						at[0] = r;
					}
				}
				list.setRowSelectionInterval(at[0], at[0]);
				if (at[0] > 0) {
					list.getActionMap().get("up").actionPerformed(null);
				}
			});
			MebnLearningColumns.read(window);
			if (at[0] == 0) {
				return;
			}
		}
	}
}
