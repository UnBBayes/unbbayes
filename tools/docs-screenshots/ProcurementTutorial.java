import java.io.File;

/**
 * Screenshot scenario for "A second example: public procurement red flags" in {@code docs/tutorials/prowl2.md} and
 * {@code docs/pt/prowl2.md} (#1983). It opens {@code examples/mebn/ProcurementRedFlags/ProcurementRedFlags.ubf} with the
 * text-mode plug-in's reader and shows Rigging_MF, the MFrag where Collusion is defined, and nothing else: the file holds
 * the MTheory without a scene, so the editor has no individuals to query (the tested numbers are those of
 * {@code ProcurementRedFlagsTest}). Two images: the reader question and the MTheory.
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
			Shots.quit();
		} catch (Throwable t) {
			t.printStackTrace();
			System.exit(1);
		}
	}
}
