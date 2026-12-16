package unbbayes.datamining.gui.neuralnetwork;

import static org.junit.Assert.assertEquals;

import java.util.Locale;
import java.util.ResourceBundle;

import org.junit.Test;

import unbbayes.datamining.gui.neuralnetwork.resources.NeuralNetworkResource;

/**
 * The neural network window's tab names, as the data-mining tutorial quotes them (#2097): the chart tab was
 * spelled "Trainning Chart" in English, which the page's new step and its screenshot would have shown.
 */
public class NeuralNetworkTextsTest {

	/** @return the window's bundle in a locale, as the window loads it */
	private static ResourceBundle bundle(Locale locale) {
		return ResourceBundle.getBundle(NeuralNetworkResource.class.getName(), locale);
	}

	/**
	 * The chart tab's English name is spelled right. English is the base bundle; {@link Locale#ROOT} asks for it
	 * without falling back to the JVM's default locale (which could be Portuguese).
	 */
	@Test
	public void chartTabInEnglish() {
		assertEquals("Training Chart", bundle(Locale.ROOT).getString("chartPanel"));
	}

	/** The Portuguese name, which the PT page quotes, is unchanged. */
	@Test
	public void chartTabInPortuguese() {
		assertEquals("Gráfico de treinamento", bundle(new Locale("pt", "BR")).getString("chartPanel"));
	}
}
