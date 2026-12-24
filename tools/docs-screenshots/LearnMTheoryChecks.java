import java.awt.Component;
import java.awt.Container;
import java.awt.Window;
import java.io.File;
import java.util.prefs.Preferences;

import javax.swing.AbstractButton;
import javax.swing.JDialog;
import javax.swing.JEditorPane;
import javax.swing.JMenuItem;
import javax.swing.text.JTextComponent;

import unbbayes.gui.UnBBayesFrame;

/**
 * Checks the "Learn MTheory from data..." dialog of an installed plug-in through its real menu item (#2712), without a run: nothing is filled in with
 * no window open, the selected MTheory is, also the second time, and the "mebn-learning not found" message shows the tutorial's address. Takes no pictures. The user's saved
 * program is put back. Exits with 1 when a check fails.
 *
 * <pre>
 * SCENARIO_LOG=checks.log THEMES=light UNBBAYES_HOME=... tools/docs-screenshots/capture.sh LearnMTheoryChecks MTHEORY.ubf target/checks pt
 * </pre>
 *
 * Run it with a PATH that has no mebn-learning, and with {@code <name>.population.json} next to the MTheory.
 */
public class LearnMTheoryChecks {

	private static boolean failed;

	public static void main(String[] args) throws Exception {
		File ubf = new File(args[1]).getAbsoluteFile();
		new File(args[0]).mkdirs();
		Runnable restore = LearnMTheoryTutorial.keepProgramSetting();
		try {
			Preferences.userRoot().node("unbbayes/learning/mebn/gui").remove("mebnLearningProgram");
			UnBBayesFrame frame = Shots.start();
			Shots.settle();
			JMenuItem item = Dialogs.menuItem(frame, LearnMTheoryTutorial.ITEM);
			Dialogs.clickLater(item);
			JDialog dialog = Dialogs.waitForDialogOfClass("LearnMTheoryDialog");
			Shots.settle();
			String empty = ((JTextComponent) LearnMTheoryTutorial.named(dialog, "mtheory")).getText();
			check("empty with no window open", empty.isEmpty(), empty);
			Dialogs.clickLater((AbstractButton) LearnMTheoryTutorial.named(dialog, "close"));
			Shots.settle();
			javax.swing.JInternalFrame window = MebnTutorial.openMTheory(frame, ubf);
			for (int time = 1; time <= 2; time++) {
				if (time == 2) {
					Dialogs.clickLater((AbstractButton) LearnMTheoryTutorial.named(dialog, "close"));
					Shots.settle();
					check("the MTheory's window is selected after the dialog closes", frame.getDesktop().getSelectedFrame() == window, window.getTitle());
				}
				Dialogs.clickLater(item);
				dialog = Dialogs.waitForDialogOfClass("LearnMTheoryDialog");
				Shots.settle();
				String mtheory = ((JTextComponent) LearnMTheoryTutorial.named(dialog, "mtheory")).getText();
				check("MTheory filled in, time " + time, new File(mtheory).equals(ubf), mtheory);
			}
			JDialog form = dialog, open = dialog;
			Shots.onEdt(() -> { // filled in by hand, so that this check doesn't depend on the first one
				File folder = ubf.getParentFile();
				((JTextComponent) LearnMTheoryTutorial.named(form, "mtheory")).setText(ubf.getPath());
				((JTextComponent) LearnMTheoryTutorial.named(form, "population"))
						.setText(new File(folder, ubf.getName().replaceFirst("(?i)\\.ubf$", ".population.json")).getPath());
				((JTextComponent) LearnMTheoryTutorial.named(form, "outDir")).setText(new File(folder, "checks-run").getPath());
			});
			Dialogs.clickLater((AbstractButton) LearnMTheoryTutorial.named(dialog, "run"));
			String message = null;
			for (int i = 0; i < 50 && message == null; i++) {
				Thread.sleep(200);
				for (Window w : Window.getWindows()) {
					if (w != open && w instanceof JDialog && w.isShowing()) {
						message = html((JDialog) w);
					}
				}
			}
			String shown = String.valueOf(message).replaceAll("<[^>]+>", " ").replaceAll("\\s+", " ");
			check("the not-found message shows the tutorial's address", shown.contains("https://unbbayes.org/unbbayes/") && !shown.contains("{0}"), shown);
		} finally {
			restore.run();
		}
		System.out.flush();
		Runtime.getRuntime().halt(failed ? 1 : 0); // the message box is modal: it would hold a normal exit
	}

	private static void check(String what, boolean ok, String found) {
		System.out.println((ok ? "OK: " : "FAILED: ") + what + ": " + found);
		failed |= !ok;
	}

	private static String html(Container root) {
		for (Component c : root.getComponents()) {
			String text = c instanceof JEditorPane ? ((JEditorPane) c).getText() : c instanceof Container ? html((Container) c) : null;
			if (text != null) {
				return text;
			}
		}
		return null;
	}
}
