package unbbayes.draw;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.ResourceBundle;

import javax.swing.JMenuItem;

import org.junit.Test;

import unbbayes.gui.resources.GuiResources;

/**
 * Issue #203 (SourceForge bug 69): the graph's popup menu ("fit to text", "change color", "align"...) had its
 * labels hard-coded in English, so it could not be translated. They now come from {@code GuiResources}.
 */
public class PopupMenuLocalizationTest {

	/** The keys of every popup label the shapes use. */
	private static final String[] KEYS = { "popupResizeToFitText", "popupColorChange", "popupDistributeHorizontally",
			"popupDistributeVertically", "popupAlignLeft", "popupAlignRight", "popupAlignTop", "popupAlignBottom",
			"popupNodeDistributionVertical", "popupNodeDistributionHorizontal", "popupLineSize1", "popupLineSize2",
			"popupLineSize3", "popupLineShapeDash", "popupLineShapeDash2", "popupInvertEdge", "popupBeliefBar",
			"popupDefaultShape" };

	private static ResourceBundle bundle(Locale locale) {
		return ResourceBundle.getBundle(GuiResources.class.getName(), locale);
	}

	/** Every popup label exists in English and Portuguese, and the Portuguese one is a translation. */
	@Test
	public void everyPopupLabelIsTranslated() {
		for (String key : KEYS) {
			String en = bundle(Locale.ENGLISH).getString(key);
			String pt = bundle(new Locale("pt")).getString(key);
			assertTrue(key, !en.trim().isEmpty() && !pt.trim().isEmpty());
			assertNotEquals(key + " is not translated", en, pt);
		}
	}

	/** The popup a node shape builds uses the bundle's texts (the bundle of the program's own locale), not literals. */
	@Test
	public void theNodePopupUsesTheBundle() {
		UShape shape = new UShape(null, null, 0, 0, 10, 10) { private static final long serialVersionUID = 1L; };
		shape.createPopupMenu();
		List<String> labels = new ArrayList<String>();
		for (java.awt.Component c : shape.popup.getComponents()) {
			if (c instanceof JMenuItem) {
				labels.add(((JMenuItem) c).getText());
			}
		}
		assertEquals(10, labels.size());
		for (String key : new String[] { "popupResizeToFitText", "popupColorChange", "popupDistributeHorizontally",
				"popupDistributeVertically", "popupAlignLeft", "popupAlignRight", "popupAlignTop", "popupAlignBottom",
				"popupNodeDistributionVertical", "popupNodeDistributionHorizontal" }) {
			assertTrue(key + " in " + labels, labels.contains(UShape.resource.getString(key)));
		}
	}
}
