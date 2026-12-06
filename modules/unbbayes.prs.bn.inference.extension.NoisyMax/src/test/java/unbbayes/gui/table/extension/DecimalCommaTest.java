package unbbayes.gui.table.extension;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

import unbbayes.util.extension.bn.inference.TemporalFactorizationInferenceAlgorithmOptionPanel;

/**
 * Tests that the decimal comma is accepted by the Noisy-MAX plug-in (#553).
 */
public class DecimalCommaTest {

	@Test
	public void testWeightParsing() {
		assertEquals(0.5f, WeightedAveragePotentialTableGUI.parseDecimal("0,5"), 0f);
		assertEquals(0.5f, WeightedAveragePotentialTableGUI.parseDecimal("0.5"), 0f);
		assertEquals(2f, WeightedAveragePotentialTableGUI.parseDecimal(" 2 "), 0f);
	}

	@Test(expected = NumberFormatException.class)
	public void testWeightParsingInvalid() {
		WeightedAveragePotentialTableGUI.parseDecimal("abc");
	}

	@Test
	public void testTemporalFactorizationErrorMargin() throws Exception {
		TemporalFactorizationInferenceAlgorithmOptionPanel panel = new TemporalFactorizationInferenceAlgorithmOptionPanel();
		java.lang.reflect.Field f = TemporalFactorizationInferenceAlgorithmOptionPanel.class.getDeclaredField("textField");
		f.setAccessible(true);
		((javax.swing.JTextField) f.get(panel)).setText("0,25");
		panel.commitChanges();
		assertEquals(0.25f, ((unbbayes.util.extension.bn.inference.ICIFactorizationJunctionTreeAlgorithm) panel.getInferenceAlgorithm()).getProbErrorMargin(), 0f);
	}
}
