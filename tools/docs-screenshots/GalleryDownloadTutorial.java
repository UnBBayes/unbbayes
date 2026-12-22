import java.io.File;

import javax.swing.JDialog;
import javax.swing.JFileChooser;

import unbbayes.gui.UnBBayesFrame;

/**
 * Screenshot for the "Or download it from the gallery" paragraph of "Your first Bayesian network"
 * ({@code docs/get-started/first-network.md}, {@code docs/pt/primeira-rede.md}), issue #2433.
 * <p>
 * {@code gallery-download-open.png}: <b>File &gt; Open...</b> with {@code asia.net}, as the gallery's download
 * page serves it (#1799), selected in the reader's downloads folder. The scenario then opens the file, so a
 * file UnBBayes cannot read fails the run instead of giving a picture of a dialog that leads nowhere.
 * <p>
 * Arguments: output folder, the downloaded {@code asia.net} (put it in a folder named {@code Downloads}, which
 * the dialog shows).
 */
public final class GalleryDownloadTutorial {

	private GalleryDownloadTutorial() {
	}

	/**
	 * @param args the output folder and the path of the downloaded {@code asia.net}
	 * @throws Exception if a step fails, or the file does not open
	 */
	public static void main(String[] args) throws Exception {
		File out = new File(args[0]);
		File file = new File(args[1]).getAbsoluteFile();
		UnBBayesFrame frame = Shots.start();

		// File > Open..., the downloads folder, asia.net selected (not yet opened)
		Dialogs.clickLater(Dialogs.menuItem(frame, "Open...", "Abrir..."));
		JDialog dialog = Dialogs.waitForFileChooser();
		JFileChooser chooser = Dialogs.component(dialog, JFileChooser.class);
		Shots.onEdt(() -> {
			chooser.setCurrentDirectory(file.getParentFile());
			chooser.setSelectedFile(file);
		});
		Shots.settle();
		Dialogs.shootWithDialog(frame, dialog, out, "gallery-download-open.png");

		// Open: the credited file must load as the Asia network
		Dialogs.chooseFile(dialog, file);
		for (int i = 0; i < 300; i++) {
			Object[] selected = new Object[1];
			Shots.onEdt(() -> selected[0] = frame.getSelectedWindow());
			if (selected[0] instanceof unbbayes.gui.NetworkWindow
					&& ((unbbayes.gui.NetworkWindow) selected[0]).getNet().getNode("D") != null) {
				Shots.quit();
				return;
			}
			Thread.sleep(200);
		}
		throw new IllegalStateException(file + " did not open");
	}
}
