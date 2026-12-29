import java.awt.Window;
import java.io.File;

import javax.swing.JDialog;
import javax.swing.JInternalFrame;

import unbbayes.gui.UnBBayesFrame;

/**
 * Screenshot scenario for "A second example: public procurement red flags" in {@code docs/tutorials/prowl2.md} and
 * {@code docs/pt/prowl2.md} (#1983, #2654). It opens {@code examples/mebn/ProcurementRedFlags/ProcurementRedFlags.ubf} with
 * the text-mode plug-in's reader and shows Rigging_MF, the MFrag where Collusion is defined; then it loads the scene,
 * {@code ProcurementRedFlags-Scene.plm} in the same folder, into the default knowledge base and asks Collusion(L1).
 * {@code ProcurementRedFlagsTest} checks the answer. Four images: the reader question, the MTheory, the query and the SSBN.
 * <p>
 * Usage: {@code ProcurementTutorial <image-folder> <ubf-file>}, as {@code capture.sh} calls it, with {@code UNBBAYES_HOME}
 * set to a download with the MEBN and PR-OWL 2 text-mode plug-ins.
 */
public class ProcurementTutorial {

	/**
	 * Runs the scenario and exits; exits with 1 if a step fails, so the capture script stops.
	 *
	 * @param args the folder of the images and the {@code .ubf} file
	 */
	public static void main(String[] args) {
		try {
			Prowl2Tutorial.Steps steps = new Prowl2Tutorial.Steps();
			steps.mfrag = "Rigging_MF";
			steps.readerImage = "01-reader.png";
			steps.mtheoryImage = "02-collusion.png";
			steps.knowledgeBaseImage = null;
			steps.queryImage = null;
			steps.ssbnImage = null;
			steps.query = false;
			Prowl2Tutorial.run(new File(args[1]), new File(args[0]), steps);
			query(new File(args[1]), new File(args[0]));
			Shots.quit();
		} catch (Throwable t) {
			t.printStackTrace();
			System.exit(1);
		}
	}

	/** Load Knowledge Base with the scene, then Execute Query for Collusion(L1). */
	private static void query(File ubf, File out) throws Exception {
		UnBBayesFrame frame = null;
		for (Window w : Window.getWindows()) {
			if (w instanceof UnBBayesFrame && w.isShowing()) {
				frame = (UnBBayesFrame) w;
			}
		}
		JInternalFrame window = MebnTutorial.waitForWindow(frame, "MEBNNetworkWindow");
		Dialogs.clickLater(MebnTutorial.buttons(MebnTutorial.find(window, "DefaultKBToolBar")).get(0));
		Dialogs.chooseFile(Dialogs.waitForFileChooser(), new File(ubf.getParentFile(), "ProcurementRedFlags-Scene.plm"));
		JDialog loaded = MebnTutorial.waitForMessage("Knowledge Base was successfully loaded",
				"Base de conhecimento carregado com sucesso");
		Dialogs.click(loaded, "OK");
		Shots.settle();
		MebnTutorial.query(frame, window, out, null, "03-query.png", "Collusion", "L1");
		MebnTutorial.waitForSsbn(window);
		Prowl2Tutorial.printSsbn(window);
		Shots.shoot(frame, out, "04-ssbn.png");
	}
}
