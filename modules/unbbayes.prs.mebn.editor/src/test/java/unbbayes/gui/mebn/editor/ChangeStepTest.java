package unbbayes.gui.mebn.editor;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.awt.Color;
import java.awt.Component;
import java.awt.Container;
import java.awt.GraphicsEnvironment;
import java.awt.event.ActionEvent;
import java.awt.event.KeyEvent;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

import javax.swing.AbstractButton;
import javax.swing.JMenuItem;
import javax.swing.JTextArea;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;

import org.junit.Assume;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import unbbayes.gui.util.Shortcuts;
import unbbayes.io.mebn.UbfIO;
import unbbayes.prs.Node;
import unbbayes.prs.mebn.IdentityNode;
import unbbayes.prs.mebn.MFrag;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.OrdinaryVariable;
import unbbayes.prs.mebn.ResidentNode;

/** A change of a name, a description or a colour is one step of <i>Undo</i> and <i>Redo</i> (#4820). */
public class ChangeStepTest {

	private static final File EXAMPLES = new File("../unbbayes.prs.mebn/examples/mebn");

	@Rule
	public final TemporaryFolder folder = new TemporaryFolder();

	private MultiEntityBayesianNetwork model;
	private MEBNEditor editor;
	private final List<String> told = new ArrayList<>();

	private interface Step {
		void run() throws Exception;
	}

	@Before
	public void needsADisplay() {
		Assume.assumeFalse("needs a display", GraphicsEnvironment.isHeadless());
	}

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
		SwingUtilities.invokeAndWait(() -> { }); // what the step left for later
	}

	private void open(File file) throws Exception {
		model = new UbfIO().loadMebn(file);
		on(() -> {
			editor = new MEBNEditor(model, null, Locale.ENGLISH);
			editor.setSize(1280, 780);
			editor.setWarn(told::add); // a dialog would stay open for the tests that come after
		});
	}

	/** What a file has, and the names, descriptions, colours and tables of the objects. */
	private String content() throws Exception {
		File file = new File(folder.getRoot(), "same.ubf");
		new UbfIO().saveMebn(file, model);
		StringBuilder all = new StringBuilder(String.join("\n", Files.readAllLines(file.toPath(), StandardCharsets.UTF_8)));
		all.append('\n').append(NodeStepTest.facts(new File(folder.getRoot(), "same.owl")));
		all.append('\n').append(model.getName()).append(model.getDescription());
		for (MFrag mfrag : model.getDomainMFragList()) {
			all.append('\n').append(System.identityHashCode(mfrag)).append(mfrag.getName()).append(mfrag.getDescription());
			for (Node node : mfrag.getNodes()) {
				all.append('\n').append(System.identityHashCode(node)).append(node.getName()).append(node.getDescription())
						.append(node.getColor());
				if (node instanceof ResidentNode) {
					all.append(((ResidentNode) node).getTableFunction());
				}
			}
		}
		return all.toString();
	}

	/** Does a change that must be one step, takes it back and makes it again. */
	private void oneStep(Step change) throws Exception {
		String before = content();
		on(change);
		String after = content();
		assertFalse("nothing changed", before.equals(after));
		on(() -> editor.getCanvas().undo());
		assertEquals("undone", before, content());
		on(() -> editor.getCanvas().redo());
		assertEquals("redone", after, content());
	}

	private void rename(Object element, String name) {
		assertNull(editor.getModelTree().getCommands().rename(element, name));
	}

	private void describe(Object element, String text) {
		editor.getPartHost().describe(element, text);
		editor.getPartHost().described();
	}

	@Test(timeout = 600000)
	public void everyStepOnEveryExample() throws Exception {
		List<File> files = new ArrayList<>();
		for (File model : EXAMPLES.listFiles()) {
			Collections.addAll(files, model.listFiles((folder, name) -> name.endsWith(".ubf")));
		}
		Collections.sort(files);
		assertTrue(files.toString(), files.size() > 5);
		for (File file : files) {
			try {
				everyStep(file);
			} catch (Exception | AssertionError e) {
				throw new AssertionError(file.getName() + ": " + e, e);
			}
		}
	}

	private void everyStep(File file) throws Exception {
		open(file);
		String start = content();
		MFrag mfrag = model.getDomainMFragList().get(0);
		List<ResidentNode> residents = editor.getController().residents();
		List<OrdinaryVariable> variables = new ArrayList<>();
		model.getDomainMFragList().forEach(one -> variables.addAll(one.getOrdinaryVariableList()));

		oneStep(() -> editor.getPartHost().setColour(Collections.singletonList(residents.get(0)), Color.PINK));
		oneStep(() -> editor.getPartHost().setColour(new ArrayList<Node>(mfrag.getNodes()), Color.ORANGE));
		oneStep(() -> describe(residents.get(0), "what a node is"));
		oneStep(() -> describe(mfrag, "what an MFrag is"));
		oneStep(() -> describe(model, "what a model is"));
		// one node and one variable of each model: a rename saves the whole model twice, too slow for all of them
		ResidentNode named = mostUsed(residents);
		oneStep(() -> rename(named, named.getName() + "X"));
		OrdinaryVariable variable = variables.get(0);
		oneStep(() -> rename(variable, variable.getName() + "x"));
		oneStep(() -> rename(mfrag, mfrag.getName() + "X"));
		oneStep(() -> rename(model, model.getName() + "X"));

		String end = content();
		while (editor.getCanvas().canUndo()) {
			on(() -> editor.getCanvas().undo());
		}
		assertEquals("all undone", start, content());
		while (editor.getCanvas().canRedo()) {
			on(() -> editor.getCanvas().redo());
		}
		assertEquals("all redone", end, content());
	}

	/** The node that the most tables name: its rename has the most to take back. */
	private static ResidentNode mostUsed(List<ResidentNode> residents) {
		return Collections.max(residents, Comparator.comparingLong(node -> residents.stream()
				.filter(other -> other.getTableFunction() != null && other.getTableFunction().contains(node.getName()))
				.count()));
	}

	/** A description that's still being typed goes into the list before the step that comes after it. */
	@Test
	public void typingAndThenMovingAreTwoSteps() throws Exception {
		open(new File(EXAMPLES, "ServerRoom/ServerRoom.ubf"));
		MFrag mfrag = model.getDomainMFragList().get(0);
		on(() -> {
			editor.getModelTree().getCommands().open(mfrag);
			editor.getPartHost().describe(mfrag, "half a sent");
			for (java.awt.Component item : editor.getCanvas().menuOfEmptyPlace().getComponents()) {
				((JMenuItem) item).doClick();
			}
		});
		assertEquals("Undo nodes arranged", "Undo Arrange", editor.getCanvas().getUndoManager().getUndoPresentationName());
		on(() -> editor.getCanvas().undo());
		assertEquals("half a sent", mfrag.getDescription());
		assertEquals("Undo description of " + mfrag.getName(), editor.getCanvas().getUndoManager().getUndoPresentationName());
		on(() -> editor.getCanvas().undo());
		assertFalse("half a sent".equals(mfrag.getDescription()));
		assertFalse(editor.getCanvas().canUndo());
	}

	@Test
	public void theStepIsNamedFromTheFirstLetterAndNoOlderOfferStays() throws Exception {
		open(new File(EXAMPLES, "ServerRoom/ServerRoom.ubf"));
		MFrag mfrag = model.getDomainMFragList().get(0);
		ResidentNode node = mfrag.getResidentNodeList().get(0);
		on(() -> {
			editor.getModelTree().getCommands().open(node);
			editor.getPartHost().setColour(Collections.<Node>singletonList(node), Color.PINK);
		});
		assertEquals(1, offers((Container) find(editor, "statusLine")));
		String before = node.getDescription();
		on(() -> editor.getPartHost().describe(node, "a"));
		assertEquals("Undo description of " + node.getName(), editor.getCanvas().getUndoManager().getUndoPresentationName());
		assertEquals(0, offers((Container) find(editor, "statusLine")));
		on(() -> { // typed away again: no step
			editor.getPartHost().describe(node, "");
			editor.getPartHost().described();
		});
		assertEquals(before, node.getDescription());
		assertEquals("Undo colour of " + node.getName(), editor.getCanvas().getUndoManager().getUndoPresentationName());
		on(() -> editor.getCanvas().undo());
		assertFalse(editor.getCanvas().canUndo());
	}

	/** A step that came to nothing stays at the end of the list, unseen: a change without <i>Undo</i> still empties it. */
	@Test
	public void aDroppedStepDoesntKeepTheListFromEmptying() throws Exception {
		open(new File(EXAMPLES, "ServerRoom/ServerRoom.ubf"));
		MFrag mfrag = model.getDomainMFragList().get(0);
		on(() -> {
			editor.getPartHost().setColour(Collections.<Node>singletonList(mfrag.getResidentNodeList().get(0)), Color.PINK);
			editor.getPartHost().describe(mfrag, "a");
			editor.getPartHost().describe(mfrag, "");
			editor.getPartHost().described();
		});
		on(() -> editor.getCanvas().undo());
		on(() -> editor.getCanvas().redo());
		assertTrue(editor.getCanvas().canUndo());
		on(() -> editor.getController().insertDomainMFrag());
		assertFalse(editor.getCanvas().canUndo() || editor.getCanvas().canRedo());
	}

	@Test
	public void theKeysInTheFieldTakeBackTheTyping() throws Exception {
		open(new File(EXAMPLES, "ServerRoom/ServerRoom.ubf"));
		MFrag mfrag = model.getDomainMFragList().get(0);
		on(() -> editor.getModelTree().getCommands().open(mfrag));
		String before = EditorController.getDescription(mfrag);
		JTextArea field = (JTextArea) find(editor, "description");
		on(() -> field.insert("typed ", 0));
		on(() -> {
			KeyStroke undo = KeyStroke.getKeyStroke(KeyEvent.VK_Z, Shortcuts.menuMask());
			field.getActionMap().get(field.getInputMap().get(undo)).actionPerformed(new ActionEvent(field, 0, "undo"));
		});
		assertEquals(before, field.getText());
		assertEquals(before, EditorController.getDescription(mfrag));
	}

	/** A plug-in node has a panel of its own, which stays when the model changes: its field follows <i>Undo</i> too. */
	@Test
	public void undoShowsInTheFieldOfAPluginNode() throws Exception {
		open(new File(EXAMPLES, "ServerRoom/ServerRoom.ubf"));
		MFrag mfrag = model.getDomainMFragList().get(0);
		on(() -> {
			IdentityNode identity = new IdentityNode("Mirror", mfrag);
			mfrag.addResidentNode(identity);
			editor.getController().editedElsewhere();
		});
		ResidentNode node = mfrag.getResidentNodeList().get(mfrag.getResidentNodeList().size() - 1);
		on(() -> editor.getModelTree().getCommands().open(node));
		JTextArea field = (JTextArea) find(editor, "description");
		String before = field.getText();
		on(() -> field.insert("plug text", 0));
		on(() -> editor.getPartHost().described());
		on(() -> editor.getCanvas().undo());
		assertEquals(before, ((JTextArea) find(editor, "description")).getText());
	}

	private static Component find(Container parent, String name) {
		for (Component child : parent.getComponents()) {
			Component found = name.equals(child.getName()) ? child
					: child instanceof Container ? find((Container) child, name) : null;
			if (found != null) {
				return found;
			}
		}
		return null;
	}

	/** @return how many <i>Undo</i> buttons the status line shows */
	private static int offers(Container line) {
		int offers = 0;
		for (Component part : line.getComponents()) {
			if (part instanceof AbstractButton && part.isVisible() && "Undo".equals(((AbstractButton) part).getText())) {
				offers++;
			}
		}
		return offers;
	}

	/** What is typed in a table and can't be read yet keeps a name, after <i>Undo</i> as after a rename by hand. */
	@Test
	public void undoOfARenameSaysWhichTypedTextKeepsTheName() throws Exception {
		open(new File(EXAMPLES, "ServerRoom/ServerRoom.ubf"));
		List<ResidentNode> residents = editor.getController().residents();
		ResidentNode user = null, used = null;
		for (ResidentNode one : residents) {
			for (ResidentNode other : residents) {
				if (one != other && one.getTableFunction() != null && one.getTableFunction().contains(other.getName())) {
					user = one;
					used = other;
				}
			}
		}
		ResidentNode table = user, renamed = used;
		on(() -> rename(renamed, "Renamed"));
		on(() -> {
			editor.openTable(table);
			javax.swing.text.Document text = editor.getDock().getTable().getScript().getDocument();
			text.insertString(text.getLength(), "\nif any x have (Renamed = ", null);
		});
		told.clear();
		on(() -> editor.getCanvas().undo());
		assertEquals(told.toString(), 1, told.size());
		assertTrue(told.get(0), told.get(0).contains(table.getName()));
	}

	@Test
	public void aLongNameIsCutInTheMenuAndWholeInTheStatus() {
		ChangeStep step = new ChangeStep("rename of AVeryLongNameOfANode to AnotherVeryLongName", null, null, null, null, null);
		assertEquals(40, step.getPresentationName().length());
		assertTrue(step.getPresentationName().endsWith("\u2026"));
		assertTrue(step.getWholeName().endsWith("AnotherVeryLongName"));
	}
}
