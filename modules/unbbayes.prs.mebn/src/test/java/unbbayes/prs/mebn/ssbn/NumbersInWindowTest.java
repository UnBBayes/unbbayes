package unbbayes.prs.mebn.ssbn;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assume.assumeFalse;

import java.awt.GraphicsEnvironment;
import java.awt.Rectangle;
import java.awt.event.InputEvent;
import java.awt.event.MouseEvent;
import java.io.File;
import java.util.Arrays;
import java.util.Collections;

import javax.swing.SwingUtilities;
import javax.swing.tree.TreePath;

import org.junit.Test;

import unbbayes.controller.mebn.MEBNController;
import unbbayes.gui.EvidenceTree;
import unbbayes.gui.mebn.MEBNNetworkWindow;
import unbbayes.io.NetIO;
import unbbayes.io.XMLBIFIO;
import unbbayes.prs.Node;
import unbbayes.prs.bn.JunctionTreeAlgorithm;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.bn.numeric.AnswerPrecision;
import static org.junit.Assert.assertArrayEquals;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.numeric.NumericType;
import unbbayes.prs.mebn.NodeNumber;
import unbbayes.prs.mebn.RandomVariableFinding;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.exception.MEBNException;
import unbbayes.prs.mebn.ssbn.HeadlessMebn.Answer;
import unbbayes.prs.mebn.ssbn.laskeyalgorithm.LaskeyAlgorithmParameters;
import unbbayes.prs.mebn.ssbn.laskeyalgorithm.LaskeySSBNGenerator;

/** The MEBN window shows the answer to a question with numbers as {@link HeadlessMebn} gives it (#2595). Nothing is opened on the screen. */
public class NumbersInWindowTest extends NumberTestModel {

	private interface Work {
		void run() throws Exception;
	}

	private MEBNController controller;

	private static void onEventThread(Work work) throws Exception {
		assumeFalse("needs a display (use xvfb-run)", GraphicsEnvironment.isHeadless());
		Throwable[] thrown = new Throwable[1];
		SwingUtilities.invokeAndWait(() -> {
			try {
				work.run();
			} catch (Throwable e) {
				thrown[0] = e;
			}
		});
		if (thrown[0] instanceof Error) {
			throw (Error) thrown[0];
		} else if (thrown[0] != null) {
			throw (Exception) thrown[0];
		}
	}

	/** Two rooms' worth of sensors in one room: S1 is read, S2 and S3 aren't. */
	private void rooms() throws Exception {
		type("Room", "R1");
		type("Sensor", "S1", "S2", "S3");
		mfrag("Room_MFrag", "r:Room").states("Season", Arrays.asList("hot", "cold"), "r").setTableFunction("lpd2 { hot: 0.3, cold: 0.7 }");
		mfrag("Place_MFrag", "s:Sensor").entity("PlaceOf", "Room", "s");
		MFragOf sensors = mfrag("Sensor_MFrag", "s:Sensor", "r:Room");
		sensors.number("Temperature", new NodeNumber(NumericType.parse("Real[-50..150]").withUnit("\u00b0C")), "s")
				.setTableFunction("lpd2 case { any { r : Season(r) = hot } -> truncate(normal(30, 4), -50, 150); else -> truncate(normal(22, 5), -50, 150) }");
		sensors.input("Season", "r");
		sensors.link("r", "PlaceOf", "s");
		MFragOf alarm = mfrag("Alarm_MFrag", "s:Sensor", "r:Room");
		alarm.number("Average", "Real", "r").setTableFunction("lpd2 normal(mean: mean { s : Temperature(s) }, sd: 2)");
		alarm.bool("Alarm", "r").setTableFunction("lpd2 case { any { s : Temperature(s) > 30 } -> true; else -> false }");
		alarm.input("Temperature", "s");
		alarm.link("r", "PlaceOf", "s");
		for (String sensor : new String[] {"S1", "S2", "S3"}) {
			find("PlaceOf", "R1", sensor);
		}
		find("Temperature", "28.4", "S1");
	}

	private void askInWindow(String... nodes) throws Exception {
		for (HeadlessMebn.Finding finding : findings()) {
			RandomVariableFinding own = HeadlessMebn.toFinding(mebn, finding);
			((ResidentNode) own.getNode()).addRandomVariableFinding(own);
		}
		controller = (MEBNController) new MEBNNetworkWindow(mebn).getController();
		LaskeyAlgorithmParameters parameters = new LaskeyAlgorithmParameters();
		for (int step : new int[] {LaskeyAlgorithmParameters.DO_INITIALIZATION, LaskeyAlgorithmParameters.DO_BUILDER, LaskeyAlgorithmParameters.DO_PRUNE,
				LaskeyAlgorithmParameters.DO_CPT_GENERATION}) {
			parameters.setParameterValue(step, "true");
		}
		LaskeySSBNGenerator generator = new LaskeySSBNGenerator(parameters);
		generator.setBuilderStructure(BuilderStructureImpl.newInstance());
		controller.setSSBNGenerator(generator);
		java.util.List<Query> questions = new java.util.ArrayList<Query>();
		for (String node : nodes) {
			String[] named = node.split("\\("); // "Warm(S1)"; a node alone is asked about R1
			questions.add(new MEBNQueryService().createQuery(mebn, named[0], named.length > 1 ? named[1].replace(")", "") : "R1"));
		}
		controller.executeQuery(questions);
		if (controller.getSSBN().getNumbers() != null) {
			signsAreRight();
		}
	}

	/** The core finds the signs from the network in the window, and the engine from its own: they must agree about each node. */
	private void signsAreRight() {
		ProbabilisticNetwork network = controller.getSpecificSituationBayesianNetwork();
		NumberNetwork numbers = controller.getSSBN().getNumbers();
		for (Node node : network.getNodes()) {
			if (numbers.isObserved(node)) {
				assertNull("its formula was only lent", ((ProbabilisticNode) node).getNumericPart());
			} else {
				AnswerPrecision engine = numbers.getPrecision(node), window = controller.getSENController().getAnswer().getPrecision(node);
				assertEquals(node.getName(), !engine.isExact(), controller.getSENController().getAnswer().isApproximate(node));
				if (!engine.isExact()) { // the same reason too
					assertEquals(node.getName(), engine.getChild().getName() + " uses " + engine.getParent().getName(),
							window.getChild().getName() + " uses " + window.getParent().getName());
				}
			}
		}
	}

	private ProbabilisticNode shown(String prefix) {
		ProbabilisticNetwork network = controller.getSpecificSituationBayesianNetwork();
		return (ProbabilisticNode) network.getNodes().stream().filter(node -> node.getName().toLowerCase().startsWith(prefix.toLowerCase())).findFirst().get();
	}

	private static String states(ProbabilisticNode node) {
		StringBuilder out = new StringBuilder();
		for (int i = 0; i < node.getStatesSize(); i++) {
			out.append(i == 0 ? "" : " | ").append(node.getStateAt(i));
		}
		return out.toString();
	}

	private double alarm() {
		ProbabilisticNode alarm = shown("Alarm");
		return alarm.getMarginalAt("true".equals(alarm.getStateAt(0)) ? 0 : 1);
	}

	@Test
	public void theWindowShowsTheAnswerOfTheEngine() throws Exception {
		rooms();
		Answer average = ask("Average", "R1");
		Answer alarm = ask("Alarm", "R1");
		onEventThread(() -> {
			askInWindow("Average", "Alarm");
			assertNotNull(controller.getSENController());
			ProbabilisticNode shown = shown("Average");
			assertEquals(average.getAverage(), controller.getSENController().getAnswer().getNumber(shown).getAverage(), 0.05); // more nodes, other steps
			assertEquals("approximate", average.getLabel());
			assertTrue(controller.getSENController().getAnswer().isApproximate(shown));
			assertEquals(alarm.getMarginal("true"), alarm(), 1e-6);
			assertEquals("exact", alarm.getLabel());
			assertFalse(controller.getSENController().getAnswer().isApproximate(shown("Alarm")));

			controller.selectNode(shown); // the reason for the sign
			String status = controller.getScreen().getStatus().getText();
			assertTrue(status, status.matches("\u2248 Close, not exact: Average\\(R1\\) uses the value of Temperature\\(s[23]\\) in a formula\\."
					+ " UnBBayes calculates it in 3[2-9] steps\\."));
			controller.selectNode(shown("Alarm"));
			assertFalse("an exact one has no reason", controller.getScreen().getStatus().getText().startsWith("\u2248 Close, not"));

			controller.setEditionMode();
			assertNull("the editor has no answer", controller.getSENController());
		});
	}

	/** The user reads the line below the answer, which isn't the label that the window keeps the text in (#4259). */
	@Test
	public void theLineBelowTheAnswerSaysWhatTheSignsMean() throws Exception {
		rooms();
		onEventThread(() -> {
			askInWindow("Average", "Alarm");
			assertSignsExplained();
			controller.getSENController().propagate();
			assertSignsExplained();
		});
	}

	private void assertSignsExplained() {
		String kept = controller.getScreen().getStatus().getText();
		assertTrue(kept, kept.contains("\u2248"));
		java.util.List<String> texts = new java.util.ArrayList<String>();
		labels(((MEBNNetworkWindow) controller.getScreen()).getSsbnCompilationPane(), texts);
		assertTrue(texts.toString(), texts.contains(kept));
	}

	private static void labels(java.awt.Container pane, java.util.List<String> texts) {
		for (java.awt.Component component : pane.getComponents()) {
			if (component instanceof javax.swing.JLabel) {
				texts.add(((javax.swing.JLabel) component).getText());
			} else if (component instanceof java.awt.Container) {
				labels((java.awt.Container) component, texts);
			}
		}
	}

	@Test
	public void statesHaveWords() throws Exception {
		rooms();
		onEventThread(() -> {
			askInWindow("Alarm");
			assertEquals("28.4 \u00b0C | any other value", states(shown("Temperature__S1")));
			assertEquals("30 or less | above 30", states(shown("Temperature__s2__limits")));
			assertEquals("Temperature__s2, by limits", shown("Temperature__s2__limits").getLabel());
		});
	}

	/** Its value is in the formulas of its children, so another one would give a wrong answer without a message. */
	@Test
	public void anObservedNumberStaysInTheWindow() throws Exception {
		rooms();
		onEventThread(() -> {
			askInWindow("Alarm");
			double before = alarm();

			ProbabilisticNode read = shown("Temperature__S1");
			read.addFinding(1);
			controller.propagate();
			assertEquals(before, alarm(), 1e-7);
			assertEquals("28.4 \u00b0C comes from the findings of the model. To change it, change the finding and ask again.",
					controller.getScreen().getStatus().getText());
			read.resetEvidence();
			controller.propagate();
			assertEquals(before, alarm(), 1e-7);
			assertEquals(0, read.getEvidence());

			shown("Season").addFinding(shown("Season").getStateAt(0).equals("hot") ? 0 : 1); // other nodes can be observed as before
			controller.propagate();
			assertTrue(alarm() > before + 0.1);
			assertFalse(controller.getScreen().getStatus().getText().contains("28.4"));
			controller.initialize();
			assertEquals(before, alarm(), 1e-7);
			assertTrue("it is still there", controller.getScreen().getStatus().getText().startsWith("28.4 \u00b0C comes from"));
		});
	}

	@Test
	public void aNetworkWithoutANumberIsShownAsBefore() throws Exception {
		type("Room", "R1");
		mfrag("Room_MFrag", "r:Room").states("Season", Arrays.asList("hot", "cold"), "r").setTableFunction("lpd2 { hot: 0.3, cold: 0.7 }");
		onEventThread(() -> {
			askInWindow("Season");
			assertNull(controller.getSENController());
			assertEquals(Collections.singletonList("cold | hot"), Collections.singletonList(states(shown("Season"))));
		});
	}

	/** The button that saves the network of a question: other programs and the main window read the file. */
	@Test
	public void theSavedNetworkOpensAgain() throws Exception {
		rooms();
		File file = File.createTempFile("ssbn", ".net");
		try {
			onEventThread(() -> {
				askInWindow("Alarm");
				new NetIO().save(file, controller.getSpecificSituationBayesianNetwork());
				ProbabilisticNetwork again = (ProbabilisticNetwork) new NetIO().load(file);
				assertEquals(controller.getSpecificSituationBayesianNetwork().getNodeCount(), again.getNodeCount());
				JunctionTreeAlgorithm algorithm = new JunctionTreeAlgorithm(again);
				algorithm.run();
				((ProbabilisticNode) again.getNode(shown("Temperature__S1").getName())).addFinding(0); // a .net file has no findings
				algorithm.propagate();
				ProbabilisticNode alarm = (ProbabilisticNode) again.getNode(shown("Alarm").getName());
				assertEquals(alarm(), alarm.getMarginalAt("true".equals(alarm.getStateAt(0)) ? 0 : 1), 1e-5);
			});
		} finally {
			file.delete();
		}
	}

	/**
	 * Each reading of the file holds only what it says itself (#4212). Calculated by hand, from the densities of 28.4 and 27.1 degrees if cooling is
	 * broken (mean 30, variance 9 + 4) and if it works (mean 22, variance 4 + 4), with the two readings of one temperature: 10 % with no reading,
	 * 50.54 % with S1 alone, 24.27 % with S2 alone and 50.62 % with both. The engine calculates in bins and is about one point from this: asked in the
	 * window with S1 alone it says 49.55 %, and so does the file.
	 */
	@Test
	public void theSavedNetworkIsRightWithSomeOfTheObservedNumbers() throws Exception {
		serverRoom(2);
		File file = File.createTempFile("ssbn", ".net");
		try {
			onEventThread(() -> {
				askInWindow("Cooling");
				double before = shown("Cooling").getMarginalAt("broken".equals(shown("Cooling").getStateAt(0)) ? 0 : 1);
				float[] used = tableOf("Reading__S1"), other = tableOf("Reading__S2");
				assertNull(controller.saveNetworkOfQuestion(new NetIO(), file, controller.getSpecificSituationBayesianNetwork()));
				assertEquals(10, broken(file), 0.05);
				assertEquals(byHand(28.4), broken(file, "Reading__S1"), 1.1);
				assertEquals("as the engine says when only S1 is read", 49.55, broken(file, "Reading__S1"), 0.05);
				assertEquals(byHand(27.1), broken(file, "Reading__S2"), 0.3);
				assertEquals(byHand(28.4, 27.1), broken(file, "Reading__S1", "Reading__S2"), 0.3);
				assertEquals(100 * before, broken(file, "Reading__S1", "Reading__S2"), 0.01);
				assertArrayEquals("the window keeps its tables", used, tableOf("Reading__S1"), 0);
				assertArrayEquals("the window keeps its tables", other, tableOf("Reading__S2"), 0);
			});
		} finally {
			file.delete();
		}
	}

	/**
	 * Warm is calculated at what S1 reads, and no arc shows that. So the file is right only with that number entered, and says so. The reading of S2
	 * is below the same parent, and still gets a table of its own.
	 */
	@Test
	public void aNodeThatUsesAReadingKeepsItInTheMessage() throws Exception {
		serverRoom(2);
		MFragOf warm = mfrag("Warm_MFrag", "s:Sensor");
		warm.bool("Warm", "s").setTableFunction("lpd2 case { Reading(s) > 25 -> true; else -> false }");
		warm.input("Reading", "s");
		File file = File.createTempFile("ssbn", ".net");
		try {
			onEventThread(() -> {
				askInWindow("Cooling", "Warm(S1)");
				float[] used = tableOf("Reading__S1");
				String said = controller.saveNetworkOfQuestion(new NetIO(), file, controller.getSpecificSituationBayesianNetwork());
				assertEquals("This file is right only with these observed numbers entered:\nReading(S1) = 28.4 \u00b0C.\n"
						+ "Without any one of them, its answers are wrong.", said);
				assertEquals("the file says it too", said.replace('\n', ' '),
						((ProbabilisticNetwork) new NetIO().load(file)).getNode("Reading__S1").getExplanationDescription());
				assertEquals("S1 entered, S2 not: as with S1 alone", 49.55, broken(file, "Reading__S1"), 0.05);
				assertArrayEquals("the window keeps its tables", used, tableOf("Reading__S1"), 0);
			});
		} finally {
			file.delete();
		}
	}

	/** Readings 250 degrees apart: a float can't hold what they say together in two tables, so the file is right only with both. */
	@Test
	public void whoSavesReadingsThatDisagreeVeryMuchIsToldToEnterThem() throws Exception {
		serverRoom(0);
		find("Reading", "150", "S1");
		find("Reading", "-100", "S2");
		File file = File.createTempFile("ssbn", ".net");
		try {
			onEventThread(() -> {
				askInWindow("Cooling");
				java.awt.Color color = shown("Reading__S1").getColor();
				String said = controller.saveNetworkOfQuestion(new NetIO(), file, controller.getSpecificSituationBayesianNetwork());
				assertEquals("This file is right only with these observed numbers entered:\nReading(S1) = 150 \u00b0C, Reading(S2) = -100 \u00b0C.\n"
						+ "Without any one of them, its answers are wrong.", said);
				assertEquals("the file says it too", said.replace('\n', ' '), ((ProbabilisticNetwork) new NetIO().load(file)).getNode("Reading__S1").getExplanationDescription());
				assertEquals("only the file", Node.DESCRIPTION_TYPE, shown("Reading__S1").getInformationType());
				assertEquals("", String.valueOf(shown("Reading__S1").getExplanationDescription()));
				assertEquals(color, shown("Reading__S1").getColor());
			});
		} finally {
			file.delete();
		}
	}

	/** A long list of numbers that the file needs is counted; here the readings disagree so much that all are needed. */
	@Test
	public void aLongListOfObservedNumbersIsCounted() throws Exception {
		serverRoom(6);
		find("Reading", "-30", "S7");
		File file = File.createTempFile("ssbn", ".xml"); // has no place for an explanation
		try {
			onEventThread(() -> {
				askInWindow("Cooling");
				String said = controller.saveNetworkOfQuestion(new XMLBIFIO(), file, controller.getSpecificSituationBayesianNetwork());
				assertTrue(said, said.contains("Reading(S5) = 24.1 \u00b0C and 2 more.\n"));
				assertFalse(said, said.contains("S6"));
			});
		} finally {
			file.delete();
		}
	}

	@Test
	public void nothingIsSaidAboutAFileWithoutAnObservedNumber() throws Exception {
		serverRoom(0);
		File file = File.createTempFile("ssbn", ".net");
		try {
			onEventThread(() -> {
				askInWindow("Cooling", "Temperature");
				assertNull(controller.saveNetworkOfQuestion(new NetIO(), file, controller.getSpecificSituationBayesianNetwork()));
				assertEquals(10, broken(file), 0.05);
			});
		} finally {
			file.delete();
		}
	}

	private float[] tableOf(String prefix) {
		PotentialTable table = shown(prefix).getProbabilityFunction();
		float[] cells = new float[table.tableSize()];
		for (int i = 0; i < cells.length; i++) {
			cells[i] = table.getValue(i);
		}
		return cells;
	}

	/** @return the probability of broken cooling in percent with these readings of the temperature of one room */
	private static double byHand(double... readings) {
		double broken = 0.1 * density(30, 9, readings), works = 0.9 * density(22, 4, readings);
		return 100 * broken / (broken + works);
	}

	/** The density of readings with variance 4 around a temperature that is normal with this mean and variance. */
	private static double density(double mean, double variance, double... readings) {
		double density = 1;
		for (double reading : readings) {
			double spread = variance + 4;
			density *= Math.exp(-(reading - mean) * (reading - mean) / (2 * spread)) / Math.sqrt(2 * Math.PI * spread);
			mean += variance / spread * (reading - mean);
			variance = variance * 4 / spread;
		}
		return density;
	}

	/** The example ServerRoom, with this many sensors that were read. */
	private void serverRoom(int sensors) throws Exception {
		type("Room", "R1");
		type("Sensor", "S1", "S2", "S3", "S4", "S5", "S6", "S7");
		NodeNumber celsius = new NodeNumber(NumericType.parse("Real").withUnit("\u00b0C"));
		MFragOf room = mfrag("Room_MFrag", "r:Room");
		ResidentNode cooling = room.states("Cooling", Arrays.asList("broken", "works"), "r");
		cooling.setTableFunction("lpd2 { broken: 0.1, works: 0.9 }");
		ResidentNode temperature = room.number("Temperature", celsius, "r");
		temperature.setTableFunction("lpd2 case { Cooling(r) = works -> normal(mean: 22, sd: 2); else -> normal(mean: 30, sd: 3) }");
		room.edge(cooling, temperature);
		mfrag("Location_MFrag", "s:Sensor").entity("Location", "Room", "s");
		MFragOf reading = mfrag("Reading_MFrag", "s:Sensor", "r:Room");
		reading.number("Reading", celsius, "s").setTableFunction("lpd2 normal(mean: mean { r : Temperature(r) }, sd: 2)");
		reading.input("Temperature", "r");
		reading.link("r", "Location", "s");
		for (int i = 1; i <= 7; i++) {
			find("Location", "R1", "S" + i);
			if (i <= sensors) {
				find("Reading", i == 1 ? "28.4" : (29 - i) + ".1", "S" + i);
			}
		}
	}

	/** @return how probable "broken" is in the file, in percent, if only these readings are entered */
	private static double broken(File file, String... readings) throws Exception {
		ProbabilisticNetwork network = (ProbabilisticNetwork) new NetIO().load(file);
		JunctionTreeAlgorithm algorithm = new JunctionTreeAlgorithm(network);
		algorithm.run();
		for (String reading : readings) {
			((ProbabilisticNode) network.getNode(reading)).addFinding(0);
		}
		algorithm.propagate();
		ProbabilisticNode cooling = (ProbabilisticNode) network.getNode("Cooling__R1");
		return 100 * cooling.getMarginalAt("broken".equals(cooling.getStateAt(0)) ? 0 : 1);
	}

	/** A double-click on a row of the list enters a state, or for a number opens the core's small window, which MEBN doesn't have. */
	@Test
	public void aDoubleClickInTheListSaysWhatToDo() throws Exception {
		rooms();
		onEventThread(() -> {
			askInWindow("Alarm");
			doubleClick("any other value", "Temperature__S1");
			assertEquals("28.4 \u00b0C comes from the findings of the model. To change it, change the finding and ask again.",
					controller.getScreen().getStatus().getText());
			assertEquals(0, shown("Temperature__S1").getEvidence());
			doubleClick("average", "Temperature__s2");
			assertEquals("To observe this number, add a finding to the model and ask again.", controller.getScreen().getStatus().getText());
			doubleClick("hot", "Season");
			assertTrue("states are entered as before", shown("Season").hasEvidence());
			assertFalse(controller.getScreen().getStatus().getText().contains("28.4"));
		});
	}

	private void doubleClick(String row, String node) {
		EvidenceTree tree = controller.getScreen().getEvidenceTree();
		tree.expandRow(0);
		for (int i = 0; i < tree.getRowCount(); i++) {
			tree.expandRow(i);
		}
		tree.setSize(tree.getPreferredSize());
		for (int i = 0; i < tree.getRowCount(); i++) {
			TreePath path = tree.getPathForRow(i);
			if (path.getLastPathComponent().toString().startsWith(row) && path.getParentPath().getLastPathComponent().toString().startsWith(node)) {
				Rectangle at = tree.getRowBounds(i);
				tree.dispatchEvent(new MouseEvent(tree, MouseEvent.MOUSE_PRESSED, 0, InputEvent.BUTTON1_DOWN_MASK, at.x + 3, at.y + 3, 2, false,
						MouseEvent.BUTTON1));
				return;
			}
		}
		throw new AssertionError("no row " + row + " of " + node);
	}

	/** A reading says something about the temperature, and its formula uses the temperature's value: so both answers are only close. */
	@Test
	public void anObservedNumberMakesTheAnswerAboveItClose() throws Exception {
		type("Room", "R1");
		type("Sensor", "S1", "S2");
		MFragOf rooms = mfrag("Room_MFrag", "r:Room");
		ResidentNode source = rooms.states("Cooling", Arrays.asList("works", "broken"), "r");
		source.setTableFunction("lpd2 { works: 0.9, broken: 0.1 }");
		ResidentNode temperature = rooms.number("Temperature", "Real", "r");
		temperature.setTableFunction("lpd2 case { Cooling(r) = works -> normal(mean: 22, sd: 2); else -> normal(mean: 30, sd: 3) }");
		rooms.edge(source, temperature);
		mfrag("Place_MFrag", "s:Sensor").entity("PlaceOf", "Room", "s");
		MFragOf sensors = mfrag("Sensor_MFrag", "s:Sensor", "r:Room");
		sensors.number("Reading", "Real", "s").setTableFunction("lpd2 normal(mean: mean { r : Temperature(r) }, sd: 2)");
		sensors.input("Temperature", "r");
		sensors.link("r", "PlaceOf", "s");
		find("PlaceOf", "R1", "S1");
		find("PlaceOf", "R1", "S2");
		find("Reading", "28.4", "S1");
		Answer cooling = ask("Cooling", "R1");
		assertEquals("approximate", cooling.getLabel());
		onEventThread(() -> {
			askInWindow("Cooling", "Temperature");
			ProbabilisticNode shown = shown("Cooling");
			assertEquals(cooling.getMarginal(shown.getStateAt(0)), shown.getMarginalAt(0), 1e-4);
			assertTrue(controller.getSENController().getAnswer().isApproximate(shown));
			controller.selectNode(shown);
			String status = controller.getScreen().getStatus().getText();
			assertTrue(status, status.startsWith("\u2248 Close, not exact: Reading(S1) uses the value of Temperature(R1) in a formula."));
			controller.propagate();
			signsAreRight();
		});
	}

	/** The window shows the message of the exception, so it must be the sentence alone, without the names of classes. */
	@Test
	public void impossibleFindingsAreRefusedWithOneSentence() throws Exception {
		type("Room", "R1");
		MFragOf rooms = mfrag("Room_MFrag", "r:Room");
		ResidentNode source = rooms.states("Cooling", Arrays.asList("works", "broken"), "r");
		source.setTableFunction("lpd2 { works: 0.9, broken: 0.1 }");
		for (String name : new String[] {"Inside", "Outside"}) {
			ResidentNode number = rooms.number(name, "Real", "r");
			number.setTableFunction("lpd2 case { Cooling(r) = works -> uniform(10, 20); else -> uniform(30, 40) }");
			rooms.edge(source, number);
		}
		find("Inside", "15", "R1"); // only if it works
		find("Outside", "35", "R1"); // only if it is broken
		String refusal = refusal("Cooling");
		assertTrue(refusal, refusal.startsWith("The observed values of the nodes with the same parents as "));
		assertFalse(refusal, refusal.contains("Exception"));
	}

	@Test
	public void aTableThatIsTooLargeIsRefusedWithOneSentence() throws Exception {
		type("Room", "R1");
		type("Sensor", "S1", "S2", "S3", "S4", "S5", "S6", "S7", "S8");
		mfrag("Sensor_MFrag", "s:Sensor").number("Reading", "Real", "s").setTableFunction("lpd2 normal(20, 5)");
		MFragOf rooms = mfrag("Room_MFrag", "r:Room", "s:Sensor");
		rooms.number("Average", "Real", "r").setTableFunction("lpd2 normal(mean: mean { s : Reading(s) }, sd: 2)");
		rooms.input("Reading", "s");
		String refusal = refusal("Average");
		assertTrue(refusal, refusal.contains("Average"));
		assertFalse(refusal, refusal.contains("Exception"));
	}

	private String refusal(String node) throws Exception {
		String[] said = new String[1];
		onEventThread(() -> {
			try {
				askInWindow(node);
			} catch (MEBNException e) {
				assertNotNull("the exception itself isn't lost", e.getCause());
				said[0] = e.getMessage();
			}
		});
		assertNotNull("refused", said[0]);
		return said[0];
	}
}
