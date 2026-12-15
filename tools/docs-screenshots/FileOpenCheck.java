import java.awt.Window;
import java.io.File;

import javax.swing.JDialog;
import javax.swing.JFileChooser;
import javax.swing.JFrame;

import unbbayes.gui.UnBBayesFrame;

/**
 * Checks that File &gt; Open goes straight to the file chooser with the plug-ins installed, and paints it
 * (#2034).
 * <p>
 * To fill the chooser's filters, the core builds every installed module and throws it away. Before #2034
 * the PRM (RU) plug-in's window asked for a database in its constructor, so its modal "New data source"
 * dialog ({@code DialogNewDBSchema}) came up before the chooser. Run this with that plug-in installed (see
 * {@code capture.sh}, {@code UNBBAYES_HOME}):
 * <ol>
 * <li>{@code 01-file-open.png}: the file chooser, the first dialog File &gt; Open shows;</li>
 * <li>{@code 02-new-prm-ru.png}: File &gt; New &gt; PRM - RU, which still asks for the data source.</li>
 * </ol>
 * It prints what it sees ({@code capture.sh} passes on its "Error:" lines) and exits with status 1 if another
 * dialog comes first, or if the PRM (RU) plug-in is not installed (the check would prove nothing). Arguments: output folder, then the (unused) network
 * file.
 */
public class FileOpenCheck {

	/** How long to wait for the first dialog, in milliseconds. */
	private static final long TIMEOUT = 60_000;

	/**
	 * @param args the output folder, then the (unused) network file
	 * @throws Exception if a step fails
	 */
	public static void main(String[] args) throws Exception {
		File out = new File(args[0]);
		UnBBayesFrame frame = Shots.start();

		// the check needs PRM (RU): its File > New item is "PRM - RU"
		try {
			Dialogs.menuItem(frame, "PRM - RU");
			System.out.println("FileOpenCheck: the PRM (RU) plug-in is installed (File > New > PRM - RU)");
		} catch (RuntimeException e) {
			System.out.println("Error: FileOpenCheck: the PRM (RU) plug-in is not installed: " + e.getMessage());
			exit(1);
		}

		System.out.println("FileOpenCheck: File > Open");
		Dialogs.clickLater(Dialogs.menuItem(frame, "Open...", "Abrir..."));

		JDialog first = firstDialog();
		if (first == null) {
			System.out.println("Error: FileOpenCheck: no dialog within " + TIMEOUT / 1000 + " s");
			exit(1);
		}
		boolean chooser = Dialogs.component(first, JFileChooser.class) != null;
		System.out.println("FileOpenCheck: first dialog: " + first.getClass().getName() + " \"" + first.getTitle()
				+ "\", file chooser: " + chooser);
		if (!chooser) {
			System.out.println("Error: FileOpenCheck: File > Open showed " + first.getClass().getSimpleName()
					+ " before the file chooser");
			exit(1);
		}
		Dialogs.shootWithDialog(frame, first, out, "01-file-open.png");
		System.out.println("FileOpenCheck: OK, File > Open went straight to the file chooser");
		Dialogs.click(first, "Cancel", "Cancelar");

		// File > New > PRM - RU must still ask for the data source: the fix moved the question, not dropped it
		System.out.println("FileOpenCheck: File > New > PRM - RU");
		Dialogs.clickLater(Dialogs.menuItem(frame, "PRM - RU"));
		JDialog source = Dialogs.waitForDialogOfClass("DialogNewDBSchema");
		System.out.println("FileOpenCheck: File > New > PRM - RU asks for the data source: \"" + source.getTitle()
				+ "\"");
		Dialogs.shootWithDialog(frame, source, out, "02-new-prm-ru.png");
		Dialogs.click(source, "Cancel", "Cancelar");
		System.out.println("FileOpenCheck: OK");
		Shots.quit();
	}

	/**
	 * Waits for the first dialog that shows after File &gt; Open, whatever it is.
	 *
	 * @return the dialog, or null if none showed in time
	 */
	private static JDialog firstDialog() throws Exception {
		long end = System.currentTimeMillis() + TIMEOUT;
		while (System.currentTimeMillis() < end) {
			JDialog[] found = new JDialog[1];
			Shots.onEdt(() -> {
				for (Window w : Window.getWindows()) {
					if (w instanceof JDialog && w.isShowing()) {
						found[0] = (JDialog) w;
					}
				}
			});
			if (found[0] != null) {
				Shots.settle();
				return found[0];
			}
			Thread.sleep(200);
		}
		return null;
	}

	/** Closes every window and ends the JVM with {@code status}. */
	private static void exit(int status) throws Exception {
		Shots.onEdt(() -> {
			for (java.awt.Frame f : JFrame.getFrames()) {
				f.dispose();
			}
		});
		System.exit(status);
	}
}
