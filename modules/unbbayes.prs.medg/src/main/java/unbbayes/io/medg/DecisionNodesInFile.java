package unbbayes.io.medg;

import java.io.BufferedReader;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import unbbayes.io.medg.owlapi.IPROWL2DecisionModelUser;
import unbbayes.util.Debug;

/**
 * Tells whether a MEBN file may have decision or utility nodes, so that MEDG's readers leave plain MEBN files to the MEBN
 * and PR-OWL 2 plug-ins (#3117).
 * <p>
 * The node types are not in the <code>.ubf</code> file but in the PR-OWL file saved beside it, whose name the
 * <code>.ubf</code> gives (<code>PrOwl="fisher.owl"</code>). There, each decision or utility node names its class.
 */
final class DecisionNodesInFile {

	/** The line of a .ubf that names its PR-OWL file. */
	private static final Pattern PROWL_FILE = Pattern.compile("\\s*PrOwl\\s*=\\s*[\"']?([^\"'\\r\\n]+?)[\"']?\\s*");

	/** The classes of decision and utility nodes in PR-OWL 1 and in PR-OWL 2. */
	private static final String[] NODE_CLASSES = {
			PROWLDecisionIO.MEDG_DECISION_NODE, PROWLDecisionIO.MEDG_UTILITY_NODE,
			IPROWL2DecisionModelUser.DOMAINDECISION, IPROWL2DecisionModelUser.DOMAINUTILITY };

	private DecisionNodesInFile() {
		// static methods only
	}

	/**
	 * @param file a .ubf or a PR-OWL file
	 * @return false only if the PR-OWL file was read and names no decision or utility node. If it can't be found or read,
	 *         true: a reader without decision nodes would drop them without a word, which is worse than a question
	 */
	static boolean mayBeIn(File file) {
		try {
			File prowl = file.getName().toLowerCase().endsWith(".ubf") ? prowlFileOf(file) : file;
			return prowl == null || !prowl.isFile() || hasLineWithNodeClass(prowl);
		} catch (IOException | RuntimeException e) {
			Debug.println(DecisionNodesInFile.class, "Could not look for decision nodes in " + file, e);
			return true;
		}
	}

	/** @return the PR-OWL file that a .ubf names, which is in the same folder; null if it names none */
	private static File prowlFileOf(File ubf) throws IOException {
		try (BufferedReader reader = open(ubf)) {
			for (String line = reader.readLine(); line != null; line = reader.readLine()) {
				Matcher matcher = PROWL_FILE.matcher(line);
				if (matcher.matches()) {
					return new File(ubf.getAbsoluteFile().getParentFile(), matcher.group(1));
				}
			}
		}
		return null;
	}

	private static boolean hasLineWithNodeClass(File prowl) throws IOException {
		try (BufferedReader reader = open(prowl)) {
			for (String line = reader.readLine(); line != null; line = reader.readLine()) {
				for (String nodeClass : NODE_CLASSES) {
					if (line.contains(nodeClass)) {
						return true;
					}
				}
			}
		}
		return false;
	}

	/** The names looked for are ASCII, and in this charset no byte is invalid. */
	private static BufferedReader open(File file) throws IOException {
		return Files.newBufferedReader(file.toPath(), StandardCharsets.ISO_8859_1);
	}
}
