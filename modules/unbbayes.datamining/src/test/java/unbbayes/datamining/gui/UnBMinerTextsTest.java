package unbbayes.datamining.gui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;

import java.util.Enumeration;
import java.util.ResourceBundle;

import org.junit.Test;

import unbbayes.datamining.gui.id3.resources.DecisiontreeResource;
import unbbayes.datamining.gui.id3.resources.DecisiontreeResource_pt;
import unbbayes.datamining.gui.resources.GuiResource;
import unbbayes.datamining.gui.resources.GuiResource_pt;

/** Texts of UnBMiner come from the resource bundles in both languages (issue #517). */
public class UnBMinerTextsTest {

	private static final String[] MENU_KEYS = { "instancesPreprocessor", "id3Classifier",
			"naiveBayesClassifier", "evaluation", "cnmClassifier", "c45Classifier",
			"bayesianLearning", "neuralNetwork", "discretize" };

	@Test
	public void preprocessorMenuItemIsReadable() {
		assertEquals("Instances Preprocessor", new GuiResource().getString("instancesPreprocessor"));
		assertEquals("Pré-processador de instâncias", new GuiResource_pt().getString("instancesPreprocessor"));
	}

	@Test
	public void menuItemsExistInBothLanguagesAndPortugueseIsTranslated() {
		ResourceBundle en = new GuiResource();
		ResourceBundle pt = new GuiResource_pt();
		for (String key : MENU_KEYS) {
			assertFalse(key, en.getString(key).contains("Initialize"));
			assertFalse(key, pt.getString(key).contains("Initialize"));
		}
		for (String key : new String[] { "id3Classifier", "naiveBayesClassifier", "evaluation",
				"cnmClassifier", "c45Classifier", "bayesianLearning", "neuralNetwork" }) {
			assertNotEquals(key + " not translated", en.getString(key), pt.getString(key));
		}
	}

	@Test
	public void portugueseAttributesLabelHasNoTypo() {
		assertEquals("Atributos = ", new GuiResource_pt().getString("attributes"));
	}

	@Test
	public void id3WindowTextsExistInBothLanguages() {
		ResourceBundle en = new DecisiontreeResource();
		ResourceBundle pt = new DecisiontreeResource_pt();
		for (String key : new String[] { "windowTitle", "treeWindowTitle", "operationCancelled" }) {
			assertNotEquals(key, en.getString(key), pt.getString(key));
		}
		assertEquals("Operação cancelada", pt.getString("operationCancelled"));
	}

	@Test
	public void bothGuiBundlesHaveTheSameKeys() {
		assertSameKeys(new GuiResource(), new GuiResource_pt());
	}

	private static void assertSameKeys(ResourceBundle a, ResourceBundle b) {
		Enumeration<String> keys = a.getKeys();
		while (keys.hasMoreElements()) {
			String k = keys.nextElement();
			assertFalse("missing in pt: " + k, !b.containsKey(k));
		}
	}
}
