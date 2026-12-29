package unbbayes.gui.mebn.auxiliary;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.awt.Component;
import java.awt.Container;
import java.awt.GraphicsEnvironment;
import java.awt.event.KeyEvent;
import java.awt.event.KeyListener;
import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;

import javax.swing.JTextField;
import javax.swing.SwingUtilities;

import org.junit.Assume;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import unbbayes.controller.mebn.MEBNController;
import unbbayes.gui.mebn.ArgumentEditionPane;
import unbbayes.gui.mebn.EntityEditionPane;
import unbbayes.gui.mebn.MEBNNetworkWindow;
import unbbayes.io.mebn.UbfIO;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.OrdinaryVariable;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.entity.ObjectEntity;

/** The classic editor doesn't take a name that starts with a digit: the saved file couldn't be opened again (#3243). */
public class NameRuleTest {

	@Rule
	public TemporaryFolder folder = new TemporaryFolder();

	@Test
	public void onlyADigitAtTheStartIsNew() {
		for (String name : new String[] { "", "a", "a1", "_1", "Abc_9" }) {
			assertTrue(name, NameRule.PATTERN.matcher(name).matches());
		}
		for (String name : new String[] { "1", "9abc", "0_", "a b", "a-b", "\u00e1", " a" }) {
			assertFalse(name, NameRule.PATTERN.matcher(name).matches());
		}
	}

	/** Why the rule is there, and that a name it takes opens again. */
	@Test
	public void aDigitAtTheStartCannotBeOpened() throws Exception {
		File example = new File("../../examples/mebn/StarTrek/StarTrek.ubf");
		File saved = new File(folder.getRoot().getCanonicalFile(), "Saved.ubf");
		for (String name : new String[] { "a1abc", "_1abc", "1abc" }) {
			MultiEntityBayesianNetwork model = UbfIO.getInstance().loadMebn(example);
			model.getDomainResidentNode("StarshipZone").setName(name);
			UbfIO.getInstance().saveMebn(saved, model);
			boolean opens;
			try {
				opens = UbfIO.getInstance().loadMebn(saved).getDomainResidentNode(name) != null;
			} catch (Exception e) {
				opens = false;
			}
			if (NameRule.PATTERN.matcher(name).matches()) {
				assertTrue(name, opens);
			}
		}
	}

	/** Types a name with a digit at the start into every field that names something, and presses Enter. */
	@Test
	public void theEditorRefusesItEverywhere() throws Exception {
		Assume.assumeFalse("needs a display", GraphicsEnvironment.isHeadless());
		List<String> shown = new ArrayList<String>();
		BiConsumer<Component, String[]> before = NameRule.setDialog((parent, texts) -> shown.add(texts[0]));
		try {
			SwingUtilities.invokeAndWait(() -> {
				try {
					typeEverywhere(shown);
				} catch (Exception e) {
					throw new AssertionError(e);
				}
			});
		} finally {
			NameRule.setDialog(before);
		}
	}

	/** An entity can't have the name of an MFrag: the pane says so, and the entity keeps its name (#3596). */
	@Test
	public void theEntityPaneRefusesTheNameOfAnMFrag() throws Exception {
		Assume.assumeFalse(GraphicsEnvironment.isHeadless());
		List<String> shown = new ArrayList<String>();
		BiConsumer<Component, String[]> before = NameRule.setDialog((parent, texts) -> shown.add(texts[0]));
		try {
			SwingUtilities.invokeAndWait(() -> {
				try {
					MultiEntityBayesianNetwork mebn = new MultiEntityBayesianNetwork("Shop");
					MEBNController controller = (MEBNController) new MEBNNetworkWindow(mebn).getController();
					controller.insertDomainMFrag();
					controller.renameMFrag(mebn.getCurrentMFrag(), "Vehicle");
					ObjectEntity entity = controller.createObjectEntity();
					String name = entity.getName();
					EntityEditionPane pane = new EntityEditionPane(controller);
					pane.getJTreeEntities().expandRow(0);
					pane.getJTreeEntities().setSelectionRow(1);
					for (JTextField field : fields(pane, new ArrayList<JTextField>())) {
						if (field.getKeyListeners().length > 0) {
							assertEquals(name, field.getText());
							field.setText("Vehicle");
							for (KeyListener listener : field.getKeyListeners()) {
								listener.keyPressed(new KeyEvent(field, KeyEvent.KEY_PRESSED, 0, 0, KeyEvent.VK_ENTER, '\n'));
							}
						}
					}
					assertEquals(shown.toString(), 1, shown.size());
					assertEquals(name, entity.getName());
					assertEquals(1, mebn.getObjectEntityContainer().getListEntity().stream().filter(one -> one == entity).count());
				} catch (Exception e) {
					throw new AssertionError(e);
				}
			});
		} finally {
			NameRule.setDialog(before);
		}
	}

	private void typeEverywhere(List<String> shown) throws Exception {
		MultiEntityBayesianNetwork mebn = new MultiEntityBayesianNetwork("Shop");
		MEBNController controller = (MEBNController) new MEBNNetworkWindow(mebn).getController();
		controller.insertDomainMFrag();
		controller.renameMFrag(mebn.getCurrentMFrag(), "Orders");
		ObjectEntity entity = controller.createObjectEntity();
		controller.renameObjectEntity(entity, "Order");
		ResidentNode node = (ResidentNode) controller.insertResidentNode(100, 90);
		controller.renameDomainResidentNode(node, "IsLate");
		OrdinaryVariable variable = controller.insertOrdinaryVariable(50, 60);
		controller.renameOrdinaryVariable(variable, "order1");

		// the tool bars of the model, the MFrag, the resident node and the variable are all there, one of them on top
		controller.selectNode(variable);
		controller.selectNode(node);
		refusedInAll(controller.getMebnEditionPane().getNodeSelectedToolBar(), 4, shown);
		refusedInAll(new ArgumentEditionPane(controller, node), 1, shown);
		refusedInAll(new EntityEditionPane(controller), 1, shown);

		assertEquals("Shop", mebn.getName());
		assertEquals("Orders", mebn.getCurrentMFrag().getName());
		assertEquals("IsLate", node.getName());
		assertEquals("order1", variable.getName());
		assertEquals("Order", entity.getName());
	}

	/** Types into every field that can be typed into, all of which are for names. */
	private void refusedInAll(Container pane, int expected, List<String> shown) {
		int typed = 0;
		for (JTextField field : fields(pane, new ArrayList<JTextField>())) {
			if (field.getKeyListeners().length > 0) {
				type(field, shown);
				typed++;
			}
		}
		assertEquals("fields for names in " + pane.getClass(), expected, typed);
	}

	private void type(JTextField field, List<String> shown) {
		shown.clear();
		field.setText("1abc");
		KeyEvent enter = new KeyEvent(field, KeyEvent.KEY_PRESSED, 0, 0, KeyEvent.VK_ENTER, '\n');
		for (KeyListener listener : field.getKeyListeners()) {
			listener.keyPressed(enter);
			listener.keyReleased(enter);
		}
		assertEquals(shown.toString(), 1, shown.size());
		assertTrue(shown.get(0), shown.get(0).contains("d\u00edgito") || shown.get(0).contains("digit"));
	}

	private static List<JTextField> fields(Container container, List<JTextField> found) {
		for (Component component : container.getComponents()) {
			if (component instanceof JTextField) {
				found.add((JTextField) component);
			} else if (component instanceof Container) {
				fields((Container) component, found);
			}
		}
		return found;
	}
}
