import java.io.File;

/**
 * Screenshot scenario for the PR-OWL 2 RL section of "A PR-OWL 2 ontology in the MEBN editor"
 * ({@code docs/tutorials/prowl2.md} and {@code docs/pt/prowl2.md}, issue #421). Run it with {@code UNBBAYES_HOME}
 * set to the PR-OWL 2 RL plug-in's installed download and the {@code FraudInPublicProcurement.ubf} its zip ships
 * in {@code examples/}.
 * <p>
 * It opens the file with "UnBBayes File with PR-OWL 2 RL", shows SuspiciousProcurement_MFrag, selects the
 * "Triplestore Reasoner" knowledge base in MEBN Options, connects it to a GraphDB repository, and runs
 * isSuspiciousProcurement(procurement1). The repository must be running and loaded as the page says (#606):
 * GraphDB on {@code http://localhost:7200/}, repository {@code procurement}, or the address and repository in the
 * system properties {@code prowl2rl.url} and {@code prowl2rl.repository}.
 * <p>
 * Usage: {@code Prowl2RlTutorial <image-folder> <ubf-file>}, as {@code capture.sh} calls it.
 */
public class Prowl2RlTutorial {

	/**
	 * Runs the scenario and exits; exits with 1 if a step fails, so the capture script stops.
	 *
	 * @param args the folder of the images and the {@code .ubf} file
	 */
	public static void main(String[] args) {
		try {
			Prowl2Tutorial.Steps steps = new Prowl2Tutorial.Steps();
			steps.reader = "UnBBayes File with PR-OWL 2 RL";
			steps.knowledgeBase = "Triplestore Reasoner";
			steps.pluginTab = "Property2Node";
			steps.mfrag = "SuspiciousProcurement_MFrag";
			steps.databaseUrl = System.getProperty("prowl2rl.url", "http://localhost:7200/");
			steps.repository = System.getProperty("prowl2rl.repository", "procurement");
			steps.randomVariable = "isSuspiciousProcurement";
			steps.arguments = new String[] { "procurement1" };
			steps.readerImage = "01-reader.png";
			steps.mtheoryImage = "02-mtheory.png";
			steps.knowledgeBaseImage = "03-knowledge-base.png";
			steps.queryImage = "04-query.png";
			steps.ssbnImage = "05-ssbn.png";
			Prowl2Tutorial.run(new File(args[1]), new File(args[0]), steps);
			Shots.quit();
		} catch (Throwable t) {
			t.printStackTrace();
			System.exit(1);
		}
	}
}
