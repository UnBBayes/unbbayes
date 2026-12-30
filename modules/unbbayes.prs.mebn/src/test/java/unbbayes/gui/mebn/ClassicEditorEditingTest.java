package unbbayes.gui.mebn;

import java.util.Set;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNotSame;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.awt.GraphicsEnvironment;
import java.awt.event.InputEvent;
import java.awt.event.MouseEvent;
import java.awt.event.WindowEvent;
import java.util.ArrayList;
import java.util.List;

import javax.swing.SwingUtilities;
import javax.swing.text.BadLocationException;
import javax.swing.text.JTextComponent;

import org.junit.Assume;
import org.junit.Before;
import org.junit.Test;

import unbbayes.gui.mebn.finding.EntityFindingEditionPane;
import unbbayes.controller.mebn.IMEBNMediator;
import unbbayes.controller.mebn.MEBNController;
import unbbayes.gui.GraphAction;
import unbbayes.gui.mebn.cpt.CPTFrame;
import unbbayes.gui.mebn.cpt.CPTFrameFactory;
import unbbayes.gui.mebn.cpt.OpenTables;
import unbbayes.prs.Edge;
import unbbayes.prs.Node;
import unbbayes.prs.mebn.ContextNode;
import unbbayes.prs.mebn.InputNode;
import unbbayes.prs.mebn.MFrag;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.OrdinaryVariable;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.entity.ObjectEntity;
import unbbayes.prs.mebn.entity.ObjectEntityInstanceOrdereable;
import unbbayes.prs.mebn.exception.DuplicatedNameException;
import unbbayes.prs.mebn.exception.ReservedWordException;

/**
 * Building a model in the classic editor, with clicks on the canvas and calls to its controller (#2959). It was
 * written before the editing commands moved to {@code ModelController}, and passed on that code too: the split must
 * not change what the classic editor does. The window is never shown.
 */
public class ClassicEditorEditingTest {

	private MultiEntityBayesianNetwork mebn;
	private MEBNController controller;
	private MEBNGraphPane canvas;

	@Before
	public void openAnEmptyModel() throws Exception {
		Assume.assumeFalse("needs a display", GraphicsEnvironment.isHeadless());
		mebn = new MultiEntityBayesianNetwork("Shop");
		SwingUtilities.invokeAndWait(() -> {
			MEBNNetworkWindow window = new MEBNNetworkWindow(mebn);
			controller = (MEBNController) window.getController();
			canvas = (MEBNGraphPane) window.getGraphPane();
		});
	}

	/** Clicks the canvas with a tool chosen, as a user does to insert something. */
	private void click(GraphAction tool, int x, int y) {
		canvas.setAction(tool);
		canvas.mouseClicked(new MouseEvent(canvas, MouseEvent.MOUSE_CLICKED, 0, InputEvent.BUTTON1_DOWN_MASK, x, y, 1,
				false, MouseEvent.BUTTON1));
	}

	/** Clicks with a tool, then checks that the new node is drawn, selected and in the current MFrag. */
	private Node insert(GraphAction tool, int x, int y) {
		click(tool, x, y);
		Node node = controller.getSelectedNode();
		assertNotNull("a shape for " + node, canvas.getNodeUShape(node));
		assertTrue(canvas.getSelectedGroup().contains(node));
		assertEquals(x, node.getPosition().getX(), 0);
		assertEquals(y, node.getPosition().getY(), 0);
		assertTrue(mebn.getCurrentMFrag().getNodes().contains(node));
		assertEquals(node.getDescription(), controller.getMebnEditionPane().getDescriptionText());
		return node;
	}

	@Test
	public void clicksInsertNodesAndDeletingFreesTheirNames() throws Exception {
		SwingUtilities.invokeAndWait(() -> {
			click(GraphAction.CREATE_DOMAIN_MFRAG, 10, 10);
			MFrag mfrag = mebn.getCurrentMFrag();
			assertTrue(mebn.getNamesUsed().contains(mfrag.getName()));

			Node resident = insert(GraphAction.CREATE_RESIDENT_NODE, 100, 90);
			assertTrue(resident instanceof ResidentNode);
			assertSame(resident, controller.getResidentNodeActive());
			assertEquals("a new node is Boolean", 3, ((ResidentNode) resident).getPossibleValueLinkList().size());
			Node input = insert(GraphAction.CREATE_INPUT_NODE, 200, 90);
			assertTrue(input instanceof InputNode);
			assertSame(input, controller.getInputNodeActive());
			Node context = insert(GraphAction.CREATE_CONTEXT_NODE, 300, 90);
			assertTrue(context instanceof ContextNode);
			assertSame(context, controller.getContextNodeActive());
			Node variable = insert(GraphAction.CREATE_ORDINARYVARIABLE_NODE, 400, 90);
			assertTrue(variable instanceof OrdinaryVariable);

			Edge edge = new Edge(input, resident);
			assertTrue(canvas.insertEdge(edge));
			assertEquals(1, mfrag.getEdges().size());
			controller.deleteSelected(edge);
			assertEquals(0, mfrag.getEdges().size());

			// the name of a deleted node can be used again
			for (Node node : new Node[] {resident, input, context, variable}) {
				controller.deleteSelected(node);
				assertFalse(node.getName(), mfrag.getNodes().contains(node));
				assertFalse(node.getName(), mebn.getNamesUsed().contains(node.getName()));
			}
		});
	}

	/** The pasted node has its own condition: what is deleted, by a cut or later, doesn't reach it (#3580). */
	@Test
	public void aPastedConditionKeepsItsVariables() throws Exception {
		MultiEntityBayesianNetwork starTrek = unbbayes.io.mebn.UbfIO.getInstance().loadMebn(
				new java.io.File("../../examples/mebn/StarTrek/StarTrek.ubf"));
		SwingUtilities.invokeAndWait(() -> {
			MEBNNetworkWindow window = new MEBNNetworkWindow(starTrek);
			MEBNController classic = (MEBNController) window.getController();
			MFrag mfrag = starTrek.getDomainMFragList().stream()
					.filter(each -> each.getContextNodeList().stream().anyMatch(context -> !context.getVariableList().isEmpty()))
					.findFirst().get();
			classic.setCurrentMFrag(mfrag);
			MEBNGraphPane pane = (MEBNGraphPane) window.getGraphPane();
			pane.resetGraph();
			ContextNode original = mfrag.getContextNodeList().stream().filter(each -> !each.getVariableList().isEmpty())
					.findFirst().get();
			Set<OrdinaryVariable> variables = original.getVariableList();
			String label = original.getLabel();

			Node copy = pane.addClonedNode(original, 20, 30);
			assertNotSame(original.getFormulaTree(), ((ContextNode) copy).getFormulaTree());
			original.delete();
			assertEquals(variables, ((ContextNode) copy).getVariableList());

			// what a cut and paste does: the node is gone when it is pasted
			((ContextNode) copy).delete();
			Node pasted = pane.addClonedNode(copy, 20, 30);
			assertEquals(variables, ((ContextNode) pasted).getVariableList());
			((ContextNode) pasted).updateLabel();
			assertEquals(label, ((ContextNode) pasted).getLabel());
		});
	}

	/** Delete, Cut and the tree's menus: a no leaves the node, its shape and its MFrag where they are (#3245). */
	@Test
	public void deletingANodeThatAFormulaNamesAsksFirst() throws Exception {
		MultiEntityBayesianNetwork starTrek = unbbayes.io.mebn.UbfIO.getInstance().loadMebn(
				new java.io.File("../../examples/mebn/StarTrek/StarTrek.ubf"));
		SwingUtilities.invokeAndWait(() -> {
			try {
				List<String> asked = new ArrayList<String>();
				boolean[] answer = {false};
				MEBNNetworkWindow window = new MEBNNetworkWindow(starTrek);
				MEBNController classic = (MEBNController) window.getController();
				ResidentNode zone = starTrek.getDomainResidentNode("StarshipZone");
				MFrag data = zone.getMFrag();
				classic.setCurrentMFrag(data);
				MEBNGraphPane pane = new MEBNGraphPane(classic, new javax.swing.JViewport()) {
					@Override
					protected boolean confirmDeleting(String question) {
						asked.add(question);
						return answer[0];
					}
				};
				pane.resetGraph();
				pane.getNodeUShape(zone).setState(unbbayes.draw.UShape.STATE_SELECTED, null);
				pane.DeleteSelectedShape();
				pane.cutSelection();
				assertEquals(asked.toString(), 2, asked.size());
				assertTrue(asked.get(0), asked.get(0).contains("StarshipZone"));
				assertTrue(data.getResidentNodeList().contains(zone));
				assertNotNull("its shape stays", pane.getNodeUShape(zone));

				MTheoryTree tree = classic.getMebnEditionPane().getMTheoryTree();
				tree.confirm = question -> {
					asked.add(question);
					return answer[0];
				};
				chooseDelete(tree, "popupMFrag", data, 1);
				chooseDelete(tree, "popupNode", zone, 0);
				assertEquals(asked.toString(), 4, asked.size());
				assertTrue(starTrek.getDomainMFragList().contains(data));
				assertTrue(data.getResidentNodeList().contains(zone));

				// a variable that is an argument: the formulas of other MFrags lose it (#3323)
				OrdinaryVariable ship = zone.getOrdinaryVariableList().get(0);
				pane.getNodeUShape(ship).setState(unbbayes.draw.UShape.STATE_SELECTED, null);
				pane.DeleteSelectedShape();
				chooseDelete(tree, "popupNode", ship, 0);
				assertEquals(asked.toString(), 6, asked.size());
				assertTrue(asked.get(5), asked.get(5).contains("StarshipExistence_MFrag: ( StarshipZone(st) = z )"));
				assertEquals(1, zone.getOrdinaryVariableList().size());

				answer[0] = true;
				chooseDelete(tree, "popupNode", ship, 0);
				assertTrue(zone.getOrdinaryVariableList().isEmpty());
				assertTrue(starTrek.getMFragByName("StarshipExistence_MFrag").getContextNodeList().stream()
						.anyMatch(context -> context.getLabel().equals("( StarshipZone() = z )")));
				chooseDelete(tree, "popupNode", zone, 0);
				assertFalse(data.getResidentNodeList().contains(zone));
			} catch (Exception e) {
				throw new AssertionError(e);
			}
		});
	}

	/** The MFrag on the screen shows at once which of its input nodes have lost their node (#3384). */
	@Test
	public void deletingAnMFragEmptiesTheInputNodesOnTheScreen() throws Exception {
		MultiEntityBayesianNetwork starTrek = unbbayes.io.mebn.UbfIO.getInstance().loadMebn(
				new java.io.File("../../examples/mebn/StarTrek/StarTrek.ubf"));
		SwingUtilities.invokeAndWait(() -> {
			try {
				MEBNNetworkWindow window = new MEBNNetworkWindow(starTrek);
				MEBNController classic = (MEBNController) window.getController();
				MFrag starship = starTrek.getMFragByName("Starship_MFrag");
				MFrag danger = starTrek.getMFragByName("DangerToSelf_MFrag");
				InputNode species = danger.getInputNodeList().stream()
						.filter(input -> input.getLabel().startsWith("OperatorSpecies")).findFirst().get();
				classic.setCurrentMFrag(danger);
				MEBNGraphPane pane = (MEBNGraphPane) window.getGraphPane();
				assertEquals(species.getLabel(), pane.getNodeUShape(species).getLabel());
				MTheoryTree tree = classic.getMebnEditionPane().getMTheoryTree();
				List<String> asked = new ArrayList<String>();
				tree.confirm = question -> !asked.add(question);
				chooseDelete(tree, "popupMFrag", starship, 1);
				assertTrue(asked.toString(), asked.get(0).contains("- " + species.getName() + " in DangerToSelf_MFrag: OperatorSpecies"));
				assertTrue(starTrek.getDomainMFragList().contains(starship));
				tree.confirm = question -> true;
				chooseDelete(tree, "popupMFrag", starship, 1);
				assertEquals(danger, classic.getCurrentMFrag());
				assertNull(species.getInputInstanceOf());
				assertEquals(" ", pane.getNodeUShape(species).getLabel());
			} catch (Exception e) {
				throw new AssertionError(e);
			}
		});
	}

	/** The panel's button asks when formulas use the node, and works on the panel's node, also with nothing selected (#3406). */
	@Test
	public void takingAnArgumentOffInThePanelAsksFirst() throws Exception {
		for (boolean second : new boolean[] {false, true}) {
			MultiEntityBayesianNetwork starTrek = unbbayes.io.mebn.UbfIO.getInstance().loadMebn(
					new java.io.File("../../examples/mebn/StarTrek/StarTrek.ubf"));
			SwingUtilities.invokeAndWait(() -> {
				List<String> asked = new ArrayList<String>();
				boolean[] answer = {false};
				java.util.function.Predicate<String> confirm = question -> {
					asked.add(question);
					return answer[0];
				};
				MEBNController classic = (MEBNController) new MEBNNetworkWindow(starTrek).getController();
				ResidentNode zone = starTrek.getDomainResidentNode("StarshipZone");
				classic.setCurrentMFrag(zone.getMFrag());
				classic.selectNode(zone); // as a double click in the tree does: nothing is selected on the canvas
				assertNull(classic.getScreen().getGraphPane().getSelected());
				OrdinaryVariable ship = zone.getOrdinaryVariableList().get(0);
				ArgumentEditionPane first = classic.getMebnEditionPane().getEditArgumentsTab();
				ArgumentEditionPane2 other = new ArgumentEditionPane2(classic, zone);
				first.confirm = confirm;
				other.confirm = confirm;
				(second ? other.treeResident : first.treeResident).setOVariableSelected(ship);
				javax.swing.JButton remove = second ? other.btnDel : first.btnDel;
				remove.doClick(0);
				assertEquals(asked.toString(), 1, asked.size());
				assertTrue(asked.get(0), asked.get(0).contains("StarshipExistence_MFrag: ( StarshipZone(st) = z )"));
				assertEquals("a no leaves it", 1, zone.getOrdinaryVariableList().size());

				answer[0] = true;
				remove.doClick(0);
				assertTrue(zone.getOrdinaryVariableList().isEmpty());
				assertTrue(starTrek.getMFragByName("StarshipExistence_MFrag").getContextNodeList().stream()
						.anyMatch(context -> context.getLabel().equals("( StarshipZone() = z )")));
				assertTrue("the variable stays", zone.getMFrag().getOrdinaryVariableList().contains(ship));
			});
		}
	}

	/** Without a formula or input node that uses the node, there is nothing to ask. */
	@Test
	public void anArgumentThatNothingUsesGoesWithoutAQuestion() throws Exception {
		SwingUtilities.invokeAndWait(() -> {
			try {
				controller.insertDomainMFrag();
				ResidentNode node = (ResidentNode) insert(GraphAction.CREATE_RESIDENT_NODE, 100, 90);
				OrdinaryVariable argument = controller.addNewOrdinaryVariableInResident();
				ArgumentEditionPane panel = controller.getMebnEditionPane().getEditArgumentsTab();
				panel.confirm = question -> {
					throw new AssertionError(question);
				};
				panel.treeResident.setOVariableSelected(argument);
				panel.btnDel.doClick(0);
				assertTrue(node.getOrdinaryVariableList().isEmpty());
			} catch (Exception e) {
				throw new AssertionError(e);
			}
		});
	}

	/** Chooses <i>Delete</i> in a context menu of the tree, which can't open without a window on the screen. */
	private static void chooseDelete(MTheoryTree tree, String menu, Object element, int item) throws Exception {
		java.lang.reflect.Field selected = MTheoryTree.class.getDeclaredField("objectSelected");
		selected.setAccessible(true);
		selected.set(tree, element);
		java.lang.reflect.Field popup = MTheoryTree.class.getDeclaredField(menu);
		popup.setAccessible(true);
		((javax.swing.JMenuItem) ((javax.swing.JPopupMenu) popup.get(tree)).getComponent(item)).doClick(0);
	}

	@Test
	public void aCopyKeepsTheStatesAndTheArguments() throws Exception {
		SwingUtilities.invokeAndWait(() -> {
			try {
				controller.insertDomainMFrag();
				ResidentNode node = (ResidentNode) insert(GraphAction.CREATE_RESIDENT_NODE, 100, 90);
				OrdinaryVariable argument = controller.addNewOrdinaryVariableInResident();
				ResidentNode copy = (ResidentNode) canvas.addClonedNode(node, 30, 40);
				assertNotSame(node, copy);
				assertEquals(node.getName() + "_1", copy.getName());
				assertEquals(130, copy.getPosition().getX(), 0);
				assertEquals(130, copy.getPosition().getY(), 0);
				assertEquals(node.getPossibleValueLinkList(), copy.getPossibleValueLinkList());
				assertEquals(1, copy.getOrdinaryVariableList().size());
				assertSame("the argument is in the same MFrag", argument, copy.getOrdinaryVariableList().get(0));
				assertSame(copy, controller.getSelectedNode());
			} catch (Exception e) {
				throw new AssertionError(e);
			}
		});
	}

	/** A node's hash code is its name's: the window was lost by a rename, and then its close button did nothing (#2877). */
	@Test
	public void theTablesWindowStaysWithItsNodeThroughARename() throws Exception {
		SwingUtilities.invokeAndWait(() -> {
			try {
				CPTFrame[] made = new CPTFrame[1];
				controller.setLPDFrameFactory(new CPTFrameFactory() {
					@Override
					public CPTFrame buildCPTFrame(IMEBNMediator mediator, ResidentNode node) {
						return made[0] = new CPTFrame(mediator, node) {
							private static final long serialVersionUID = 1L;

							@Override
							protected void initComponents() {
								setFocusableWindowState(false); // a test never takes the keyboard
								super.initComponents();
							}
						};
					}
				});
				controller.insertDomainMFrag();
				ResidentNode node = (ResidentNode) insert(GraphAction.CREATE_RESIDENT_NODE, 100, 90);
				controller.openCPTDialog(node);
				controller.renameDomainResidentNode(node, "Risk");
				assertSame(made[0], controller.getCPTEditionFrame(node));
				made[0].dispatchEvent(new WindowEvent(made[0], WindowEvent.WINDOW_CLOSING));
				assertFalse(made[0].isDisplayable());
				assertNull(controller.getCPTEditionFrame(node));
			} catch (DuplicatedNameException | ReservedWordException e) {
				throw new AssertionError(e);
			}
		});
	}

	/** An open table gets the new name between what the user typed; one that can't be read is told, and keeps its text (#3253). */
	@Test
	public void renamingANodeReachesTheOpenTables() throws Exception {
		MultiEntityBayesianNetwork starTrek = unbbayes.io.mebn.UbfIO.getInstance().loadMebn(
				new java.io.File("../../examples/mebn/StarTrek/StarTrek.ubf"));
		SwingUtilities.invokeAndWait(() -> {
			try {
				MEBNController classic = (MEBNController) new MEBNNetworkWindow(starTrek).getController();
				List<String> told = new ArrayList<String>();
				classic.setWarn(told::add);
				classic.setLPDFrameFactory(new CPTFrameFactory() {
					@Override
					public CPTFrame buildCPTFrame(IMEBNMediator mediator, ResidentNode node) {
						return new CPTFrame(mediator, node) {
							private static final long serialVersionUID = 1L;

							@Override
							protected void initComponents() {
								setFocusableWindowState(false); // a test never takes the keyboard
								super.initComponents();
							}
						};
					}
				});
				ResidentNode species = starTrek.getDomainResidentNode("OperatorSpecies");
				ResidentNode cloak = starTrek.getDomainResidentNode("CloakMode");
				ResidentNode danger = starTrek.getDomainResidentNode("DangerToSelf");
				classic.openCPTDialog(cloak);
				classic.openCPTDialog(danger);
				JTextComponent typing = OpenTables.textIn(classic.getCPTEditionFrame(cloak).getContentPane());
				JTextComponent broken = OpenTables.textIn(classic.getCPTEditionFrame(danger).getContentPane());
				typing.getDocument().insertString(typing.getDocument().getLength(), "  \n ", null);
				broken.getDocument().insertString(0, "OperatorSpecies ", null);
				String typed = OpenTables.textOf(typing);
				String wrong = OpenTables.textOf(broken);

				classic.renameDomainResidentNode(species, "Kind");
				assertEquals(typed.replace("OperatorSpecies", "Kind"), OpenTables.textOf(typing));
				assertTrue(cloak.getTableFunction(), cloak.getTableFunction().contains("Kind"));
				assertEquals(wrong, OpenTables.textOf(broken));
				assertTrue("the model's own text can be read", danger.getTableFunction().contains("Kind"));
				assertEquals(told.toString(), 1, told.size());
				assertTrue(told.get(0), told.get(0).contains("- DangerToSelf in " + danger.getMFrag().getName()));
				assertFalse(told.get(0), told.get(0).contains("CloakMode"));

				typed = OpenTables.textOf(typing);
				classic.renameOrdinaryVariable(cloak.getMFrag().getOrdinaryVariableByName("st"), "ship");
				assertEquals("a variable's name too (#3472)", typed.replaceAll("\\bst\\b", "ship"), OpenTables.textOf(typing));
				assertTrue(cloak.getTableFunction(), cloak.getTableFunction().contains("any ship"));
				assertEquals("nothing to tell", 1, told.size());

				classic.closeAllCPTDialogs();
				classic.renameDomainResidentNode(species, "Species");
				assertEquals("nothing to tell", 1, told.size());
			} catch (DuplicatedNameException | ReservedWordException | BadLocationException e) {
				throw new AssertionError(e);
			}
		});
	}

	/** Steps that a program added without an order: the list says so, moving one sets it, and saving asks to check it (#3550). */
	@Test
	public void stepsWithoutAnOrderAreShownAndTold() throws Exception {
		MultiEntityBayesianNetwork starTrek = unbbayes.io.mebn.UbfIO.getInstance().loadMebn(
				new java.io.File("../../examples/mebn/StarTrek/StarTrek.ubf"));
		ObjectEntity steps = starTrek.getObjectEntityContainer().getObjectEntityByName("TimeStep");
		List<String> told = new ArrayList<String>();
		java.io.File folder = java.nio.file.Files.createTempDirectory("steps").toFile();
		try {
			SwingUtilities.invokeAndWait(() -> {
				try {
					MEBNController classic = (MEBNController) new MEBNNetworkWindow(starTrek).getController();
					classic.setWarn(told::add);
					EntityFindingEditionPane pane = new EntityFindingEditionPane(classic);
					pane.showEntityInstanceListPane(steps);
					assertEquals("[T0, T1, T2, T3] ordered", listOf(pane));
					starTrek.getObjectEntityContainer().addEntityInstance(steps.addInstance("Extra"));
					pane.showEntityInstanceListPane(steps);
					assertEquals("[T0, T1, T2, T3, Extra] These have no order yet.", listOf(pane));
					unbbayes.io.mebn.UbfIO.getInstance().save(new java.io.File(folder, "steps.ubf"), starTrek);
					classic.upEntityInstance((ObjectEntityInstanceOrdereable) steps.getInstanceByName("Extra"));
					pane.showEntityInstanceListPane(steps);
					assertEquals("[T0, T1, T2, Extra, T3] ordered", listOf(pane));
				} catch (Exception e) {
					throw new AssertionError(e);
				}
			});
			SwingUtilities.invokeAndWait(() -> { });
			assertEquals(told.toString(), 1, told.size());
			assertTrue(told.get(0), told.get(0).contains("TimeStep") && told.get(0).contains("T3, Extra"));
		} finally {
			for (java.io.File file : folder.listFiles()) {
				file.delete();
			}
			folder.delete();
		}
	}

	/** The names in the pane's list of entities, and what is written above it. */
	private static String listOf(java.awt.Container pane) {
		for (java.awt.Component part : pane.getComponents()) {
			if (part instanceof javax.swing.JScrollPane && ((javax.swing.JScrollPane) part).getViewport().getView() instanceof javax.swing.JList) {
				javax.swing.ListModel<?> list = ((javax.swing.JList<?>) ((javax.swing.JScrollPane) part).getViewport().getView()).getModel();
				if (list.getSize() == 0 || !(list.getElementAt(0) instanceof ObjectEntityInstanceOrdereable)) {
					continue; // the list of types
				}
				List<String> names = new ArrayList<String>();
				for (int i = 0; i < list.getSize(); i++) {
					names.add(((ObjectEntityInstanceOrdereable) list.getElementAt(i)).getName());
				}
				javax.swing.JViewport above = ((javax.swing.JScrollPane) part).getColumnHeader();
				String said = above == null || above.getView() == null ? "ordered" : ((javax.swing.JLabel) above.getView()).getText();
				return names + " " + said.replaceAll("<[^>]*>", "").replaceAll("yet\\..*", "yet.");
			}
			String found = part instanceof java.awt.Container ? listOf((java.awt.Container) part) : null;
			if (found != null) {
				return found;
			}
		}
		return null;
	}

	@Test
	public void renamingChecksTheNamesInUse() throws Exception {
		SwingUtilities.invokeAndWait(() -> {
			try {
				controller.insertDomainMFrag();
				MFrag first = mebn.getCurrentMFrag();
				controller.renameMFrag(first, "Orders");
				ResidentNode node = (ResidentNode) controller.insertResidentNode(100, 90);
				controller.renameDomainResidentNode(node, "IsLate");
				assertEquals("IsLate", node.getName());
				try {
					controller.renameDomainResidentNode(node, "Orders");
					fail("two things can't have one name");
				} catch (DuplicatedNameException expected) {
					assertEquals("IsLate", node.getName());
				}
				try {
					controller.renameMTheory("exists");
					fail("the knowledge base uses this word");
				} catch (ReservedWordException expected) {
					assertEquals("Shop", mebn.getName());
				}
				controller.renameMTheory("Store");
				assertTrue(mebn.getNamesUsed().contains("Store"));

				controller.insertDomainMFrag();
				MFrag second = mebn.getCurrentMFrag();
				controller.removeDomainMFrag(second);
				assertSame("the first MFrag is shown instead", first, mebn.getCurrentMFrag());
				controller.removeDomainMFrag(first);
				assertNull(mebn.getCurrentMFrag());
			} catch (Exception e) {
				throw new AssertionError(e);
			}
		});
	}

	@Test
	public void newVariablesHaveTheFirstTypeThatIsNotTheRoot() throws Exception {
		SwingUtilities.invokeAndWait(() -> {
			try {
				controller.insertDomainMFrag();
				ObjectEntity entity = controller.createObjectEntity();
				controller.renameObjectEntity(entity, "Order");
				assertEquals("Order", entity.getName());
				OrdinaryVariable variable = controller.insertOrdinaryVariable(50, 60);
				assertEquals(entity.getType(), variable.getValueType());
				controller.renameOrdinaryVariable(variable, "order1");
				assertEquals("order1", variable.getName());
				controller.createEntityIntance(entity, "O1");
				assertNotNull(mebn.getObjectEntityContainer().getEntityInstanceByName("O1"));
				controller.removeObjectEntity(entity);
				assertFalse(mebn.getNamesUsed().contains("Order"));
			} catch (Exception e) {
				throw new AssertionError(e);
			}
		});
	}
}
