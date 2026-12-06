package unbbayes.gui.medg.ssid;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.ResourceBundle;

import javax.swing.JCheckBox;
import javax.swing.border.TitledBorder;

import org.junit.After;
import org.junit.Test;

import unbbayes.gui.medg.ssid.resources.SSIDResources;
import unbbayes.prs.medg.ssid.SSIDGenerator;
import unbbayes.util.ResourceController;

/**
 * The SSID options in MEBN Options &gt; SSBN Algorithm speak the language UnBBayes runs in (#688).
 */
public class SSIDOptionPanelTest {

	private final Locale before = ResourceController.newInstance().getDefaultLocale();

	@After
	public void restoreLocale() {
		Locale.setDefault(before);
	}

	/** Every text has a Portuguese version, and no Portuguese text is left in English. */
	@Test
	public void portugueseHasEveryKey() {
		ResourceBundle en = ResourceBundle.getBundle(SSIDResources.class.getName(), Locale.ROOT);
		ResourceBundle pt = ResourceBundle.getBundle(SSIDResources.class.getName(), new Locale("pt"));
		List<String> keys = new ArrayList<String>(en.keySet());
		Collections.sort(keys);
		for (String key : keys) {
			assertTrue("pt has " + key, pt.containsKey(key));
			if (!key.equals(SSIDResources.TITLE)) {
				assertTrue("pt translates " + key, !en.getString(key).equals(pt.getString(key)));
			}
		}
	}

	/** In Portuguese, the panel's check boxes are in Portuguese. */
	@Test
	public void panelInPortuguese() {
		Locale.setDefault(new Locale("pt", "BR"));
		SSIDOptionPanel panel = new SSIDOptionPanel();
		panel.setSSBNGenerator(SSIDGenerator.getInstance());
		assertEquals("SSID", ((TitledBorder) panel.getBorder()).getTitle());
		assertEquals("Ligar automaticamente as instâncias de nós de decisão",
				((JCheckBox) panel.getComponent(0)).getText());
	}

	/** In English, the texts are those the panel always had. */
	@Test
	public void panelInEnglish() {
		Locale.setDefault(Locale.ENGLISH);
		SSIDOptionPanel panel = new SSIDOptionPanel();
		panel.setSSBNGenerator(SSIDGenerator.getInstance());
		assertEquals("Automatically connect decision node instances", ((JCheckBox) panel.getComponent(0)).getText());
	}
}
