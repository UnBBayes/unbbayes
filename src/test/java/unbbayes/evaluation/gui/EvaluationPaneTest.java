package unbbayes.evaluation.gui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.awt.AWTKeyStroke;
import java.awt.Component;
import java.awt.Container;
import java.awt.KeyboardFocusManager;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.ResourceBundle;
import java.util.Set;

import javax.swing.JTextArea;
import javax.swing.SwingUtilities;

import org.junit.Test;

import unbbayes.gui.resources.GuiResources;
import unbbayes.gui.resources.GuiResources_pt;

/**
 * Tests the lines of the evaluation pane about target states that were never sampled (#69) or can't happen (#3846).
 */
public class EvaluationPaneTest {

	/** The warning names the states, and disappears when every state was sampled. */
	@Test
	public void testUnsampledTargetStatesWarning() {
		EvaluationPane pane = new EvaluationPane();
		assertEquals("", pane.getUnsampledTargetStatesWarning());

		pane.setUnsampledTargetStates(Arrays.asList("rare", "rarer"));
		String warning = pane.getUnsampledTargetStatesWarning();
		assertTrue(warning, warning.contains("rare, rarer"));

		pane.setUnsampledTargetStates(Collections.<String>emptyList());
		assertEquals("", pane.getUnsampledTargetStatesWarning());
	}

	/** The warning is translated: English and Portuguese bundles both have it. */
	@Test
	public void testWarningInBothLanguages() {
		for (Locale locale : new Locale[] { Locale.ENGLISH, Locale.forLanguageTag("pt") }) {
			ResourceBundle bundle = ResourceBundle.getBundle(GuiResources.class.getName(), locale);
			assertTrue(locale.toString(), bundle.getString("evaluationUnsampledTargetStates").contains("{0}"));
			assertTrue(locale.toString(), bundle.getString("evaluationUnsampledTargetStatesToolTip").length() > 0);
		}
		assertTrue(ResourceBundle.getBundle(GuiResources.class.getName(), Locale.forLanguageTag("pt"))
				.getString("evaluationUnsampledTargetStates").startsWith("Nunca"));
	}

	private static final List<String> LONG_NAMES = Arrays.asList("between 1000 and 2000 euros", "between 2000 and 3000 euros",
			"between 3000 and 4000 euros", "between 4000 and 5000 euros", "between 5000 and 6000 euros");

	/** #3846: the states that can't happen are named, with the apostrophe that MessageFormat drops if it isn't doubled. */
	@Test
	public void namesTheTargetStatesThatCannotHappen() {
		EvaluationPane en = new EvaluationPane(new GuiResources());
		EvaluationPane pt = new EvaluationPane(new GuiResources_pt());
		assertEquals("", en.getImpossibleTargetStatesNote());

		en.setImpossibleTargetStates(Arrays.asList("z"));
		pt.setImpossibleTargetStates(Arrays.asList("z"));
		assertEquals("Target states that can't happen: z. Left out of the PCC.", en.getImpossibleTargetStatesNote());
		assertEquals("Estados do alvo que n\u00e3o podem acontecer: z. Ficam fora da PCC.", pt.getImpossibleTargetStatesNote());
		assertEquals("each line has its own states", "", en.getUnsampledTargetStatesWarning());

		en.setImpossibleTargetStates(Collections.<String>emptyList());
		assertEquals("", en.getImpossibleTargetStatesNote());
	}

	/** #3846: both lines name 5 states at most, in the order of the target's states, and count the others. */
	@Test
	public void namesFiveStatesAndCountsTheOthers() {
		List<String> seven = Arrays.asList("a", "b", "c", "d", "e", "f", "g");
		EvaluationPane en = new EvaluationPane(new GuiResources());
		EvaluationPane pt = new EvaluationPane(new GuiResources_pt());
		for (EvaluationPane pane : new EvaluationPane[] { en, pt }) {
			pane.setImpossibleTargetStates(seven);
			pane.setUnsampledTargetStates(seven);
		}
		assertEquals("Target states that can't happen: a, b, c, d, e and 2 more. Left out of the PCC.",
				en.getImpossibleTargetStatesNote());
		assertEquals("Never sampled: a, b, c, d, e and 2 more. Raise the sample size.", en.getUnsampledTargetStatesWarning());
		assertEquals("Estados do alvo que n\u00e3o podem acontecer: a, b, c, d, e e mais 2. Ficam fora da PCC.",
				pt.getImpossibleTargetStatesNote());
		assertEquals("Nunca amostrados: a, b, c, d, e e mais 2. Aumente o tamanho da amostra.",
				pt.getUnsampledTargetStatesWarning());

		en.setImpossibleTargetStates(seven.subList(0, 5));
		assertEquals("Target states that can't happen: a, b, c, d, e. Left out of the PCC.", en.getImpossibleTargetStatesNote());
	}

	/** #3846: neither line is cut or higher than its text, at the size the pane asks for, narrower, and larger. */
	@Test
	public void bothLinesGetTheHeightOfTheirText() {
		for (ResourceBundle resource : new ResourceBundle[] { new GuiResources(), new GuiResources_pt() }) {
			EvaluationPane pane = new EvaluationPane(resource);
			pane.setImpossibleTargetStates(LONG_NAMES);
			pane.setUnsampledTargetStates(LONG_NAMES);
			for (int[] size : new int[][] { { 500, 322 }, { 300, 450 }, { 760, 600 }, { 500, 322 } }) {
				pane.setSize(size[0], size[1]);
				layOut(pane);
				List<JTextArea> lines = lines(pane);
				assertEquals(2, lines.size());
				for (JTextArea line : lines) {
					String where = size[0] + " x " + size[1] + ": " + line.getText();
					assertEquals(where, line.getPreferredSize().height, line.getHeight());
					assertTrue(where, line.getWidth() <= size[0]);
					assertTrue("more than one row, " + where, line.getHeight() > 1.5 * line.getFontMetrics(line.getFont()).getHeight());
					int bottom = SwingUtilities.convertPoint(line, 0, line.getHeight(), pane).y;
					assertTrue("inside the pane, " + where, bottom <= size[1]);
				}
			}
		}
	}

	/** #3846: a pane without such states has the layout it would have without the lines. */
	@Test
	public void noEmptySpaceWithoutStates() {
		EvaluationPane pane = new EvaluationPane(new GuiResources());
		int before = pane.getPreferredSize().height;
		pane.setImpossibleTargetStates(Arrays.asList("z"));
		pane.setUnsampledTargetStates(Arrays.asList("rare"));
		assertTrue(pane.getPreferredSize().height > before);
		pane.setImpossibleTargetStates(null);
		pane.setUnsampledTargetStates(Collections.<String>emptyList());
		assertEquals(before, pane.getPreferredSize().height);
	}

	/** #3846: Tab reaches the lines and leaves them, and a screen reader gets the text and the tooltip. */
	@Test
	public void aScreenReaderCanReadTheLines() {
		EvaluationPane pane = new EvaluationPane(new GuiResources());
		pane.setImpossibleTargetStates(Arrays.asList("z"));
		pane.setUnsampledTargetStates(Arrays.asList("rare"));
		Set<AWTKeyStroke> tab = KeyboardFocusManager.getCurrentKeyboardFocusManager()
				.getDefaultFocusTraversalKeys(KeyboardFocusManager.FORWARD_TRAVERSAL_KEYS);
		for (JTextArea line : lines(pane)) {
			assertTrue(line.isFocusable());
			assertFalse(line.isEditable());
			assertEquals(tab, line.getFocusTraversalKeys(KeyboardFocusManager.FORWARD_TRAVERSAL_KEYS));
			assertEquals(line.getText(), line.getAccessibleContext().getAccessibleName());
			assertEquals(line.getToolTipText(), line.getAccessibleContext().getAccessibleDescription());
			assertTrue(line.getToolTipText().length() > 0);
		}
	}

	/** Lays out a tree of components that is in no window. */
	private static void layOut(Container root) {
		root.invalidate(); // without a window a new size doesn't do it
		root.doLayout();
		for (Component child : root.getComponents()) {
			if (child instanceof Container) {
				layOut((Container) child);
			}
		}
	}

	private static List<JTextArea> lines(Container root) {
		List<JTextArea> found = new ArrayList<JTextArea>();
		for (Component child : root.getComponents()) {
			if (child instanceof JTextArea) {
				found.add((JTextArea) child);
			} else if (child instanceof Container) {
				found.addAll(lines((Container) child));
			}
		}
		return found;
	}
}
