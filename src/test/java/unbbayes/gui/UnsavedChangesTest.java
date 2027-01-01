package unbbayes.gui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assume.assumeFalse;

import java.awt.Component;
import java.awt.Container;
import java.awt.GraphicsEnvironment;
import java.awt.Window;
import java.awt.event.KeyEvent;
import java.awt.event.WindowEvent;
import java.io.File;
import java.util.Arrays;
import java.util.Collections;
import javax.swing.AbstractButton;
import javax.swing.JTable;
import javax.swing.JTextField;
import unbbayes.prs.Edge;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.bn.numeric.NumericEdit;
import unbbayes.prs.bn.numeric.NumericParser;
import unbbayes.prs.bn.numeric.NumericPart;
import unbbayes.prs.bn.numeric.NumericType;
import unbbayes.prs.bn.numeric.ParentTypes;
import java.util.ArrayList;
import java.util.List;
import java.util.ResourceBundle;
import java.util.concurrent.Callable;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;

import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JDialog;
import javax.swing.JFileChooser;
import javax.swing.JFrame;
import javax.swing.JOptionPane;
import javax.swing.JTextArea;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;

import org.junit.After;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import unbbayes.controller.CompilationThread;
import unbbayes.controller.MainController;
import unbbayes.gui.resources.GuiResources;
import unbbayes.gui.resources.GuiResources_pt;
import unbbayes.io.NetIO;
import unbbayes.prs.Node;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.TreeVariable;
import unbbayes.util.extension.UnBBayesModule;

/**
 * Closing a network and quitting ask about unsaved changes (#2908), driven in-process with the real windows and questions.
 * Needs a display; run it with the window-placement agent, so that the windows stay off the main screen.
 */
public class UnsavedChangesTest {

	/** Ends a test that waits for a window (#5119). */
	@org.junit.Rule
	public final WindowTimeLimit windowLimit = new WindowTimeLimit();

	private static final ResourceBundle TEXT = unbbayes.util.ResourceController.newInstance()
			.getBundle(GuiResources.class.getName());

	@Rule
	public TemporaryFolder folder = new TemporaryFolder();

	private UnBBayesFrame frame;

	@Before
	public void setUp() throws Exception {
		assumeFalse("needs a display", GraphicsEnvironment.isHeadless());
		SwingUtilities.invokeAndWait(() -> {
			frame = new MainController().getScreen();
			frame.setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE); // closing must not end the test's JVM
		});
	}

	@After
	public void tearDown() throws Exception {
		SwingUtilities.invokeAndWait(() -> {
			for (Window window : Window.getWindows()) {
				if (window instanceof JDialog) {
					window.dispose(); // ends a modal window that a failed test left open
				}
			}
			if (frame != null) {
				frame.dispose();
			}
		});
	}

	// ---- helpers

	private static <T> T onEdt(Callable<T> work) throws Exception {
		FutureTask<T> task = new FutureTask<T>(work);
		SwingUtilities.invokeLater(task);
		return task.get(60, TimeUnit.SECONDS);
	}

	/** Opens a copy of asia.net from the test's folder. */
	private NetworkWindow open(String name) throws Exception {
		File file = new File(folder.getRoot(), name);
		java.nio.file.Files.copy(getClass().getResourceAsStream("/testCases/asia.net"), file.toPath());
		return onEdt(() -> {
			NetworkWindow window = new NetworkWindow((ProbabilisticNetwork) new NetIO().load(file));
			window.setFile(file);
			frame.addWindow(window);
			window.setVisible(true);
			return window;
		});
	}

	private static void change(NetworkWindow window) throws Exception {
		onEdt(() -> {
			window.getNet().getNodeAt(0).setDescription("changed here");
			return null;
		});
	}

	private static String savedDescription(File file) throws Exception {
		return ((ProbabilisticNetwork) new NetIO().load(file)).getNodeAt(0).getDescription();
	}

	private static <T extends Component> List<T> all(Container in, Class<T> type, List<T> found) {
		for (Component c : in.getComponents()) {
			if (type.isInstance(c)) {
				found.add(type.cast(c));
			}
			if (c instanceof Container) {
				all((Container) c, type, found);
			}
		}
		return found;
	}

	/** Waits for a dialog with this title that holds such a component. */
	private static JDialog dialog(Class<? extends Component> holding) throws Exception {
		for (int i = 0; i < 400; i++) {
			JDialog found = onEdt(() -> {
				for (Window window : Window.getWindows()) {
					if (window instanceof JDialog && window.isShowing()
							&& !all(window, holding, new ArrayList<>()).isEmpty()) {
						return (JDialog) window;
					}
				}
				return null;
			});
			if (found != null) {
				return found;
			}
			Thread.sleep(25);
		}
		throw new AssertionError("no dialog with " + holding.getSimpleName());
	}

	private static JDialog question(String key) throws Exception {
		JDialog dialog = dialog(JOptionPane.class);
		assertEquals(message(dialog), TEXT.getString(key), dialog.getTitle());
		return dialog;
	}

	private static JDialog quitQuestion() throws Exception {
		return quitQuestion(JCheckBox.class);
	}

	private static JDialog quitQuestion(Class<? extends Component> holding) throws Exception {
		JDialog dialog = dialog(holding);
		assertTrue(dialog.getClass().getName(), dialog instanceof QuitDialog);
		return dialog;
	}

	private static void press(JDialog dialog, String key) throws Exception {
		SwingUtilities.invokeAndWait(() -> {
			for (JButton button : all(dialog, JButton.class, new ArrayList<>())) {
				if (TEXT.getString(key).equals(button.getText())) {
					button.doClick(0);
					return;
				}
			}
			throw new AssertionError("no button " + TEXT.getString(key));
		});
		for (int i = 0; i < 200 && onEdt(dialog::isShowing); i++) { // one question at a time
			Thread.sleep(10);
		}
	}

	private static void choose(File file) throws Exception {
		JDialog dialog = dialog(JFileChooser.class);
		SwingUtilities.invokeAndWait(() -> {
			JFileChooser chooser = all(dialog, JFileChooser.class, new ArrayList<>()).get(0);
			if (file == null) {
				chooser.cancelSelection();
			} else {
				chooser.setSelectedFile(file);
				chooser.approveSelection();
			}
		});
	}

	/** Closes the window as its close button does, without waiting for the question. */
	private static FutureTask<Boolean> close(NetworkWindow window) {
		FutureTask<Boolean> closing = new FutureTask<Boolean>(() -> {
			window.doDefaultCloseAction();
			return window.isClosed();
		});
		SwingUtilities.invokeLater(closing);
		return closing;
	}

	private FutureTask<Boolean> quit() {
		FutureTask<Boolean> quitting = new FutureTask<Boolean>(() -> frame.confirmQuit());
		SwingUtilities.invokeLater(quitting);
		return quitting;
	}

	private static boolean result(FutureTask<Boolean> task) throws Exception {
		return task.get(30, TimeUnit.SECONDS);
	}

	/** Saving to this file fails: its folder is gone. */
	private static File unwritable(File folderOfTest) {
		return new File(new File(folderOfTest, "gone"), "taken.net");
	}

	private static List<String> messages(JDialog quit) throws Exception {
		return onEdt(() -> {
			List<String> ret = new ArrayList<String>();
			for (JTextArea area : all(quit, JTextArea.class, new ArrayList<>())) {
				ret.add(area.getText());
			}
			return ret;
		});
	}

	// ---- closing one window

	@Test(timeout = 120000)
	public void anUnchangedNetworkClosesWithoutAQuestion() throws Exception {
		assertTrue(result(close(open("a.net"))));
	}

	/** A window of evidence that no file has, which can be saved, or can't, or whose save is cancelled (#5022). */
	private static class EvidenceWindow extends NetworkWindow {
		private static final long serialVersionUID = 1L;

		boolean canSave = true, cancels = false, saved = false;

		EvidenceWindow() {
			super(new ProbabilisticNetwork("evidence"));
		}

		@Override
		public boolean hasUnsavedEvidence() {
			return !saved;
		}

		@Override
		public boolean canSaveEvidence() {
			return canSave;
		}

		@Override
		public boolean saveEvidence() {
			return saved = !cancels;
		}
	}

	private EvidenceWindow evidence() throws Exception {
		return onEdt(() -> {
			EvidenceWindow made = new EvidenceWindow();
			frame.addWindow(made);
			made.setVisible(true);
			return made;
		});
	}

	@Test(timeout = 120000)
	public void observationsThatNoFileHasAreAskedAboutAndReallySaved() throws Exception {
		EvidenceWindow window = evidence();
		FutureTask<Boolean> closing = close(window);
		press(question("closeEvidenceTitle"), "closeCancel");
		assertFalse(result(closing));
		assertFalse(window.saved);
		closing = close(window);
		press(question("closeEvidenceTitle"), "closeSaveEvidence");
		assertTrue(result(closing));
		assertTrue(window.saved);
	}

	/** A triplestore can't save observations, so the question doesn't offer to (#5022). */
	@Test(timeout = 120000)
	public void observationsThatCannotBeSavedAreAskedAboutWithoutASaveButton() throws Exception {
		EvidenceWindow window = evidence();
		window.canSave = false;
		FutureTask<Boolean> closing = close(window);
		JDialog question = question("closeEvidenceNoSaveTitle");
		assertEquals(2, (int) onEdt(() -> all(question, JOptionPane.class, new ArrayList<>()).get(0).getOptions().length));
		press(question, "closeCancel");
		assertFalse(result(closing));
		closing = close(window);
		press(question("closeEvidenceNoSaveTitle"), "closeAnyway");
		assertTrue(result(closing));
		assertFalse(window.saved);
	}

	@Test(timeout = 120000)
	public void notSavingTheModelStillAsksAboutTheEvidence() throws Exception {
		EvidenceWindow window = evidence();
		onEdt(() -> {
			ProbabilisticNode node = new ProbabilisticNode();
			node.setName("A");
			node.appendState("yes");
			window.getNet().addNode(node);
			return null;
		});
		FutureTask<Boolean> closing = close(window);
		press(question("closeQuestionTitle"), "closeDontSave");
		press(question("closeEvidenceTitle"), "closeCancel");
		assertFalse(result(closing));
		assertFalse(window.saved);
	}

	@Test(timeout = 120000)
	public void quittingListsTheEvidenceAndSavesIt() throws Exception {
		EvidenceWindow window = evidence();
		FutureTask<Boolean> quitting = quit();
		JDialog question = quitQuestion();
		assertEquals(Arrays.asList(TEXT.getString("quitEvidence")), messages(question));
		press(question, "quitSaveAndQuit");
		assertTrue(result(quitting));
		assertTrue(window.saved);
	}

	@Test(timeout = 120000)
	public void uncheckedEvidenceIsNotSavedWhenQuitting() throws Exception {
		EvidenceWindow window = evidence();
		FutureTask<Boolean> quitting = quit();
		JDialog question = quitQuestion();
		SwingUtilities.invokeAndWait(() -> all(question, JCheckBox.class, new ArrayList<>()).get(0).doClick(0));
		press(question, "quitWithoutSaving");
		assertTrue(result(quitting));
		assertFalse(window.saved);
	}

	@Test(timeout = 120000)
	public void aCancelledSaveOfEvidenceBringsTheQuitListBack() throws Exception {
		EvidenceWindow window = evidence();
		window.cancels = true;
		FutureTask<Boolean> quitting = quit();
		press(quitQuestion(), "quitSaveAndQuit");
		JDialog again = quitQuestion();
		assertEquals(Arrays.asList(TEXT.getString("quitNotSaved")), messages(again));
		press(again, "quitKeepWorking");
		assertFalse(result(quitting));
	}

	@Test(timeout = 120000)
	public void saveWritesTheChangesAndCloses() throws Exception {
		NetworkWindow window = open("a.net");
		change(window);
		FutureTask<Boolean> closing = close(window);
		JDialog question = question("closeQuestionTitle");
		assertEquals("Save changes to a.net?",
				onEdt(() -> all(question, JOptionPane.class, new ArrayList<>()).get(0).getMessage()));
		press(question, "closeSave");
		assertTrue(result(closing));
		assertEquals("changed here", savedDescription(window.getFile()));
	}

	@Test(timeout = 120000)
	public void dontSaveClosesAndLeavesTheFile() throws Exception {
		NetworkWindow window = open("a.net");
		change(window);
		FutureTask<Boolean> closing = close(window);
		press(question("closeQuestionTitle"), "closeDontSave");
		assertTrue(result(closing));
		assertFalse("changed here".equals(savedDescription(window.getFile())));
	}

	@Test(timeout = 120000)
	public void cancelKeepsTheWindowAndTheChanges() throws Exception {
		NetworkWindow window = open("a.net");
		change(window);
		FutureTask<Boolean> closing = close(window);
		press(question("closeQuestionTitle"), "closeCancel");
		assertFalse(result(closing));
		assertTrue(onEdt(window::hasUnsavedChanges));
		assertFalse("changed here".equals(savedDescription(window.getFile())));
	}

	@Test(timeout = 120000)
	public void aSaveThatFailsKeepsTheWindow() throws Exception {
		NetworkWindow window = open("a.net");
		change(window);
		File taken = unwritable(folder.getRoot());
		onEdt(() -> {
			window.setFile(taken);
			return null;
		});
		FutureTask<Boolean> closing = close(window);
		press(question("closeQuestionTitle"), "closeSave");
		JDialog error = question("error");
		SwingUtilities.invokeAndWait(error::dispose);
		assertFalse(result(closing));
		assertTrue(onEdt(window::hasUnsavedChanges));
	}

	/** A new network has no file: Save asks for one, and cancelling that keeps the window. */
	@Test(timeout = 120000)
	public void aNewNetworkAsksForItsFile() throws Exception {
		NetworkWindow window = onEdt(() -> {
			NetworkWindow created = new NetworkWindow(new ProbabilisticNetwork("New BN"));
			frame.addWindow(created);
			created.setVisible(true);
			return created;
		});
		assertFalse("an empty new network has nothing to lose", onEdt(window::hasUnsavedChanges));
		onEdt(() -> window.getNetworkController().insertProbabilisticNode(100, 100));
		FutureTask<Boolean> closing = close(window);
		press(question("closeQuestionTitle"), "closeSave");
		choose(null);
		assertFalse(result(closing));
		assertNull(window.getFile());

		File file = new File(folder.getRoot(), "new.net");
		closing = close(window);
		press(question("closeQuestionTitle"), "closeSave");
		choose(file);
		assertTrue(result(closing));
		assertEquals(1, ((ProbabilisticNetwork) new NetIO().load(file)).getNodeCount());
	}

	/** The NET format has no size for one node: the question says so instead of calling it saved. */
	@Test(timeout = 120000)
	public void saysWhatTheFormatCannotKeep() throws Exception {
		NetworkWindow window = open("a.net");
		onEdt(() -> {
			Node node = window.getNet().getNodeAt(0);
			node.setSize(node.getWidth() + 60, node.getHeight() + 30);
			return null;
		});
		FutureTask<Boolean> closing = close(window);
		press(question("closeQuestionTitle"), "closeSave");
		JDialog again = question("closeQuestionTitle");
		String message = String.valueOf(onEdt(() -> all(again, JOptionPane.class, new ArrayList<>()).get(0).getMessage()));
		assertTrue(message, message.startsWith("a.net doesn't have all your changes.")
				&& message.contains("can't keep: the size of nodes"));
		press(again, "closeSaveAs"); // XML-BIF has the size
		choose(new File(folder.getRoot(), "a.xml"));
		assertTrue(result(closing));
	}

	@Test(timeout = 60000)
	public void notesAreKeptInNetAndToldForXmlWithoutAChange() throws Exception {
		savesNotes(false);
	}

	@Test(timeout = 60000)
	public void notesAreKeptInNetAndToldForXmlAfterAChange() throws Exception {
		savesNotes(true);
	}

	/** Notes of an ordinary, a decision and a utility node and of the network, saved through the window (#5079). */
	private void savesNotes(boolean changed) throws Exception {
		File original = new File(folder.getRoot(), "n.net");
		ProbabilisticNetwork net = (ProbabilisticNetwork) new NetIO().load(
				new File(getClass().getResource("/testCases/asia.net").toURI()));
		unbbayes.prs.id.DecisionNode decision = new unbbayes.prs.id.DecisionNode();
		decision.setName("Act");
		decision.appendState("go");
		net.addNode(decision);
		unbbayes.prs.id.UtilityNode utility = new unbbayes.prs.id.UtilityNode();
		utility.setName("Value");
		net.addNode(utility);
		net.getNodeAt(0).setExplanationDescription("of a chance node");
		decision.setExplanationDescription("of a decision");
		utility.setExplanationDescription("of a utility");
		net.addProperty(NetIO.NOTES, "of the network");
		new NetIO().save(original, net);

		NetworkWindow window = onEdt(() -> {
			NetworkWindow opened = new NetworkWindow((ProbabilisticNetwork) new NetIO().load(original));
			opened.setFile(original);
			frame.addWindow(opened);
			opened.setVisible(true);
			return opened;
		});
		if (changed) {
			change(window);
		}
		File kept = new File(folder.getRoot(), "kept.net");
		save(true);
		choose(kept);
		saved();
		ProbabilisticNetwork again = (ProbabilisticNetwork) new NetIO().load(kept);
		assertEquals("of a chance node", again.getNodeAt(0).getExplanationDescription());
		assertEquals("of a decision", again.getNode("Act").getExplanationDescription());
		assertEquals("of a utility", again.getNode("Value").getExplanationDescription());
		assertEquals("of the network", again.getProperty(NetIO.NOTES));
		assertFalse(onEdt(window::hasUnsavedChanges));

		save(true);
		choose(new File(folder.getRoot(), "n.xml"));
		saved();
		assertTrue("told", onEdt(() -> all(window, javax.swing.JLabel.class, new ArrayList<>()).stream()
				.anyMatch(label -> label.isShowing() && String.valueOf(label.getText()).startsWith("This format doesn't keep notes."))));
		FutureTask<Boolean> closing = close(window);
		JDialog question = question("closeQuestionTitle");
		String message = String.valueOf(onEdt(() -> all(question, JOptionPane.class, new ArrayList<>()).get(0).getMessage()));
		assertTrue(message, message.contains("notes"));
		press(question, "closeAnyway");
		assertTrue(result(closing));
	}

	/** The table with all cases of a number is a window of its own, but Save there is for its network, with what is typed (#2804). */
	@Test(timeout = 60000)
	public void saveInTheTableOfCasesSavesTheNetwork() throws Exception {
		NetworkWindow window = open("a.net");
		onEdt(() -> {
			ProbabilisticNetwork net = (ProbabilisticNetwork) window.getNet();
			Node above = net.getNodeAt(0);
			ProbabilisticNode number = new ProbabilisticNode();
			number.setName("Warmth");
			number.appendState("a");
			number.getProbabilityFunction().addVariable(number);
			net.addNode(number);
			net.addEdge(new Edge(above, number));
			List<String> states = Arrays.asList(above.getStateAt(0), above.getStateAt(1));
			number.setNumericPart(NumericPart.numeric(NumericType.REAL, NumericParser.numeric("normal(40, 5)", NumericType.REAL,
					ParentTypes.of(Collections.<String, NumericType>emptyMap(), Collections.singletonMap(above.getName(), states))),
					Collections.<Double>emptyList(), 4));
			NumericEdit.update(net, "Build", null);
			window.getGraphPane().update();
			window.getGraphPane().selectAndShow(number);
			all(window, AbstractButton.class, new ArrayList<>()).stream().filter(each -> "allCases".equals(each.getName()))
					.findFirst().get().doClick();
			CasesWindow cases = all(frame.getContentPane(), CasesWindow.class, new ArrayList<>()).get(0);
			assertTrue("in front", cases.isSelected());
			JTable table = all(cases, JTable.class, new ArrayList<>()).get(0);
			assertTrue(table.editCellAt(1, 2));
			((JTextField) table.getEditorComponent()).setText("61");
			return null;
		});
		SwingUtilities.invokeLater(() -> frame.saveSelectedWindow(false)); // it waits until the message is closed
		JDialog message = question("sucess");
		SwingUtilities.invokeAndWait(message::dispose);
		assertTrue("the network is in front now", onEdt(window::isSelected));
		String saved = new String(java.nio.file.Files.readAllBytes(new File(folder.getRoot(), "a.net").toPath()), "UTF-8");
		assertTrue(saved, saved.contains("61"));
	}

	// ---- numeric nodes (#4031)

	/** Opens a file with Type and Age above Load, a number with four lines, of which two name Age. */
	private NetworkWindow openNumber(String name) throws Exception {
		File file = new File(folder.getRoot(), name);
		return onEdt(() -> {
			ProbabilisticNetwork net = new ProbabilisticNetwork("Workshop");
			java.util.Map<String, List<String>> above = new java.util.LinkedHashMap<String, List<String>>();
			above.put("Type", Arrays.asList("press", "lathe"));
			above.put("Age", Arrays.asList("new", "old"));
			ProbabilisticNode load = new ProbabilisticNode();
			load.setName("Load");
			load.appendState("a");
			load.getProbabilityFunction().addVariable(load);
			net.addNode(load);
			for (java.util.Map.Entry<String, List<String>> each : above.entrySet()) {
				ProbabilisticNode node = new ProbabilisticNode();
				node.setName(each.getKey());
				each.getValue().forEach(node::appendState);
				node.getProbabilityFunction().addVariable(node);
				node.getProbabilityFunction().setValue(0, 0.5f);
				node.getProbabilityFunction().setValue(1, 0.5f);
				node.setPosition(100 + 100 * net.getNodeCount(), 100);
				net.addNode(node);
				net.addEdge(new Edge(node, load));
			}
			load.setPosition(200, 200);
			NumericType scale = NumericType.real(0, 100);
			load.setNumericPart(NumericPart.numeric(scale, NumericParser.numeric("case { Type = press and Age = old -> truncate(normal(80, 5), 0, 100); "
					+ "Type = press -> truncate(normal(60, 5), 0, 100); Age = new -> truncate(normal(40, 5), 0, 100); "
					+ "else -> truncate(normal(20, 5), 0, 100) }", scale,
					ParentTypes.of(Collections.<String, NumericType>emptyMap(), above)), Collections.<Double>emptyList(), 4));
			NumericEdit.update(net, "Build", null);
			new NetIO().save(file, net);
			NetworkWindow window = new NetworkWindow((ProbabilisticNetwork) new NetIO().load(file));
			window.setFile(file);
			frame.addWindow(window);
			window.setVisible(true);
			return window;
		});
	}

	private static void type(NetworkWindow window, String field, String text) throws Exception {
		onEdt(() -> {
			window.getGraphPane().selectAndShow(window.getNet().getNode("Load"));
			JTextField typed = all(window, JTextField.class, new ArrayList<>()).stream().filter(each -> field.equals(each.getName()))
					.findFirst().get();
			typed.setText(text); // without Enter
			return null;
		});
	}

	private static String message(JDialog question) throws Exception {
		return String.valueOf(onEdt(() -> all(question, JOptionPane.class, new ArrayList<>()).get(0).getMessage()));
	}

	private static String textOf(File file) throws Exception {
		return new String(java.nio.file.Files.readAllBytes(file.toPath()), "UTF-8");
	}

	private void save(boolean as) {
		SwingUtilities.invokeLater(() -> frame.saveSelectedWindow(as)); // it waits for the questions
	}

	/** Waits for the message that it was saved, and closes it. */
	private static void saved() throws Exception {
		JDialog message = question("sucess");
		SwingUtilities.invokeAndWait(message::dispose);
	}

	/** Correct first saves nothing; Save anyway asks again only when something else is marked. */
	@Test(timeout = 120000)
	public void savingWithoutTheMarkedLinesAsksFirst() throws Exception {
		NetworkWindow window = openNumber("n.net");
		String before = textOf(window.getFile());
		onEdt(() -> {
			window.getGraphPane().selectAndShow(window.getNet().getNode("Age"));
			window.getGraphPane().deleteSelection();
			window.getGraphPane().selectAndShow(window.getNet().getNode("Type"));
			return null;
		});
		save(false);
		JDialog question = question("saveMarkedTitle");
		assertEquals("A file can't keep lines or texts that still need correcting. It gets what the network uses now:\n\n"
				+ "    Load: without 2 of its 4 lines\n\nWhat you typed stays in this window until you close it.", message(question));
		press(question, "saveCorrectFirst");
		assertEquals("the place to correct", "Load", onEdt(() -> window.getTableOwner().getName()));
		assertEquals(before, textOf(window.getFile()));

		save(false);
		press(question("saveMarkedTitle"), "saveAnyway");
		saved();
		String saved = textOf(window.getFile());
		assertTrue(saved, saved.contains("Type = press") && !saved.contains("Age"));
		save(false);
		saved();

		type(window, "SECOND", "-5");
		save(false);
		press(question("saveMarkedTitle"), "saveCorrectFirst");

		FutureTask<Boolean> closing = close(window);
		JDialog close = question("closeMarkedTitle");
		assertEquals("What still needs correcting in Load isn't saved. A file can't keep it.", message(close));
		press(close, "closeCancel");
		assertFalse(result(closing));
		closing = close(window);
		press(question("closeMarkedTitle"), "closeAnyway");
		assertTrue(result(closing));
	}

	/** Even without Enter: closing takes over the text first, and it is wrong. */
	@Test(timeout = 120000)
	public void closingWithAWrongNumberAsks() throws Exception {
		NetworkWindow window = openNumber("n.net");
		type(window, "SECOND", "-5");
		FutureTask<Boolean> closing = close(window);
		press(question("closeMarkedTitle"), "saveCorrectFirst");
		assertFalse(result(closing));
		assertEquals("Load", onEdt(() -> window.getTableOwner().getName()));

		FutureTask<Boolean> quitting = quit();
		JDialog quit = quitQuestion(JTextArea.class);
		assertEquals("[What still needs correcting in Load isn't saved. A file can't keep it.]", messages(quit).toString());
		assertTrue("nothing to save", onEdt(() -> all(quit, JCheckBox.class, new ArrayList<>())).isEmpty());
		assertEquals("Enter keeps the text", TEXT.getString("quitKeepWorking"),
				onEdt(() -> quit.getRootPane().getDefaultButton().getText()));
		press(quit, "quitAnyway");
		assertTrue(result(quitting));
	}

	/** A right number without Enter is a change, so closing offers to save it; the answer about the marks isn't asked for twice. */
	@Test(timeout = 120000)
	public void closingSavesWhatIsTyped() throws Exception {
		NetworkWindow window = openNumber("n.net");
		type(window, "FIRST", "77");
		FutureTask<Boolean> closing = close(window);
		press(question("closeQuestionTitle"), "closeSave");
		assertTrue(result(closing));
		assertTrue(textOf(window.getFile()).contains("77"));

		NetworkWindow marked = openNumber("m.net");
		type(marked, "FIRST", "77");
		type(marked, "SECOND1", "-5");
		closing = close(marked);
		press(question("closeQuestionTitle"), "closeSave");
		press(question("saveMarkedTitle"), "saveAnyway");
		assertTrue(result(closing));
	}

	/** Save anyway is remembered only while the window stays: closing or quitting after it loses what is marked, so it asks again. */
	@Test(timeout = 120000)
	public void closingAsksAgainAfterSaveAnyway() throws Exception {
		NetworkWindow window = openNumber("n.net");
		type(window, "SECOND", "-5");
		save(true);
		press(question("saveMarkedTitle"), "saveAnyway");
		choose(null);
		save(false); // nothing was saved, so there is nothing to remember
		press(question("saveMarkedTitle"), "saveAnyway");
		saved();
		change(window);

		FutureTask<Boolean> quitting = quit();
		press(quitQuestion(), "quitSaveAndQuit");
		press(question("saveMarkedTitle"), "saveCorrectFirst");
		assertFalse(result(quitting));

		FutureTask<Boolean> closing = close(window);
		press(question("closeQuestionTitle"), "closeSave");
		JDialog question = question("saveMarkedTitle");
		assertTrue(message(question), message(question).endsWith("\n\nThen the window closes, and what needs correcting is lost."));
		press(question, "saveAnyway");
		assertTrue(result(closing));
	}

	/** One window can be saved and another one has only something marked: Enter still keeps working. */
	@Test(timeout = 120000)
	public void quittingWithBothKindsKeepsWorkingOnEnter() throws Exception {
		type(openNumber("n.net"), "SECOND", "-5");
		change(open("a.net"));
		FutureTask<Boolean> quitting = quit();
		JDialog quit = quitQuestion();
		assertEquals(1, onEdt(() -> all(quit, JCheckBox.class, new ArrayList<>())).size());
		assertEquals(TEXT.getString("quitKeepWorking"), onEdt(() -> quit.getRootPane().getDefaultButton().getText()));
		press(quit, "quitKeepWorking");
		assertFalse(result(quitting));
	}

	/** Quitting stops at once if the user wants to correct something first. */
	@Test(timeout = 120000)
	public void quittingStopsAtThePlaceToCorrect() throws Exception {
		NetworkWindow window = openNumber("n.net");
		change(window);
		type(window, "SECOND", "-5");
		FutureTask<Boolean> quitting = quit();
		press(quitQuestion(), "quitSaveAndQuit");
		press(question("saveMarkedTitle"), "saveCorrectFirst");
		assertFalse(result(quitting));
	}

	/** The unit is in no table, but it is a change. */
	@Test(timeout = 120000)
	public void anotherUnitIsAChange() throws Exception {
		NetworkWindow window = openNumber("n.net");
		assertFalse("just opened", onEdt(window::hasUnsavedChanges));
		onEdt(() -> {
			ProbabilisticNode load = (ProbabilisticNode) window.getNet().getNode("Load");
			NumericPart part = load.getNumericPart();
			load.setNumericPart(NumericPart.numeric(part.getType().withUnit("kg"), part.getDistribution(), part.getUserEdges(),
					part.getWantedBins()));
			return null;
		});
		assertTrue(onEdt(window::hasUnsavedChanges));
	}

	/** A name without extension, saved as .net.gz, is written as it is: the question about it comes after the format (#3047). */
	@Test(timeout = 60000)
	public void aFormatPickedLaterAsksAboutItsFile() throws Exception {
		NetworkWindow window = open("a.net");
		File before = window.getFile();
		File plain = new File(folder.getRoot(), "asia");
		java.nio.file.Files.write(plain.toPath(), "mine".getBytes("UTF-8"));
		for (String answer : new String[] { "replaceFileNo", "replaceFileYes" }) {
			SwingUtilities.invokeLater(() -> frame.saveSelectedWindow(true));
			choose(plain);
			JDialog formats = question("IOConflictTitle");
			onEdt(() -> {
				JOptionPane pane = all(formats, JOptionPane.class, new ArrayList<>()).get(0);
				pane.setInputValue(".net.gz");
				pane.setValue(JOptionPane.OK_OPTION);
				return null;
			});
			JDialog replace = question("replaceFileTitle");
			assertEquals("asia already exists. Do you want to replace it?",
					onEdt(() -> all(replace, JOptionPane.class, new ArrayList<>()).get(0).getMessage()));
			assertEquals("untouched so far", 4, plain.length());
			press(replace, answer);
			if (answer.equals("replaceFileNo")) {
				SwingUtilities.invokeAndWait(() -> { });
				assertEquals("cancelled", 4, plain.length());
				assertEquals(before, onEdt(window::getFile));
			}
		}
		JDialog saved = question("sucess");
		onEdt(() -> {
			saved.dispose();
			return null;
		});
		assertTrue("written as gzip", java.nio.file.Files.readAllBytes(plain.toPath())[0] == 0x1f);
		assertFalse(new File(folder.getRoot(), "asia.net").exists());
	}

	// ---- what is no change

	/**
	 * Compiling in the window, evidence and going back to editing: nothing to save. NetworkContentTest compiles every
	 * example without a window; here are one plain network and those whose tables compiling scales, or that do not compile.
	 */
	@Test(timeout = 600000)
	public void openingCompilingAndEvidenceAreNoChange() throws Exception {
		List<File> files = NetworkContentTest.examples();
		files.removeIf(f -> !f.getName().matches("asia\\.net|Football\\.net|car_buyer.*|CN\\.xml"));
		assertTrue(files.toString(), files.size() >= 4);
		for (File file : files) {
			NetworkWindow window = onEdt(() -> {
				NetworkWindow opened = (NetworkWindow) new NetworkWindow(new ProbabilisticNetwork("x")).openFile(file);
				frame.addWindow(opened);
				opened.setVisible(true);
				return opened;
			});
			SwingUtilities.invokeAndWait(() -> { });
			assertFalse(file + " opened", onEdt(window::hasUnsavedChanges));
			if (!file.getName().equals("CN.xml")) { // continuous nodes do not compile
				Thread compilation = onEdt(() -> {
					window.getNetWindowEdition().getBtnCompile().doClick(0);
					return CompilationThread.t;
				});
				compilation.join();
				assertFalse(file + " compiled", onEdt(window::hasUnsavedChanges));
				onEdt(() -> {
					for (Node node : window.getNet().getNodes()) {
						if (node instanceof TreeVariable) {
							((TreeVariable) node).addFinding(0);
							break;
						}
					}
					window.getNetworkController().propagate();
					return null;
				});
				assertFalse(file + " evidence", onEdt(window::hasUnsavedChanges));
				onEdt(() -> {
					window.changeToPNEditionPane();
					return null;
				});
				assertFalse(file + " back to editing", onEdt(window::hasUnsavedChanges));
			}
			assertTrue(file + " closes", result(close(window)));
		}
	}

	/** The end of a compilation accepts what compiling does, not what the user changed meanwhile or before. */
	@Test(timeout = 120000)
	public void changesMadeWhileCompilingStayUnsaved() throws Exception {
		for (boolean works : new boolean[] { true, false }) {
			NetworkWindow window = open("compiling-" + works + ".net");
			onEdt(() -> {
				window.setCompiling(true);
				window.getNetworkController().insertProbabilisticNode(100, 100);
				if (works) { // a failed compilation ends without calculating
					new unbbayes.prs.bn.JunctionTreeAlgorithm((ProbabilisticNetwork) window.getNet()).run();
				}
				window.setCompiling(false);
				return null;
			});
			assertTrue("a node added while compiling, works: " + works, onEdt(window::hasUnsavedChanges));
			FutureTask<Boolean> closing = close(window);
			press(question("closeQuestionTitle"), "closeDontSave");
			assertTrue(result(closing));
		}
		NetworkWindow window = open("before.net");
		onEdt(() -> {
			unbbayes.prs.bn.PotentialTable table = (unbbayes.prs.bn.PotentialTable) ((unbbayes.prs.bn.ProbabilisticNode) window
					.getNet().getNodeAt(0)).getProbabilityFunction();
			table.setValue(0, table.getValue(0) + 0.0008f); // its column is a little off 1, so compiling scales it
			window.setCompiling(true);
			new unbbayes.prs.bn.JunctionTreeAlgorithm((ProbabilisticNetwork) window.getNet()).run();
			window.setCompiling(false);
			return null;
		});
		assertTrue("changed before compiling", onEdt(window::hasUnsavedChanges));
	}

	// ---- quitting

	@Test(timeout = 120000)
	public void quittingWithoutChangesAsksNothing() throws Exception {
		open("a.net");
		assertTrue(result(quit()));
	}

	@Test(timeout = 120000)
	public void quittingSavesTheCheckedNetworks() throws Exception {
		NetworkWindow first = open("a.net");
		NetworkWindow second = open("b.net");
		open("unchanged.net");
		change(first);
		change(second);
		FutureTask<Boolean> quitting = quit();
		JDialog question = quitQuestion();
		List<JCheckBox> checks = onEdt(() -> all(question, JCheckBox.class, new ArrayList<>()));
		assertEquals("one line for each changed network", 2, checks.size());
		SwingUtilities.invokeAndWait(() -> {
			for (JCheckBox check : checks) {
				assertTrue("already checked", check.isSelected());
				if (check.getAccessibleContext().getAccessibleName().contains("b.net")) {
					check.doClick(0);
				}
			}
		});
		press(question, "quitSaveAndQuit");
		assertTrue(result(quitting));
		assertEquals("changed here", savedDescription(first.getFile()));
		assertFalse("changed here".equals(savedDescription(second.getFile())));
	}

	@Test(timeout = 120000)
	public void nothingCheckedQuitsWithoutSaving() throws Exception {
		NetworkWindow window = open("a.net");
		change(window);
		FutureTask<Boolean> quitting = quit();
		JDialog question = quitQuestion();
		SwingUtilities.invokeAndWait(() -> all(question, JCheckBox.class, new ArrayList<>()).get(0).doClick(0));
		press(question, "quitWithoutSaving");
		assertTrue(result(quitting));
		assertFalse("changed here".equals(savedDescription(window.getFile())));
	}

	@Test(timeout = 120000)
	public void escKeepsWorking() throws Exception {
		change(open("a.net"));
		FutureTask<Boolean> quitting = quit();
		JDialog question = quitQuestion();
		SwingUtilities.invokeAndWait(() -> question.getRootPane()
				.getActionForKeyStroke(KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0)).actionPerformed(null));
		assertFalse(result(quitting));
	}

	/** One that fails and one whose file window is cancelled bring the question back; the saved one has left the list. */
	@Test(timeout = 120000)
	public void whatWasNotSavedBringsTheQuestionBack() throws Exception {
		NetworkWindow saved = open("a.net");
		NetworkWindow failing = open("b.net");
		change(saved);
		change(failing);
		File taken = unwritable(folder.getRoot());
		onEdt(() -> {
			failing.setFile(taken);
			return null;
		});
		FutureTask<Boolean> quitting = quit();
		press(quitQuestion(), "quitSaveAndQuit");
		JDialog again = quitQuestion();
		List<String> messages = messages(again);
		assertEquals(messages.toString(), 1, messages.size());
		assertTrue(messages.get(0), messages.get(0).startsWith("Wasn't saved. ") && messages.get(0).contains("taken.net"));
		assertEquals("changed here", savedDescription(saved.getFile()));

		onEdt(() -> { // without a file: Save and quit asks for one
			failing.setFile(null);
			return null;
		});
		press(again, "quitSaveAndQuit");
		choose(null);
		JDialog third = quitQuestion();
		assertEquals("[Wasn't saved.]", messages(third).toString());
		press(third, "quitKeepWorking");
		assertFalse(result(quitting));
	}

	/** What a format can't keep: the line says it and offers another file, and a save that fails there shows its reason. */
	@Test(timeout = 120000)
	public void quittingSaysWhatTheFormatCannotKeep() throws Exception {
		NetworkWindow window = open("a.net");
		onEdt(() -> {
			Node node = window.getNet().getNodeAt(0);
			node.setSize(node.getWidth() + 60, node.getHeight() + 30);
			return null;
		});
		FutureTask<Boolean> quitting = quit();
		press(quitQuestion(), "quitSaveAndQuit");
		JDialog lossy = quitQuestion();
		String sentence = "[Doesn't have all your changes. Its format can't keep: the size of nodes.]";
		assertEquals(sentence, messages(lossy).toString());
		assertEquals("Save as...", onEdt(() -> all(lossy, JCheckBox.class, new ArrayList<>()).get(0).getText()));
		press(lossy, "quitSaveAndQuit");
		choose(null);
		JDialog cancelled = quitQuestion();
		assertEquals("cancelled", sentence, messages(cancelled).toString());
		press(cancelled, "quitSaveAndQuit");
		choose(unwritable(folder.getRoot()));
		JDialog failed = quitQuestion();
		assertTrue(messages(failed).toString(), messages(failed).get(0).startsWith("Wasn't saved. "));
		press(failed, "quitKeepWorking");
		assertFalse(result(quitting));
	}

	/** The close button of the main window asks too, and "Keep working" keeps it. */
	@Test(timeout = 120000)
	public void closingTheMainWindowAsks() throws Exception {
		change(open("a.net"));
		SwingUtilities.invokeLater(() -> frame.dispatchEvent(new WindowEvent(frame, WindowEvent.WINDOW_CLOSING)));
		press(quitQuestion(), "quitKeepWorking");
		SwingUtilities.invokeAndWait(() -> { });
		assertTrue(onEdt(frame::isDisplayable));
		assertEquals("closes as before next time", JFrame.DISPOSE_ON_CLOSE, (int) onEdt(frame::getDefaultCloseOperation));
	}

	/** Quit in the application menu (Cmd+Q on a Mac) asks the same, and always answers the system. */
	@Test(timeout = 120000)
	public void theSystemsQuitAsksToo() throws Exception {
		List<String> answers = java.util.Collections.synchronizedList(new ArrayList<String>());
		java.awt.desktop.QuitResponse response = new java.awt.desktop.QuitResponse() {
			@Override
			public void performQuit() {
				answers.add("quit");
			}

			@Override
			public void cancelQuit() {
				answers.add("cancel");
			}
		};
		change(open("a.net"));
		for (String button : new String[] { "quitKeepWorking", "quitSaveAndQuit" }) {
			FutureTask<Boolean> asked = new FutureTask<Boolean>(() -> {
				frame.answerQuitRequest(response);
				return true;
			});
			SwingUtilities.invokeLater(asked);
			press(quitQuestion(), button);
			assertTrue(result(asked));
		}
		assertEquals("[cancel, quit]", answers.toString());
	}

	/** A plug-in's window has no unsaved changes by default; one that says it has, or fails to tell, is asked about. */
	@Test(timeout = 120000)
	public void aPluginsWindowCanTellItsChanges() throws Exception {
		assertFalse(onEdt(() -> new PluginWindow(null).superAnswer()));
		for (Boolean answer : new Boolean[] { true, null }) {
			PluginWindow window = onEdt(() -> {
				PluginWindow added = new PluginWindow(answer);
				frame.addWindow(added);
				added.setVisible(true);
				return added;
			});
			SwingUtilities.invokeLater(window::doDefaultCloseAction);
			press(question("closeQuestionTitle"), "closeDontSave");
			assertTrue(onEdt(window::isClosed));
		}
	}

	/** A window with a network of its own kind, as the MEBN editor is, and one added without addWindow: no question. */
	@Test(timeout = 120000)
	public void windowsThatExtendTheNetworkWindowAreNotAskedAbout() throws Exception {
		NetworkWindow own = onEdt(() -> {
			NetworkWindow window = new NetworkWindow() {
				private static final long serialVersionUID = 1L;
			};
			window.setDefaultCloseOperation(NetworkWindow.DISPOSE_ON_CLOSE);
			frame.addWindow(window);
			window.setVisible(true);
			frame.getDesktop().add(new NetworkWindow(new ProbabilisticNetwork("added")));
			return window;
		});
		assertTrue(result(quit()));
		assertTrue(result(close(own)));
	}

	private static class PluginWindow extends UnBBayesModule {
		private static final long serialVersionUID = 1L;
		private final Boolean answer;

		PluginWindow(Boolean answer) {
			super("plug-in");
			this.answer = answer;
			setDefaultCloseOperation(DISPOSE_ON_CLOSE);
		}

		boolean superAnswer() {
			return super.hasUnsavedChanges();
		}

		@Override
		public boolean hasUnsavedChanges() {
			return answer; // null: a module with a bug
		}

		@Override
		public UnBBayesModule openFile(File file) {
			return null;
		}

		@Override
		public String getModuleName() {
			return "plug-in";
		}

		@Override
		public String getName() {
			return "plug-in";
		}

		@Override
		public unbbayes.io.BaseIO getIO() {
			return null;
		}

		@Override
		public unbbayes.prs.Graph getPersistingGraph() {
			return null;
		}

		@Override
		public String getSavingMessage() {
			return "";
		}
	}

	/** Portuguese has every text. */
	@Test
	public void portugueseHasTheTexts() {
		ResourceBundle portuguese = new GuiResources_pt();
		for (String key : new String[] { "closeQuestionTitle", "closeQuestion", "closeSave", "closeDontSave", "closeCancel",
				"closeNotKept", "closeSaveAs", "closeAnyway", "quitNotKept", "notKept", "notKeptSize", "notKeptCounts", "notKeptPosition", "notKeptOther", "quitTitle",
				"quitUnsaved", "quitSaveIt", "quitNotSaved", "quitSaveAndQuit", "quitWithoutSaving", "quitKeepWorking" }) {
			assertFalse(key, portuguese.getString(key).equals(new GuiResources().getString(key)));
		}
	}
}
