import java.io.File;

import javax.swing.JDialog;
import javax.swing.JInternalFrame;
import javax.swing.JTextField;

import unbbayes.gui.UnBBayesFrame;

/**
 * Screenshots for the "PRM - RU" part of "Try probabilistic relational models (PRM)"
 * ({@code docs/tutorials/prm.md}), issues #502 and #443. Run it with the PRM - RU plug-in
 * ({@code unbbayes.prs.prm2}) installed (see {@code capture.sh}, {@code UNBBAYES_HOME}):
 * <ol>
 * <li>{@code 06-ru-source.png}: the plug-in's menu item, the "New data source" dialog with the JDBC URL of the
 * example Derby database;</li>
 * <li>{@code 07-ru-schema.png}: the window with the database's tables.</li>
 * </ol>
 * Arguments: output folder, a copy of the example database folder ({@code BloodType.db}) at
 * {@code <folder>/plugins/<plug-in>/examples/bloodType/BloodType.db}: Derby writes into the database it opens, and
 * the dialog then shows the URL relative to {@code <folder>}, as a reader types it in the UnBBayes folder.
 */
public final class PrmRuTutorial {

	private PrmRuTutorial() {
	}

	/**
	 * @param args the output folder and the database folder
	 * @throws Exception if a step fails
	 */
	public static void main(String[] args) throws Exception {
		try {
			run(args);
		} catch (Throwable e) {
			// a failed step must end the JVM, or capture.sh waits for ever
			e.printStackTrace();
			System.exit(1);
		}
	}

	private static void run(String[] args) throws Exception {
		File out = new File(args[0]);
		UnBBayesFrame frame = Shots.start();

		// 1. The plug-in's item asks for a data source: the JDBC URL of the database
		Dialogs.clickLater(Dialogs.menuItem(frame, "PRM - RU"));
		JDialog source = Dialogs.waitForDialogOfClass("DialogNewDBSchema"); // its title follows the language (#560)
		JTextField url = Dialogs.component(source, JTextField.class);
		// the reader's URL is relative to the UnBBayes folder; here Derby resolves it against derby.system.home
		String path = new File(args[1]).getAbsolutePath();
		int plugins = path.lastIndexOf("/plugins/");
		if (plugins < 0) {
			throw new IllegalArgumentException("the database copy must be in a plugins/ folder: " + path);
		}
		System.setProperty("derby.system.home", path.substring(0, plugins));
		String jdbc = "jdbc:derby:" + path.substring(plugins + 1);
		Shots.onEdt(() -> {
			url.setText(jdbc);
			url.setCaretPosition(0);
		});
		Dialogs.shootWithDialog(frame, source, out, "06-ru-source.png");
		Dialogs.click(source, "OK");

		// 2. The window shows the tables of the database
		JInternalFrame window = null;
		for (int i = 0; i < 300 && window == null; i++) {
			JInternalFrame[] found = new JInternalFrame[1];
			Shots.onEdt(() -> found[0] = frame.getSelectedWindow());
			window = found[0];
			if (window == null) {
				Thread.sleep(200);
			}
		}
		if (window == null) {
			throw new IllegalStateException("the PRM - RU window did not open");
		}
		JInternalFrame shown = window;
		Shots.onEdt(() -> {
			try {
				shown.setMaximum(true);
			} catch (java.beans.PropertyVetoException e) {
				throw new RuntimeException(e);
			}
		});
		Shots.shoot(frame, out, "07-ru-schema.png");
		Shots.quit();
	}
}
