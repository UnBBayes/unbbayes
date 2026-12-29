package unbbayes.io;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.List;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.valueTree.ValueTreeProbabilisticNode;

/**
 * The value-tree reader opens only files with a value tree, so that File &gt; Open does not ask which reader to use for
 * every <code>.net</code> file (#531).
 */
public class ValueTreeNetIOSupportsTest {

	@Rule
	public final TemporaryFolder folder = new TemporaryFolder();

	private final ValueTreeNetIO valueTreeIO = new ValueTreeNetIO();

	/** @return the readers that File &gt; Open finds for a file when the plug-in is installed: more than one is a question */
	private List<BaseIO> readersOf(File file) {
		FileExtensionIODelegator open = FileExtensionIODelegator.newInstance();
		open.setDelegators(Arrays.<BaseIO>asList(new NetIO(), valueTreeIO));
		return open.getCompatibleIOs(file, true);
	}

	private File write(String name, String mark) throws Exception {
		File file = folder.newFile(name);
		Files.write(file.toPath(), ("net\n{\n}\n\nnode A\n{\n" + mark
				+ "     label = \"caf\u00e9\";\n     position = (10 10);\n     states = (\"x\" \"y\");\n}\n\n"
				+ "potential (A)\n{\n data = (0.5 0.5);\n}\n").getBytes(StandardCharsets.ISO_8859_1));
		return file;
	}

	/** The example that the tutorial opens has one reader, the core's. */
	@Test
	public void anOrdinaryNetworkHasOneReader() {
		File asia = new File("../../examples/bn/net/asia.net");
		assertTrue(asia.getPath(), asia.isFile());
		List<BaseIO> readers = readersOf(asia);
		assertEquals(1, readers.size());
		assertEquals(NetIO.class, readers.get(0).getClass());
	}

	/** A file with a value tree still offers its reader, and that reader still builds the value tree. */
	@Test
	public void aValueTreeStillOpensWithItsReader() throws Exception {
		File file = write("tree.net", "     %valueTreeRoot \n");
		assertTrue(readersOf(file).contains(valueTreeIO));
		ProbabilisticNetwork net = (ProbabilisticNetwork) valueTreeIO.load(file);
		assertTrue(net.getNode("A") instanceof ValueTreeProbabilisticNode);
	}

	/** A missing file, a folder and another file type have no value tree to read. */
	@Test
	public void claimsNothingElse() throws Exception {
		assertFalse(valueTreeIO.supports(new File(folder.getRoot(), "missing.net"), true));
		assertFalse(valueTreeIO.supports(folder.newFolder("folder.net"), true));
		assertFalse(valueTreeIO.supports(write("tree.xml", "     %valueTreeRoot \n"), true));
	}

	/** When saving, the content of the file says nothing about the network, so the writer is still offered. */
	@Test
	public void stillOffersToSave() throws Exception {
		assertTrue(valueTreeIO.supports(new File(folder.getRoot(), "new.net"), false));
		assertTrue(valueTreeIO.supports(write("ordinary.net", ""), false));
	}
}
