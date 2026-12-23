package unbbayes.simulation.likelihoodweighting.inference.gui.extension;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.io.File;

import org.junit.After;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import unbbayes.io.NetIO;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;

/**
 * The Likelihood Weighting module is started from its menu item and asks for the network itself. It must not claim any
 * file type for File &gt; Open: before issue #2620 it claimed .net and XMLBIF, so with the sampling plug-ins
 * installed, File &gt; Open (and Open from Gallery) of a plain {@code .net} asked which module to use, with a
 * sampling module preselected. Same fix as #565 and #1943 for the learning wizards.
 * <p>
 * Headless: the module is a {@code JInternalFrame}, which needs no display.
 */
public class LikelihoodWeightingSamplingModuleIOTest {

	@Rule
	public TemporaryFolder tmp = new TemporaryFolder();

	private LikelihoodWeightingSamplingModule module;

	@Before
	public void newModule() {
		module = new LikelihoodWeightingSamplingModule();
	}

	@After
	public void dispose() {
		module.dispose();
	}

	/** File &gt; Open routes no file to the module, so it never competes with the network editor. */
	@Test
	public void claimsNoFileForFileOpen() {
		assertFalse(".net must open in the network editor only", module.getIO().supports(new File("asia.net"), true));
		assertFalse(module.getIO().supports(new File("asia.xml"), true));
		assertFalse("nor is it offered as a save target", module.getIO().supports(new File("asia.net"), false));
		assertEquals(0, module.getSupportedFileExtensions(true).length);
	}

	/** The module still reads .net and XMLBIF networks through its own I/O, the one {@code openFile} uses. */
	@Test
	public void stillReadsNetworks() throws Exception {
		assertTrue(module.getNetworkIO().supports(new File("asia.net"), true));
		assertTrue(module.getNetworkIO().supports(new File("asia.xml"), true));

		ProbabilisticNetwork net = new ProbabilisticNetwork("roundTrip");
		ProbabilisticNode node = new ProbabilisticNode();
		node.setName("A");
		node.appendState("yes");
		node.appendState("no");
		node.getProbabilityFunction().addVariable(node);
		net.addNode(node);
		File file = tmp.newFile("roundTrip.net");
		new NetIO().save(file, net);

		ProbabilisticNetwork read = (ProbabilisticNetwork) module.getNetworkIO().load(file);
		assertNotNull(read.getNode("A"));
	}
}
