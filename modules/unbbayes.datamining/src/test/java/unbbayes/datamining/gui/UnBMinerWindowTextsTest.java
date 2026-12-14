package unbbayes.datamining.gui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;

import java.util.Locale;
import java.util.ResourceBundle;

import javax.swing.JInternalFrame;
import javax.swing.SwingUtilities;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import unbbayes.datamining.classifiers.resources.ClassifiersResource;
import unbbayes.datamining.classifiers.resources.ClassifiersResource_pt;
import unbbayes.datamining.gui.evaluation.resources.EvaluationResource;
import unbbayes.datamining.gui.evaluation.resources.EvaluationResource_pt;
import unbbayes.datamining.gui.neuralmodel.resources.NeuralModelResource;
import unbbayes.datamining.gui.neuralmodel.resources.NeuralModelResource_pt;
import unbbayes.datamining.gui.neuralnetwork.resources.NeuralNetworkResource;
import unbbayes.datamining.gui.neuralnetwork.resources.NeuralNetworkResource_pt;
import unbbayes.datamining.gui.preprocessor.resources.PreprocessorResource;
import unbbayes.datamining.gui.preprocessor.resources.PreprocessorResource_pt;

/**
 * UnBMiner's windows take their titles and status texts from the resource bundles, so they follow
 * the user's language (issue #517). Before, the preprocessor, C4.5, CNM and neural-network windows
 * had hard-coded English titles (the preprocessor's read "InitializePreprocessors"), "Operation
 * cancelled" was a garbled hard-coded Portuguese text, and the ID3 and C4.5 trees' top node was
 * "root" in every language.
 * <p>
 * The window tests pin the default locale to Portuguese, build the window on the event dispatch
 * thread and read its title; they fail on the hard-coded English titles.
 */
public class UnBMinerWindowTextsTest {

	private Locale saved;

	@Before
	public void portuguese() {
		saved = Locale.getDefault();
		Locale.setDefault(new Locale("pt", "BR"));
	}

	@After
	public void restore() {
		Locale.setDefault(saved);
	}

	@Test
	public void preprocessorWindowIsInPortuguese() throws Exception {
		assertEquals("Pré-processador de instâncias",
				title(() -> new unbbayes.datamining.gui.preprocessor.PreprocessorMain()));
	}

	@Test
	public void c45WindowIsInPortuguese() throws Exception {
		assertEquals("Classificador C4.5", title(() -> new unbbayes.datamining.gui.c45.DecisionTreeMain(new unbbayes.gui.MDIDesktopPane())));
	}

	@Test
	public void neuralNetworkWindowIsInPortuguese() throws Exception {
		assertEquals("Rede Neural", title(() -> new unbbayes.datamining.gui.neuralnetwork.NeuralNetworkMain()));
	}

	@Test
	public void treeRootIsInPortuguese() {
		assertEquals("Raiz", unbbayes.datamining.classifiers.decisiontree.Id3.treeRootText());
		assertEquals("Raiz", unbbayes.datamining.classifiers.decisiontree.C45.treeRootText());
	}

	@Test
	public void preprocessorTitleHasNoLeakedRename() {
		assertEquals("Instances Preprocessor - ", new PreprocessorResource().getString("preprocessorTitle"));
		assertEquals("Pré-processador de instâncias - ", new PreprocessorResource_pt().getString("preprocessorTitle"));
	}

	@Test
	public void newTextsExistInBothLanguagesAndAreTranslated() {
		assertTranslated(new PreprocessorResource(), new PreprocessorResource_pt(), "windowTitle", "operationCancelled");
		assertTranslated(new unbbayes.datamining.gui.c45.resources.DecisiontreeResource(),
				new unbbayes.datamining.gui.c45.resources.DecisiontreeResource_pt(),
				"windowTitle", "treeWindowTitle", "modelWindowTitle", "operationCancelled");
		assertTranslated(new unbbayes.datamining.gui.id3.resources.DecisiontreeResource(),
				new unbbayes.datamining.gui.id3.resources.DecisiontreeResource_pt(), "modelWindowTitle");
		assertTranslated(new EvaluationResource(), new EvaluationResource_pt(), "operationCancelled",
				"modelBayesianNetwork", "modelDecisionTree", "modelCnm", "modelNeuralNetwork");
		assertTranslated(new NeuralModelResource(), new NeuralModelResource_pt(), "windowTitle");
		assertTranslated(new NeuralNetworkResource(), new NeuralNetworkResource_pt(), "windowTitle");
		assertTranslated(new ClassifiersResource(), new ClassifiersResource_pt(), "treeRoot");
	}

	/** The discretize window follows the language too; it used to be in Portuguese in every language. */
	@Test
	public void discretizeWindowTextsAreTranslated() throws Exception {
		assertTranslated(new PreprocessorResource(), new PreprocessorResource_pt(), "chooseFile", "saveNewFile",
				"discretizationType", "dependentVariable", "discretizationTypeTip", "considerWeight", "overallWeight",
				"acceptLossUpTo", "discretizeIdle", "discretizeDone", "multipleDiscretization");
		assertEquals("Discretize", new PreprocessorResource().getString("discretizeButton"));
		assertEquals("Discretizar", new PreprocessorResource_pt().getString("discretizeButton"));
		String[] title = new String[1];
		SwingUtilities.invokeAndWait(() -> {
			unbbayes.datamining.gui.preprocessor.janeladiscret window = new unbbayes.datamining.gui.preprocessor.janeladiscret();
			title[0] = window.getTitle();
			window.dispose();
		});
		assertTrue("title " + title[0], "Discretize".equals(title[0]) || "Discretizar".equals(title[0]));
	}

	/** The C4.5 window no longer calls its model window "ID3". */
	@Test
	public void c45ModelWindowIsCalledC45() {
		String en = new unbbayes.datamining.gui.c45.resources.DecisiontreeResource().getString("modelWindowTitle");
		assertTrue(en, en.startsWith("C4.5"));
	}

	private static void assertTranslated(ResourceBundle en, ResourceBundle pt, String... keys) {
		for (String key : keys) {
			String e = en.getString(key);
			String p = pt.getString(key);
			assertFalse(key + " is empty", e.trim().isEmpty() || p.trim().isEmpty());
			assertFalse(key + " has a replacement character", p.indexOf('�') >= 0);
			assertNotEquals(key + " not translated", e, p);
		}
	}

	/** Builds the window on the event dispatch thread and returns its title. */
	private static String title(java.util.concurrent.Callable<JInternalFrame> window) throws Exception {
		String[] title = new String[1];
		Exception[] failure = new Exception[1];
		SwingUtilities.invokeAndWait(() -> {
			try {
				title[0] = window.call().getTitle();
			} catch (Exception e) {
				failure[0] = e;
			}
		});
		if (failure[0] != null) {
			throw failure[0];
		}
		return title[0];
	}
}
