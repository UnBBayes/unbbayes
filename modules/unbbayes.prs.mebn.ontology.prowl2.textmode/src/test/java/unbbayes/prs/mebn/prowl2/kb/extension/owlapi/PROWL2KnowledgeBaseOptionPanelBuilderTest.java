package unbbayes.prs.mebn.prowl2.kb.extension.owlapi;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import java.awt.Component;
import java.awt.Container;
import java.awt.Rectangle;
import java.util.Collections;
import java.util.Locale;
import java.util.ResourceBundle;

import javax.swing.JCheckBox;
import javax.swing.JComponent;
import javax.swing.border.TitledBorder;
import javax.swing.text.JTextComponent;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.prowl2.kb.extension.owlapi.resources.Resources;
import unbbayes.prs.mebn.prowl2.kb.extension.owlapi.resources.Resources_pt;

/** The settings of PR-OWL 2's knowledge base, in the options (#2217). */
public class PROWL2KnowledgeBaseOptionPanelBuilderTest {

	private final Locale before = Locale.getDefault();
	private final PROWL2KnowledgeBase base = new PROWL2KnowledgeBase() { };
	private PROWL2KnowledgeBaseOptionPanelBuilder options;

	@Before
	public void showTheSettings() {
		Locale.setDefault(Locale.ENGLISH);
		base.setDefaultMEBN(new MultiEntityBayesianNetwork("Model"));
		options = new PROWL2KnowledgeBaseOptionPanelBuilder();
		options.setKB(base);
	}

	@After
	public void leaveTheLanguageAlone() {
		Locale.setDefault(before);
	}

	/** <i>Cancel</i> put only the first of the two back. */
	@Test
	public void cancelPutsBothCheckBoxesBack() {
		options.getChooseFileCheckBox().setSelected(true);
		options.getEnableRDFTypeCheckBox().setSelected(true);
		options.discardChanges();
		assertFalse(options.getChooseFileCheckBox().isSelected());
		assertFalse(options.getEnableRDFTypeCheckBox().isSelected());

		options.getEnableRDFTypeCheckBox().setSelected(true);
		options.commitChanges();
		assertTrue(base.supportsRDFType());
		options.getEnableRDFTypeCheckBox().setSelected(false);
		options.discardChanges();
		assertTrue("what was confirmed last", options.getEnableRDFTypeCheckBox().isSelected());
	}

	@Test
	public void aChangeOfThemeKeepsWhatTheUserHasChosen() {
		JCheckBox box = options.getEnableRDFTypeCheckBox();
		box.setSelected(true);
		options.updateUI();
		assertSame(box, options.getEnableRDFTypeCheckBox());
		assertTrue(box.isSelected());
	}

	@Test
	public void itNamesTheReasonerAndHasNoFrames() {
		assertEquals("Questions use the facts that the ontology states, with the members of classes below and the values of inverse properties. They don't use what only follows from a class defined by a condition or equivalent to another, a property below another, a transitive property, a chain of properties, the domain or range of a property, or two names of one individual. If a question needs such a fact, state it in the ontology.",
				((JTextComponent) find(options, "reasoner")).getText());
		assertNoFrames(options);
	}

	/** The last words of the line about the reasoner were cut off. */
	@Test
	public void theLineAboutTheReasonerHasRoomForAllItsWords() throws Exception {
		JTextComponent line = (JTextComponent) find(options, "reasoner");
		options.setSize(line.getPreferredSize().width + 20, options.getPreferredSize().height);
		layOut(options);
		Rectangle end = line.modelToView(line.getText().length());
		assertTrue(line.getSize() + " doesn't show " + end, end.y + end.height <= line.getHeight());
	}

	private static void layOut(Container parent) {
		parent.doLayout();
		for (Component child : parent.getComponents()) {
			if (child instanceof Container) {
				layOut((Container) child);
			}
		}
	}

	@Test
	public void theWordsAreInBothLanguages() {
		ResourceBundle english = new Resources(), portuguese = new Resources_pt();
		assertEquals(english.keySet(), portuguese.keySet());
		for (String key : Collections.list(english.getKeys())) {
			assertFalse(key, english.getString(key).equals(portuguese.getString(key)));
		}
		Locale.setDefault(new Locale("pt"));
		options = new PROWL2KnowledgeBaseOptionPanelBuilder();
		options.setKB(base);
		assertEquals(portuguese.getString("rdfType"), options.getEnableRDFTypeCheckBox().getText());
	}

	private static void assertNoFrames(Container parent) {
		for (Component child : parent.getComponents()) {
			if (child instanceof JComponent) {
				assertFalse(((JComponent) child).getBorder() instanceof TitledBorder);
			}
			if (child instanceof Container) {
				assertNoFrames((Container) child);
			}
		}
	}

	private static Component find(Container parent, String name) {
		for (Component child : parent.getComponents()) {
			Component found = name.equals(child.getName()) ? child : child instanceof Container ? find((Container) child, name) : null;
			if (found != null) {
				return found;
			}
		}
		return null;
	}
}
