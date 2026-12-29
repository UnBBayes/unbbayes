package unbbayes.gui.mebn;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotSame;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import java.awt.Component;
import java.awt.Container;
import java.io.File;
import java.util.ArrayList;
import java.util.List;

import javax.swing.JComboBox;
import javax.swing.JToggleButton;
import javax.swing.SwingUtilities;

import org.junit.Test;

import unbbayes.controller.mebn.IMEBNMediator;
import unbbayes.controller.mebn.MEBNController;
import unbbayes.gui.mebn.extension.editor.IMEBNEditionPanelBuilder;
import unbbayes.io.mebn.UbfIO;
import unbbayes.prs.mebn.MFrag;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.OrdinaryVariable;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.entity.ObjectEntity;
import unbbayes.prs.mebn.entity.ObjectEntityContainer;

/**
 * Pins what plug-ins do to the open MEBN editor through {@link IMEBNMediator#getMebnEditionPane()} (#2875), so
 * that the split of {@code MEBNController} (#2959) keeps it working.
 * <p>
 * SciCast's {@code TuuyiServerOptionPanelBuilder} is the one builder that changes the user's own pane, not a
 * second one. Its module is not in {@code modules/pom.xml}, so CI can't load the class: this test makes the
 * same calls, in the same order. The builders that make a second pane are tested in their own modules.
 * <p>
 * No window is shown.
 */
public class EditionPaneGettersForPluginsTest {

	/** The SciCast knowledge base turns three tabs off and goes to the tree; its undo turns them on again. */
	@Test
	public void aKnowledgeBaseCanTurnTheEntityAndFindingTabsOff() throws Exception {
		MultiEntityBayesianNetwork mebn = new MultiEntityBayesianNetwork("Tabs");
		SwingUtilities.invokeAndWait(() -> {
			MEBNNetworkWindow window = new MEBNNetworkWindow(mebn);
			IMEBNMediator mediator = (IMEBNMediator) window.getController();
			MEBNEditionPane pane = mediator.getMebnEditionPane();
			assertSame("the mediator gives the pane on screen", window.getMebnEditionPane(), pane);
			Component tree = shownCard(pane);
			pane.getBtnTabOptionEntity().doClick();
			assertNotSame(tree, shownCard(pane));

			// TuuyiServerOptionPanelBuilder.setKB, doCommand
			JToggleButton[] off = { pane.getBtnTabOptionEntity(), pane.getBtnTabOptionEntityFinding(),
					pane.getBtnTabOptionNodeFinding() };
			for (JToggleButton button : off) {
				button.setEnabled(false);
			}
			pane.getBtnTabOptionTree().doClick();
			assertSame("the click shows the MTheory tree", tree, shownCard(pane));
			for (JToggleButton button : off) {
				assertTrue("the getter gives the button in the bar",
						SwingUtilities.isDescendingFrom(button, pane.getJtbTabSelection()));
				button.doClick();
				assertSame("a disabled tab doesn't open", tree, shownCard(pane));
			}

			// undoCommand
			for (JToggleButton button : off) {
				button.setEnabled(true);
				button.doClick();
				assertNotSame("the tab opens again", tree, shownCard(pane));
			}
		});
	}

	/**
	 * What the drop of an ontology property (PR-OWL 2) and the panels of a decision or utility node (MEDG) do with
	 * the resident node: open its arguments and its tab, name it, and add it to the tree.
	 */
	@Test
	public void aPluginCanOpenTheTabsOfAResidentNode() throws Exception {
		MultiEntityBayesianNetwork mebn = (MultiEntityBayesianNetwork) UbfIO.getInstance()
				.load(new File("../../examples/mebn/StarTrek/StarTrek.ubf"));
		SwingUtilities.invokeAndWait(() -> {
			MEBNNetworkWindow window = new MEBNNetworkWindow(mebn);
			IMEBNMediator mediator = (IMEBNMediator) window.getController();
			MEBNEditionPane pane = mediator.getMebnEditionPane();
			ResidentNode node = mebn.getDomainResidentNode("HarmPotential");
			mediator.setCurrentMFrag(node.getMFrag());
			Component tree = shownCard(pane);

			pane.setEditArgumentsTabActive(node);
			Component arguments = shownCard(pane);
			assertTrue(arguments instanceof ArgumentEditionPane);
			pane.setResidentNodeTabActive(node);
			assertTrue(shownCard(pane) instanceof ResidentNodePane);
			pane.setArgumentTabActive();
			assertNotSame(arguments, shownCard(pane));
			pane.setResidentBarActive();
			pane.setTxtNameResident(node.getName());
			pane.setDescriptionText("A description", DescriptionPane.DESCRIPTION_PANE_RESIDENT);
			assertEquals("A description", pane.getDescriptionPane().getDescriptionText());
			pane.getMTheoryTree().addNode(node.getMFrag(), node);

			pane.getBtnTabOptionTree().doClick();
			assertSame(tree, shownCard(pane));
			assertFalse("nothing was shown on screen", window.isShowing());
		});
	}

	/**
	 * What {@code HMLP_Console} does as it turns an HMLP theory into a model, after the resident node calls above.
	 * Its module isn't in {@code modules/pom.xml} either, so this makes the same calls.
	 */
	@Test
	public void hmlpCanFillTheEditorWithAModel() throws Exception {
		MultiEntityBayesianNetwork mebn = new MultiEntityBayesianNetwork("Converted");
		SwingUtilities.invokeAndWait(() -> {
			MEBNNetworkWindow window = new MEBNNetworkWindow(mebn);
			MEBNController controller = window.getMebnEditionPane().getMebnController();
			MEBNEditionPane pane = controller.getMebnEditionPane();
			assertSame("the pane gives the window's controller", window.getController(), controller);
			Component tree = shownCard(pane);
			int[] changes = { 0 };
			pane.addPropertyChangeListener(IMEBNEditionPanelBuilder.MEBN_EDITION_PANEL_CHANGE_PROPERTY,
					change -> changes[0]++);
			try {
				controller.insertDomainMFrag();
				MFrag mfrag = controller.getCurrentMFrag();
				ObjectEntityContainer entities = mebn.getObjectEntityContainer();
				ObjectEntity starship = entities.createObjectEntity("Starship",
						(ObjectEntity) entities.getRootObjectEntity());
				assertFalse("the bar doesn't know the new type yet", typesInBar(pane).contains(starship.getType()));
				pane.getToolBarOVariable().updateListOfTypes();
				assertTrue("the bar offers the new type", typesInBar(pane).contains(starship.getType()));
				pane.firePropertyChange(IMEBNEditionPanelBuilder.MEBN_EDITION_PANEL_CHANGE_PROPERTY, true, false);
				assertEquals("plug-in tabs hear of the change", 1, changes[0]);

				OrdinaryVariable variable = controller.insertOrdinaryVariable(1, 1);
				assertSame(mfrag, variable.getMFrag());
				assertNotSame("a new node opens its own tab", tree, shownCard(pane));
				assertSame(window, pane.getNetworkWindow());
				pane.getNetworkWindow().getGraphPane().update();
				assertSame("the drawing has the new node", variable,
						window.getGraphPane().getNodeUShape(variable).getNode());
				pane.setMTheoryTreeActive();
				assertSame(tree, shownCard(pane));
			} catch (Exception e) {
				throw new AssertionError(e);
			}
		});
	}

	/** The types the ordinary variable's bar offers. */
	private static List<Object> typesInBar(MEBNEditionPane pane) {
		List<Object> types = new ArrayList<Object>();
		collectItems(pane.getToolBarOVariable(), types);
		return types;
	}

	private static void collectItems(Container parent, List<Object> items) {
		for (Component child : parent.getComponents()) {
			if (child instanceof JComboBox) {
				JComboBox<?> box = (JComboBox<?>) child;
				for (int i = 0; i < box.getItemCount(); i++) {
					items.add(box.getItemAt(i));
				}
			} else if (child instanceof Container) {
				collectItems((Container) child, items);
			}
		}
	}

	/** The one visible card below the tab bar. */
	private static Component shownCard(MEBNEditionPane pane) {
		Component shown = null;
		for (Component card : pane.getJpTabSelected().getComponents()) {
			if (card.isVisible()) {
				assertEquals("two cards at once", null, shown);
				shown = card;
			}
		}
		assertTrue("no card", shown != null);
		return shown;
	}
}
