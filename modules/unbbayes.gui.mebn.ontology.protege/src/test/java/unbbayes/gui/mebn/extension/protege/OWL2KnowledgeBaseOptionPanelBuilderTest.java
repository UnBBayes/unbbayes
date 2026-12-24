package unbbayes.gui.mebn.extension.protege;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import java.util.Collections;
import java.util.Locale;
import java.util.ResourceBundle;

import javax.swing.JCheckBox;

import org.junit.After;
import org.junit.Test;

import unbbayes.gui.mebn.extension.kb.protege.OWL2KnowledgeBaseOptionPanelBuilder;
import unbbayes.gui.mebn.extension.kb.protege.resources.Resources;
import unbbayes.gui.mebn.extension.kb.protege.resources.Resources_pt;
import unbbayes.prs.mebn.kb.extension.ontology.protege.PROWL2KnowledgeBase;

/** The settings of PR-OWL 2 Prot&eacute;g&eacute;'s knowledge base, in the options (#2217). */
public class OWL2KnowledgeBaseOptionPanelBuilderTest {

	private final Locale before = Locale.getDefault();

	@After
	public void leaveTheLanguageAlone() {
		Locale.setDefault(before);
	}

	/** A model that isn't in an ontology has no reasoner, and <i>Cancel</i> failed for it. */
	@Test
	public void theChoiceStaysUntilCancel() {
		OWL2KnowledgeBaseOptionPanelBuilder options = new OWL2KnowledgeBaseOptionPanelBuilder();
		options.setKB(new PROWL2KnowledgeBase());
		JCheckBox box = options.getChooseFileCheckBox();
		box.setSelected(true);
		options.updateUI(); // a change of theme
		assertSame(box, options.getChooseFileCheckBox());
		assertTrue(box.isSelected());
		options.discardChanges();
		assertFalse(box.isSelected());
	}

	@Test
	public void theWordsAreInBothLanguages() {
		ResourceBundle english = new Resources(), portuguese = new Resources_pt();
		assertEquals(english.keySet(), portuguese.keySet());
		for (String key : Collections.list(english.getKeys())) {
			assertFalse(key, english.getString(key).equals(portuguese.getString(key)));
		}
		Locale.setDefault(new Locale("pt"));
		OWL2KnowledgeBaseOptionPanelBuilder options = new OWL2KnowledgeBaseOptionPanelBuilder();
		options.setKB(new PROWL2KnowledgeBase());
		assertEquals(portuguese.getString("separateFile"), options.getChooseFileCheckBox().getText());
	}
}
