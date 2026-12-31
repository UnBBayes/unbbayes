package unbbayes.gui.mebn.editor;

import org.w3c.dom.NodeList;
import javax.swing.UIManager;
import java.awt.Color;
import javax.imageio.stream.ImageInputStream;
import javax.imageio.metadata.IIOMetadataNode;
import javax.imageio.metadata.IIOMetadata;
import javax.imageio.ImageReader;
import java.awt.Graphics2D;
import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.awt.Component;
import java.awt.Container;
import java.awt.Dimension;
import java.awt.GraphicsEnvironment;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.event.KeyEvent;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.io.File;
import unbbayes.prs.mebn.NodeNumber;
import unbbayes.prs.bn.numeric.NumericType;
import unbbayes.prs.mebn.ssbn.exception.SSBNTableTooLargeException;
import unbbayes.prs.mebn.MFrag;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import java.lang.reflect.Field;
import java.lang.reflect.Proxy;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import java.util.prefs.Preferences;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import com.formdev.flatlaf.util.UIScale;
import javax.imageio.ImageIO;
import javax.swing.AbstractButton;
import javax.swing.CellRendererPane;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JTextField;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JTextArea;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;

import org.junit.After;
import org.junit.Assume;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import unbbayes.controller.WindowAnswer;
import unbbayes.controller.mebn.ModelController;
import unbbayes.draw.CanvasPalette;
import unbbayes.draw.NodeStyle;
import unbbayes.draw.UCanvas;
import unbbayes.draw.UShape;
import unbbayes.gui.BeliefCanvas;
import unbbayes.gui.GraphPane;
import unbbayes.gui.NetworkWindow;
import unbbayes.gui.Theme;
import unbbayes.io.NetIO;
import unbbayes.io.mebn.UbfIO;
import unbbayes.prs.Network;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.mebn.ssbn.MEBNQueryService;
import unbbayes.prs.mebn.ssbn.Query;
import unbbayes.prs.Node;
import unbbayes.actions.NumberAnswer;
import unbbayes.prs.id.UtilityNode;
import unbbayes.prs.mebn.RandomVariableFinding;
import unbbayes.prs.mebn.OrdinaryVariable;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.entity.Entity;
import unbbayes.prs.mebn.entity.ObjectEntityInstance;
import unbbayes.prs.mebn.entity.SoftEvidenceEntity;
import unbbayes.prs.mebn.ssbn.bayesballalgorithm.BayesBallSSBNGenerator;
import unbbayes.prs.mebn.kb.powerloom.PowerLoomKB;
import unbbayes.prs.mebn.ssbn.ISSBNGenerator;
import unbbayes.prs.mebn.ssbn.NewProbabilities;
import unbbayes.prs.mebn.ssbn.SSBN;
import unbbayes.prs.mebn.ssbn.SSBNWarning;
import unbbayes.util.PercentText;

/** The <i>Beliefs</i> view of the editor (#2881), with the StarTrek example. */
public class BeliefsViewTest {

	private static final File FOLDER = new File("examples/mebn/StarTrek");

	private MEBNEditorWindow window;
	private MEBNEditor editor;
	private Preferences usual;
	private final List<NetworkWindow> windows = new ArrayList<>();
	private final List<JDialog> dialogs = new ArrayList<>();

	@Rule
	public final TemporaryFolder folder = new TemporaryFolder();

	@Before
	public void open() throws Exception {
		Assume.assumeFalse("needs a display", GraphicsEnvironment.isHeadless());
		Locale.setDefault(Locale.ENGLISH);
		if (System.getProperty("pictures") != null) { // pictures show the program as it looks
			Locale.setDefault(new Locale(System.getProperty("pictures.language", "en")));
			System.setProperty(Theme.PROPERTY, System.getProperty("pictures.look", "light"));
			on(() -> {
				Theme.installAtStartup();
				return null;
			});
		}
		usual = BeliefsView.remembered;
		BeliefsView.remembered = Preferences.userRoot().node("unbbayes-test-beliefs-" + System.nanoTime());
		openWindow();
	}

	private void openWindow() throws Exception {
		openWindow(new File(FOLDER, "StarTrek.ubf"), new File(FOLDER, "KnowledgeBase_Situation1.plm"));
	}

	private void openWindow(File model, File facts) throws Exception {
		on(() -> {
			if (window != null) {
				window.dispose();
			}
			window = new MEBNEditorWindow(new UbfIO().loadMebn(model));
			editor = window.getEditor();
			editor.setSize(1280, 760);
			layOut(editor);
			editor.setWarn(text -> fail(text));
			editor.setOpenAnswer(windows::add);
			beliefs().getFiles().setOpen(dialogs::add);
			editor.getKnowledgeBase().setChoose((chooser, toLoad) -> facts);
			editor.getKnowledgeBase().load();
			return null;
		});
	}

	/** The engine and PowerLoom are one for the whole program. */
	@After
	public void close() throws Exception {
		if (window == null) {
			return;
		}
		waitUntil(() -> QueryRun.getCurrent() == null);
		on(() -> {
			if (commands().getKnowledgeBaseInUse() instanceof PowerLoomKB) {
				commands().clearKnowledgeBase();
			}
			window.dispose();
			windows.forEach(NetworkWindow::dispose);
			dialogs.forEach(JDialog::dispose);
			return null;
		});
		BeliefsView.remembered.removeNode();
		BeliefsView.remembered = usual;
	}

	/** Runs a step on the interface thread, and then what the step left for later. */
	private static <T> T on(Callable<T> step) throws Exception {
		List<T> result = new ArrayList<>();
		Throwable[] failed = new Throwable[1];
		SwingUtilities.invokeAndWait(() -> {
			try {
				result.add(step.call());
			} catch (Throwable e) {
				failed[0] = e;
			}
		});
		SwingUtilities.invokeAndWait(() -> { });
		if (failed[0] instanceof Error) {
			throw (Error) failed[0];
		} else if (failed[0] != null) {
			throw (Exception) failed[0];
		}
		return result.get(0);
	}

	private static void waitUntil(Callable<Boolean> done) throws Exception {
		long end = System.nanoTime() + TimeUnit.SECONDS.toNanos(60);
		while (!on(done)) {
			assertTrue("it takes too long", System.nanoTime() < end);
			Thread.sleep(10);
		}
	}

	private static void layOut(Container parent) {
		if (parent instanceof CellRendererPane) {
			return; // its stamps are laid out when they are painted
		}
		parent.doLayout();
		for (Component child : parent.getComponents()) {
			if (child instanceof Container) {
				layOut((Container) child);
			}
		}
	}

	private static List<Component> all(Container parent, String name) {
		List<Component> found = new ArrayList<>();
		for (Component child : parent.getComponents()) {
			if (name.equals(child.getName())) {
				found.add(child);
			}
			if (child instanceof Container) {
				found.addAll(all((Container) child, name));
			}
		}
		return found;
	}

	private Component part(String name) {
		List<Component> found = all(editor, name);
		assertFalse("no " + name, found.isEmpty());
		return found.get(0);
	}

	private void press(String name) {
		AbstractButton button = (AbstractButton) part(name);
		assertTrue(name + " is off", button.isEnabled() && button.isVisible());
		button.doClick(0);
	}

	private String text(String name) {
		Component part = part(name);
		return !isShown(part) ? null : part instanceof JLabel ? ((JLabel) part).getText() : ((JTextArea) part).getText();
	}

	private boolean isShown(Component part) {
		return part == editor || part.isVisible() && isShown(part.getParent());
	}

	/** @return the rows of a list, as a screen reader reads them */
	private List<String> rows(String list) {
		List<String> rows = new ArrayList<>();
		for (Component row : all((Container) part(list), "nodeValue")) {
			rows.add(row.getAccessibleContext().getAccessibleName());
		}
		return rows;
	}

	private ModelController commands() {
		return editor.getController().getModelController();
	}

	private BeliefsView beliefs() {
		return editor.getBeliefs();
	}

	private Answer answer() {
		return beliefs().getAnswer();
	}

	private Node node(String name) {
		for (Node node : answer().getNodes()) {
			if (answer().nameOf(node).equals(name)) {
				return node;
			}
		}
		throw new AssertionError("no " + name);
	}

	private void ask(String node, String... names) throws Exception {
		on(() -> {
			editor.openAsk();
			editor.getQueryPanel().setQuestion(editor.getModel().getDomainResidentNode(node), Arrays.asList(names));
			press("askNow");
			return null;
		});
		waitUntil(() -> QueryRun.getCurrent() == null);
		on(() -> {
			layOut(editor);
			return null;
		});
	}

	private void askAboutDanger() throws Exception {
		ask("DangerToSelf", "ST0", "T0");
	}

	/** Clicks a state on its card. */
	private void click(String name, String state) {
		BeliefCanvas canvas = beliefs().getCanvas();
		Node node = node(name);
		Rectangle card = canvas.boxOf(node);
		assertNotNull(name + " isn't shown", card);
		int row = 0;
		for (int each : answer().statesOf(node)) {
			if (node.getStateAt(each).equals(state)) {
				break;
			}
			row++;
		}
		double zoom = canvas.getZoom();
		int x = (int) ((card.x + 20) * zoom), y = (int) ((card.y + NodeStyle.HEADER_HEIGHT + (row + 0.5) * NodeStyle.STATE_ROW_HEIGHT) * zoom);
		canvas.dispatchEvent(new MouseEvent(canvas, MouseEvent.MOUSE_PRESSED, 0, 0, x, y, 1, false, MouseEvent.BUTTON1));
		canvas.dispatchEvent(new MouseEvent(canvas, MouseEvent.MOUSE_RELEASED, 0, 0, x, y, 1, false, MouseEvent.BUTTON1));
	}

	private String status() {
		return editor.getStatus().getText();
	}

	// ---- the answer ----

	@Test
	public void aNumberShowsCoresPanelInThePlaceOfStates() throws Exception {
		File room = new File("../unbbayes.prs.mebn/examples/mebn/ServerRoom");
		openWindow(new File(room, "ServerRoom.ubf"), new File(room, "ServerRoom.plm"));
		ask("Alarm", "R1");
		on(() -> {
			Node temperature = null, cooling = null;
			for (Node node : answer().getNodes()) {
				temperature = answer().nameOf(node).equalsIgnoreCase("Temperature(R1)") ? node : temperature;
				cooling = answer().nameOf(node).equalsIgnoreCase("Cooling(R1)") ? node : cooling;
			}
			beliefs().choose(temperature);
			beliefs().observe(cooling, 0);
			beliefs().choose(temperature);
			layOut(editor);
			assertTrue(((Component) part("beliefsNumber")).isVisible());
			assertFalse(((Component) part("beliefsBars")).isVisible());
			assertTrue(beliefs().textOf(temperature), beliefs().textOf(temperature).contains("\u00b0C"));
			assertFalse("Core's panel has the name", ((Component) part("beliefsNode")).isVisible());
			picture("number");
			Node reading = answer().getNodes().stream().filter(n -> answer().nameOf(n).equalsIgnoreCase("Reading(S1)")).findFirst().get();
			beliefs().choose(reading);
			layOut(editor);
			assertFalse(((Component) part("beliefsBars")).isVisible());
			assertTrue(((Component) part("beliefsValue")).isVisible());
			assertFalse(beliefs().textOf(reading), beliefs().textOf(reading).contains("%"));
			picture("observed");
			beliefs().choose(answer().getAsked());
			layOut(editor);
			assertTrue(((Component) part("beliefsBars")).isVisible());
			picture("state");
			return null;
		});
	}

	/** A number can't be observed in the answer's network, so the view opens the form of the model with the node's entities. */
	@Test
	public void anObservationOfANumberIsAddedFromTheAnswer() throws Exception {
		File room = new File("../unbbayes.prs.mebn/examples/mebn/ServerRoom");
		openWindow(new File(room, "ServerRoom.ubf"), new File(room, "ServerRoom.plm"));
		ask("Alarm", "R1");
		int before = countObservations();
		on(() -> {
			Node temperature = answer().getNodes().stream().filter(n -> answer().nameOf(n).equalsIgnoreCase("Temperature(R1)")).findFirst().get();
			beliefs().choose(answer().getAsked());
			layOut(editor);
			assertFalse("a node with states is observed with a click", isShown(part("beliefsAddObservation")));
			beliefs().choose(temperature);
			layOut(editor);
			assertTrue(isShown(part("beliefsAddObservation")));
			picture("add");
			assertEquals("What do you know about it?", text("beliefsKnowTitle"));
			press("beliefsAddObservation");
			layOut(editor);
			assertTrue("the form of the observation shows", isShown(part("evidencePanel")));
			assertEquals("R1", ((Entity) ((JComboBox<?>) part("argument")).getSelectedItem()).getName());
			JTextField field = (JTextField) part("number", JTextField.class);
			field.setText("28");
			picture("form");
			press("addObservation");
			return null;
		});
		on(() -> {
			assertEquals(before + 1, countObservations());
			layOut(editor);
			picture("added");
			assertTrue("the form stays", isShown(part("evidencePanel")));
			assertTrue(status(), buttons((Container) editor).stream().anyMatch(button -> "Ask again".equals(((AbstractButton) button).getText())));
			pressStatus("Ask again");
			return null;
		});
		waitUntil(() -> beliefs().getAnswer() != null && answer().getNodes().stream()
				.anyMatch(n -> answer().isObservedNumber(n) && answer().nameOf(n).equalsIgnoreCase("Temperature(R1)")));
		// the answer stays after an entity that it is about has gone, and no other entity takes its place
		on(() -> {
			Node reading = answer().getNodes().stream().filter(n -> answer().nameOf(n).equalsIgnoreCase("Reading(S3)")).findFirst().get();
			beliefs().choose(reading);
			commands().removeEntityInstance(commands().getModel().getObjectEntityContainer().getEntityInstanceByName("S3"));
			layOut(editor);
			press("beliefsAddObservation");
			assertTrue(status(), status().startsWith("S3 isn't in the knowledge base any more."));
			assertTrue(status(), buttons((Container) editor).stream().anyMatch(button -> "Ask again\u2026".equals(((AbstractButton) button).getText())));
			assertTrue("the answer still shows", isShown(part("beliefsNumber")));
			return null;
		});
	}

	/**
	 * Above some size Core calculates a number on another thread and tells its listeners; the view's lists show it then. A network
	 * that large takes half a minute to ask, so the number is taken out of Core's answer and put back.
	 */
	@Test
	@SuppressWarnings("unchecked")
	public void aNumberThatTakesLongerShowsWhenItIsReady() throws Exception {
		File room = new File("../unbbayes.prs.mebn/examples/mebn/ServerRoom");
		openWindow(new File(room, "ServerRoom.ubf"), new File(room, "ServerRoom.plm"));
		ask("Alarm", "R1");
		on(() -> {
			Node reading = answer().getNodes().stream().filter(n -> answer().nameOf(n).equalsIgnoreCase("Reading(S3)")).findFirst().get();
			WindowAnswer known = answer().getNumbers().getAnswer();
			Map<Node, NumberAnswer> numbers = (Map<Node, NumberAnswer>) fieldOf(known, "numbers");
			NumberAnswer later = numbers.remove(reading);
			beliefs().choose(reading);
			beliefs().choose(answer().getAsked()); // its Depends on has the number
			layOut(editor);
			assertTrue(rows("beliefsParents").toString(), isLater(reading));
			numbers.put(reading, later);
			((List<Runnable>) fieldOf(known, "numberListeners")).forEach(Runnable::run);
			layOut(editor);
			assertFalse(rows("beliefsParents").toString(), isLater(reading));
			return null;
		});
	}

	private static Object fieldOf(WindowAnswer answer, String name) throws Exception {
		Field field = WindowAnswer.class.getDeclaredField(name);
		field.setAccessible(true);
		return field.get(answer);
	}

	/** @return whether the chosen node's parents still wait for this number */
	private boolean isLater(Node node) {
		return rows("beliefsParents").stream().anyMatch(row -> row.startsWith(answer().nameOf(node)) && row.contains("\u2026"));
	}

	private static void invalidate(Container parent) {
		parent.invalidate();
		for (Component child : parent.getComponents()) {
			if (child instanceof Container) {
				invalidate((Container) child);
			}
		}
	}

	/** Paints the window to a file of the folder that the property {@code pictures} names, to look at it. */
	private void picture(String name) throws Exception {
		String where = System.getProperty("pictures");
		if (where != null) {
			editor.addNotify(); // without it the rows of a tree are painted empty
			for (int twice = 0; twice < 2; twice++) { // sizes from before the texts were set are still kept here
				invalidate(editor);
				layOut(editor);
			}
			BufferedImage image = new BufferedImage(editor.getWidth(), editor.getHeight(), BufferedImage.TYPE_INT_RGB);
			editor.printAll(image.getGraphics());
			ImageIO.write(image, "png", new File(where, name + ".png"));
		}
	}

	@Test
	public void theViewOpensOnTheAnswerAndItsParents() throws Exception {
		on(() -> {
			assertFalse("there is no answer yet", editor.getHeader().views.isEnabledAt(2));
			return null;
		});
		askAboutDanger();
		on(() -> {
			assertEquals(2, editor.getHeader().views.getSelectedIndex());
			assertEquals("9 of 40 nodes", text("beliefsCount"));
			assertEquals("DangerToSelf(ST0, T0)", text("beliefsNode"));
			assertEquals("Answer", beliefs().getPanel().getTitle());
			assertSame(answer().getAsked(), beliefs().getNodeList().getSelectedNode());
			assertEquals("40 nodes, 69 arcs, and 19 of the 36 observations in the knowledge base.", status());
			assertEquals("about the zone of ST0 (#4173)", "1 warning while building this network", text("beliefsWarnings"));
			assertNull(text("beliefsRefused"));
			assertEquals("19", text("evidenceCount"));
			assertEquals("CloakMode(ST1), false", rows("evidence").get(0));
			assertEquals(4, rows("evidence").size());
			assertTrue("the knowledge base's have no \u2715", all(editor, "takeBack").isEmpty());
			assertEquals("HarmPotential(ST1, T0), false 95.0%", rows("beliefsParents").get(0));
			assertEquals("the only state that is possible", "HarmPotential(ST2, T0), true 100.0%", rows("beliefsParents").get(1));
			assertTrue(windows.isEmpty());
			return null;
		});
	}

	@Test
	public void showIsRememberedAndAHiddenNodeIsBroughtIn() throws Exception {
		askAboutDanger();
		on(() -> {
			Node zone = node("ZoneNature(Z2)");
			assertFalse(beliefs().getCanvas().shows(zone));
			beliefs().getNodeList().setSelectedNode(null);
			chooseInList(zone);
			assertTrue(beliefs().getCanvas().shows(zone));
			assertSame(zone, beliefs().getCanvas().getSelectedNode());
			assertEquals("10 of 40 nodes", text("beliefsCount"));
			assertEquals("Node", beliefs().getPanel().getTitle());
			((JComboBox<?>) part("beliefsShow", JComboBox.class)).setSelectedIndex(2);
			assertEquals("40 of 40 nodes", text("beliefsCount"));
			return null;
		});
		openWindow();
		askAboutDanger();
		on(() -> {
			assertEquals("40 of 40 nodes", text("beliefsCount"));
			return null;
		});
	}

	private Component part(String name, Class<?> type) {
		return all(editor, name).stream().filter(type::isInstance).findFirst().get();
	}

	/** Chooses a row as a click does. */
	private void chooseInList(Node node) {
		javax.swing.JList<?> list = (javax.swing.JList<?>) all(beliefs().getNodeList(), "nodes").get(0);
		for (int i = 0; i < list.getModel().getSize(); i++) {
			if (list.getModel().getElementAt(i) == node) {
				list.setSelectedIndex(i);
				return;
			}
		}
		fail("not in the list: " + node);
	}

	// ---- the "what if" ----

	@Test
	public void anObservationOnACardUpdatesAtOnceAndCanBeTakenBack() throws Exception {
		askAboutDanger();
		on(() -> {
			int before = countObservations();
			String first = beliefs().textOf(answer().getAsked());
			assertNull(text("beliefsChanged"));
			click("HarmPotential(ST3, T0)", "false");
			assertFalse(first.equals(beliefs().textOf(answer().getAsked())));
			assertEquals("HarmPotential(ST3, T0), false", rows("evidence").get(0));
			assertEquals("20", text("evidenceCount"));
			String changed = text("beliefsChanged");
			assertTrue(changed, changed.matches("What you added (raised|lowered) \\w+ from \\d+\\.\\d% to \\d+\\.\\d%\\. The mark on each bar shows where it was before\\."));
			assertEquals("the knowledge base stays as it is", before, countObservations());

			click("HarmPotential(ST3, T0)", "false"); // a second click takes it back
			assertEquals(first, beliefs().textOf(answer().getAsked()));
			click("HarmPotential(ST3, T0)", "true");
			press("takeBack");
			assertEquals(first, beliefs().textOf(answer().getAsked()));
			click("HarmPotential(ST3, T0)", "true");
			click("HarmPotential(ST1, T0)", "true");
			press("nodeValuesAction");
			assertEquals(first, beliefs().textOf(answer().getAsked()));
			assertEquals("19", text("evidenceCount"));
			assertNull(text("beliefsChanged"));
			assertTrue(all(editor, "nodeValuesAction").isEmpty());
			return null;
		});
	}

	private int countObservations() {
		return new Evidence(commands(), new Entities(commands(), new Words(Locale.ENGLISH)), new Words(Locale.ENGLISH)).count();
	}

	@Test
	public void anObservationThatCannotBeTrueIsNotAddedAndALineSaysSo() throws Exception {
		askAboutDanger();
		on(() -> {
			String first = beliefs().textOf(answer().getAsked());
			Point place = placeOf("HarmPotential(ST2, T0)");
			click("HarmPotential(ST2, T0)", "false"); // 0.0%
			layOut(editor);
			assertEquals("HarmPotential(ST2, T0) = false can't be true together with the evidence. It wasn't added.", text("beliefsRefused"));
			assertEquals("19", text("evidenceCount"));
			assertEquals(first, beliefs().textOf(answer().getAsked()));
			assertEquals("the line moves no card", place, placeOf("HarmPotential(ST2, T0)"));
			beliefs().getActionMap().get("closeRefused").actionPerformed(null); // Esc
			assertNull(text("beliefsRefused"));
			assertFalse("then Esc is for something else", beliefs().getActionMap().get("closeRefused").isEnabled());
			click("HarmPotential(ST2, T0)", "false");
			assertNotNull(text("beliefsRefused"));
			((AbstractButton) all((Container) part("beliefsParents"), "nodeValue").get(0)).doClick(0);
			assertNull("the user went on to another node", text("beliefsRefused"));
			click("HarmPotential(ST2, T0)", "false");
			click("HarmPotential(ST1, T0)", "false");
			assertNull("the next one that works takes the line away", text("beliefsRefused"));
			return null;
		});
	}

	@Test
	public void aChangeTooSmallForTheNumbersIsStillAChange() throws Exception {
		on(() -> {
			assertEquals("What you added didn't change this node.", beliefs().whatChanged("Un", 0.744f, 0.744005f));
			assertEquals("What you added changed this node by less than 0.1%.", beliefs().whatChanged("Un", 0.7441f, 0.7442f));
			assertEquals("What you added raised Un from 74.4% to 74.5%. The mark on each bar shows where it was before.",
					beliefs().whatChanged("Un", 0.744f, 0.745f));
			return null;
		});
	}

	/** The green check means that it is certain. */
	@Test
	public void whatWasAddedStaysWhenTheSameQuestionIsAskedAgain() throws Exception {
		File room = new File("../unbbayes.prs.mebn/examples/mebn/ServerRoom");
		openWindow(new File(room, "ServerRoom.ubf"), new File(room, "ServerRoom.plm"));
		ask("Alarm", "R1");
		on(() -> {
			Node alarm = find("Alarm(R1)");
			beliefs().observe(alarm, 0);
			beliefs().choose(find("Temperature(R1)"));
			layOut(editor);
			press("beliefsAddObservation");
			layOut(editor);
			((JTextField) part("number", JTextField.class)).setText("28");
			press("addObservation");
			return null;
		});
		on(() -> {
			pressStatus("Ask again");
			return null;
		});
		waitUntil(() -> QueryRun.getCurrent() == null);
		on(() -> {
			Node alarm = find("Alarm(R1)");
			assertEquals(Arrays.asList(alarm), answer().getAdded());
			assertEquals(alarm.getStateAt(0), answer().observedState(alarm));
			assertEquals(Arrays.asList("Nobody(R9)"), beliefs().addAgain(Collections.singletonMap("Nobody(R9)", "true")));
			return null;
		});
	}

	@Test
	public void whatIsTakenBackWhileTheQuestionRunsStaysTakenBack() throws Exception {
		File room = new File("../unbbayes.prs.mebn/examples/mebn/ServerRoom");
		openWindow(new File(room, "ServerRoom.ubf"), new File(room, "ServerRoom.plm"));
		ask("Alarm", "R1");
		on(() -> {
			beliefs().observe(find("Alarm(R1)"), 0);
			askAgainAtOnce();
			beliefs().observe(find("Alarm(R1)"), 0); // the answer can't arrive before this has run
			return null;
		});
		waitUntil(() -> QueryRun.getCurrent() == null);
		on(() -> {
			assertEquals(Collections.emptyList(), answer().getAdded());
			return null;
		});
	}

	@Test
	public void whatWasAddedToOneQuestionIsNotPutOnAnother() throws Exception {
		File room = new File("../unbbayes.prs.mebn/examples/mebn/ServerRoom");
		openWindow(new File(room, "ServerRoom.ubf"), new File(room, "ServerRoom.plm"));
		ask("Alarm", "R1");
		on(() -> {
			beliefs().observe(find("Alarm(R1)"), 0);
			editor.openAsk();
			editor.getQueryPanel().setQuestion(editor.getModel().getDomainResidentNode("Temperature"), Arrays.asList("R1"));
			press("askNow");
			java.lang.reflect.Method stop = MEBNEditor.class.getDeclaredMethod("stopRun");
			stop.setAccessible(true);
			stop.invoke(editor);
			return null;
		});
		waitUntil(() -> QueryRun.getCurrent() == null);
		on(() -> {
			askAgainAtOnce();
			return null;
		});
		waitUntil(() -> QueryRun.getCurrent() == null);
		on(() -> {
			assertEquals("Temperature(R1)", answer().nameOf(answer().getAsked()));
			assertEquals(Collections.emptyList(), answer().getAdded());
			return null;
		});
	}

	/** The observation form of a node with states, which a node that was a number at the question can have become. */
	@Test
	public void theEntitiesOfAnAnswerLeaveTheValueAlone() throws Exception {
		File room = new File("../unbbayes.prs.mebn/examples/mebn/ServerRoom");
		openWindow(new File(room, "ServerRoom.ubf"), new File(room, "ServerRoom.plm"));
		on(() -> {
			Class<?> type = Class.forName(MEBNEditor.class.getName() + "$BeliefsHost");
			java.lang.reflect.Constructor<?> make = type.getDeclaredConstructor(MEBNEditor.class);
			make.setAccessible(true);
			java.lang.reflect.Method add = type.getDeclaredMethod("addObservation", ResidentNode.class, List.class);
			add.setAccessible(true);
			add.invoke(make.newInstance(editor), editor.getModel().getDomainResidentNode("Alarm"), Arrays.asList("R1"));
			layOut(editor);
			assertNotNull(((JComboBox<?>) all((Container) part("evidencePanel"), "value").get(0)).getSelectedItem());
			return null;
		});
	}

	private void askAgainAtOnce() throws Exception {
		java.lang.reflect.Method again = MEBNEditor.class.getDeclaredMethod("askAgain", boolean.class);
		again.setAccessible(true);
		again.invoke(editor, true);
	}

	@Test
	public void theLogHasTheProbabilityOfTheEvidenceOrWhyThereIsNone() throws Exception {
		askAboutDanger();
		on(() -> {
			String first = beliefs().log();
			assertTrue(first, first.matches("(?s).*The probability of the evidence is [^\n]*%\\.$"));
			beliefs().observe(answer().getAsked(), 0);
			assertEquals(2, beliefs().log().split("The probability of the evidence is", -1).length - 1);
			return null;
		});
		File room = new File("../unbbayes.prs.mebn/examples/mebn/ServerRoom");
		openWindow(new File(room, "ServerRoom.ubf"), new File(room, "ServerRoom.plm"));
		ask("Alarm", "R1");
		on(() -> {
			assertTrue(beliefs().log(), beliefs().log().contains("There is no probability here, because one exact value of Reading(S1) has none."));
			return null;
		});
	}

	@Test
	public void theLogHasNoPercentageWhenAWholeNumberWasObserved() throws Exception {
		File room = new File("../unbbayes.prs.mebn/examples/mebn/ServerRoom"), copy = folder.newFolder("whole");
		copy(room, copy, "ServerRoom.ubf", "Number_Type=\"Real[-50..150]\"", "Number_Type=\"Int[-50..150]\"");
		copy(room, copy, "ServerRoom.owl", "truncate(normal(mean: mean { r : Temperature(r) }, sd: 2), -50, 150)", "uniform(20, 40)");
		copy(room, copy, "ServerRoom.plm", "(READING S1) 28.4", "(READING S1) 28");
		copy(copy, copy, "ServerRoom.plm", "(READING S2) 27.1", "(READING S2) 27");
		openWindow(new File(copy, "ServerRoom.ubf"), new File(copy, "ServerRoom.plm"));
		ask("Alarm", "R1");
		on(() -> {
			assertFalse(status(), beliefs().log().isEmpty());
			assertFalse(beliefs().log(), beliefs().log().contains("probability of the evidence"));
			assertFalse(beliefs().log(), beliefs().log().contains("There is no probability here"));
			return null;
		});
	}

	@Test
	public void useMoreStepsAsksTheQuestionThatShowsAndFollowsUndo() throws Exception {
		File room = new File("../unbbayes.prs.mebn/examples/mebn/ServerRoom");
		openWindow(new File(room, "ServerRoom.ubf"), new File(room, "ServerRoom.plm"));
		ask("Alarm", "R1");
		on(() -> {
			press("beliefsAccuracy");
			JTextField steps = (JTextField) part("steps", JTextField.class);
			steps.setText("2");
			steps.postActionEvent();
			return null;
		});
		ask("Temperature", "R1");
		on(() -> { // another question, cancelled: the answer about the temperature stays
			editor.openAsk();
			editor.getQueryPanel().setQuestion(editor.getModel().getDomainResidentNode("Alarm"), Arrays.asList("R1"));
			press("askNow");
			press("queryStop");
			return null;
		});
		waitUntil(() -> QueryRun.getCurrent() == null);
		on(() -> {
			editor.getHeader().views.setSelectedIndex(2);
			press("beliefsUseSteps");
			return null;
		});
		waitUntil(() -> QueryRun.getCurrent() == null);
		on(() -> {
			assertEquals("Temperature(R1)", answer().nameOf(answer().getAsked()));
			assertEquals("Use 8 steps and ask", ((JButton) part("beliefsUseSteps")).getText());
			editor.getCanvas().undo();
			return null;
		});
		on(() -> { // the window shows the change in a later event
			assertEquals(2, editor.getModel().getDomainResidentNode("Temperature").getNumber().getWantedBins());
			assertEquals("Use 4 steps and ask", ((JButton) part("beliefsUseSteps")).getText());
			assertTrue(((JTextArea) part("beliefsMoreSteps")).getText().endsWith("in place of 2. Undo brings the 2 back."));
			return null;
		});
	}

	@Test
	public void aTableOfNumbersThatIsTooLargeSaysWhatHelps() throws Exception {
		File room = new File("../unbbayes.prs.mebn/examples/mebn/ServerRoom"), copy = folder.newFolder("large");
		copy(room, copy, "ServerRoom.ubf", "Number_Bins=32", "Number_Bins=64");
		copy(room, copy, "ServerRoom.owl", "any { s : Reading(s) > 30 }", "mean { s : Reading(s) } > 30");
		String facts = new String(Files.readAllBytes(new File(room, "ServerRoom.plm").toPath()), StandardCharsets.UTF_8)
				.replaceAll("\\(ASSERT \\(= \\(READING .*\\r?\\n", "").replace("(LOCATION S4) R2", "(LOCATION S4) R1");
		Files.write(new File(copy, "ServerRoom.plm").toPath(), facts.getBytes(StandardCharsets.UTF_8));
		openWindow(new File(copy, "ServerRoom.ubf"), new File(copy, "ServerRoom.plm"));
		ask("Alarm", "R1");
		on(() -> {
			assertTrue(status(), status().contains("The table of Alarm(R1) would have 33,554,432 numbers"));
			assertTrue(status(), status().endsWith("It depends on 4 numbers that nobody observed: "
					+ "Reading(S1), Reading(S2), Reading(S3), Reading(S4)."));
			assertEquals("What helps: observe one of them, or give Reading 16 steps in place of 64. With fewer steps, the answer is less close."
					+ " Undo brings the 64 back.", ((JTextArea) part("queryHelp")).getText());
			assertFalse(part("askNow").isVisible()); // it would only stop at the same table
			picture("too-large");
			press("queryAddObservation");
			layOut(editor);
			assertTrue("the form of the observation shows", isShown(part("evidencePanel")));
			assertEquals("S1", ((Entity) ((JComboBox<?>) part("argument")).getSelectedItem()).getName());
			return null;
		});
		NodeNumber[] before = new NodeNumber[1];
		on(() -> { // ends of steps that the author asked for stay, so fewer steps would not help
			ResidentNode reading = editor.getModel().getDomainResidentNode("Reading");
			before[0] = reading.getNumber();
			List<Double> ends = new ArrayList<Double>();
			for (int end = 1; end <= 40; end++) {
				ends.add((double) end);
			}
			reading.setNumber(new NodeNumber(before[0].getType(), 64, ends));
			return null;
		});
		ask("Alarm", "R1");
		on(() -> {
			assertFalse(part("queryUseSteps").isVisible());
			assertEquals("What helps: observe some of them.", ((JTextArea) part("queryHelp")).getText());
			editor.getModel().getDomainResidentNode("Reading").setNumber(before[0]);
			return null;
		});
		ask("Alarm", "R1"); // refused again, with the same button
		on(() -> {
			press("queryUseSteps");
			return null;
		});
		waitUntil(() -> QueryRun.getCurrent() == null);
		on(() -> {
			assertEquals(16, editor.getModel().getDomainResidentNode("Reading").getNumber().getWantedBins());
			assertEquals("Alarm(R1)", answer().nameOf(answer().getAsked()));
			return null;
		});
	}

	@Test
	public void theNumbersThatNobodyObservedAreSaidAsOneOrAtMostFive() throws Exception {
		SSBNTableTooLargeException one = new SSBNTableTooLargeException("", "A", 1, 9000, 5000);
		one.setUnobserved(Arrays.asList("Reading(S1)"), null, Arrays.asList("S1"));
		SSBNTableTooLargeException seven = new SSBNTableTooLargeException("", "A", 7, 9000, 5000);
		seven.setUnobserved(Arrays.asList("B(1)", "B(2)", "B(3)", "B(4)", "B(5)", "B(6)", "B(7)"), null, Arrays.asList("1"));
		Words words = new Words(Locale.ENGLISH);
		MultiEntityBayesianNetwork model = new MultiEntityBayesianNetwork("m");
		assertTrue(QueryProblem.reason(one, model, words).endsWith(" Nobody observed Reading(S1)."));
		assertTrue(QueryProblem.reason(seven, model, words)
				.endsWith(" It depends on 7 numbers that nobody observed: B(1), B(2), B(3), B(4), B(5) and 2 more."));
	}

	@Test
	public void aTableThatIsTooLargeStillSaysWhatHelpsWhenNoStepsCanBeGiven() throws Exception {
		ResidentNode shares = new ResidentNode("N", new MFrag("F", new MultiEntityBayesianNetwork("m")));
		shares.setNumber(new NodeNumber(NumericType.real(0, 10), 64, Collections.<Double>emptyList()));
		shares.setTableFunction("lpd2\nbins { 0..5: 0.3, 5..10: 0.7 }");
		SSBNTableTooLargeException large = new SSBNTableTooLargeException("", "N", 0, 9000, 5000);
		large.setFewerSteps(shares, 32);
		assertTrue(QueryProblem.reason(large, shares.getMFrag().getMultiEntityBayesianNetwork(), new Words(Locale.ENGLISH))
				.endsWith(" With fewer entities in the knowledge base, it gets smaller."));
	}

	@Test
	public void anUncertainFindingNextToANumberIsSaidAndShown() throws Exception {
		File room = new File("../unbbayes.prs.mebn/examples/mebn/ServerRoom");
		openWindow(new File(room, "ServerRoom.ubf"), new File(room, "ServerRoom.plm"));
		on(() -> {
			ResidentNode cooling = editor.getModel().getDomainResidentNode("Cooling");
			ObjectEntityInstance r1 = editor.getModel().getObjectEntityContainer().getEntityInstanceByName("R1");
			ObjectEntityInstance r2 = editor.getModel().getObjectEntityContainer().getEntityInstanceByName("R2");
			for (RandomVariableFinding old : new ArrayList<RandomVariableFinding>(cooling.getRandomVariableFindingList())) {
				cooling.removeRandomVariableFinding(old);
			}
			cooling.addRandomVariableFinding(new RandomVariableFinding(cooling, new ObjectEntityInstance[] {r2},
					(Entity) cooling.getPossibleValueListIncludingEntityInstances().get(0), editor.getModel())); // listed first, and certain
			float[] chances = new float[cooling.getPossibleValueListIncludingEntityInstances().size()];
			Arrays.fill(chances, 1f / chances.length);
			List<Float> numbers = new ArrayList<Float>();
			for (float chance : chances) {
				numbers.add(chance);
			}
			cooling.addRandomVariableFinding(new RandomVariableFinding(cooling, new ObjectEntityInstance[] {r1},
					new SoftEvidenceEntity("uncertain", numbers, false), editor.getModel()));
			return null;
		});
		ask("Alarm", "R1");
		on(() -> {
			assertTrue(status(), status().endsWith("The evidence of Cooling(R1) is uncertain, and that isn't possible in a network with a number."));
			assertEquals("What helps: a node for the reading, with a table that says how often it is wrong.",
					((JTextArea) part("queryHelp")).getText());
			assertFalse(part("queryOptions").isVisible());
			picture("uncertain");
			press("queryShowEvidence");
			layOut(editor);
			assertTrue("the observations of Cooling show", isShown(part("evidencePanel")));
			assertEquals("Cooling", editor.getEvidenceTree().getSelected().getName());
			return null;
		});
		on(() -> {
			JButton focused = (JButton) editor.getFocusAskedFor();
			String spoken = focused.getAccessibleContext().getAccessibleName();
			assertTrue(spoken, spoken.contains("R1"));
			((JButton) focused).doClick(0);
			assertTrue(status(), status().startsWith("Removed uncertain evidence: Cooling(R1)."));
			pressStatus("Ask again");
			return null;
		});
		waitUntil(() -> QueryRun.getCurrent() == null);
		on(() -> {
			assertFalse(status(), status().contains("uncertain"));
			return null;
		});
	}

	@Test
	public void anAlgorithmThatDoesNotKnowNumbersHasALinkToTheOptions() throws Exception {
		File room = new File("../unbbayes.prs.mebn/examples/mebn/ServerRoom");
		openWindow(new File(room, "ServerRoom.ubf"), new File(room, "ServerRoom.plm"));
		ISSBNGenerator usual = commands().getSSBNGenerator();
		commands().setSSBNGenerator(new BayesBallSSBNGenerator());
		try {
			ask("Alarm", "R1");
			on(() -> {
				assertTrue(part("queryOptions").isVisible());
				assertFalse(part("queryHelp").isVisible());
				assertFalse(part("queryShowEvidence").isVisible());
				picture("algorithm");
				return null;
			});
		} finally {
			commands().setSSBNGenerator(usual);
		}
	}

	/** Copies a file, with one text in it replaced. */
	private static void copy(File from, File to, String name, String old, String with) throws Exception {
		String text = new String(Files.readAllBytes(new File(from, name).toPath()), StandardCharsets.UTF_8);
		assertTrue(name + " has no " + old, text.contains(old));
		Files.write(new File(to, name).toPath(), text.replace(old, with).getBytes(StandardCharsets.UTF_8));
	}

	@Test
	public void theProbabilityInTheLogIsThatOfTheEvidence() throws Exception {
		askAboutDanger();
		on(() -> {
			double before = lastProbability();
			double belief = answer().beliefIn(answer().getAsked(), 0);
			beliefs().observe(answer().getAsked(), 0);
			assertEquals(before * belief, lastProbability(), before * belief * 0.02); // both are written with three digits
			return null;
		});
	}

	/** @return the last percentage of the log, as a number */
	private double lastProbability() {
		java.util.regex.Matcher line = java.util.regex.Pattern.compile("The probability of the evidence is (\\S+)%\\.").matcher(beliefs().log());
		double last = Double.NaN;
		while (line.find()) {
			last = Double.parseDouble(line.group(1).replace(",", ""));
		}
		return last;
	}

	@Test
	public void theProbabilityOfTheEvidenceHasThreeDigits() {
		assertEquals("0.042%", Answer.percentText(0.00042f, Math.log(0.00042), Locale.US));
		assertEquals("0.00149%", Answer.percentText(0.0000149f, Math.log(0.0000149), Locale.US));
		assertEquals("12.3%", Answer.percentText(0.12345f, Math.log(0.12345), Locale.US));
		assertEquals("100%", Answer.percentText(1f, 0, Locale.US));
		assertEquals("5.42E-10%", Answer.percentText(5.41735e-12f, Math.log(5.41735e-12), Locale.US));
		assertEquals("1.00E-4%", Answer.percentText(9.9999e-7f, Math.log(9.9999e-7), Locale.US));
		assertEquals("0,042%", Answer.percentText(0.00042f, Math.log(0.00042), Locale.forLanguageTag("pt-BR")));
		assertEquals("1.00E-60%", Answer.percentText(0f, Math.log(1e-62), Locale.US));
	}

	@Test
	public void theLogOfAQuestionIsForgottenWhenTheAnswerIsElsewhere() throws Exception {
		askAboutDanger();
		on(() -> {
			assertFalse(beliefs().log().isEmpty());
			beliefs().setElsewhere("a window", () -> true);
			assertEquals("", beliefs().log());
			return null;
		});
	}

	@Test
	public void newProbabilitiesInAQuestionWithNumbersGiveTheBeliefsOfTheQuery() throws Exception {
		File room = new File("../unbbayes.prs.mebn/examples/mebn/ServerRoom");
		openWindow(new File(room, "ServerRoom.ubf"), new File(room, "ServerRoom.plm"));
		on(() -> {
			ResidentNode node = editor.getModel().getDomainResidentNode("Alarm"); // a probability on a parent of a number is refused
			Map<Entity, Double> numbers = new LinkedHashMap<>();
			for (Entity state : node.getPossibleValueList()) {
				numbers.put(state, numbers.isEmpty() ? 70d : 30d);
			}
			ObjectEntityInstance room1 = commands().getModel().getObjectEntityContainer().getEntityInstanceByName("R1");
			node.addRandomVariableFinding(new RandomVariableFinding(node, new ObjectEntityInstance[] { room1 },
					new UncertainEvidence("uncertain", node, numbers, false), editor.getModel()));
			java.lang.reflect.Field field = MEBNEditor.class.getDeclaredField("classic");
			field.setAccessible(true);
			((ClassicViews) field.get(editor)).controller().setToIncludeSoftEvidences(true);
			return null;
		});
		ask("Alarm", "R1");
		on(() -> {
			assertNotNull(status(), answer());
			Query query = new MEBNQueryService().createQuery(editor.getModel(), "Alarm", new String[] { "R1" });
			Network expected = commands().query(Collections.singletonList(query), () -> false).getNetwork();
			for (Node node : expected.getNodes()) {
				Node shown = answer().getNodes().stream().filter(one -> node.getName().equals(one.getName())).findFirst().orElse(null);
				if (shown == null) {
					continue;
				}
				for (int state = 0; state < node.getStatesSize(); state++) {
					assertEquals(node.getName(), ((ProbabilisticNode) node).getMarginalAt(state), answer().beliefIn(shown, state), 1e-4f);
				}
			}
			assertEquals(70f / 100, answer().beliefIn(find("Alarm(R1)"), 0), 1e-4f);
			return null;
		});
	}

	/** The second calculation, which gets the answer ready for the view, is on the same thread; a click then takes the answer away too. */
	@Test
	public void cancelWhileTheAnswerIsMadeReadyGivesNoAnswer() throws Exception {
		File room = new File("../unbbayes.prs.mebn/examples/mebn/ServerRoom");
		openWindow(new File(room, "ServerRoom.ubf"), new File(room, "ServerRoom.plm"));
		QueryRun[] run = new QueryRun[1];
		QueryRun.Result[] result = new QueryRun.Result[1];
		on(() -> {
			Query query = new MEBNQueryService().createQuery(editor.getModel(), "Alarm", new String[] { "R1" });
			run[0] = new QueryRun("test", commands(), query, ssbn -> run[0].cancel(), ended -> result[0] = ended, System::currentTimeMillis);
			assertTrue(run[0].start());
			return null;
		});
		waitUntil(() -> result[0] != null);
		assertTrue(result[0].stopped);
		assertNull(result[0].answer);
	}

	@Test
	public void anArgumentThatTheNodeGotSinceTheQuestionIsForTheUserToChoose() throws Exception {
		File room = new File("../unbbayes.prs.mebn/examples/mebn/ServerRoom");
		openWindow(new File(room, "ServerRoom.ubf"), new File(room, "ServerRoom.plm"));
		ask("Alarm", "R1");
		int before = countObservations();
		on(() -> {
			ResidentNode node = editor.getModel().getDomainResidentNode("Temperature");
			OrdinaryVariable other = new OrdinaryVariable("other", node.getOrdinaryVariableList().get(0).getValueType(), node.getMFrag());
			node.getMFrag().addOrdinaryVariable(other);
			node.addArgument(other, true);
			beliefs().choose(find("Temperature(R1)"));
			layOut(editor);
			press("beliefsAddObservation");
			layOut(editor);
			List<Component> choices = all((Container) part("evidencePanel"), "argument");
			assertEquals(2, choices.size());
			assertNull(((JComboBox<?>) choices.get(1)).getSelectedItem());
			((JTextField) part("number", JTextField.class)).setText("28");
			press("addObservation");
			assertEquals(before, countObservations());
			return null;
		});
	}

	@Test
	public void anAnswerInOneStepIsAskedAgainWithTwiceTheSteps() throws Exception {
		File room = new File("../unbbayes.prs.mebn/examples/mebn/ServerRoom");
		openWindow(new File(room, "ServerRoom.ubf"), new File(room, "ServerRoom.plm"));
		ask("Alarm", "R1");
		on(() -> {
			assertTrue(((JTextArea) part("beliefsClose")).getText().startsWith("\u2248 Close, not exact"));
			press("beliefsAccuracy");
			JTextField steps = (JTextField) part("steps", JTextField.class);
			steps.setText("2");
			steps.postActionEvent();
			return null;
		});
		ask("Temperature", "R1");
		on(() -> {
			assertTrue(status(), answer().isInOneStep(answer().getAsked()));
			picture("one-step");
			JButton use = (JButton) part("beliefsUseSteps");
			assertEquals("Use 4 steps and ask", use.getText());
			assertEquals("This changes the model: Temperature gets 4 steps in place of 2. Undo brings the 2 back.",
					((JTextArea) part("beliefsMoreSteps")).getText());
			press("beliefsAccuracy"); // to the page, where the steps are changed, and back
			JTextField steps = (JTextField) part("steps", JTextField.class);
			steps.setText("3");
			steps.postActionEvent();
			editor.getHeader().views.setSelectedIndex(2);
			assertEquals("Use 6 steps and ask", use.getText());
			use.doClick();
			return null;
		});
		waitUntil(() -> QueryRun.getCurrent() == null);
		on(() -> {
			assertEquals(6, answer().residentOf(answer().getAsked()).getNumber().getWantedBins());
			return null;
		});
	}

	private Node find(String name) {
		return answer().getNodes().stream().filter(one -> answer().nameOf(one).equalsIgnoreCase(name)).findFirst()
				.orElseThrow(() -> new AssertionError("no " + name + " in " + answer().getNodes().stream().map(answer()::nameOf).collect(java.util.stream.Collectors.toList())));
	}

	@Test
	public void uncertainEvidenceHasNoCheck() throws Exception {
		on(() -> {
			ResidentNode node = editor.getModel().getDomainResidentNode("StarshipClass");
			RandomVariableFinding known = node.getRandomVariableFindingList().stream()
					.filter(one -> one.getArguments()[0].getName().equals("ST2")).findFirst().get();
			Map<Entity, Double> numbers = new LinkedHashMap<>();
			for (Entity state : node.getPossibleValueList()) {
				numbers.put(state, state == known.getState() ? 70d : 10d);
			}
			node.removeRandomVariableFinding(known);
			node.addRandomVariableFinding(new RandomVariableFinding(node, known.getArguments(),
					new UncertainEvidence("uncertain", node, numbers, true), editor.getModel()));
			java.lang.reflect.Field field = MEBNEditor.class.getDeclaredField("classic");
			field.setAccessible(true);
			((ClassicViews) field.get(editor)).controller().setToIncludeSoftEvidences(true);
			return null;
		});
		askAboutDanger();
		on(() -> {
			for (Component all : all((Container) part("evidence"), "nodeValuesAll")) {
				((AbstractButton) all).doClick(0);
			}
			layOut(editor);
			assertEquals("StarshipClass(ST2), uncertain", rows("evidence").stream().filter(row -> row.contains("uncertain")).findFirst().get());
			for (Component row : all((Container) part("evidence"), "nodeValue")) {
				boolean uncertain = row.getAccessibleContext().getAccessibleName().contains("uncertain");
				assertEquals(row.getAccessibleContext().getAccessibleName(), !uncertain, hasGreen(row));
			}
			return null;
		});
	}

	private static boolean hasGreen(Component part) {
		BufferedImage image = new BufferedImage(part.getWidth(), part.getHeight(), BufferedImage.TYPE_INT_RGB);
		part.printAll(image.getGraphics());
		int green = CanvasPalette.current().observed().getRGB();
		for (int x = 0; x < image.getWidth(); x++) {
			for (int y = 0; y < image.getHeight(); y++) {
				if (image.getRGB(x, y) == green) {
					return true;
				}
			}
		}
		return false;
	}

	/** @return where a card is in the window, whatever scrolls or moves around it */
	private Point placeOf(String name) {
		Rectangle box = beliefs().getCanvas().boxOf(node(name));
		double zoom = beliefs().getCanvas().getZoom();
		return SwingUtilities.convertPoint(beliefs().getCanvas(), (int) (box.x * zoom), (int) (box.y * zoom), editor);
	}

	/** The words get longer after the row was laid out, and there is room for all of them. */
	@Test
	public void theKnowledgeBasesButtonShowsAllItsWords() throws Exception {
		on(() -> {
			Header header = new Header(new Words(Locale.ENGLISH));
			JFrame frame = new JFrame(); // never shown; a row outside a window keeps the widths that it read first
			try {
				frame.add(header);
				frame.addNotify();
				frame.setSize(1000, 100);
				frame.validate();
				header.setObservations(1234);
				frame.validate();
				JButton button = (JButton) all(header, "knowledgeBase").get(0);
				assertEquals("Knowledge base: 1234 observations", button.getText());
				assertEquals(button.getPreferredSize().width, button.getWidth());
			} finally {
				frame.dispose();
			}
			return null;
		});
	}

	/** <i>Absurd</i> goes away from one card, and still each card is where it was, so that a second click takes the observation back. */
	@Test
	public void noCardMovesWhenAStateIsClicked() throws Exception {
		askAboutDanger();
		on(() -> {
			Point parent = placeOf("OperatorSpecies(ST3)"), asked = placeOf("DangerToSelf(ST0, T0)");
			int states = answer().statesOf(node("OperatorSpecies(ST3)")).size();
			click("HarmPotential(ST3, T0)", "true");
			layOut(editor);
			assertEquals("one state fewer", states - 1, answer().statesOf(node("OperatorSpecies(ST3)")).size());
			assertEquals(parent, placeOf("OperatorSpecies(ST3)"));
			assertEquals(asked, placeOf("DangerToSelf(ST0, T0)"));
			assertEquals("HarmPotential(ST3, T0), true, observed", rows("beliefsParents").get(2));
			return null;
		});
	}

	@Test
	public void anObservationOfTheKnowledgeBaseIsExplainedAndStays() throws Exception {
		askAboutDanger();
		on(() -> {
			chooseInList(node("CloakMode(ST1)"));
			click("CloakMode(ST1)", "true");
			assertEquals("19", text("evidenceCount"));
			assertTrue(text("beliefsKnown"), text("beliefsKnown").startsWith("The network was built from this observation."));
			assertFalse("there is nothing to press", part("beliefsBars").isFocusable());
			return null;
		});
	}

	// ---- the model changes ----

	@Test
	public void afterAChangeTheStatusLineOffersToAskAgain() throws Exception {
		askAboutDanger();
		Answer first = answer();
		on(() -> {
			editor.getHeader().views.setSelectedIndex(0);
			editor.getController().editedElsewhere();
			return null;
		});
		on(() -> {
			assertSame("the answer stays", first, answer());
			editor.getHeader().views.setSelectedIndex(2);
			assertEquals("The model has changed since this answer.", status());
			pressStatus("Ask again");
			return null;
		});
		waitUntil(() -> QueryRun.getCurrent() == null);
		on(() -> {
			assertFalse(first == answer());
			assertEquals("DangerToSelf(ST0, T0)", text("beliefsNode"));
			assertEquals("40 nodes, 69 arcs, and 19 of the 36 observations in the knowledge base.", status());
			return null;
		});
	}

	private void pressStatus(String word) {
		for (Component button : buttons(editor.getStatus())) {
			if (word.equals(((AbstractButton) button).getText()) && button.isVisible()) {
				((AbstractButton) button).doClick(0);
				return;
			}
		}
		fail("no " + word + " after " + status());
	}

	private static List<Component> buttons(Container parent) {
		List<Component> found = new ArrayList<>();
		for (Component child : parent.getComponents()) {
			if (child instanceof AbstractButton) {
				found.add(child);
			} else if (child instanceof Container) {
				found.addAll(buttons((Container) child));
			}
		}
		return found;
	}

	@Test
	public void askAgainOpensTheSameQuestionAndAnMFragCanBeOpened() throws Exception {
		askAboutDanger();
		on(() -> {
			chooseInList(node("HarmPotential(ST3, T0)"));
			press("openItsMFrag");
			assertEquals(0, editor.getHeader().views.getSelectedIndex());
			ResidentNode harm = editor.getModel().getDomainResidentNode("HarmPotential");
			assertSame(harm.getMFrag(), editor.getController().getCurrentMFrag());
			assertSame(harm, editor.getController().getSelectedNode());
			editor.getHeader().views.setSelectedIndex(2);
			editor.getQueryPanel().setNode(harm);
			press("beliefsAskAgain");
			assertTrue(editor.isAsking());
			assertEquals("DangerToSelf", editor.getQueryPanel().getNode().getName());
			assertEquals(Arrays.asList("ST0", "T0"), editor.getQueryPanel().getNames());
			return null;
		});
	}

	// ---- other networks ----

	/** What an algorithm does to its result. */
	private void change(Consumer<SSBN> change) {
		ISSBNGenerator real = commands().getSSBNGenerator();
		commands().setSSBNGenerator((ISSBNGenerator) Proxy.newProxyInstance(getClass().getClassLoader(), new Class<?>[] {ISSBNGenerator.class},
				(proxy, method, arguments) -> {
					Object result = method.invoke(real, arguments);
					if (result instanceof SSBN) {
						change.accept((SSBN) result);
					}
					return result;
				}));
	}

	@Test
	public void warningsHaveALineWithTheirNumberAndAList() throws Exception {
		change(ssbn -> ssbn.setWarningList(Arrays.asList(new SSBNWarning(SSBNWarning.CONTEXT_NODE_FAILURE, null, null, "MFrag", "condition"),
				new SSBNWarning(SSBNWarning.CONTEXT_NODE_FAILURE, null, null, "MFrag", "condition"))));
		askAboutDanger();
		on(() -> {
			// the third one: these observations aren't checked together for an algorithm that isn't the Default one (#4652)
			assertEquals("3 warnings while building this network", text("beliefsWarnings"));
			press("showWarnings");
			assertEquals("Warnings", dialogs.get(0).getTitle());
			assertFalse(((JTextArea) all(dialogs.get(0), "answerText").get(0)).getText().isEmpty());
			return null;
		});
	}

	/** Opens a model where two reports are about Obj1, and gives each report of the names new probabilities of 20%, 30% and 50%. */
	private void askAboutReports(String... reports) throws Exception {
		openWithNumbers("ImageTypeReport", reports);
		ask("ObjectType", "Obj1");
	}

	/** The same, about the entities of any node with the states NonVehicle, Tracked and Wheeled. */
	private void openWithNumbers(String about, String... entities) throws Exception {
		File vehicles = new File("examples/mebn/VehicleIdentification"), facts = folder.newFile();
		String text = new String(Files.readAllBytes(new File(vehicles, "VehicleIdentification.plm").toPath()), StandardCharsets.UTF_8);
		Files.write(facts.toPath(), text.replace("(REPORTEDOBJECT RPT2) OBJ2", "(REPORTEDOBJECT RPT2) OBJ1")
				.replace("(REPORTEDREGION RPT2) RGN2", "(REPORTEDREGION RPT2) RGN1").getBytes(StandardCharsets.UTF_8));
		openWindow(new File(vehicles, "VehicleIdentification.ubf"), facts);
		on(() -> {
			ResidentNode node = editor.getModel().getDomainResidentNode(about);
			for (String entity : entities) {
				ObjectEntityInstance argument = editor.getModel().getObjectEntityContainer().getEntityInstanceByName(entity);
				node.addRandomVariableFinding(new RandomVariableFinding(node, new ObjectEntityInstance[] {argument},
						new SoftEvidenceEntity("uncertain", Arrays.asList(0.2f, 0.3f, 0.5f), false), editor.getModel()));
			}
			return null;
		});
	}

	/** Two nodes with new probabilities move each other, so the user reads where each of them ended (#3482). */
	@Test
	public void nodesThatMissTheirNumbersHaveALineAListAndASentence() throws Exception {
		askAboutReports("Rpt1", "Rpt2");
		on(() -> {
			List<NewProbabilities> missed = answer().getMissed();
			assertEquals(2, missed.size());
			NewProbabilities first = missed.get(0);
			String name = answer().nameOf((Node) first.getNode()), state = first.getStateName(first.getFarthestState());
			String line = text("beliefsMissed");
			assertTrue(line, line.matches("2 nodes didn't end on your numbers\\. The largest difference: " + Pattern.quote(name) + ", where you gave " + state
					+ " (20|30|50)%, and it is \\d+\\.\\d%\\."));
			assertEquals("for a screen reader", line, part("beliefsMissed").getAccessibleContext().getAccessibleName());
			assertNull("the asked node got no numbers", text("beliefsMissedHere"));

			press("showMissed");
			JDialog list = dialogs.get(0);
			assertEquals("Nodes that didn't end on your numbers", list.getTitle());
			assertEquals(2, all(list, "missedNode").size());
			assertEquals(name, ((AbstractButton) all(list, "missedNode").get(0)).getText());
			List<JLabel> cells = new ArrayList<>();
			for (Component cell : ((Container) all(list, "missedList").get(0)).getComponents()) {
				if (cell instanceof JLabel) {
					cells.add((JLabel) cell);
				}
			}
			assertEquals("State, You gave, In the answer", cells.subList(0, 3).stream().map(JLabel::getText).collect(Collectors.joining(", ")));
			int states = answer().statesOf((Node) first.getNode()).size();
			assertEquals("a heading and all the states of both", 2 * 3 * (1 + states), cells.size());
			for (int i = 0; i < states; i++) {
				int at = answer().statesOf((Node) first.getNode()).get(i);
				JLabel cell = cells.get(3 + 3 * i);
				assertEquals(first.getStateName(at), cell.getText());
				assertEquals(cell.getText(), first.isMissed(at), cell.getFont().isBold());
			}

			((AbstractButton) all(list, "missedNode").get(0)).doClick(0);
			assertEquals("a click selects the node", line.substring(line.indexOf(name) + name.length()).replace(", where", ":"),
					text("beliefsMissedHere").substring((name + " didn't end on your numbers").length()));
			return null;
		});
	}

	/** Every node on its numbers: nothing to say. */
	@Test
	public void theLineAboutMissedNumbersFollowsWhatTheUserTries() throws Exception {
		askAboutReports("Rpt1");
		on(() -> {
			assertNull("one node is on its numbers", text("beliefsMissed"));
			click("ObjectType(Obj1)", "Tracked");
			assertNull("also with an observation that the user tries", text("beliefsMissed"));
			return null;
		});
		askAboutReports("Rpt1", "Rpt2");
		on(() -> {
			String before = text("beliefsMissed");
			assertNotNull(before);
			click("ObjectType(Obj1)", "Tracked");
			assertFalse("the numbers moved", before.equals(text("beliefsMissed")));
			click("ObjectType(Obj1)", "Tracked");
			assertEquals("taken back", before, text("beliefsMissed"));
			for (Node node : answer().getNodes()) { // everything that the reports share
				if (!answer().isKnown(node) && answer().observedState(node) == null) {
					beliefs().observe(node, answer().mostLikely(node));
				}
			}
			assertNull("each is on its numbers", text("beliefsMissed"));
			return null;
		});
	}

	private JDialog openMissedList() {
		press("showMissed");
		return dialogs.get(dialogs.size() - 1);
	}

	private static String numbers(JDialog list) {
		return Arrays.stream(((Container) all(list, "missedList").get(0)).getComponents())
				.map(cell -> cell instanceof JLabel ? ((JLabel) cell).getText() : ((AbstractButton) cell).getText()).collect(Collectors.joining(" "));
	}

	@Test
	public void theListOfMissedNumbersFollowsTheAnswerAndClosesWithIt() throws Exception {
		askAboutReports("Rpt1", "Rpt2");
		on(() -> {
			JDialog list = openMissedList();
			String before = numbers(list);
			click("ObjectType(Obj1)", "Tracked");
			String now = numbers(list);
			assertFalse("it follows what the user tries", before.equals(now));
			for (NewProbabilities numbers : answer().getMissed()) {
				int state = numbers.getFarthestState();
				assertTrue(now, now.contains(new PercentText(1, Locale.ENGLISH).format(numbers.getInAnswer(state))));
			}
			click("ObjectType(Obj1)", "Tracked");
			assertEquals(before, numbers(list));

			press("showMissed");
			assertEquals("the open one comes to the front", 1, dialogs.size());

			for (Node node : answer().getNodes()) {
				if (!answer().isKnown(node) && answer().observedState(node) == null) {
					beliefs().observe(node, answer().mostLikely(node));
				}
			}
			assertNull(text("beliefsMissed"));
			assertFalse("every node is on its numbers", list.isDisplayable());
			return null;
		});
	}

	@Test
	public void theListOfMissedNumbersClosesWithAnotherAnswerAndWithNone() throws Exception {
		askAboutReports("Rpt1", "Rpt2");
		JDialog first = on(this::openMissedList);
		ask("ObjectType", "Obj1");
		on(() -> {
			assertFalse("another answer", first.isDisplayable());
			JDialog second = openMissedList();
			assertTrue(second != first && second.isDisplayable());
			beliefs().forget();
			assertFalse("no answer", second.isDisplayable());
			return null;
		});
	}

	@Test
	public void escClosesTheListOfMissedNumbers() throws Exception {
		askAboutReports("Rpt1", "Rpt2");
		on(() -> {
			JDialog list = openMissedList();
			list.getRootPane().getActionForKeyStroke(KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0)).actionPerformed(null);
			assertFalse(list.isDisplayable());
			assertTrue("Show opens a new one", openMissedList().isDisplayable());
			return null;
		});
	}

	/** Only a wheeled vehicle is very fast, so the numbers for the other types couldn't be kept. */
	@Test
	public void anObservationThatRulesOutAStateWithANumberIsNotAdded() throws Exception {
		openWithNumbers("ObjectType", "Obj1");
		ask("Speed", "Obj1", "T0");
		on(() -> {
			Node type = node("ObjectType(Obj1)"), speed = node("Speed(Obj1, T0)");
			String first = beliefs().textOf(type);
			int state = 0;
			while (!speed.getStateAt(state).equals("VeryFast")) {
				state++;
			}
			beliefs().observe(speed, state);
			assertEquals("Speed(Obj1, T0) = VeryFast can't be true together with the evidence. It wasn't added.", text("beliefsRefused"));
			assertEquals(first, beliefs().textOf(type));
			return null;
		});
	}

	@Test
	public void aLongNameIsCutInTheMiddle() {
		assertEquals("ImageTypeReport(Rpt1)", MissedNumbers.shorter("ImageTypeReport(Rpt1)"));
		String cut = MissedNumbers.shorter("AnExtremelyLongNameOfAReportAboutTheTypeOfAnObject(Report_1, Region_1)");
		assertEquals(48, cut.length());
		assertTrue(cut, cut.startsWith("AnExtremelyLong") && cut.contains("\u2026") && cut.endsWith("(Report_1, Region_1)"));
	}

	/** An influence diagram can't be shown here. */
	@Test
	public void anAnswerWithDecisionsHasAWindowAndTheViewSaysWhere() throws Exception {
		change(ssbn -> {
			UtilityNode utility = new UtilityNode();
			utility.setName("Cost");
			ssbn.getNetwork().addNode(utility);
		});
		ask("HarmPotential", "ST4", "T0");
		on(() -> {
			assertEquals(1, windows.size());
			assertEquals(2, editor.getHeader().views.getSelectedIndex());
			assertNull(answer());
			assertEquals("The answer is in the window \"HarmPotential(ST4, T0)\"", text("beliefsElsewhere"));
			windows.get(0).dispose();
			press("beliefsShowIt");
			assertEquals("The window with the answer was closed.", text("beliefsElsewhere"));
			press("beliefsShowIt"); // it asks again now
			assertTrue(editor.isAsking());
			return null;
		});
	}

	// ---- files ----

	@Test
	public void theNetworkThePictureAndTheLogCanBeSaved() throws Exception {
		askAboutDanger();
		File network = new File(folder.getRoot(), "answer"), picture = new File(folder.getRoot(), "answer.png");
		on(() -> {
			beliefs().getFiles().setChoose(chooser -> {
				assertEquals("DangerToSelf_ST0_T0.net", chooser.getSelectedFile().getName());
				return network;
			});
			press("saveNetwork");
			assertEquals("Saved as answer.net.", status());
			beliefs().getFiles().setChoose(chooser -> picture);
			press("saveBeliefsPicture");
			assertEquals("Saved as answer.png.", status());
			return null;
		});
		assertNotNull("files keep today's names", ((Network) new NetIO().load(new File(folder.getRoot(), "answer.net"))).getNode("DangerToSelf__ST0_T0"));
		Rectangle shown = on(() -> beliefs().getCanvas().getContentBounds());
		assertEquals("all of it, twice as sharp", 2 * shown.width, ImageIO.read(picture).getWidth());
		on(() -> {
			for (Component item : editor.moreMenu().getComponents()) {
				if (item instanceof AbstractButton && !"options".equals(item.getName()) && !"savePicture".equals(item.getName())) {
					assertTrue(item.getName(), item.isEnabled());
					((AbstractButton) item).doClick(0);
				}
			}
			assertEquals(Arrays.asList("Print", "Show log"), Arrays.asList(dialogs.get(0).getTitle(), dialogs.get(1).getTitle()));
			assertTrue(((JTextArea) all(dialogs.get(1), "answerText").get(0)).getText().length() > 100);
			return null;
		});
	}

	/** A picture is for other people: it shows no selection, and the view keeps the one it had (#3868). */
	@Test
	public void savedPicturesShowNoSelection() throws Exception {
		askAboutDanger();
		on(() -> {
			BeliefCanvas beliefsCanvas = beliefs().getCanvas();
			Node shown = beliefsCanvas.getSelectedNode(); // the node asked about
			editor.getHeader().views.setSelectedIndex(2);
			beliefsCanvas.setSelectedNode(null);
			layOut(editor);
			BufferedImage plain = image(AnswerFiles.pictureOf(beliefsCanvas, 0));
			beliefsCanvas.setSelectedNode(shown);
			assertSameImage(plain, image(AnswerFiles.pictureOf(beliefsCanvas, 0)));
			assertEquals(shown, beliefsCanvas.getSelectedNode());

			editor.getHeader().views.setSelectedIndex(0);
			layOut(editor);
			UShape shape = Arrays.stream(editor.getCanvas().getComponents()).filter(each -> each instanceof UShape && ((UShape) each).getNode() != null)
					.map(each -> (UShape) each).findFirst().get();
			shape.setState(UShape.STATE_NONE, null);
			plain = image(AnswerFiles.pictureOf(editor.getCanvas(), 0));
			shape.setState(UShape.STATE_SELECTED, null);
			assertSameImage(plain, image(AnswerFiles.pictureOf(editor.getCanvas(), 0)));
			assertEquals(UShape.STATE_SELECTED, shape.getState());
			return null;
		});
	}

	private static BufferedImage image(JComponent picture) {
		BufferedImage image = new BufferedImage(picture.getWidth(), picture.getHeight(), BufferedImage.TYPE_INT_RGB);
		Graphics2D g = image.createGraphics();
		picture.paint(g);
		g.dispose();
		return image;
	}

	private static void assertSameImage(BufferedImage expected, BufferedImage actual) {
		assertEquals(expected.getWidth(), actual.getWidth());
		assertEquals(expected.getHeight(), actual.getHeight());
		int width = expected.getWidth(), height = expected.getHeight();
		assertArrayEquals(expected.getRGB(0, 0, width, height, null, 0, width), actual.getRGB(0, 0, width, height, null, 0, width));
	}

	/** The Map's picture says how many dots an inch has, and is light and on white in the dark theme too (#4745). */
	@Test
	public void theMapsPictureIsReadyForAPaper() throws Exception {
		File file = new File(folder.getRoot(), "map.png");
		on(() -> {
			beliefs().getFiles().setChoose(chooser -> file);
			editor.getHeader().views.setSelectedIndex(1);
			layOut(editor);
			JComponent map = editor.getMap().picture();
			BufferedImage light = image(map);
			assertEquals("the margin is white", 0xffffffff, light.getRGB(0, 0));
			Object window = UIManager.put("Panel.background", Color.BLACK); // what makes the drawing dark
			try {
				assertSameImage(light, image(editor.getMap().picture()));
			} finally {
				UIManager.put("Panel.background", window);
			}
			saveAsPicture();
			BufferedImage saved = ImageIO.read(file);
			double onPage = Math.min(468.0 / map.getWidth(), 600.0 / map.getHeight()); // in points
			double dpi = saved.getWidth() * 72 / (map.getWidth() * onPage);
			assertTrue(dpi + " dots per inch", dpi >= 299);
			try (ImageInputStream in = ImageIO.createImageInputStream(file)) {
				ImageReader reader = ImageIO.getImageReaders(in).next();
				reader.setInput(in);
				IIOMetadata data = reader.getImageMetadata(0);
				NodeList size = ((IIOMetadataNode) data.getAsTree("javax_imageio_png_1.0")).getElementsByTagName("pHYs");
				IIOMetadataNode says = (IIOMetadataNode) size.item(0);
				assertEquals("meter", says.getAttribute("unitSpecifier"));
				assertEquals("the file says it", dpi / 0.0254, Double.parseDouble(says.getAttribute("pixelsPerUnitXAxis")), 2);
			}
			return null;
		});
	}

	/** <i>Save as picture…</i> is one command of the menu, and saves what shows: the canvas, the map or the answer. */
	@Test
	public void eachViewSavesItsOwnPicture() throws Exception {
		askAboutDanger();
		File file = new File(folder.getRoot(), "picture.png");
		on(() -> {
			beliefs().getFiles().setChoose(chooser -> file);
			List<BufferedImage> pictures = new ArrayList<>();
			for (int view : new int[] {2, 1, 0}) {
				editor.getHeader().views.setSelectedIndex(view);
				layOut(editor);
				saveAsPicture();
				pictures.add(ImageIO.read(file));
				assertTrue(file.delete());
			}
			assertEquals(2 * beliefs().getCanvas().getContentBounds().width, pictures.get(0).getWidth());
			// the Map's picture is for a paper: 300 dots per inch or more where it fills a page of 16.5 by 21 cm (#4745)
			JComponent map = editor.getMap().picture();
			assertTrue(pictures.get(1).getWidth() >= 2 * map.getWidth());
			assertTrue("at most 40 million pixels", (long) pictures.get(1).getWidth() * pictures.get(1).getHeight() <= 40_000_000);
			assertEquals(2 * AnswerFiles.pictureOf(editor.getCanvas(), UIScale.scale(24)).getWidth(), pictures.get(2).getWidth());
			for (BufferedImage image : pictures) {
				assertTrue("something is drawn", Arrays.stream(image.getRGB(0, 0, image.getWidth(), image.getHeight(), null, 0, image.getWidth()))
						.distinct().count() > 10);
			}
			return null;
		});
	}

	/** Before, the picture ended where the smaller nodes of the classic window would (#3660). */
	@Test
	public void theModelsPictureHasEveryNodeWholeAtAnyZoomAndPlace() throws Exception {
		File file = new File(folder.getRoot(), "model.png");
		on(() -> {
			beliefs().getFiles().setChoose(chooser -> file);
			editor.getModelTree().getCommands().open(editor.getModel().getMFragByName("SensorReport_MFrag"));
			layOut(editor);
			GraphPane canvas = editor.getCanvas();
			canvas.setZoom(1);
			Rectangle all = canvas.getContentBounds();
			int margin = UIScale.scale(24);
			BufferedImage first = null;
			for (double zoom : new double[] {1, 0.5, 2}) {
				canvas.setZoom(zoom);
				layOut(editor);
				canvas.scrollRectToVisible(new Rectangle(canvas.getWidth() - 1, canvas.getHeight() - 1, 1, 1));
				saveAsPicture();
				BufferedImage picture = ImageIO.read(file);
				assertTrue(file.delete());
				assertEquals("the view stays as it was", zoom, canvas.getZoom(), 0);
				assertEquals(2 * (all.width + 2 * margin), picture.getWidth());
				assertEquals(2 * (all.height + 2 * margin), picture.getHeight());
				if (first == null) {
					first = picture;
					int background = picture.getRGB(1, 1);
					for (Component node : canvas.getComponents()) {
						if (node instanceof UShape && node.isVisible() && node.getWidth() > 0) {
							Point middle = new Point(node.getX() + node.getWidth() / 2 - all.x + margin, node.getY() + node.getHeight() / 2 - all.y + margin);
							assertTrue(node.getName(), Arrays.stream(picture.getRGB(2 * middle.x - 20, 2 * middle.y - 6, 40, 12, null, 0, 40))
									.anyMatch(color -> color != background));
						}
					}
					for (int x = 0; x < picture.getWidth(); x++) { // nothing reaches the edge, and there are no dots
						assertEquals(background, picture.getRGB(x, 0));
						assertEquals(background, picture.getRGB(x, picture.getHeight() - 1));
					}
					for (int y = 0; y < picture.getHeight(); y++) {
						assertEquals(background, picture.getRGB(0, y));
						assertEquals(background, picture.getRGB(picture.getWidth() - 1, y));
					}
				} else {
					assertArrayEquals("zoom " + zoom, pixels(first), pixels(picture));
				}
			}
			return null;
		});
	}

	/** The canvas of the beliefs puts its cards in the middle, so they have another place at each zoom. */
	@Test
	public void thePictureOfEachViewIsTheSameAtAnyZoom() throws Exception {
		askAboutDanger();
		File file = new File(folder.getRoot(), "zoom.png");
		on(() -> {
			beliefs().getFiles().setChoose(chooser -> file);
			for (int view : new int[] {2, 1, 0}) {
				editor.getHeader().views.setSelectedIndex(view);
				layOut(editor);
				UCanvas canvas = view == 2 ? beliefs().getCanvas() : view == 1 ? editor.getMap().getCanvas() : editor.getCanvas();
				BufferedImage first = null;
				for (double zoom : new double[] {1, 0.4, 2}) {
					canvas.setZoom(zoom);
					layOut(editor);
					saveAsPicture();
					BufferedImage picture = ImageIO.read(file);
					assertTrue(file.delete());
					if (first == null) {
						first = picture;
					}
					assertArrayEquals("view " + view + ", zoom " + zoom, pixels(first), pixels(picture));
				}
			}
			return null;
		});
	}

	private static int[] pixels(BufferedImage image) {
		return image.getRGB(0, 0, image.getWidth(), image.getHeight(), null, 0, image.getWidth());
	}

	/** Without room for a sharp picture it is saved at its own size, and without room for that a message says so, in all three views (#3660). */
	@Test
	public void aPictureThatIsTooLargeIsNotSavedAndAMessageSaysSo() throws Exception {
		askAboutDanger();
		File file = new File(folder.getRoot(), "large.png");
		on(() -> {
			List<String> warnings = new ArrayList<>();
			editor.setWarn(warnings::add);
			beliefs().getFiles().setChoose(chooser -> file);
			for (int view : new int[] {2, 1, 0}) {
				editor.getHeader().views.setSelectedIndex(view);
				layOut(editor);
				beliefs().getFiles().setRoom(() -> Long.MAX_VALUE);
				saveAsPicture();
				BufferedImage sharp = ImageIO.read(file);
				// its own size: the Map's is not saved at twice that but with the dots per inch of a paper (#4745)
				JComponent own = view == 1 ? editor.getMap().picture() : null;
				int width = own != null ? own.getWidth() : sharp.getWidth() / 2,
						height = own != null ? own.getHeight() : sharp.getHeight() / 2;
				beliefs().getFiles().setRoom(() -> 4L * width * height);
				assertTrue(file.delete());
				saveAsPicture();
				assertEquals(width, ImageIO.read(file).getWidth());
				assertEquals(height, ImageIO.read(file).getHeight());
				assertEquals(Collections.emptyList(), warnings);

				assertTrue(file.delete());
				beliefs().getFiles().setRoom(() -> 4L * width * height - 4);
				saveAsPicture();
				assertFalse(file.exists());
				Words words = new Words(Locale.ENGLISH);
				assertEquals(Collections.singletonList("large.png wasn't saved. The picture would have " + words.number(width) + " \u00d7 "
						+ words.number(height) + " pixels, and there isn't enough memory for it."), warnings);
				warnings.clear();
			}
			return null;
		});
	}

	/** A write that runs out of memory keeps the file that was to be replaced and leaves nothing else (#3889). */
	@Test
	public void aPictureThatFailsWhileItIsWrittenKeepsTheOldFile() throws Exception {
		File file = new File(folder.newFolder("pictures"), "old.gif");
		Files.write(file.toPath(), "the old picture".getBytes(StandardCharsets.UTF_8));
		on(() -> {
			List<String> warnings = new ArrayList<>();
			editor.setWarn(warnings::add);
			editor.setConfirm(question -> true);
			beliefs().getFiles().setChoose(chooser -> file);
			beliefs().getFiles().setEncoder((image, ending, out) -> {
				Files.write(out.toPath(), new byte[] {'G', 'I', 'F'});
				throw new OutOfMemoryError("for the test");
			});
			saveAsPicture();
			assertEquals("the old picture", new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8));
			assertEquals(Arrays.asList(file.getName()), Arrays.asList(file.getParentFile().list()));
			assertEquals(1, warnings.size());
			assertTrue(warnings.get(0), warnings.get(0).contains("there isn't enough memory for it"));

			beliefs().getFiles().setEncoder(ImageIO::write);
			saveAsPicture();
			assertNotNull("a write that works replaces it", ImageIO.read(file));
			assertEquals(Arrays.asList(file.getName()), Arrays.asList(file.getParentFile().list()));
			return null;
		});
	}

	private void saveAsPicture() {
		for (Component item : editor.moreMenu().getComponents()) {
			if ("savePicture".equals(item.getName())) {
				assertTrue(item.isEnabled());
				((AbstractButton) item).doClick(0);
				return;
			}
		}
		fail("the menu has no picture");
	}

	/** The map folds the inspector away, and the model gets it back, also with the answer in between. */
	@Test
	public void theMapAndTheAnswerLeaveTheModelsInspectorOpen() throws Exception {
		askAboutDanger();
		on(() -> {
			editor.getHeader().views.setSelectedIndex(0);
			layOut(editor);
			assertTrue(editor.getColumns().isPanelOpen());
			editor.getHeader().views.setSelectedIndex(1);
			layOut(editor);
			assertFalse(editor.getColumns().isPanelOpen());
			String map = status();
			editor.getHeader().views.setSelectedIndex(2);
			assertEquals("40 nodes, 69 arcs, and 19 of the 36 observations in the knowledge base.", status());
			editor.getHeader().views.setSelectedIndex(1);
			layOut(editor);
			assertEquals(map, status());
			editor.getHeader().views.setSelectedIndex(0);
			layOut(editor);
			assertTrue(editor.getColumns().isPanelOpen());
			return null;
		});
	}

	@Test
	public void theBarOfTheMostLikelyStateIsNamedWithItsNumberOnCopy() throws Exception {
		askAboutDanger();
		String text = on(() -> beliefs().textOf(answer().getAsked()));
		assertTrue(text, text.startsWith("DangerToSelf(ST0, T0)\n"));
		assertTrue(text, text.contains("Un\t74."));
		assertEquals(Collections.emptyList(), windows);
	}
}
