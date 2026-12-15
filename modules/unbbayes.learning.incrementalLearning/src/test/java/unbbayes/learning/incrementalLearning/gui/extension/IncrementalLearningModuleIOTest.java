package unbbayes.learning.incrementalLearning.gui.extension;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.util.Arrays;
import java.util.List;

import org.junit.After;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import unbbayes.io.NetIO;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;

/**
 * The Incremental Learning module is a wizard started from Tools &gt; Incremental Learning: it asks
 * for the network, the frontier set and the new data itself. It must not claim any file type for
 * File &gt; Open: before issue #1943 it claimed every network format, so with the plug-in installed
 * File &gt; Open of a plain {@code .net} asked which module to use (Incremental Learning or
 * Probabilistic Network), the same bug #565 fixed for Virtual Evidence Learning.
 * <p>
 * Headless: the module is a {@code JInternalFrame}, which needs no display.
 */
public class IncrementalLearningModuleIOTest {

	@Rule
	public TemporaryFolder tmp = new TemporaryFolder();

	private IncrementalLearningModule module;

	@Before
	public void newModule() {
		module = new IncrementalLearningModule();
	}

	@After
	public void dispose() {
		module.dispose();
	}

	/** File &gt; Open routes no file to the module, so it never competes with the network editor. */
	@Test
	public void claimsNoFileForFileOpen() {
		assertFalse(".net must open in the network editor only",
				module.getIO().supports(new File("asia.net"), true));
		assertFalse(module.getIO().supports(new File("asia.xml"), true));
		assertFalse("nor is it offered as a save target",
				module.getIO().supports(new File("asia.net"), false));
		assertEquals(0, module.getSupportedFileExtensions(true).length);
	}

	/** The wizard still chooses, reads and writes .net and XMLBIF networks through its own I/O. */
	@Test
	public void wizardStillReadsAndWritesNetworks() throws Exception {
		assertTrue(module.getNetworkIO().supports(new File("asia.net"), true));
		assertTrue(module.getNetworkIO().supports(new File("asia.xml"), true));
		assertTrue(module.getNetworkIO().supports(new File("asia.net"), false));
		List<String> extensions = Arrays.asList(module.getNetworkIO().getSupportedFileExtensions(true));
		assertTrue(extensions.toString(), extensions.contains("net"));

		// a round trip through the I/O the wizard uses, as its load and save steps do
		ProbabilisticNetwork net = new ProbabilisticNetwork("roundTrip");
		ProbabilisticNode node = new ProbabilisticNode();
		node.setName("A");
		node.appendState("yes");
		node.appendState("no");
		node.getProbabilityFunction().addVariable(node);
		net.addNode(node);
		File file = tmp.newFile("roundTrip.net");
		new NetIO().save(file, net);

		ProbabilisticNetwork read = module.getIncrementalLearningIO().getNet(file, module.getNetworkIO());
		assertNotNull("the wizard reads the network it is given", read);
		assertNotNull(read.getNode("A"));

		File saved = new File(tmp.getRoot(), "saved.net");
		module.getIncrementalLearningIO().saveNet(saved, module.getNetworkIO(), read);
		assertTrue(saved.length() > 0);
		assertNotNull(((ProbabilisticNetwork) new NetIO().load(saved)).getNode("A"));
	}
}
