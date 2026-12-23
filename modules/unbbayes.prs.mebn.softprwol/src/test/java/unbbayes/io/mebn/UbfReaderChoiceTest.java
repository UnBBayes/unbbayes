package unbbayes.io.mebn;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.List;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import unbbayes.io.BaseIO;
import unbbayes.io.FileExtensionIODelegator;

/**
 * #2620: with the PR-OWL 2 RL plug-in installed, File &gt; Open of a .ubf asked which of three readers to use
 * ("I/O extension conflict": UnBBayes File with PR-OWL 2 RL preselected, UnBBayes File, UnBBayes File with PR-OWL 2.0).
 * Each reader now claims only the .ubf files that declare its version, so the MEBN window's reader finds one reader
 * and asks nothing. This module has all three readers on its class path, as the installed plug-ins do.
 */
public class UbfReaderChoiceTest {

	@Rule
	public TemporaryFolder tmp = new TemporaryFolder();

	private UbfIO ubf;
	private UbfIO2 prowl2;
	private UbfIO2RL prowl2rl;
	private FileExtensionIODelegator delegator;

	@Before
	public void readers() {
		ubf = new UbfIO();
		prowl2 = UbfIO2.getInstance();
		prowl2rl = UbfIO2RL.getInstance();
		// the order the installed plug-ins gave: RL first, as the question preselected it
		delegator = FileExtensionIODelegator.newInstance();
		delegator.setDelegators(new java.util.ArrayList<BaseIO>(Arrays.<BaseIO>asList(prowl2rl, ubf, prowl2)));
	}

	private File ubf(String name, String version) throws IOException {
		File f = tmp.newFile(name);
		Files.write(f.toPath(), ("% UBF file header\nVersion=" + version + "\nMTheory=Test\n")
				.getBytes(StandardCharsets.ISO_8859_1));
		return f;
	}

	private void onlyReader(BaseIO expected, File file) {
		List<BaseIO> readers = delegator.getCompatibleIOs(file, true);
		assertEquals(file.getName() + ": " + readers, 1, readers.size());
		assertSame(file.getName(), expected, readers.get(0));
	}

	@Test
	public void eachVersionHasOneReader() throws IOException {
		onlyReader(ubf, ubf("old.ubf", "0.04"));
		onlyReader(prowl2, ubf("prowl2.ubf", "2.0"));
		onlyReader(prowl2rl, ubf("prowl2rl.ubf", "2.5"));
	}

	/** The files the docs open: the RL example this plug-in ships, a PR-OWL 2 one and an old UBF one. */
	@Test
	public void theExamplesOpenWithoutAQuestion() {
		onlyReader(prowl2rl, new File("examples/FraudInPublicProcurement.ubf"));
		onlyReader(prowl2, new File("examples/vehicleIdentification.ubf"));
		File asia = new File("../../examples/mebn/Asia/asia3.ubf");
		org.junit.Assume.assumeTrue(asia.isFile());
		onlyReader(ubf, asia);
		onlyReader(prowl2, new File("../../examples/mebn/ProcurementRedFlags/ProcurementRedFlags.ubf"));
	}

	/** A .ubf whose version cannot be read is still offered to every reader, as before; so is a new file. */
	@Test
	public void unknownFilesKeepTheQuestion() throws IOException {
		File none = tmp.newFile("none.ubf");
		Files.write(none.toPath(), "% nothing\n".getBytes(StandardCharsets.ISO_8859_1));
		assertEquals(3, delegator.getCompatibleIOs(none, true).size());
		assertTrue(prowl2rl.supports(new File(tmp.getRoot(), "new.ubf"), true));
	}
}
