import java.io.File;

/**
 * Screenshot scenario for the Protégé section of "A PR-OWL 2 ontology in the MEBN editor"
 * ({@code docs/tutorials/prowl2.md} and {@code docs/pt/prowl2.md}, issue #421). Run it with {@code UNBBAYES_HOME}
 * set to the PR-OWL 2 Protégé plug-in's installed download and the {@code VehicleIdentification.ubf} its zip ships
 * in {@code examples/VehicleIdentification/}.
 * <p>
 * The steps are those of {@link Prowl2Tutorial}, with the Protégé plug-in's reader ("UnBBayes File with PR-OWL
 * 2.0") and knowledge base ("Protégé reasoners (for PR-OWL 2)"). It takes three images: the reader, the knowledge
 * base and the SSBN.
 * <p>
 * Usage: {@code Prowl2ProtegeTutorial <image-folder> <ubf-file>}, as {@code capture.sh} calls it.
 */
public class Prowl2ProtegeTutorial {

	/**
	 * Runs the scenario and exits; exits with 1 if a step fails, so the capture script stops.
	 *
	 * @param args the folder of the images and the {@code .ubf} file
	 */
	public static void main(String[] args) {
		try {
			Prowl2Tutorial.Steps steps = new Prowl2Tutorial.Steps();
			steps.reader = "UnBBayes File with PR-OWL 2.0";
			steps.knowledgeBase = "Protégé reasoners (for PR-OWL 2)";
			steps.pluginTab = "OWL2Entities";
			steps.readerImage = "01-reader.png";
			steps.mtheoryImage = null;
			steps.knowledgeBaseImage = "02-knowledge-base.png";
			steps.queryImage = null;
			steps.ssbnImage = "03-ssbn.png";
			Prowl2Tutorial.run(new File(args[1]), new File(args[0]), steps);
			Shots.quit();
		} catch (Throwable t) {
			t.printStackTrace();
			System.exit(1);
		}
	}
}
