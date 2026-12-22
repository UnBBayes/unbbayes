package unbbayes.learning.gui.extension.virtualevidence;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Collections;
import java.util.ListResourceBundle;
import java.util.Locale;
import java.util.ResourceBundle;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.Test;

import unbbayes.util.ResourceController;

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

	private static final Pattern KEY_USE = Pattern.compile("LearningWindows\\.text\\(\"([A-Za-z0-9]+)\"\\)");

	private static Set<String> keys(ListResourceBundle bundle) {
		return new TreeSet<String>(Collections.list(bundle.getKeys()));
	}

	/** The dialogs of the wizard read their texts from the Learning bundles, in EN and PT (#1668). */
	@Test
	public void everyKeyTheModuleUsesIsInBothBundles() throws IOException {
		// surefire runs in the module's folder
		File source = new File(
				"src/main/java/unbbayes/learning/gui/extension/virtualevidence/LikelihoodParameterLearningModule.java");
		Matcher m = KEY_USE.matcher(new String(Files.readAllBytes(source.toPath()), StandardCharsets.UTF_8));
		Set<String> used = new TreeSet<String>();
		while (m.find()) {
			used.add(m.group(1));
		}
		assertFalse("the wizard uses the Learning bundles", used.isEmpty());
		Set<String> en = keys(new unbbayes.learning.resources.Resources());
		Set<String> pt = keys(new unbbayes.learning.resources.Resources_pt());
		for (String key : used) {
			assertTrue("EN lacks " + key, en.contains(key));
			assertTrue("PT lacks " + key, pt.contains(key));
		}
		// the error title comes from the core GuiResources, which also has it in both languages
		ClassLoader loader = unbbayes.gui.resources.GuiResources.class.getClassLoader();
		ResourceBundle guiEn = ResourceController.newInstance().getBundle(
				unbbayes.gui.resources.GuiResources.class.getName(), Locale.ENGLISH, loader);
		ResourceBundle guiPt = ResourceController.newInstance().getBundle(
				unbbayes.gui.resources.GuiResources.class.getName(), new Locale("pt"), loader);
		assertEquals("Error", guiEn.getString("error"));
		assertEquals("Erro", guiPt.getString("error"));
	}

	/** setName is also what the Tools menu shows: it must follow the interface's language (#1668). */
	@Test
	public void menuNameComesFromTheBundleInBothLanguages() {
		ResourceController controller = ResourceController.newInstance();
		Locale original = controller.getDefaultLocale();
		try {
			controller.setDefaultLocale(Locale.ENGLISH);
			LikelihoodParameterLearningModule en = new LikelihoodParameterLearningModule();
			try {
				assertEquals(new unbbayes.learning.resources.Resources().getString("likelihoodParameterLearningName"),
						en.getName());
			} finally {
				en.dispose();
			}
			controller.setDefaultLocale(new Locale("pt"));
			LikelihoodParameterLearningModule pt = new LikelihoodParameterLearningModule();
			try {
				assertEquals(new unbbayes.learning.resources.Resources_pt().getString("likelihoodParameterLearningName"),
						pt.getName());
			} finally {
				pt.dispose();
			}
		} finally {
			controller.setDefaultLocale(original);
		}
	}
}
