package unbbayes.gui.mebn.editor;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import java.awt.event.MouseEvent;
import java.awt.event.InputEvent;
import java.awt.Component;
import java.awt.GraphicsEnvironment;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.TreeSet;

import javax.swing.AbstractButton;
import javax.swing.SwingUtilities;
import javax.xml.parsers.DocumentBuilderFactory;

import org.junit.Assume;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;
import org.w3c.dom.Element;
import org.w3c.dom.Node;

import unbbayes.controller.mebn.ModelController;
import unbbayes.io.mebn.UbfIO;
import unbbayes.prs.bn.numeric.NumericType;
import unbbayes.prs.mebn.MFrag;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.NodeNumber;
import unbbayes.prs.mebn.RandomVariableFinding;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.entity.Entity;
import unbbayes.prs.mebn.entity.NumberEntity;
import unbbayes.prs.mebn.entity.ObjectEntity;
import unbbayes.prs.mebn.entity.ObjectEntityInstance;
import unbbayes.prs.mebn.entity.StateLink;

/** Each change of a number is one step of <i>Undo</i> and <i>Redo</i>, which brings everything back (#4151). */
public class NodeStepTest {

	private static final File SERVER_ROOM = new File("../unbbayes.prs.mebn/examples/mebn/ServerRoom/ServerRoom.ubf");
	private static final String UNIFORM = "lpd2 uniform(0, 50)";

	@Rule
	public final TemporaryFolder folder = new TemporaryFolder();

	private MultiEntityBayesianNetwork model;
	private MEBNEditor editor;
	private ModelController commands;
	private ResidentNode reading, cooling;
	private int files;

	private interface Step {
		void run() throws Exception;
	}

	@Before
	public void openTheServerRoom() throws Exception {
		Assume.assumeFalse("needs a display", GraphicsEnvironment.isHeadless());
		open(Locale.ENGLISH);
	}

	private void open(Locale language) throws Exception {
		model = new UbfIO().loadMebn(SERVER_ROOM);
		on(() -> {
			editor = new MEBNEditor(model, null, language);
			editor.setSize(1280, 780);
		});
		commands = editor.getController().getModelController();
		reading = node("Reading");
		cooling = node("Cooling");
		on(() -> {
			observe(reading, "S1", NumberEntity.of(28.4));
			observe(reading, "S2", NumberEntity.of(120));
			observe(cooling, "R1", state(cooling, "broken"));
			editor.getController().editedElsewhere();
		});
		assertFalse(editor.getCanvas().canUndo());
	}

	/** Runs a step on the interface thread, and then what it left for later. */
	private static void on(Step step) throws Exception {
		Throwable[] failed = new Throwable[1];
		SwingUtilities.invokeAndWait(() -> {
			try {
				step.run();
			} catch (Exception | Error e) {
				failed[0] = e;
			}
		});
		if (failed[0] instanceof Error) {
			throw (Error) failed[0];
		}
		if (failed[0] != null) {
			throw (Exception) failed[0];
		}
		SwingUtilities.invokeAndWait(() -> { });
	}

	private ResidentNode node(String name) {
		for (MFrag mfrag : model.getDomainMFragList()) {
			for (ResidentNode node : mfrag.getResidentNodeList()) {
				if (node.getName().equals(name)) {
					return node;
				}
			}
		}
		throw new AssertionError(name);
	}

	private static Entity state(ResidentNode node, String name) {
		return node.getPossibleValueByName(name).getState();
	}

	/** Adds an observation about an entity, which is made if the model doesn't have it. */
	private void observe(ResidentNode node, String entity, Entity value) throws Exception {
		commands.addFinding(node, new ObjectEntityInstance[] {entity(node, entity)}, value);
	}

	private ObjectEntityInstance entity(ResidentNode node, String name) throws Exception {
		ObjectEntity type = model.getObjectEntityContainer().getObjectEntityByType(node.getOrdinaryVariableList().get(0).getValueType());
		ObjectEntityInstance known = model.getObjectEntityContainer().getEntityInstanceByName(name);
		if (known == null) {
			assertNull(new Entities(commands, new Words(Locale.ENGLISH)).addEntity(type, name));
			known = model.getObjectEntityContainer().getEntityInstanceByName(name);
		}
		return known;
	}

	/** Both files that the model is saved in, and what a file doesn't have: the observations and what the states know. */
	private String content() throws Exception {
		File file = new File(folder.getRoot(), "same.ubf"); // the name is in the file
		new UbfIO().saveMebn(file, model);
		StringBuilder all = new StringBuilder();
		all.append(String.join("\n", Files.readAllLines(file.toPath(), StandardCharsets.UTF_8)))
				.append("\n").append(facts(new File(folder.getRoot(), "same.owl")));
		for (MFrag mfrag : model.getDomainMFragList()) {
			for (ResidentNode node : mfrag.getResidentNodeList()) {
				all.append("\n").append(node).append(" ").append(node.getNumber()).append(node.isNumberWithoutType()).append(node.getTypeOfStates());
				for (StateLink link : node.getPossibleValueLinkList()) {
					all.append(" ").append(System.identityHashCode(link)).append(link.getState()).append(link.isGloballyExclusive())
							.append(link.getState().isPossibleValueOf(node));
				}
				for (RandomVariableFinding observation : node.getRandomVariableFindingList()) {
					all.append(" ").append(observation).append(System.identityHashCode(observation));
				}
				all.append("\n").append(node.getTableFunction());
			}
		}
		return all.toString();
	}

	/** What an .owl file says, one fact a line. Its writer doesn't always nest and order the same facts in the same way. */
	static String facts(File owl) throws Exception {
		TreeSet<String> facts = new TreeSet<String>();
		for (Element thing : children(DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(owl).getDocumentElement())) {
			read(thing, facts);
		}
		assertTrue(facts.size() + " facts", facts.size() > 300);
		return String.join("\n", facts);
	}

	/** @return the name of the thing; for one without a name, what the file says about it */
	private static String read(Element thing, Set<String> facts) {
		String name = (thing.getAttribute("rdf:ID") + thing.getAttribute("rdf:about")).replace("#", "");
		Set<String> about = new TreeSet<String>();
		if (!thing.getTagName().equals("rdf:Description")) {
			about.add("is a " + thing.getTagName());
		}
		for (Element property : children(thing)) {
			List<Element> values = children(property);
			if (values.isEmpty()) {
				about.add(property.getTagName() + " " + property.getAttribute("rdf:resource").replace("#", "") + property.getTextContent());
			}
			for (Element value : values) {
				about.add(property.getTagName() + " " + read(value, facts));
			}
		}
		if (name.isEmpty()) {
			return about.toString();
		}
		for (String fact : about) {
			facts.add(name + " " + fact);
		}
		return name;
	}

	private static List<Element> children(Element parent) {
		List<Element> children = new ArrayList<Element>();
		for (Node child = parent.getFirstChild(); child != null; child = child.getNextSibling()) {
			if (child instanceof Element) {
				children.add((Element) child);
			}
		}
		return children;
	}

	private boolean change(ResidentNode node, String step, Runnable change) {
		return editor.getPartHost().editNode(node, step, null, change, step + " done.");
	}

	private String said() {
		return editor.getStatus().getText();
	}

	/** Changes a node, and compares the model before and after with the one that Undo and Redo give, twice. */
	private void undoes(ResidentNode node, String step, Runnable change) throws Exception {
		String[] before = {null}, after = {null};
		on(() -> before[0] = content());
		on(() -> assertTrue(change(node, step, change)));
		on(() -> after[0] = content());
		assertNotEquals(step + " changes something", before[0], after[0]);
		for (int i = 0; i < 2; i++) {
			on(() -> {
				assertTrue(step, editor.getCanvas().canUndo());
				editor.getCanvas().undo();
				assertEquals("Undone: " + step + ".", said());
			});
			on(() -> assertEquals("after undoing " + step, before[0], content()));
			on(() -> {
				assertTrue("still there after the editor has read the model", editor.getCanvas().canRedo());
				editor.getCanvas().redo();
				assertEquals(step + " done.", said());
			});
			on(() -> assertEquals("after redoing " + step, after[0], content()));
		}
	}

	private static NodeNumber number(double low, double high, String unit, int steps, Double... ends) {
		return new NodeNumber(NumericType.real(low, high).withUnit(unit), steps, Arrays.asList(ends));
	}

	/** Every change that the design lists, on top of each other; then all of them are taken back. */
	@Test
	public void everyChangeOfANumberIsOneStep() throws Exception {
		String[] first = {null};
		on(() -> first[0] = content());
		undoes(reading, "limits", () -> commands.makeNumber(reading, number(-50, 100, "\u00b0C", 32))); // 120 goes
		assertEquals(1, reading.getRandomVariableFindingList().size());
		undoes(reading, "no limit", () -> commands.makeNumber(reading, number(-50, Double.POSITIVE_INFINITY, "\u00b0C", 32)));
		undoes(reading, "unit", () -> commands.makeNumber(reading, number(-50, 100, "K", 32)));
		undoes(reading, "steps", () -> commands.makeNumber(reading, number(-50, 100, "K", 128)));
		undoes(reading, "ends of steps", () -> commands.makeNumber(reading, number(-50, 100, "K", 128, 30.0, 45.5)));
		undoes(reading, "distribution", () -> reading.setTableFunction(UNIFORM));
		undoes(reading, "whole numbers", () -> commands.makeNumber(reading, new NodeNumber(NumericType.whole(0, 40)))); // 28.4 goes
		assertEquals(0, reading.getRandomVariableFindingList().size());
		undoes(reading, "observation", () -> commands.addFinding(reading,
				new ObjectEntityInstance[] {model.getObjectEntityContainer().getEntityInstanceByName("S1")}, NumberEntity.of(30)));
		undoes(reading, "no observation", () -> reading.getRandomVariableFindingList().clear());
		undoes(reading, "states", () -> commands.makeNodeWithStates(reading));
		undoes(reading, "true or false", () -> new NodeEdits(commands, new Entities(commands, new Words(Locale.ENGLISH)),
				new Words(Locale.ENGLISH)).setValues(reading, NodeEdits.Values.TRUE_FALSE, null));
		on(() -> {
			while (editor.getCanvas().canUndo()) {
				editor.getCanvas().undo();
			}
		});
		on(() -> assertEquals("all of them", first[0], content()));
	}

	/** The states, their marks, the table and the observation of a node come back when it was a number for a while. */
	@Test
	public void aNodeWithStatesBecomesANumberAndBack() throws Exception {
		on(() -> cooling.getPossibleValueLinkList().get(0).setGloballyExclusive(true));
		undoes(cooling, "number", () -> {
			commands.makeNumber(cooling, number(0, 100, "", 32));
			cooling.setTableFunction(UNIFORM);
		});
		assertEquals(0, cooling.getRandomVariableFindingList().size());
		ResidentNode location = node("Location"); // its values are the entities of a type
		undoes(location, "number too", () -> commands.makeNumber(location, number(0, 100, "", 32)));
	}

	/** A number that the file doesn't explain, because only the .owl was there. */
	@Test
	public void aNumberWithoutItsTypeIsOneAgain() throws Exception {
		on(() -> {
			reading.setNumber(null);
			reading.setNumberWithoutType(true);
		});
		undoes(reading, "type", () -> commands.makeNumber(reading, number(0, 200, "\u00b0C", 32)));
		on(() -> {
			editor.getCanvas().undo();
			assertTrue(reading.isNumberWithoutType());
		});
	}

	@Test
	public void applyingTheTableOfANumberIsAStep() throws Exception {
		String table = reading.getTableFunction();
		on(() -> editor.openTable(reading));
		on(() -> {
			script().setScript(UNIFORM);
			assertTrue(editor.getDock().getTable().apply());
			assertEquals("The distribution of Reading(s) is in the model now.", said());
		});
		on(() -> {
			editor.getCanvas().undo();
			assertEquals("Undone: distribution of Reading.", said());
			assertEquals(table, reading.getTableFunction());
			assertEquals("the table shows it", table, script().getScript());
			assertFalse(editor.hasTypedInTables());
		});
		on(() -> {
			script().setScript("lpd2 uniform(0, 7)"); // typed after Undo, and not applied
			editor.getCanvas().redo();
			assertEquals(UNIFORM, script().getScript());
		});
		on(() -> {
			editor.getCanvas().undo();
			assertEquals("what was typed isn't lost", "lpd2 uniform(0, 7)", script().getScript());
			assertEquals(table, reading.getTableFunction());
		});
	}

	/** The change writes another table while the old one is open with text that isn't in the model. */
	@Test
	public void textThatWasNotAppliedComesBackToo() throws Exception {
		on(() -> editor.openTable(cooling));
		on(() -> {
			script().setScript("[ broken = 0.5, works = 0.5 ]");
			change(cooling, "number", () -> {
				commands.makeNumber(cooling, number(0, 100, "", 32));
				cooling.setTableFunction(UNIFORM);
			});
			assertEquals("the new table shows", UNIFORM, script().getScript());
		});
		on(() -> editor.getDock().close());
		assertNull("nothing is lost by closing it", editor.getDock().getTable());
		on(() -> {
			editor.getCanvas().undo();
			assertSame("the table opens again", cooling, editor.getDock().getTable().getNode());
			assertEquals("[ broken = 0.5, works = 0.5 ]", script().getScript());
			assertTrue(editor.hasTypedInTables());
		});
	}

	/** The step is the only one that has a typed text, and the user stays with the text of another table, so it can't be shown yet. */
	@Test
	public void typedTextIsKeptWhenAnotherTableStaysOpen() throws Exception {
		on(() -> editor.openTable(cooling));
		on(() -> {
			script().setScript("[ broken = 0.5, works = 0.5 ]");
			change(cooling, "number", () -> {
				commands.makeNumber(cooling, number(0, 100, "", 32));
				cooling.setTableFunction(UNIFORM);
			});
		});
		on(() -> editor.openTable(reading));
		on(() -> {
			script().setScript("lpd2 uniform(0, 7)");
			editor.setAskAboutTable((node, problem) -> TableDock.Typed.CANCEL);
			editor.getCanvas().undo();
			assertSame("the user stays here", reading, editor.getDock().getTable().getNode());
			editor.getCanvas().redo();
			editor.setAskAboutTable((node, problem) -> TableDock.Typed.DISCARD);
			editor.getCanvas().undo();
			assertSame(cooling, editor.getDock().getTable().getNode());
			assertEquals("[ broken = 0.5, works = 0.5 ]", script().getScript());
		});
	}

	/** Other limits don't touch the table, so what is typed there meanwhile stays. */
	@Test
	public void aStepThatKeepsTheTableKeepsWhatIsTyped() throws Exception {
		on(() -> editor.openTable(reading));
		on(() -> {
			change(reading, "limits", () -> commands.makeNumber(reading, number(0, 200, "", 32)));
			script().setScript(UNIFORM);
			editor.getCanvas().undo();
		});
		on(() -> assertEquals(UNIFORM, script().getScript()));
	}

	@Test
	public void anObservationOfANumberCanBeTakenBack() throws Exception {
		String[] before = {null};
		on(() -> before[0] = content());
		on(() -> editor.getEvidenceCommands().remove(reading.getRandomVariableFindingList().get(0)));
		on(() -> {
			assertEquals(1, reading.getRandomVariableFindingList().size());
			assertTrue(said(), said().startsWith("Removed "));
			editor.getCanvas().undo();
			assertEquals("Undone: observation of Reading.", said());
		});
		on(() -> assertEquals(before[0], content()));
	}

	@Test
	public void aNewObservationOfANumberIsAStep() throws Exception {
		List<ObjectEntityInstance> sensor = new ArrayList<ObjectEntityInstance>();
		on(() -> sensor.add(entity(reading, "S3")));
		on(() -> assertNull(editor.getEvidenceCommands().add(reading, sensor, NumberEntity.of(21))));
		on(() -> {
			assertEquals(3, reading.getRandomVariableFindingList().size());
			assertTrue(said(), said().startsWith("Added "));
			editor.getCanvas().undo();
			assertEquals(2, reading.getRandomVariableFindingList().size());
			editor.getCanvas().redo();
			assertEquals(3, reading.getRandomVariableFindingList().size());
			assertTrue(said(), said().startsWith("Added "));
			editor.getCanvas().undo();
			List<ObjectEntityInstance> first = Collections.singletonList(entity(reading, "S1"));
			assertFalse("a second value isn't added", editor.getEvidenceCommands().add(reading, first, NumberEntity.of(99)) == null);
			assertEquals(2, reading.getRandomVariableFindingList().size());
			assertTrue("so Redo is still there", editor.getCanvas().canRedo());
		});
	}

	/** The steps of nodes stay while the user looks at another MFrag, and Undo shows the node again. */
	@Test
	public void undoShowsTheMFragOfTheNode() throws Exception {
		on(() -> editor.getModelTree().getCommands().open(reading.getMFrag()));
		on(() -> change(reading, "limits", () -> commands.makeNumber(reading, number(0, 200, "", 32))));
		on(() -> editor.getModelTree().getCommands().open(cooling.getMFrag()));
		on(() -> {
			assertTrue(editor.getCanvas().canUndo());
			editor.getCanvas().undo();
		});
		assertSame(reading.getMFrag(), editor.getController().getCurrentMFrag());
	}

	/** Places and changes of nodes are in one list, and each step comes back from another MFrag too. */
	@Test
	public void arrangingAndChangingShareTheList() throws Exception {
		on(() -> editor.getModelTree().getCommands().open(reading.getMFrag()));
		NodeNumber number = reading.getNumber();
		on(() -> change(reading, "limits", () -> commands.makeNumber(reading, number(0, 200, "", 32))));
		on(() -> editor.getCanvas().arrange());
		on(() -> {
			editor.getCanvas().undo();
			assertNotEquals("only the places", number, reading.getNumber());
			editor.getCanvas().redo();
		});
		on(() -> editor.getModelTree().getCommands().open(cooling.getMFrag()));
		on(() -> {
			editor.getCanvas().undo(); // the places of the other MFrag
			assertEquals("it is shown", reading.getMFrag(), editor.getController().getCurrentMFrag());
			assertNotEquals(number, reading.getNumber());
			editor.getCanvas().undo();
			assertEquals(number, reading.getNumber());
			assertFalse(editor.getCanvas().canUndo());
			editor.getCanvas().redo();
			assertNotEquals(number, reading.getNumber());
			assertTrue(editor.getCanvas().canRedo());
		});
	}

	/** The status line's <i>Undo</i> would take back the move, not the change that it names, so it goes (#4917). */
	@Test
	public void aMoveWithdrawsTheOfferOfAChange() throws Exception {
		on(() -> editor.getModelTree().getCommands().open(reading.getMFrag()));
		List<Step> moves = new ArrayList<Step>(Arrays.asList(() -> {
			Component shape = editor.getCanvas().getNodeUShape(reading);
			int x = shape.getWidth() / 2, y = shape.getHeight() / 2;
			mouse(shape, MouseEvent.MOUSE_PRESSED, x, y);
			mouse(shape, MouseEvent.MOUSE_DRAGGED, x + 40, y + 60);
			mouse(shape, MouseEvent.MOUSE_RELEASED, x, y);
		}, () -> editor.getCanvas().arrange()));
		int bins = 32;
		for (Step move : moves) {
			int more = bins *= 2;
			on(() -> change(reading, "steps", () -> commands.makeNumber(reading, number(0, 200, "", more))));
			assertTrue(offers());
			on(move);
			assertEquals(move == moves.get(0) ? "steps done." : "Nodes arranged.", said());
			assertEquals("only Arrange offers its own", move != moves.get(0), offers());
		}
	}

	private boolean offers() {
		return Arrays.stream(editor.getStatus().getComponents())
				.anyMatch(part -> part instanceof AbstractButton && part.isVisible() && "Undo".equals(((AbstractButton) part).getText()));
	}

	private static void mouse(Component at, int what, int x, int y) {
		at.dispatchEvent(new MouseEvent(at, what, 0, InputEvent.BUTTON1_DOWN_MASK, x, y, 1, false, MouseEvent.BUTTON1));
	}

	/** A change that isn't a step ends the list, and the offer in the status line with it. */
	@Test
	public void anotherChangeEndsTheList() throws Exception {
		List<Step> others = new ArrayList<Step>(Arrays.asList(
				() -> editor.getModelTree().getCommands().addNode(Part.RESIDENT, cooling.getMFrag()),
				() -> editor.getEvidenceCommands().remove(cooling.getRandomVariableFindingList().get(0)),
				() -> editor.getController().insertDomainMFrag(),
				() -> editor.getController().deleteMFrag(cooling.getMFrag())));
		for (Step other : others) {
			on(() -> change(reading, "steps", () -> commands.makeNumber(reading,
					new NodeNumber(reading.getNumber().getType(), reading.getNumber().getWantedBins() + 1, Collections.<Double>emptyList()))));
			on(() -> assertTrue(editor.getCanvas().canUndo()));
			on(other);
			on(() -> assertFalse(editor.getCanvas().canUndo() || editor.getCanvas().canRedo()));
		}
	}

	@Test
	public void nothingIsAStepWhenNothingChangedOrTheUserSaysNo() throws Exception {
		on(() -> {
			assertTrue(change(reading, "limits", () -> commands.makeNumber(reading, reading.getNumber())));
			assertFalse(editor.getCanvas().canUndo());
			editor.setConfirm(question -> false);
			assertFalse(editor.getPartHost().editNode(reading, "limits", new Ask("Change Reading?", "Change", "Keep"),
					() -> commands.makeNumber(reading, number(0, 1, "", 32)), null));
			assertFalse(editor.getCanvas().canUndo());
		});
		on(() -> change(reading, "limits", () -> commands.makeNumber(reading, number(0, 200, "", 32))));
		on(() -> {
			editor.setEditingPaused(true);
			assertFalse("while a question is answered", editor.getCanvas().canUndo());
			assertFalse(change(reading, "unit", () -> commands.makeNumber(reading, number(0, 200, "K", 32))));
			editor.setEditingPaused(false);
			assertTrue(editor.getCanvas().canUndo());
		});
	}

	@Test
	public void itSpeaksPortuguese() throws Exception {
		open(new Locale("pt"));
		on(() -> editor.getEvidenceCommands().remove(reading.getRandomVariableFindingList().get(0)));
		on(() -> {
			editor.getCanvas().undo();
			assertEquals("Desfeito: observa\u00e7\u00e3o de Reading.", said());
		});
	}

	private ScriptText script() {
		return editor.getDock().getTable().getScript();
	}
}
