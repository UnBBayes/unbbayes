package unbbayes.datamining.gui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;

import java.util.Arrays;
import java.util.List;

import org.junit.Test;

import unbbayes.datamining.gui.resources.GuiResource;
import unbbayes.datamining.gui.resources.GuiResource_pt;

/**
 * Texts of the UnBMiner Select Program menu (issue #517): every item comes from the resource bundles,
 * in English and in Portuguese.
 */
public class UnBMinerMenuTextsTest {

	private final GuiResource en = new GuiResource();
	private final GuiResource_pt pt = new GuiResource_pt();

	@Test
	public void preprocessorItemHasNoRenameLeak() {
		assertEquals("Instances Preprocessor", en.getString("instancesPreprocessor"));
		assertEquals("Pré-processador de instâncias", pt.getString("instancesPreprocessor"));
	}

	@Test
	public void menuItemsAreInBothBundles() {
		List<String> keys = Arrays.asList("c45Classifier", "bayesianLearning", "combinatorialNeuralModel",
				"neuralNetwork", "discretize");
		for (String key : keys) {
			assertFalse(key, en.getString(key).isEmpty());
			assertFalse(key, pt.getString(key).isEmpty());
		}
		assertEquals("Discretize", en.getString("discretize"));
		assertEquals("Discretizar", pt.getString("discretize"));
	}

	@Test
	public void portugueseItemsAreTranslated() {
		for (String key : Arrays.asList("id3Classifier", "naiveBayesClassifier", "evaluation", "c45Classifier",
				"bayesianLearning", "combinatorialNeuralModel", "neuralNetwork")) {
			assertNotEquals(key, en.getString(key), pt.getString(key));
		}
	}

	@Test
	public void attributesLabelIsSpelledCorrectly() {
		assertEquals("Atributos = ", pt.getString("attributes"));
	}
}
