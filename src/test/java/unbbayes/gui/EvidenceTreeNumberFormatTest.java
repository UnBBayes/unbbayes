package unbbayes.gui;

import static org.junit.Assert.assertEquals;

import java.text.NumberFormat;
import java.util.Locale;

import org.junit.Test;

/**
 * The evidence tree writes its values in the interface's locale, like the canvas cards,
 * and its renderer reads them back (#438).
 */
public class EvidenceTreeNumberFormatTest {

	private static final Locale PT = new Locale("pt", "BR");

	/** Portuguese uses a decimal comma, English a point; both keep two decimals. */
	@Test
	public void testDecimalSeparatorFollowsTheLocale() {
		assertEquals("9,24", EvidenceTree.numberFormat(PT).format(9.2410885));
		assertEquals("9.24", EvidenceTree.numberFormat(Locale.US).format(9.2410885));
		assertEquals("100", EvidenceTree.numberFormat(PT).format(100.0));
	}

	/** Large values (utilities) are not grouped, so the renderer can still read them. */
	@Test
	public void testNoGrouping() {
		NumberFormat pt = EvidenceTree.numberFormat(PT);
		assertEquals("1234,5", pt.format(1234.5));
		assertEquals("1234.5", EvidenceTree.numberFormat(Locale.US).format(1234.5));
	}

	/** What the tree writes in either locale is read back as the same number for the bar. */
	@Test
	public void testRendererReadsBothSeparators() {
		for (Locale locale : new Locale[] { PT, Locale.US }) {
			String label = "yes: " + EvidenceTree.numberFormat(locale).format(1234.56);
			assertEquals(label, 1234.56,
					EvidenceTreeCellRenderer.StateLabel.parse(label).number, 1e-9);
		}
	}
}
