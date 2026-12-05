import java.io.File;

import javax.swing.JDialog;
import javax.swing.JFileChooser;
import javax.swing.SwingUtilities;

import unbbayes.gui.NetworkWindow;
import unbbayes.gui.UnBBayesFrame;

/**
 * Screenshots for "Open and save other formats" ({@code docs/tutorials/file-formats-tutorial.md}), issues #412
 * and #443. Run it on an unpacked UnBBayes download (see {@code capture.sh}, {@code UNBBAYES_HOME}): the three
 * I/O plug-ins (Netica, XMLBIF, NET in GZIP) are in its {@code plugins/} folder. Each step is the one the page
 * describes, through the real menus and dialogs:
 * <ol>
 * <li>{@code 01-open.png}: {@code Threat_Assessment.dne} opened with File &gt; Open;</li>
 * <li>{@code 02-compiled.png}: after Compile: the probabilities Netica's own file stores;</li>
 * <li>{@code 03-save-as.png}: File &gt; Save as..., the file name {@code Threat_Assessment.xml} typed;</li>
 * <li>{@code 04-saved.png}: the "File saved" message;</li>
 * <li>(no image) Save as... {@code Threat_Assessment.net.gz} the same way;</li>
 * <li>{@code 05-dne-refused.png}: Save as... with a {@code .dne} name: the editor refuses it;</li>
 * <li>{@code 06-xml.png}: the {@code .xml} file opened with File &gt; Open and compiled;</li>
 * <li>{@code 07-gz.png}: the same for {@code Threat_Assessment.net.gz}.</li>
 * </ol>
 * The files are saved next to the example, in the download's {@code examples/bn/dne/} folder; files left there by
 * an earlier run are deleted first. Arguments: output folder, network file ({@code Threat_Assessment.dne}).
 */
public final class FileFormatsTutorial {

	private FileFormatsTutorial() {
	}

	/**
	 * @param args the output folder and the path of {@code Threat_Assessment.dne}
	 * @throws Exception if a step fails
	 */
	public static void main(String[] args) throws Exception {
		File out = new File(args[0]);
		File dne = new File(args[1]).getAbsoluteFile();
		File folder = dne.getParentFile();
		File xml = new File(folder, "Threat_Assessment.xml");
		File gz = new File(folder, "Threat_Assessment.net.gz");
		File refused = new File(folder, "Threat_Assessment_copy.dne");
		for (File f : new File[] { xml, gz, refused }) {
			f.delete();
		}
		UnBBayesFrame frame = Shots.start();

		// 1. File > Open the Netica file
		NetworkWindow window = open(frame, dne);
		Shots.shoot(frame, out, "01-open.png");

		// 2. Compile
		compile(window);
		Shots.shoot(frame, out, "02-compiled.png");

		// 3. File > Save as..., type Threat_Assessment.xml, Save; 4. the "File saved" message
		JDialog chooser = saveAs(frame, xml);
		Dialogs.shootWithDialog(frame, chooser, out, "03-save-as.png");
		approve(chooser);
		JDialog saved = message("Success", "Sucesso");
		Dialogs.shootWithDialog(frame, saved, out, "04-saved.png");
		ok(saved);
		Shots.settle();
		check(xml);

		// File > Save as..., Threat_Assessment.net.gz (opened in step 7)
		approve(saveAs(frame, gz));
		ok(message("Success", "Sucesso"));
		Shots.settle();
		check(gz);

		// 5. Save as... with a .dne name: the editor has no Netica writer
		approve(saveAs(frame, refused));
		JDialog error = message("Error", "Erro");
		Dialogs.shootWithDialog(frame, error, out, "05-dne-refused.png");
		ok(error);
		Shots.settle();
		if (refused.exists()) {
			throw new IllegalStateException("Save as wrote " + refused + "; the page says it refuses .dne");
		}

		// 6. File > Open the .xml, Compile
		window = open(frame, xml);
		compile(window);
		Shots.shoot(frame, out, "06-xml.png");

		// 7. File > Open the .net.gz, Compile
		window = open(frame, gz);
		compile(window);
		Shots.shoot(frame, out, "07-gz.png");

		Shots.quit();
	}

	/** File &gt; Open..., chooses the file, waits for its window and maximizes it. */
	private static NetworkWindow open(UnBBayesFrame frame, File file) throws Exception {
		Object before = selected(frame);
		Dialogs.clickLater(Dialogs.menuItem(frame, "Open...", "Abrir..."));
		Dialogs.chooseFile(Dialogs.waitForFileChooser(), file);
		for (int i = 0; i < 300; i++) {
			Object now = selected(frame);
			if (now instanceof NetworkWindow && now != before) {
				NetworkWindow window = (NetworkWindow) now;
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
		throw new IllegalStateException(file + " did not open");
	}

	/** @return the selected inner window of the main window */
	private static Object selected(UnBBayesFrame frame) throws Exception {
		Object[] selected = new Object[1];
		Shots.onEdt(() -> selected[0] = frame.getSelectedWindow());
		return selected[0];
	}

	/** Clicks Compile in the toolbar, after a click on the empty drawing (no node drawn as selected). */
	private static void compile(NetworkWindow window) throws Exception {
		Shots.onEdt(() -> window.getNetworkController().unselectAll());
		Shots.onEdt(() -> window.getNetWindowEdition().getBtnCompile().doClick());
		Shots.settle();
	}

	/** File &gt; Save as..., then types the file's name in the dialog (not yet approved). */
	private static JDialog saveAs(UnBBayesFrame frame, File file) throws Exception {
		Dialogs.clickLater(Dialogs.menuItem(frame, "Save as...", "Salvar como..."));
		JDialog dialog = Dialogs.waitForFileChooser();
		JFileChooser chooser = Dialogs.component(dialog, JFileChooser.class);
		Shots.onEdt(() -> {
			chooser.setCurrentDirectory(file.getParentFile());
			chooser.setSelectedFile(file);
		});
		Shots.settle();
		return dialog;
	}

	/**
	 * Waits for a message box by its title.
	 *
	 * @param titles its title in English and in Portuguese
	 * @return the message box
	 * @throws Exception if none appears within a minute
	 */
	private static JDialog message(String... titles) throws Exception {
		for (int i = 0; i < 300; i++) {
			JDialog[] found = new JDialog[1];
			Shots.onEdt(() -> {
				for (java.awt.Window w : java.awt.Window.getWindows()) {
					if (w instanceof JDialog && w.isShowing()
							&& java.util.Arrays.asList(titles).contains(((JDialog) w).getTitle())) {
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
		throw new IllegalStateException("no message " + String.join(" or ", titles));
	}

	/** Clicks the OK button of a message box (its only button; its text depends on the language). */
	private static void ok(JDialog dialog) {
		Dialogs.clickLater(Dialogs.component(dialog, javax.swing.JButton.class));
	}

	/** Clicks Save in a file chooser. */
	private static void approve(JDialog dialog) {
		JFileChooser chooser = Dialogs.component(dialog, JFileChooser.class);
		SwingUtilities.invokeLater(chooser::approveSelection);
	}

	/** Stops if Save as... did not write the file. */
	private static void check(File file) {
		if (!file.isFile()) {
			throw new IllegalStateException("Save as did not write " + file);
		}
		System.out.println("saved " + file.getName() + " " + file.length() + " bytes");
	}
}
