package unbbayes.learning.incrementalLearning.io;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.File;
import java.io.IOException;

import javax.swing.JFileChooser;
import javax.swing.filechooser.FileFilter;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import unbbayes.io.NetIO;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;

/**
 * Saving the updated network reports failures, and the save dialogs are save dialogs that show the expected
 * file type (#544, #545).
 */
public class ILIOSaveTest {

	@Rule
	public TemporaryFolder tmp = new TemporaryFolder();

	/** A network of one binary node, A, with a uniform table. */
	private static ProbabilisticNetwork oneNode() {
		ProbabilisticNetwork net = new ProbabilisticNetwork("one");
		ProbabilisticNode a = new ProbabilisticNode();
		a.setName("A");
		a.setDescription("A");
		a.appendState("s0");
		a.appendState("s1");
		a.getProbabilityFunction().addVariable(a);
		a.getProbabilityFunction().setValue(0, 0.5f);
		a.getProbabilityFunction().setValue(1, 0.5f);
		net.addNode(a);
		return net;
	}

	@Test
	public void saveNetWritesTheNetwork() throws Exception {
		File file = new File(tmp.getRoot(), "one.net");
		new ILIO().saveNet(file, new NetIO(), oneNode());
		ProbabilisticNetwork read = (ProbabilisticNetwork) new NetIO().load(file);
		assertNotNull(read.getNode("A"));
	}

	@Test
	public void saveNetReportsAFailure() {
		// a file in a folder that does not exist cannot be written
		try {
			new ILIO().saveNet(new File(tmp.getRoot(), "missing/one.net"), new NetIO(), oneNode());
			fail("saving into a missing folder did not fail");
		} catch (IOException expected) {
			assertTrue(expected.getMessage(), expected.getMessage().length() > 0);
		}
	}

	@Test
	public void saveChooserIsASaveDialogWithTheFileTypeSelected() {
		JFileChooser chooser = new ILIO().newChooser(new String[] { "net" }, "Save the network file", true);
		assertEquals(JFileChooser.SAVE_DIALOG, chooser.getDialogType());
		FileFilter filter = chooser.getFileFilter();
		assertTrue(filter.getDescription(), filter.getDescription().contains("net"));
		assertTrue(filter.accept(new File("x.net")));
	}

	@Test
	public void openChooserSelectsTheFileType() {
		JFileChooser chooser = new ILIO().newChooser(new String[] { "txt" }, "Choose the training set", false);
		assertEquals(JFileChooser.OPEN_DIALOG, chooser.getDialogType());
		assertTrue(chooser.getFileFilter().getDescription().contains("txt"));
	}
}
