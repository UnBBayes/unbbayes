import java.io.File;

import unbbayes.gui.NetworkWindow;
import unbbayes.gui.UnBBayesFrame;

/**
 * Pictures for the MCP server tutorial (issue #1432): a network the assistant built or opened, shown in
 * the desktop editor as the reader sees it after opening the saved file.
 * <ol>
 * <li>{@code 01-open.png}: the network opened in edit mode;</li>
 * <li>{@code 02-compiled.png}: compiled, no evidence;</li>
 * <li>{@code 03-evidence.png}: only when {@code MCP_EVIDENCE} is set: each {@code Node=state} entered in the
 * evidence tree and propagated.</li>
 * </ol>
 * Arguments: output folder and network file; the findings are in the environment variable
 * {@code MCP_EVIDENCE} ({@code Node=state,Node=state}). Paints the window with
 * {@code printAll}; no screen capture.
 */
public final class McpOpenedNetwork {

	private McpOpenedNetwork() {
	}

	/**
	 * @param args output folder and network file
	 * @throws Exception if a step fails
	 */
	public static void main(String[] args) throws Exception {
		try {
			File out = new File(args[0]);
			UnBBayesFrame frame = Shots.start();
			NetworkWindow window = Shots.open(frame, new File(args[1]));
			Shots.shoot(frame, out, "01-open.png");
			Shots.onEdt(() -> window.getNetworkController().unselectAll());
			Shots.onEdt(() -> window.getNetWindowEdition().getBtnCompile().doClick());
			Shots.settle();
			Shots.shoot(frame, out, "02-compiled.png");
			// capture.sh passes only the folder and the file: the findings come from MCP_EVIDENCE, "Node=state,Node=state"
			String findings = System.getenv("MCP_EVIDENCE");
			if (findings != null && !findings.isEmpty()) {
				for (String finding : findings.split(",")) {
					String[] pair = finding.split("=", 2);
					Shots.onEdt(() -> window.getEvidenceTree()
							.selectTreeItemByState(window.getNet().getNode(pair[0]), pair[1]));
					Shots.settle();
					Shots.onEdt(() -> window.getNetWindowCompilation().getPropagate().doClick());
					Shots.settle();
				}
				Shots.shoot(frame, out, "03-evidence.png");
			}
			Shots.quit();
		} catch (Throwable e) {
			e.printStackTrace(); // the GUI threads would keep the JVM alive
			System.exit(1);
		}
	}
}
