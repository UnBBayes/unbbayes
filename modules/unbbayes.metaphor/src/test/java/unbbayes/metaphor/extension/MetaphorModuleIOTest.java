package unbbayes.metaphor.extension;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assume.assumeFalse;

import java.awt.GraphicsEnvironment;
import java.io.File;

import javax.swing.SwingUtilities;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import unbbayes.io.NetIO;
import unbbayes.io.XMLBIFIO;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;

/**
 * Medical Metaphor claims no file for File &gt; Open, which otherwise asked which module to use for every <code>.net</code> and
 * XMLBIF file (#3116). Its own window still opens and saves networks.
 */
public class MetaphorModuleIOTest {

	@Rule
	public final TemporaryFolder folder = new TemporaryFolder();

	private MetaphorModule module;

	@Before
	public void newModule() throws Exception {
		assumeFalse("the module's window needs a display", GraphicsEnvironment.isHeadless());
		SwingUtilities.invokeAndWait(() -> module = new MetaphorModule());
	}

	/** File &gt; Open asks a module's I/O whether it opens the file: the network editor must be the only one that does. */
	@Test
	public void claimsNoFileForFileOpen() {
		assertFalse(module.getIO().supports(new File("asia.net"), true));
		assertFalse(module.getIO().supports(new File("asia.xml"), true));
		assertEquals("no line in File > Open's list of file types", 0, module.getSupportedFileExtensions(true).length);
	}

	/** File &gt; Save asks the same I/O which formats the plug-in's window can write. */
	@Test
	public void stillSavesNetworks() throws Exception {
		assertArrayEquals(new String[] {"net", "xml"}, module.getSupportedFileExtensions(false));
		for (String name : new String[] {"saved.net", "saved.xml"}) {
			File file = new File(folder.getRoot(), name);
			assertTrue(name, module.getIO().supports(file, false));
			module.getIO().save(file, network());
			assertNotNull(name, (name.endsWith(".net") ? new NetIO() : new XMLBIFIO()).load(file).getNodes().get(0));
		}
	}

	/** A program that gives the module a file still gets the network in the plug-in's window. */
	@Test
	public void stillOpensAFileItIsGiven() throws Exception {
		File file = folder.newFile("given.net");
		new NetIO().save(file, network());
		SwingUtilities.invokeAndWait(() -> {
			try {
				module.openFile(file);
			} catch (java.io.IOException e) {
				throw new AssertionError(e);
			}
		});
		assertNotNull(((ProbabilisticNetwork) module.getPersistingGraph()).getNode("A"));
	}

	/** @return a network with one node, A */
	private static ProbabilisticNetwork network() {
		ProbabilisticNetwork net = new ProbabilisticNetwork("one");
		ProbabilisticNode node = new ProbabilisticNode();
		node.setName("A");
		node.appendState("yes");
		node.appendState("no");
		node.getProbabilityFunction().addVariable(node);
		node.getProbabilityFunction().setValue(0, 0.3f);
		node.getProbabilityFunction().setValue(1, 0.7f);
		net.addNode(node);
		return net;
	}
}
