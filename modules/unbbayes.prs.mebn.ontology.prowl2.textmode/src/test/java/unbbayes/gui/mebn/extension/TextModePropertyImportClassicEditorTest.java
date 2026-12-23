package unbbayes.gui.mebn.extension;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNotSame;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import java.awt.Component;
import java.awt.GraphicsEnvironment;
import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import javax.swing.JPanel;
import javax.swing.JToggleButton;
import javax.swing.SwingUtilities;

import org.junit.Assume;
import org.junit.Before;
import org.junit.Test;

import unbbayes.controller.mebn.IMEBNMediator;
import unbbayes.gui.mebn.MEBNEditionPane;
import unbbayes.gui.mebn.MEBNNetworkWindow;
import unbbayes.gui.mebn.extension.editor.IMEBNEditionPanelBuilder;
import unbbayes.io.mebn.prowl2.owlapi.OWLAPICompatiblePROWL2IO;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;

/**
 * Pins how {@link OWLPropertyImportPanelBuilder} takes today's MEBN editor apart (#2875): it makes a second {@link MEBNEditionPane}, hides
 * and removes parts of it through its getters, and adds tab buttons and cards. The split of
 * {@code MEBNController} (#2959) must keep all of that working, because the classic editor stays for all of
 * MEBN 2.x and this plug-in casts to its window and controller.
 * <p>
 * No window is shown: the editor's internal frame has no desktop, and the panels are only built. The builder's
 * property list turns dragging on, which Java allows only with a display (CI runs the module under xvfb-run).
 */
public class TextModePropertyImportClassicEditorTest {

	/** The PR-OWL 2 vehicle example, read without opening Protégé. */
	private MultiEntityBayesianNetwork load() throws Exception {
		File file = new File(getClass().getResource("/VehicleIdentificationTBox/VehicleIdentificationTBox.owl").toURI());
		return (MultiEntityBayesianNetwork) OWLAPICompatiblePROWL2IO.newInstance().load(file);
	}

	@Before
	public void needsADisplay() {
		Assume.assumeFalse("needs a display (use xvfb-run)", GraphicsEnvironment.isHeadless());
	}

	@Test
	public void takesItsOwnPaneApartAndLeavesTheEditorAlone() throws Exception {
		MultiEntityBayesianNetwork mebn = load();
		SwingUtilities.invokeAndWait(() -> {
			MEBNNetworkWindow window = new MEBNNetworkWindow(mebn);
			OWLPropertyImportPanelBuilder builder = new OWLPropertyImportPanelBuilder();
			assertSame(builder, builder.buildPanel(mebn, (IMEBNMediator) window.getController()));
			assertTakenApart(builder, builder.getNewWindow(), window, builder.getBtnTabOptionOWLProperties(),
					builder.getBtnTabOptionDefinesUncertaintyOf());
			assertEachButtonShowsItsCard(builder.getNewWindow(), builder.getBtnTabOptionOWLProperties(),
					builder.getBtnTabOptionDefinesUncertaintyOf());
			// its own drawing takes the place of the pane's
			assertSame(builder.getJspGraph(), builder.getNewWindow().getGraphPanel().getBottomComponent());
			assertNotSame(window.getGraphPane(), builder.getGraphPane());
			assertEditorUntouched(window);
		});
	}

	/** Opening the plug-in's tab builds the pane again, taken apart the same way. */
	@Test
	public void openingTheTabBuildsThePaneAgain() throws Exception {
		MultiEntityBayesianNetwork mebn = load();
		SwingUtilities.invokeAndWait(() -> {
			MEBNNetworkWindow window = new MEBNNetworkWindow(mebn);
			OWLPropertyImportPanelBuilder builder = new OWLPropertyImportPanelBuilder();
			builder.buildPanel(mebn, (IMEBNMediator) window.getController());
			MEBNEditionPane before = builder.getNewWindow();
			openTab(builder);
			assertNotSame(before, builder.getNewWindow());
			assertEquals("the old pane is gone", 1, builder.getComponentCount());
			assertTakenApart(builder, builder.getNewWindow(), window, builder.getBtnTabOptionOWLProperties(),
					builder.getBtnTabOptionDefinesUncertaintyOf());
			assertEachButtonShowsItsCard(builder.getNewWindow(), builder.getBtnTabOptionOWLProperties(),
					builder.getBtnTabOptionDefinesUncertaintyOf());
			assertEditorUntouched(window);
		});
	}

	/** A model that didn't come from an ontology file gets no tab. */
	@Test
	public void noTabWithoutAnOntology() throws Exception {
		MultiEntityBayesianNetwork mebn = new MultiEntityBayesianNetwork("NoOntology");
		SwingUtilities.invokeAndWait(() -> assertNull(new OWLPropertyImportPanelBuilder().buildPanel(mebn,
				(IMEBNMediator) new MEBNNetworkWindow(mebn).getController())));
	}

	/**
	 * Checks everything a builder does to the pane it creates, through the same getters it uses.
	 * @param builder the built panel
	 * @param pane the pane the builder made for its own tab
	 * @param window the editor's window
	 * @param own the buttons the builder adds to the tab bar, in order, after the tree's button
	 */
	private static void assertTakenApart(JPanel builder, MEBNEditionPane pane, MEBNNetworkWindow window,
			JToggleButton... own) {
		assertNotSame("the builder makes a second pane", window.getMebnEditionPane(), pane);
		assertTrue("the pane is in the builder's tab", Arrays.asList(builder.getComponents()).contains(pane));

		// what it hides or removes
		assertFalse("the tool bar is hidden", pane.getJtbEdition().isVisible());
		assertFalse("the top panel is hidden", pane.getTopPanel().isVisible());
		// the builder also asks the tabs panel to remove the description, but the description now sits in a split
		// pane inside that panel, so it stays: pinned as it is today, not as the builder's comment means it
		assertTrue("the description stays",
				SwingUtilities.isDescendingFrom(pane.getDescriptionPane(), pane.getTabsPanel()));

		// what is left of the tab bar: the MTheory tree's button, then its own
		List<JToggleButton> expected = new ArrayList<JToggleButton>();
		expected.add(pane.getBtnTabOptionTree());
		expected.addAll(Arrays.asList(own));
		assertEquals(expected, tabButtons(pane));
		for (JToggleButton button : own) {
			assertTrue("one tab at a time: the button is in the group",
					Collections.list(pane.getGroupButtonsTabs().getElements()).contains(button));
		}
	}

	/** Each click shows one card, a different one for each button, and the tree's button brings the tree back. */
	private static void assertEachButtonShowsItsCard(MEBNEditionPane pane, JToggleButton... own) {
		pane.getBtnTabOptionTree().doClick();
		Component tree = shownCard(pane);
		List<Component> seen = new ArrayList<Component>();
		seen.add(tree);
		for (JToggleButton button : own) {
			button.doClick();
			Component card = shownCard(pane);
			assertFalse("a card of its own", seen.contains(card));
			seen.add(card);
			assertTrue(button.isSelected());
		}
		pane.getBtnTabOptionTree().doClick();
		assertSame(tree, shownCard(pane));
	}

	/** The editor the user started from keeps its tool bar, its description and its five tab buttons. */
	private static void assertEditorUntouched(MEBNNetworkWindow window) {
		MEBNEditionPane editor = window.getMebnEditionPane();
		assertTrue(editor.getJtbEdition().isVisible());
		assertTrue(editor.getTopPanel().isVisible());
		assertTrue(SwingUtilities.isDescendingFrom(editor.getDescriptionPane(), editor.getTabsPanel()));
		assertEquals(Arrays.asList(editor.getBtnTabOptionTree(), editor.getBtnTabOptionOVariable(),
				editor.getBtnTabOptionEntity(), editor.getBtnTabOptionEntityFinding(),
				editor.getBtnTabOptionNodeFinding()), tabButtons(editor));
	}

	/** The toggle buttons of the tab bar, in order. */
	private static List<JToggleButton> tabButtons(MEBNEditionPane pane) {
		List<JToggleButton> buttons = new ArrayList<JToggleButton>();
		for (Component child : pane.getJtbTabSelection().getComponents()) {
			if (child instanceof JToggleButton) {
				buttons.add((JToggleButton) child);
			}
		}
		return buttons;
	}

	/** The one visible card below the tab bar. */
	private static Component shownCard(MEBNEditionPane pane) {
		Component shown = null;
		for (Component card : pane.getJpTabSelected().getComponents()) {
			if (card.isVisible()) {
				assertNull("two cards at once", shown);
				shown = card;
			}
		}
		assertNotNull("no card", shown);
		return shown;
	}

	/** What the window tells a plug-in's tab when the user opens it (MEBNNetworkWindow). */
	private static void openTab(JPanel builder) {
		builder.firePropertyChange(IMEBNEditionPanelBuilder.MEBN_EDITION_PANEL_CHANGE_PROPERTY, 0, 1);
	}
}
