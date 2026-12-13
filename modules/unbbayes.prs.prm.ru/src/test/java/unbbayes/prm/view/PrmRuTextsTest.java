package unbbayes.prm.view;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.Locale;
import java.util.ResourceBundle;

import javax.swing.SwingUtilities;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import unbbayes.prm.view.dialogs.DialogNewDBSchema;
import unbbayes.prm.view.resources.PrmRuResources;
import unbbayes.prm.view.resources.PrmRuResources_pt;

/**
 * The PRM - RU windows' texts follow the interface language (issue #560). They were hard-coded in
 * English in every language. The dialog test pins the default locale to Portuguese and builds the
 * New data source dialog: it fails on the hard-coded "New data source".
 */
public class PrmRuTextsTest {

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
	public void newDataSourceDialogIsInPortuguese() throws Exception {
		String[] title = new String[1];
		SwingUtilities.invokeAndWait(() -> {
			DialogNewDBSchema dialog = new DialogNewDBSchema();
			title[0] = dialog.getTitle();
			dialog.dispose();
		});
		assertEquals("Nova fonte de dados", title[0]);
	}

	/** Both bundles have the same keys; only texts that read the same in both languages are equal. */
	@Test
	public void bundlesHaveTheSameKeys() {
		ResourceBundle en = new PrmRuResources();
		ResourceBundle pt = new PrmRuResources_pt();
		assertEquals(en.keySet(), pt.keySet());
		for (String key : en.keySet()) {
			boolean same = en.getString(key).equals(pt.getString(key));
			assertTrue("not translated: " + key, !same || key.equals("url") || key.equals("ok"));
		}
	}
}
