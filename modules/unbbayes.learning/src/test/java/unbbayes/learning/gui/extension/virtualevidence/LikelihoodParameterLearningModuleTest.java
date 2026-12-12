package unbbayes.learning.gui.extension.virtualevidence;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.File;

import org.junit.Test;

/**
 * The Virtual Evidence Learning module is a wizard started from the Tools menu. It must not claim
 * any file type: before issue #565 it claimed every network format, so File &gt; Open asked every
 * Learning plug-in user to choose between it and the Bayesian network editor for each .net file.
 */
public class LikelihoodParameterLearningModuleTest {

	@Test
	public void claimsNoFileForFileOpen() {
		LikelihoodParameterLearningModule module = new LikelihoodParameterLearningModule();
		try {
			assertFalse(".net must open in the network editor only",
					module.getIO().supports(new File("asia.net"), true));
			assertFalse(module.getIO().supports(new File("asia.xml"), true));
			assertEquals(0, module.getSupportedFileExtensions(true).length);
		} finally {
			module.dispose();
		}
	}

	@Test
	public void wizardStillLoadsNetworks() {
		LikelihoodParameterLearningModule module = new LikelihoodParameterLearningModule();
		try {
			// the wizard loads the network to train through the learning component's own I/O
			assertTrue(module.getLearningComponent().getNetworkIO().supports(new File("asia.net"), true));
		} finally {
			module.dispose();
		}
	}
}
