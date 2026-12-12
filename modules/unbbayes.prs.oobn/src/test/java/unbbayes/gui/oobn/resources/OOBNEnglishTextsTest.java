package unbbayes.gui.oobn.resources;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;

import java.util.Locale;
import java.util.ResourceBundle;

import org.junit.Test;

import unbbayes.controller.oobn.resources.OOBNControllerResources;

/** Pins the English texts of the OOBN resource bundles (issue #518). */
public class OOBNEnglishTextsTest {

	@Test
	public void tooltipSaysRightClick() {
		ResourceBundle b = ResourceBundle.getBundle(OOBNGuiResource.class.getName(), Locale.ENGLISH);
		assertEquals("Right-click a node to change its type", b.getString("leftClickToChangeNodeType"));
	}

	@Test
	public void statusBarSpellsEditing() {
		ResourceBundle b = ResourceBundle.getBundle(OOBNControllerResources.class.getName(), Locale.ENGLISH);
		assertEquals("Editing class: ", b.getString("statusEdittingClass"));
		assertFalse(b.getString("statusEdittingClass").contains("editt"));
	}
}
