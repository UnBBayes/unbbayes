/**
 * 
 */
package unbbayes.io;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.io.IOException;

import unbbayes.prs.Graph;
import unbbayes.prs.Node;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.TreeVariable;
import unbbayes.util.Debug;

/**
 * Default implementation of {@link IEvidenceIO}
 * @author Shou Matsumoto
 *
 */
public class EvidenceIO implements IEvidenceIO {

	private int stateOffset = 1;

	/**
	 * Default constructor is kept public in order to allow plug-ins
	 */
	public EvidenceIO() {}

	@Override
	public void loadEvidences(File file, Graph graph) throws IOException {
		
		// initial assertions
		if (file == null || !file.isFile()) {
			throw new IllegalArgumentException(file + " is not a file.");
		}
		
		if ((graph == null)
				|| !(graph instanceof ProbabilisticNetwork)) {
			throw new UnsupportedOperationException("Current version can only handle evidences for probabilistic networks. Name of network = " + graph);
		}
		ProbabilisticNetwork net = (ProbabilisticNetwork) graph;
		
		// Read the file line by line (#292). A line is "NODE: state" (the colon may be a space), so a state name may hold
		// spaces: it is the rest of the line after the node name. # starts a comment. The state is a name, or its index
		// counted from getStateOffset() (a number is tried first, as before), with optional matching quotes around it.
		BufferedReader reader = new BufferedReader(new FileReader(file));
		try {
			int lineNumber = 0;
			for (String line = reader.readLine(); line != null; line = reader.readLine()) {
				lineNumber++;
				line = withoutComment(line).trim();
				if (line.isEmpty()) {
					continue;
				}
				int split = splitPosition(line);
				String nodeName = unquote(split < 0 ? line : line.substring(0, split));
				String state = split < 0 ? "" : unquote(line.substring(split + 1));
				Node node = net.getNode(nodeName);
				if (node == null) {
					throw new IOException(file.getName() + ", line " + lineNumber + ": there is no node named \"" + nodeName
							+ "\" in the network.");
				}
				if (state.isEmpty()) {
					throw new IOException(file.getName() + ", line " + lineNumber + ": no state given for node " + nodeName
							+ " (write \"" + nodeName + ": state\").");
				}
				int stateIndex = stateIndexOf(node, state, file.getName(), lineNumber);
				if (node instanceof TreeVariable) {
					((TreeVariable) node).addFinding(stateIndex - getStateOffset());
				}
			}
		} finally {
			reader.close();
		}
		
	}

	/**
	 * The index (counted from {@link #getStateOffset()}) of the state a file line names: a number is its own index, and
	 * any other text is the name of a state of {@code node}.
	 *
	 * @throws IOException with the file name and line number when the text is neither a valid index nor a state name
	 */
	private int stateIndexOf(Node node, String state, String fileName, int lineNumber) throws IOException {
		try {
			int index = Integer.parseInt(state);
			int zeroBased = index - getStateOffset();
			if (zeroBased < 0 || zeroBased >= node.getStatesSize()) {
				throw new IOException(fileName + ", line " + lineNumber + ": state number " + state + " is out of range for node "
						+ node.getName() + " (states " + getStateOffset() + " to " + (node.getStatesSize() - 1 + getStateOffset()) + ").");
			}
			return index;
		} catch (NumberFormatException e) {
			// not a number: search for the state's name
		}
		for (int i = 0; i < node.getStatesSize(); i++) {
			if (node.getStateAt(i).equals(state)) {
				return i + getStateOffset();
			}
		}
		StringBuilder known = new StringBuilder();
		for (int i = 0; i < node.getStatesSize(); i++) {
			known.append(i == 0 ? "" : ", ").append(node.getStateAt(i));
		}
		throw new IOException(fileName + ", line " + lineNumber + ": node " + node.getName() + " has no state \"" + state
				+ "\" (its states: " + known + ").");
	}

	/** @return {@code line} without a trailing comment, which starts at the first # outside quotes. */
	private static String withoutComment(String line) {
		char quote = 0;
		for (int i = 0; i < line.length(); i++) {
			char c = line.charAt(i);
			if (quote != 0) {
				if (c == quote) {
					quote = 0;
				}
			} else if (c == '"' || c == '\'') {
				quote = c;
			} else if (c == '#') {
				return line.substring(0, i);
			}
		}
		return line;
	}

	/** @return where the node name ends: the first colon or, without one, the first space or tab; -1 when there is neither. */
	private static int splitPosition(String line) {
		int colon = line.indexOf(':');
		if (colon >= 0) {
			return colon;
		}
		for (int i = 0; i < line.length(); i++) {
			if (line.charAt(i) == ' ' || line.charAt(i) == '\t') {
				return i;
			}
		}
		return -1;
	}

	/** @return {@code text} trimmed, without one pair of matching quotes around it. */
	private static String unquote(String text) {
		text = text.trim();
		if (text.length() >= 2 && (text.charAt(0) == '"' || text.charAt(0) == '\'') && text.charAt(text.length() - 1) == text.charAt(0)) {
			return text.substring(1, text.length() - 1).trim();
		}
		return text;
	}

	@Override
	public void saveEvidence(File out, Graph net) throws IOException {
		throw new UnsupportedOperationException("Save is not supported");
	}

	@Override
	public boolean supports(File file, boolean isLoadOnly) {
		if (!isLoadOnly) {
			Debug.println(getClass(), "Save not supported");
			return false;
		}
		if (file == null) {
			return false;
		}
		if (file.exists() && file.isFile()) {
			return true;
		}
		return false;
	}

	@Override
	public String[] getSupportedFileExtensions(boolean isLoadOnly) {
		if (!isLoadOnly) {
			Debug.println(getClass(), "No extensions available -- this class does not support 'save'");
			return new String[0];
		}
		String[] ret = {"in", "txt"};
		return ret;
	}

	@Override
	public String getSupportedFilesDescription(boolean isLoadOnly) {
		if (!isLoadOnly) {
			Debug.println(getClass(), "No description available -- this class does not support 'save'");
			return "";
		}
		return "Evidences in format \"NAME: value\"";
	}

	@Override
	public String getName() {
		return "Evidences";
	}

	/**
	 * @return the stateOffset : states will start from this index
	 */
	public int getStateOffset() {
		return stateOffset;
	}

	/**
	 * @param stateOffset the stateOffset to set : states will start from this index
	 */
	public void setInitialIndex(int stateOffset) {
		this.stateOffset = stateOffset;
	}

}
