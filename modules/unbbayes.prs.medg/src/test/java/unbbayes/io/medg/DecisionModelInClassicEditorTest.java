package unbbayes.io.medg;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.awt.GraphicsEnvironment;
import java.io.File;
import java.util.Map;
import java.util.TreeMap;

import javax.swing.SwingUtilities;

import org.junit.Assume;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import unbbayes.gui.mebn.MEBNNetworkWindow;
import unbbayes.gui.mebn.plugin.EditorContextAware;
import unbbayes.prs.Node;
import unbbayes.prs.mebn.MFrag;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.extension.IMEBNPluginNode;

/**
 * MEBN's new editor opens a model in the classic editor when it has a plug-in's node that isn't {@link EditorContextAware}
 * (#2218). This checks MEDG's side: its nodes are such nodes, and saving from the classic editor's window keeps them.
 */
public class DecisionModelInClassicEditorTest {

	private static final File FISHER = new File("examples/fisher/fisher.ubf");

	@Rule
	public final TemporaryFolder folder = new TemporaryFolder();

	@Test
	public void decisionAndUtilityNodesAreOnlyForTheClassicEditor() throws Exception {
		int found = 0;
		for (MFrag mfrag : load(FISHER).getMFragList()) {
			for (Node node : mfrag.getNodeList()) {
				if (node instanceof IMEBNPluginNode) {
					assertFalse(node.getName(), node instanceof EditorContextAware);
					found++;
				}
			}
		}
		assertTrue("fisher.ubf has decision and utility nodes", found >= 2);
	}

	@Test
	public void theClassicEditorKeepsEveryNodeWhenItSaves() throws Exception {
		Assume.assumeFalse("needs a display", GraphicsEnvironment.isHeadless());
		MultiEntityBayesianNetwork model = load(FISHER);
		Map<String, String> before = kinds(model);
		File saved = folder.newFile("fisher.ubf");
		SwingUtilities.invokeAndWait(() -> {
			MEBNNetworkWindow classic = new MEBNNetworkWindow(model);
			try {
				new MEDGUBFIO2().save(saved, classic.getMultiEntityBayesianNetwork());
			} catch (Exception e) {
				throw new AssertionError(e);
			} finally {
				classic.dispose();
			}
		});
		assertEquals(before, kinds(load(saved)));
	}

	private static MultiEntityBayesianNetwork load(File file) throws Exception {
		return (MultiEntityBayesianNetwork) new MEDGUBFIO2().load(file);
	}

	private static Map<String, String> kinds(MultiEntityBayesianNetwork model) {
		Map<String, String> kinds = new TreeMap<String, String>();
		for (MFrag mfrag : model.getMFragList()) {
			for (Node node : mfrag.getNodeList()) {
				kinds.put(mfrag.getName() + "." + node.getName(), node.getClass().getSimpleName());
			}
		}
		return kinds;
	}
}
