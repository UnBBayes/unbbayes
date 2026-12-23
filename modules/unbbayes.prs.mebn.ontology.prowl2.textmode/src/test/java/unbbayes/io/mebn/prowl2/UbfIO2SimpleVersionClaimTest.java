package unbbayes.io.mebn.prowl2;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

/**
 * #2620: the "UnBBayes File with PR-OWL 2 and structural reasoner" reader claims only the .ubf files that declare
 * PR-OWL 2's version (2.0), so it is not offered for old UnBBayes Files or PR-OWL 2 RL files (2.5). It extends the
 * UnBBayes File reader, whose own rule takes the old versions, so it states its own.
 */
public class UbfIO2SimpleVersionClaimTest {

	@Rule
	public TemporaryFolder tmp = new TemporaryFolder();

	private File ubf(String name, String version) throws IOException {
		File f = tmp.newFile(name);
		Files.write(f.toPath(), ("% UBF file header\nVersion=" + version + "\nMTheory=Test\n")
				.getBytes(StandardCharsets.ISO_8859_1));
		return f;
	}

	@Test
	public void claimsOnlyPrOwl2Files() throws IOException {
		UbfIO2Simple io = new UbfIO2Simple();
		assertTrue(io.supports(ubf("prowl2.ubf", "2.0"), true));
		assertFalse(io.supports(ubf("old.ubf", "0.04"), true));
		assertFalse(io.supports(ubf("rl.ubf", "2.5"), true));
		assertTrue("a new file, by its extension", io.supports(new File(tmp.getRoot(), "new.ubf"), true));
	}
}
