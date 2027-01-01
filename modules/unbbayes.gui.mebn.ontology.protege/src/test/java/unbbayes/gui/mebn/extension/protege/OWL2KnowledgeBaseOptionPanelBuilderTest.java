package unbbayes.gui.mebn.extension.protege;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import java.awt.Component;
import java.awt.Container;
import java.awt.GraphicsEnvironment;
import java.util.ArrayList;
import java.lang.reflect.Proxy;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.ResourceBundle;

import javax.swing.AbstractButton;
import javax.swing.JFrame;
import javax.swing.JTextArea;
import javax.swing.JCheckBox;
import javax.swing.JRadioButton;

import static org.junit.Assume.assumeFalse;

import org.junit.After;
import org.junit.Test;
import org.semanticweb.owlapi.reasoner.OWLReasoner;

import unbbayes.gui.mebn.extension.kb.protege.OWL2KnowledgeBaseOptionPanelBuilder;
import unbbayes.gui.mebn.extension.kb.protege.resources.Resources;
import unbbayes.gui.mebn.extension.kb.protege.resources.Resources_pt;
import unbbayes.prs.mebn.entity.ontology.owlapi.OWLReasonerInfo;
import unbbayes.prs.mebn.kb.extension.ontology.protege.OWL2KnowledgeBase;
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

	private static OWLReasonerInfo info(String name) {
		return new OWLReasonerInfo() {
			@Override
			public String getReasonerName() {
				return name;
			}

			@Override
			public String getReasonerId() {
				return name + "-id";
			}
		};
	}

	private static OWLReasoner reasoner(String name) {
		return (OWLReasoner) Proxy.newProxyInstance(OWLReasoner.class.getClassLoader(), new Class<?>[] {OWLReasoner.class},
				(proxy, method, values) -> method.getName().equals("getReasonerName") ? name : null);
	}

	/** Only the background of a small icon said which one is chosen; and Prot&eacute;g&eacute;'s name for no reasoner is in English. */
	@Test
	public void theReasonersAreRadioButtons() {
		Locale.setDefault(new Locale("pt"));
		class Base extends OWL2KnowledgeBase {
			@Override
			public OWLReasoner getDefaultOWLReasoner() {
				return reasoner("None");
			}

			@Override
			public List<OWLReasonerInfo> getAvailableOWLReasonersInfo() {
				return Arrays.asList(info("HermiT 1.3.8"), info("None"));
			}
		}
		OWL2KnowledgeBaseOptionPanelBuilder options = new OWL2KnowledgeBaseOptionPanelBuilder();
		options.setKB(new Base());
		List<AbstractButton> buttons = Collections.list(options.getReasonerButtonGroup().getElements());
		assertEquals(2, buttons.size());
		for (AbstractButton button : buttons) {
			assertTrue(button instanceof JRadioButton);
			assertNull("the theme's own mark", button.getIcon());
		}
		assertEquals("none is the first line", "Nenhum", buttons.get(0).getText());
		assertEquals("HermiT 1.3.8", buttons.get(1).getText());
		assertTrue(buttons.get(0).isSelected());
		buttons.get(1).setSelected(true);
		options.discardChanges();
		assertTrue("by the name that Prot\u00e9g\u00e9 gives", buttons.get(0).isSelected());
	}

	@Test
	public void aModelWithoutAnOntologyIsSaidToHaveNone() {
		Locale.setDefault(Locale.ENGLISH);
		OWL2KnowledgeBaseOptionPanelBuilder options = new OWL2KnowledgeBaseOptionPanelBuilder();
		options.setKB(new PROWL2KnowledgeBase());
		assertTrue(texts(options).contains(new Resources().getString("noOntology")));
	}

	/** The classic editor keeps its options window, and Prot&eacute;g&eacute;'s own menu can change the reasoner meanwhile. */
	@Test
	public void theChoiceIsReadAgainWhenTheWindowIsShown() {
		assumeFalse(GraphicsEnvironment.isHeadless());
		String[] used = {"None"};
		class Base extends OWL2KnowledgeBase {
			@Override
			public OWLReasoner getDefaultOWLReasoner() {
				return reasoner(used[0]);
			}

			@Override
			public List<OWLReasonerInfo> getAvailableOWLReasonersInfo() {
				return Arrays.asList(info("HermiT 1.3.8"), info("None"));
			}
		}
		OWL2KnowledgeBaseOptionPanelBuilder options = new OWL2KnowledgeBaseOptionPanelBuilder();
		options.setKB(new Base());
		used[0] = "HermiT 1.3.8";
		JFrame window = new JFrame();
		try {
			window.add(options);
			window.pack();
			window.setVisible(true);
			List<AbstractButton> buttons = Collections.list(options.getReasonerButtonGroup().getElements());
			assertTrue(buttons.get(1).isSelected());

			buttons.get(0).doClick(); // chosen, not yet confirmed
			options.setVisible(false); // another tab of the window
			options.setVisible(true);
			assertTrue("the user's choice stays", buttons.get(0).isSelected());
			options.discardChanges();
			assertTrue(buttons.get(1).isSelected());
		} finally {
			window.dispose();
		}
	}

	private static List<String> texts(Container container) {
		List<String> texts = new ArrayList<String>();
		for (Component child : container.getComponents()) {
			if (child instanceof JTextArea) {
				texts.add(((JTextArea) child).getText());
			}
			if (child instanceof Container) {
				texts.addAll(texts((Container) child));
			}
		}
		return texts;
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
