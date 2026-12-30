package unbbayes.gui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assume.assumeFalse;

import java.awt.Component;
import java.awt.Container;
import java.awt.Dimension;
import java.awt.Graphics2D;
import java.awt.GraphicsEnvironment;
import java.awt.Window;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import javax.imageio.ImageIO;
import javax.swing.JPopupMenu;
import javax.swing.AbstractButton;
import javax.swing.JComboBox;
import javax.swing.JFrame;
import javax.swing.JInternalFrame;
import javax.swing.JTextField;
import javax.swing.JTextPane;
import javax.swing.LookAndFeel;
import javax.swing.MenuSelectionManager;
import javax.swing.UIManager;

import org.junit.After;
import org.junit.AfterClass;
import org.junit.Before;
import org.junit.Test;

import com.formdev.flatlaf.FlatDarkLaf;
import com.formdev.flatlaf.FlatLaf;
import com.formdev.flatlaf.FlatLightLaf;

import unbbayes.controller.MainController;
import unbbayes.controller.Observation;
import unbbayes.io.NetIO;
import unbbayes.prs.Edge;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.bn.TreeVariable;
import unbbayes.prs.bn.numeric.NumericFinding;
import unbbayes.prs.bn.numeric.NumericParser;
import unbbayes.prs.bn.numeric.NumericPart;
import unbbayes.prs.bn.numeric.NumericTables;
import unbbayes.prs.bn.numeric.NumericType;
import unbbayes.util.extension.bn.inference.AbstractInferenceAlgorithm;
import unbbayes.prs.bn.numeric.ParentTypes;

/** Networks with a number in <i>Beliefs</i> of Core 5.0 (#2989, #4031): the card with a curve, and the panel where a value is typed. */
public class NumbersInBeliefsTest {

	/** The program's window. The tests with the same look share it, each with a network window of its own (#4583). */
	private static UnBBayesFrame frame;
	private static boolean dark;
	private NetworkWindow window;
	private String styleBefore;
	private LookAndFeel lookBefore;

	@Before
	public void setUp() {
		assumeFalse("needs a display", GraphicsEnvironment.isHeadless());
		styleBefore = System.getProperty(WindowStyle.PROPERTY);
		lookBefore = UIManager.getLookAndFeel();
	}

	@After
	public void tearDown() throws Throwable {
		if (GraphicsEnvironment.isHeadless()) {
			return;
		}
		if (styleBefore == null) {
			System.clearProperty(WindowStyle.PROPERTY);
		} else {
			System.setProperty(WindowStyle.PROPERTY, styleBefore);
		}
		EdtTestSupport.runOnEdt(() -> {
			MenuSelectionManager.defaultManager().clearSelectedPath();
			if (frame != null) {
				for (Window each : frame.getOwnedWindows()) {
					each.dispose();
				}
				for (JInternalFrame each : frame.getDesktop().getAllFrames()) {
					each.dispose();
				}
			}
		});
		runQueued();
		EdtTestSupport.runOnEdt(() -> {
			FlatLaf.setGlobalExtraDefaults(null);
			UIManager.setLookAndFeel(lookBefore);
		});
	}

	@AfterClass
	public static void closeProgram() throws Throwable {
		if (frame != null) {
			EdtTestSupport.runOnEdt(() -> frame.dispose());
			frame = null;
			EdtTestSupport.settle();
		}
	}

	/** {@link EdtTestSupport#settle()} without its 20 ms for the display: for what stays inside a window that is open already. */
	private static void runQueued() throws Throwable {
		EdtTestSupport.runOnEdt(EdtTestSupport::settle);
	}

	/** The machine of the design page, in <i>Beliefs</i>. */
	private void open(FlatLaf look) throws Throwable {
		open(look, (ProbabilisticNetwork) new NetIO().load(new File("release-examples/bn/net/machine.net")));
	}

	private void open(FlatLaf look, ProbabilisticNetwork network) throws Throwable {
		if (dark != look.isDark()) {
			closeProgram();
			dark = look.isDark();
		}
		boolean opens = frame == null;
		System.setProperty(WindowStyle.PROPERTY, "new");
		EdtTestSupport.runOnEdt(() -> {
			FlatLaf.setGlobalExtraDefaults(Theme.uiOverrides(look.isDark(), WindowStyle.current()));
			UIManager.setLookAndFeel(look);
			if (opens) {
				frame = new MainController().getScreen();
				frame.setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
			}
			window = new NetworkWindow(network);
			frame.addWindow(window);
			window.setVisible(true);
			frame.setSize(1280, 800);
			frame.validate();
		});
		if (opens) {
			EdtTestSupport.settle();
			EdtTestSupport.settle();
		} else {
			runQueued();
		}
		seeBeliefs();
	}

	private void seeBeliefs() throws Throwable {
		EdtTestSupport.runOnEdt(() -> ((AbstractButton) find(window, "seeBeliefs")).doClick(0));
		await(() -> window.isCompiled() && !window.isCompiling());
	}

	private interface Question {
		boolean ask() throws Exception;
	}

	private void await(Question question) throws Throwable {
		long deadline = System.currentTimeMillis() + 60000;
		boolean[] yes = new boolean[1];
		EdtTestSupport.runOnEdt(() -> yes[0] = question.ask());
		while (!yes[0]) {
			assertTrue("in time", System.currentTimeMillis() < deadline);
			Thread.sleep(2);
			EdtTestSupport.runOnEdt(() -> yes[0] = question.ask());
		}
		runQueued();
	}

	private static Component find(Container in, String name) {
		for (Component each : in.getComponents()) {
			Component found = name.equals(each.getName()) ? each : each instanceof Container ? find((Container) each, name) : null;
			if (found != null) {
				return found;
			}
		}
		return null;
	}

	private NetworkBeliefs beliefs() {
		return window.getBeliefs();
	}

	private ProbabilisticNode node(String name) {
		return (ProbabilisticNode) window.getSingleEntityNetwork().getNode(name);
	}

	private void choose(String name) throws Throwable {
		EdtTestSupport.runOnEdt(() -> beliefs().choose(node(name)));
		runQueued();
	}

	private JTextField field(String name) {
		return (JTextField) find(beliefs().getDetails(), name);
	}

	private String text(String name) {
		Component text = find(beliefs().getDetails(), name);
		return ((JTextPane) text).getText();
	}

	private boolean shows(String name) {
		Component part = find(beliefs().getDetails(), name);
		return part != null && part.isShowing();
	}

	/** Types into fields of the panel, and presses <i>Enter</i> in the last one. */
	private void type(String... fieldsAndTexts) throws Throwable {
		EdtTestSupport.runOnEdt(() -> {
			for (int i = 0; i < fieldsAndTexts.length; i += 2) {
				field(fieldsAndTexts[i]).setText(fieldsAndTexts[i + 1]);
			}
			field(fieldsAndTexts[fieldsAndTexts.length - 2]).postActionEvent();
		});
		await(() -> !beliefs().getUpdates().isRunning());
	}

	private NumericFinding observed(String name) {
		Observation observation = beliefs().getUpdates().getObservations().get(node(name));
		return observation == null ? null : observation.getNumber();
	}

	private Dimension cardOf(String name) {
		return beliefs().getCanvas().boxOf(node(name)).getSize();
	}

	@Test
	public void aNumberHasACardAndItsOwnPanel() throws Throwable {
		open(new FlatLightLaf());
		assertTrue("the cards show it", beliefs().isOpen());
		String average = beliefs().getMostLikelyText(node("Temperature"));
		assertTrue(average, average.startsWith("\u2248 72") && average.endsWith("\u00b0C"));
		assertTrue("the alarm depends on a number", beliefs().getMostLikelyText(node("Alarm")).contains("\u2248 "));
		assertFalse("this one doesn't", beliefs().getMostLikelyText(node("Faulty")).contains("\u2248"));
		choose("Temperature");
		assertTrue(shows("knownPicture"));
		assertFalse("no bars of calculation steps", shows("beliefBars"));
		assertFalse(shows("beliefChoices"));
		assertTrue(text("knownSentence"), text("knownSentence").contains("72"));
		for (String part : new String[] { "knownTo", "knownChanceIs" }) {
			Component each = find(beliefs().getDetails(), part);
			assertTrue(part + " fits: " + each.getBounds() + " in " + each.getParent().getWidth(), each.getX() + each.getWidth() <= each.getParent().getWidth());
			assertTrue(part + " is as wide as it needs", each.getWidth() >= each.getPreferredSize().width);
		}
		assertTrue("why it is close", shows("closeTitle") && shows("closeWhy") && shows("closeAccuracy"));
		String spoken = beliefs().getCanvas().getAccessibleContext().getAccessibleDescription();
		assertTrue(spoken, spoken.startsWith("Temperature: ") && spoken.contains("72"));
		choose("Alarm");
		assertFalse(shows("knownPicture"));
		assertTrue(shows("beliefBars") && shows("beliefChoices"));
		assertTrue("the same reason for a node with states", shows("closeTitle") && shows("closeWhy"));
		choose("Faulty");
		assertFalse(shows("closeTitle") || shows("closeWhy"));
	}

	@Test
	public void aTypedValueIsOneObservationAndOneStep() throws Throwable {
		open(new FlatLightLaf());
		Dimension before = cardOf("Temperature");
		String alarm = beliefs().getMostLikelyText(node("Alarm"));
		choose("Temperature");
		type("knownIs", "88");
		assertTrue(observed("Temperature").isValue());
		assertEquals(88, observed("Temperature").getLow(), 0);
		assertEquals("88 \u00b0C", beliefs().getMostLikelyText(node("Temperature")));
		assertFalse("the numbers of the others follow", alarm.equals(beliefs().getMostLikelyText(node("Alarm"))));
		assertEquals("the card keeps its size", before, cardOf("Temperature"));
		assertTrue(window.getStatus().getText(), window.getStatus().getText().contains("88 \u00b0C"));
		EdtTestSupport.runOnEdt(() -> beliefs().observe(node("Faulty"), Observation.is(0)));
		await(() -> !beliefs().getUpdates().isRunning());
		assertEquals("one list for both", 2, beliefs().getUpdates().getCounted().size());
		EdtTestSupport.runOnEdt(() -> beliefs().getSteps().undo());
		await(() -> !beliefs().getUpdates().isRunning());
		assertNotNull(observed("Temperature"));
		EdtTestSupport.runOnEdt(() -> beliefs().getSteps().undo());
		await(() -> !beliefs().getUpdates().isRunning());
		assertNull(observed("Temperature"));
		assertEquals("", field("knownIs").getText());
		assertEquals(alarm, beliefs().getMostLikelyText(node("Alarm")));
		EdtTestSupport.runOnEdt(() -> beliefs().getSteps().redo());
		await(() -> !beliefs().getUpdates().isRunning());
		assertEquals("88", field("knownIs").getText());
		EdtTestSupport.runOnEdt(() -> beliefs().clear());
		await(() -> !beliefs().getUpdates().isRunning());
		assertNull(observed("Temperature"));
		assertEquals("", field("knownIs").getText());
	}

	@Test
	public void aRefusedValueStaysInItsField() throws Throwable {
		open(new FlatLightLaf());
		choose("Temperature");
		type("knownIs", "88");
		type("knownIs", "1000");
		assertEquals("not on the scale", 88, observed("Temperature").getLow(), 0);
		assertEquals("1000", field("knownIs").getText());
		assertTrue(shows("knownRefusal"));
		type("knownIs", "80");
		assertFalse(shows("knownRefusal"));
		EdtTestSupport.runOnEdt(() -> beliefs().observe(node("Alarm"), Observation.is(node("Alarm").getStateIndex("off"))));
		await(() -> !beliefs().getUpdates().isRunning());
		type("knownIs", "150"); // the alarm is on from 90
		assertEquals(80, observed("Temperature").getLow(), 0);
		assertEquals("150", field("knownIs").getText());
		assertTrue(text("knownRefusal"), shows("knownRefusal"));
		type("knownIs", "85");
		assertEquals(85, observed("Temperature").getLow(), 0);
		assertFalse(shows("knownRefusal"));
	}

	/** The panel goes when another node is chosen, and the reason beside the field with it. */
	@Test
	public void aTextThatIsNotUsedIsSaidWhenAnotherNodeIsChosen() throws Throwable {
		open(new FlatLightLaf());
		for (String typed : new String[] { "1000", "abc" }) {
			choose("Temperature");
			EdtTestSupport.runOnEdt(() -> {
				window.setStatus("");
				field("knownIs").setText(typed);
			});
			choose("Faulty");
			await(() -> !beliefs().getUpdates().isRunning());
			assertNull(observed("Temperature"));
			String status = window.getStatus().getText();
			assertTrue(typed + ": " + status, status.startsWith("Temperature: "));
		}
	}

	/** The update that refuses the number that is left has put the next one into the panel already. */
	@Test
	public void aRefusalDoesNotShowOnTheNextNumber() throws Throwable {
		open(new FlatLightLaf());
		EdtTestSupport.runOnEdt(() -> beliefs().observe(node("Alarm"), Observation.is(node("Alarm").getStateIndex("off"))));
		await(() -> !beliefs().getUpdates().isRunning());
		choose("Temperature");
		EdtTestSupport.runOnEdt(() -> field("knownIs").setText("150"));
		choose("Load");
		await(() -> !beliefs().getUpdates().isRunning());
		assertNull(observed("Temperature"));
		assertNull(observed("Load"));
		assertFalse(shows("knownRefusal"));
	}

	/** The rows of the panel name the unit that the number has now. */
	@Test
	public void thePanelFollowsAnEditOfTheNumber() throws Throwable {
		open(new FlatLightLaf());
		choose("Temperature");
		EdtTestSupport.runOnEdt(() -> window.changeToPNEditionPane());
		EdtTestSupport.settle();
		EdtTestSupport.runOnEdt(() -> {
			NumericType scale = NumericType.real(200, 500).withUnit("K");
			ParentTypes parents = ParentTypes.of(Collections.<String, NumericType>emptyMap(), Collections.<String, List<String>>emptyMap());
			node("Temperature").setNumericPart(NumericPart.numeric(scale,
					NumericParser.numeric("truncate(normal(340, 10), 200, 500)", scale, parents), Collections.<Double>emptyList(), 32));
			NumericTables.compute(window.getSingleEntityNetwork());
		});
		seeBeliefs();
		await(() -> !beliefs().getUpdates().isRunning());
		choose("Temperature");
		String name = field("knownIs").getAccessibleContext().getAccessibleName();
		assertTrue(name, name.endsWith(", K"));
	}

	/** The refusal of an update that takes longer than 0.2 seconds comes after the panel has the old value again. */
	@Test
	public void aLateRefusalPutsTheTypedRangeBack() throws Throwable {
		open(new FlatLightLaf());
		choose("Temperature");
		EdtTestSupport.runOnEdt(() -> beliefs().getDetails().numberRefused(node("Temperature"), NumericFinding.range(100, 120), "why"));
		assertEquals("100", field("knownFrom").getText());
		assertEquals("120", field("knownTo").getText());
		assertTrue(text("knownRefusal"), text("knownRefusal").contains("why"));
		assertNull(observed("Temperature"));
	}

	@Test
	public void whatWasTypedCountsWhenAnotherNodeIsChosen() throws Throwable {
		open(new FlatLightLaf());
		choose("Temperature");
		EdtTestSupport.runOnEdt(() -> {
			field("knownFrom").setText("80");
			field("knownTo").setText("92");
		});
		choose("Faulty");
		await(() -> !beliefs().getUpdates().isRunning());
		assertEquals(92, observed("Temperature").getHigh(), 0);
		assertEquals("the chosen node shows", node("Faulty"), beliefs().getCanvas().getSelectedNode());
		assertTrue(shows("beliefBars"));
	}

	@Test
	public void aValueCanWaitForTheNextUpdate() throws Throwable {
		open(new FlatLightLaf());
		EdtTestSupport.runOnEdt(() -> beliefs().getUpdates().setAtOnce(false));
		choose("Temperature");
		String before = text("knownSentence"), card = beliefs().getMostLikelyText(node("Temperature"));
		type("knownIs", "88");
		assertEquals("88", field("knownIs").getText());
		assertNotNull(observed("Temperature"));
		assertEquals("the beliefs are the old ones", before, text("knownSentence"));
		assertEquals(card, beliefs().getMostLikelyText(node("Temperature")));
		EdtTestSupport.runOnEdt(() -> beliefs().getUpdates().update());
		await(() -> !beliefs().getUpdates().isRunning());
		assertEquals("88 \u00b0C", beliefs().getMostLikelyText(node("Temperature")));
	}

	/** The menu on a number has no states, and only something to take back. */
	@Test
	public void theMenuTakesANumberBack() throws Throwable {
		open(new FlatLightLaf());
		EdtTestSupport.runOnEdt(() -> { // nothing to take back yet: only the shape
			JPopupMenu menu = beliefs().menu(node("Temperature"), -1);
			assertEquals(1, menu.getComponentCount());
			assertEquals("cardShape", menu.getComponent(0).getName());
		});
		choose("Temperature");
		type("knownFrom", "80", "knownTo", "92");
		EdtTestSupport.runOnEdt(() -> {
			AbstractButton back = (AbstractButton) beliefs().menu(node("Temperature"), -1).getComponent(0);
			assertTrue(back.getText(), back.getText().contains("92 \u00b0C"));
			back.doClick(0);
		});
		await(() -> !beliefs().getUpdates().isRunning());
		assertNull(observed("Temperature"));
	}

	@Test
	public void accuracyOpensInModel() throws Throwable {
		open(new FlatLightLaf());
		choose("Temperature");
		EdtTestSupport.runOnEdt(() -> ((AbstractButton) find(beliefs().getDetails(), "closeAccuracy")).doClick(0));
		EdtTestSupport.settle();
		assertFalse(beliefs().isOpen());
		assertTrue("the steps of the number in the formula", window.getNetWindowEdition().getNumbers().isAccuracyOpen(node("Load")));
		seeBeliefs();
		assertTrue(beliefs().isOpen());
	}

	/** The Assistant and plug-ins use the controller. */
	@Test
	public void aNumberThatSomebodyElseObservesIsAStepToo() throws Throwable {
		open(new FlatLightLaf());
		choose("Temperature");
		EdtTestSupport.runOnEdt(() -> assertNull(window.getController().getSENController().observe(node("Temperature"), NumericFinding.value(88))));
		EdtTestSupport.settle();
		await(() -> !beliefs().getUpdates().isRunning() && observed("Temperature") != null);
		assertEquals("88", field("knownIs").getText());
		assertTrue(beliefs().getUpdates().isCounted(node("Temperature")));
		EdtTestSupport.runOnEdt(() -> beliefs().getSteps().undo());
		await(() -> !beliefs().getUpdates().isRunning());
		assertNull(observed("Temperature"));
		assertNull("also where today's window has it", window.getController().getSENController().getAnswer().getObserved(node("Temperature")));
	}

	@Test
	public void aNumberStaysObservedInModelAndInACopy() throws Throwable {
		open(new FlatLightLaf());
		choose("Temperature");
		type("knownFrom", "80", "knownTo", "92");
		String alarm = beliefs().getMostLikelyText(node("Alarm"));
		EdtTestSupport.runOnEdt(() -> window.changeToPNEditionPane());
		EdtTestSupport.settle();
		assertFalse(beliefs().isOpen());
		seeBeliefs();
		assertEquals(92, observed("Temperature").getHigh(), 0);
		assertEquals(alarm, beliefs().getMostLikelyText(node("Alarm")));
		NetworkWindow original = window;
		EdtTestSupport.runOnEdt(() -> window = frame.openCopy(original));
		await(() -> window.isCompiled() && !window.isCompiling() && beliefs().isOpen() && !beliefs().getUpdates().isRunning());
		assertEquals(92, observed("Temperature").getHigh(), 0);
		assertEquals(alarm, beliefs().getMostLikelyText(node("Alarm")));
	}

	/** The nodes don't hold an observed number, so a second look must not take it back. */
	@Test
	public void aNumberIsStillObservedAfterAnotherLook() throws Throwable {
		open(new FlatLightLaf());
		choose("Temperature");
		type("knownIs", "88");
		lookAgain();
		assertEquals(88, observed("Temperature").getLow(), 0);
		assertTrue(beliefs().getUpdates().isCounted(node("Temperature")));
		EdtTestSupport.runOnEdt(() -> beliefs().getUpdates().setAtOnce(false));
		type("knownIs", "70");
		lookAgain();
		assertEquals("also while it waits", 70, observed("Temperature").getLow(), 0);
	}

	private void lookAgain() throws Throwable {
		EdtTestSupport.runOnEdt(() -> beliefs().lookLater());
		runQueued();
		await(() -> !beliefs().getUpdates().isRunning());
	}

	@Test
	public void aWaitingNumberThatNoLongerFitsItsScaleIsRefused() throws Throwable {
		open(new FlatLightLaf());
		EdtTestSupport.runOnEdt(() -> beliefs().observe(node("Alarm"), Observation.is(node("Alarm").getStateIndex("on"))));
		await(() -> !beliefs().getUpdates().isRunning());
		EdtTestSupport.runOnEdt(() -> beliefs().getUpdates().setAtOnce(false));
		choose("Temperature");
		type("knownIs", "150");
		EdtTestSupport.runOnEdt(() -> window.changeToPNEditionPane());
		EdtTestSupport.settle();
		EdtTestSupport.runOnEdt(() -> {
			ProbabilisticNode temperature = node("Temperature");
			NumericType scale = NumericType.real(0, 120).withUnit(temperature.getNumericPart().getType().getUnit());
			ParentTypes parents = ParentTypes.of(Collections.<String, NumericType>emptyMap(), Collections.<String, List<String>>emptyMap());
			temperature.setNumericPart(NumericPart.numeric(scale,
					NumericParser.numeric("truncate(normal(70, 10), 0, 120)", scale, parents), Collections.<Double>emptyList(), 32));
			NumericTables.compute(window.getSingleEntityNetwork());
		});
		seeBeliefs();
		await(() -> !beliefs().getUpdates().isRunning());
		String status = window.getStatus().getText();
		assertNull(status, observed("Temperature"));
		assertTrue(status, status.contains("Temperature") && status.contains("120"));
		assertTrue(beliefs().getUpdates().isCounted(node("Alarm")));
	}

	/** No sampler can calculate a table that comes from a distribution: the switch is refused with the reason, and the number stays. */
	@Test
	public void anotherAlgorithmIsRefusedAndTheNumberStays() throws Throwable {
		open(new FlatLightLaf());
		choose("Temperature");
		type("knownIs", "88");
		List<String> messages = new ArrayList<String>();
		EdtTestSupport.runOnEdt(() -> {
			window.getController().getSENController().setErrorReporter((title, message) -> messages.add(message));
			beliefs().setInferenceAlgorithm(new Sampling());
		});
		await(() -> window.isCompiled() && !window.isCompiling() && !beliefs().getUpdates().isRunning());
		assertEquals(messages.toString(), 1, messages.size());
		assertTrue(messages.get(0), messages.get(0).contains("Load"));
		assertTrue(beliefs().isOpen());
		assertEquals(88, observed("Temperature").getLow(), 0);
		assertTrue(beliefs().getUpdates().isCounted(node("Temperature")));
	}

	/** Stands for the sampling plug-ins; it calculates nothing. */
	private static final class Sampling extends AbstractInferenceAlgorithm {
		public void run() {
		}

		public void reset() {
		}

		public void propagate() {
		}

		public String getName() {
			return "sampling";
		}

		public String getDescription() {
			return "sampling";
		}
	}

	/** A finding about one calculation step has no place in the panel. */
	@Test
	public void aFindingOfAStepShowsTodaysView() throws Throwable {
		open(new FlatLightLaf());
		EdtTestSupport.runOnEdt(() -> {
			((TreeVariable) node("Load")).addFinding(3);
			beliefs().lookLater();
		});
		EdtTestSupport.settle();
		assertFalse(beliefs().isOpen());
	}

	@Test
	public void moreStepsAreAddedAndTakenBack() throws Throwable {
		open(new FlatLightLaf(), readings());
		int steps = node("Temperature").getStatesSize();
		choose("Reading");
		type("knownIs", "130");
		choose("Temperature");
		assertTrue("nearly all is in the last step", shows("knownAddSteps"));
		picture(new FlatLightLaf(), "numbers-wide-");
		EdtTestSupport.runOnEdt(() -> ((AbstractButton) find(beliefs().getDetails(), "knownAddSteps")).doClick(0));
		await(() -> !window.isCompiling() && !beliefs().getUpdates().isRunning());
		assertTrue(node("Temperature").getStatesSize() > steps);
		assertTrue(beliefs().isOpen());
		assertEquals("the evidence stays", 130, observed("Reading").getLow(), 0);
		assertFalse("it is close now", shows("knownAddSteps"));
		EdtTestSupport.runOnEdt(() -> beliefs().getSteps().undo());
		await(() -> !window.isCompiling() && !beliefs().getUpdates().isRunning());
		assertEquals(steps, node("Temperature").getStatesSize());
		assertNotNull(observed("Reading"));
	}

	/** A temperature around 80, and a reading of it with a small error, as on the design page. */
	private static ProbabilisticNetwork readings() {
		ProbabilisticNetwork network = new ProbabilisticNetwork("readings");
		NumericType heat = NumericType.real(0, 200).withUnit("\u00b0C");
		ProbabilisticNode temperature = number(network, "Temperature", heat, "truncate(normal(80, 15), 0, 200)", Collections.emptyMap());
		ProbabilisticNode reading = number(network, "Reading", NumericType.REAL.withUnit("\u00b0C"), "normal(Temperature, 2)",
				Collections.singletonMap("Temperature", heat));
		try {
			network.addEdge(new Edge(temperature, reading));
		} catch (Exception e) {
			throw new IllegalStateException(e);
		}
		NumericTables.compute(network);
		return network;
	}

	private static ProbabilisticNode number(ProbabilisticNetwork network, String name, NumericType type, String text,
			Map<String, NumericType> parents) {
		ProbabilisticNode node = new ProbabilisticNode();
		node.setName(name);
		node.setLabel(name);
		node.appendState("not computed");
		node.getProbabilityFunction().addVariable(node);
		network.addNode(node);
		ParentTypes types = ParentTypes.of(parents, Collections.<String, List<String>>emptyMap());
		node.setNumericPart(NumericPart.numeric(type, NumericParser.numeric(text, type, types), Collections.<Double>emptyList(), 32));
		return node;
	}

	/** Where the user filled in the chance of each step, there is no average, and a range can only end where a step does. */
	@Test
	public void aNumberThatHasOnlySteps() throws Throwable {
		ProbabilisticNetwork network = new ProbabilisticNetwork("ages");
		number(network, "Age", NumericType.REAL.withUnit("years"), "bins { 0..5: 0.3, 5..10: 0.4, 10..20: 0.3 }", Collections.emptyMap());
		NumericTables.compute(network);
		FlatLaf look = new FlatLightLaf();
		open(look, network);
		assertTrue(beliefs().getMostLikelyText(node("Age")), beliefs().getMostLikelyText(node("Age")).contains("40"));
		choose("Age");
		Component to = find(beliefs().getDetails(), "knownTo");
		assertTrue(to instanceof JComboBox);
		Component unit = to.getParent().getComponent(to.getParent().getComponentCount() - 1), chance = find(beliefs().getDetails(), "knownChanceIs");
		assertTrue("the unit fits", unit.getX() + unit.getPreferredSize().width <= to.getParent().getWidth());
		assertTrue("the chance fits", chance.isShowing() && chance.getX() + chance.getPreferredSize().width <= chance.getParent().getWidth());
		EdtTestSupport.runOnEdt(() -> ((JComboBox<?>) to).setSelectedItem("10"));
		await(() -> !beliefs().getUpdates().isRunning());
		assertEquals(10, observed("Age").getHigh(), 0);
		picture(look, "numbers-steps-");
		type("knownIs", "8.4");
		assertTrue(observed("Age").isValue());
	}

	/** For the pull request: nothing observed, a value, a range. */
	@Test
	public void picturesOfNumbers() throws Throwable {
		for (FlatLaf look : new FlatLaf[] { new FlatLightLaf(), new FlatDarkLaf() }) {
			closeProgram();
			open(look);
			choose("Temperature");
			picture(look, "numbers-nothing-");
			type("knownIs", "88");
			picture(look, "numbers-value-");
			type("knownFrom", "80", "knownTo", "92");
			picture(look, "numbers-range-");
			choose("Alarm");
			picture(look, "numbers-alarm-");
		}
	}

	private void picture(FlatLaf look, String name) throws Throwable {
		EdtTestSupport.runOnEdt(() -> {
			frame.validate();
			beliefs().getCanvas().zoomToFit(1);
			BufferedImage image = new BufferedImage(2 * window.getWidth(), 2 * window.getHeight(), BufferedImage.TYPE_INT_RGB);
			Graphics2D g = image.createGraphics();
			g.scale(2, 2);
			window.printAll(g);
			g.dispose();
			File folder = new File("target/screenshots");
			folder.mkdirs();
			ImageIO.write(image, "png", new File(folder, "beliefs-" + name + (look.isDark() ? "dark-" : "light-")
					+ Locale.getDefault().getLanguage() + ".png"));
		});
	}
}
