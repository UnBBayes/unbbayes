package unbbayes.gui.option;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.Locale;
import java.util.ResourceBundle;

import org.junit.Test;

import unbbayes.simulation.sampling.GibbsSampling;
import unbbayes.simulation.sampling.resources.GibbsResources;

/** The Gibbs options in the Global Option dialog: sample size and number of chains (#550). */
public class GibbsSamplingOptionPanelTest {

	@Test
	public void showsTheDefaults() {
		GibbsSamplingOptionPanel panel = new GibbsSamplingOptionPanel();
		assertEquals(String.valueOf(GibbsSampling.DEFAULT_SAMPLE_SIZE), panel.getTextField().getText());
		assertEquals(String.valueOf(GibbsSampling.DEFAULT_CHAINS), panel.getChainsField().getText());
	}

	@Test
	public void commitSetsSampleSizeAndChains() {
		GibbsSamplingOptionPanel panel = new GibbsSamplingOptionPanel();
		panel.getTextField().setText("5000");
		panel.getChainsField().setText("1");
		panel.commitChanges();
		assertEquals(5000, panel.getGibbsAlgorithm().getSampleSize());
		assertEquals(1, panel.getGibbsAlgorithm().getChains());
	}

	@Test
	public void zeroChainsKeepTheCurrentNumber() {
		GibbsSamplingOptionPanel panel = new GibbsSamplingOptionPanel();
		panel.getChainsField().setText("0");
		panel.commitChanges();
		assertEquals(GibbsSampling.DEFAULT_CHAINS, panel.getGibbsAlgorithm().getChains());
		assertEquals(String.valueOf(GibbsSampling.DEFAULT_CHAINS), panel.getChainsField().getText());
	}

	@Test
	public void revertShowsTheAlgorithmsValues() {
		GibbsSamplingOptionPanel panel = new GibbsSamplingOptionPanel();
		panel.getChainsField().setText("9");
		panel.revertChanges();
		assertEquals(String.valueOf(GibbsSampling.DEFAULT_CHAINS), panel.getChainsField().getText());
	}

	/** With one chain the answer can be wrong on a table with zeros, and the field says it (#4390). */
	@Test
	public void theChainsFieldWarnsAboutOneChain() {
		for (Locale language : new Locale[] { Locale.ENGLISH, new Locale("pt") }) {
			String label = ResourceBundle.getBundle(GibbsResources.class.getName(), language).getString("chainsLabel");
			assertTrue(label, label.contains("1") && (label.contains("zeros")));
		}
	}
}
