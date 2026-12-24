package unbbayes.learning;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.ByteArrayInputStream;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.UUID;

import org.json.JSONObject;
import org.junit.Assume;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import unbbayes.io.BaseIO;
import unbbayes.io.NetIO;
import unbbayes.io.XMLBIFIO;
import unbbayes.learning.io.CsvDataSet;
import unbbayes.learning.virtualevidence.CSVLikelihoodEvidenceParameterLearning;
import unbbayes.learning.virtualevidence.CSVLikelihoodEvidenceTesting;
import unbbayes.prs.Edge;
import unbbayes.prs.Graph;
import unbbayes.prs.Node;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;

/** The note <i>learned from a file</i> (#3409), in the form that #3408 fixed. The windows: LearnedFromFileNoteGuiTest. */
public class LearnedFromFileNoteTest {

	@Rule
	public TemporaryFolder folder = new TemporaryFolder();

	private static JSONObject note(ProbabilisticNetwork net) {
		return new JSONObject((String) net.getProperty(LearnedFromFileNote.PROPERTY));
	}

	private static List<Object> columns(ProbabilisticNetwork net) {
		return note(net).getJSONArray("columns").toList();
	}

	private File file(String name, String text) throws Exception {
		File file = folder.newFile(name);
		Files.write(file.toPath(), text.getBytes(StandardCharsets.UTF_8));
		return file;
	}

	/** The name and the three keys can't change after Learning 1.18.0: the Assistant and Core read them. */
	@Test
	public void theNoteHasTheAgreedFormAndNothingElse() {
		ProbabilisticNetwork net = new ProbabilisticNetwork("net");
		LearnedFromFileNote.write(net, Arrays.asList("Idade, anos", "Diz \"n\u00e3o\"", "a\\b"));
		assertEquals("unbbayes.learnedFromFile", LearnedFromFileNote.PROPERTY);
		JSONObject note = note(net);
		assertEquals(3, note.length());
		assertEquals(1, note.get("version"));
		assertEquals(Arrays.<Object>asList("Idade, anos", "Diz \"n\u00e3o\"", "a\\b"), columns(net));
		UUID.fromString(note.getString("id"));
	}

	@Test
	public void twoFilesWithTheSameColumnsHaveDifferentIds() {
		ProbabilisticNetwork january = new ProbabilisticNetwork("a"), february = new ProbabilisticNetwork("b");
		LearnedFromFileNote.write(january, Arrays.asList("A", "B"));
		LearnedFromFileNote.write(february, Arrays.asList("A", "B"));
		assertFalse(note(january).getString("id").equals(note(february).getString("id")));
	}

	@Test
	public void aSecondFileAddsItsColumnsAfterTheOldOnesWithANewId() {
		ProbabilisticNetwork net = new ProbabilisticNetwork("net");
		LearnedFromFileNote.write(net, Arrays.asList("A", "B"));
		String id = note(net).getString("id");
		LearnedFromFileNote.write(net, Arrays.asList("C", "B", "D"));
		assertEquals(Arrays.<Object>asList("A", "B", "C", "D"), columns(net));
		assertFalse(id.equals(note(net).getString("id")));
	}

	@Test
	public void aNoteThatCannotBeReadStaysAsItIs() {
		for (Object old : Arrays.<Object>asList("not JSON", "", "{\"version\": 2, \"columns\": [\"A\"], \"id\": \"x\"}",
				"{\"version\": \"1\", \"columns\": [\"A\"], \"id\": \"x\"}", "{\"version\": 1, \"columns\": [\"A\"]}",
				"{\"version\": 1, \"columns\": [\"A\"], \"id\": \"\"}", "{\"version\": 1, \"columns\": [], \"id\": \"x\"}",
				"{\"version\": 1, \"columns\": [1], \"id\": \"x\"}", "{\"version\": 1, \"columns\": \"A\", \"id\": \"x\"}",
				"{\"version\": 1, \"columns\": [\"A\"], \"id\": \"x\"} more", Integer.valueOf(1))) {
			ProbabilisticNetwork net = new ProbabilisticNetwork("net");
			net.addProperty(LearnedFromFileNote.PROPERTY, old);
			LearnedFromFileNote.write(net, Collections.singletonList("B"));
			assertEquals(old, net.getProperty(LearnedFromFileNote.PROPERTY));
		}
	}

	/**
	 * Core reads the note with a class of its own (#3408), and both must agree on which notes can be read. If only Core
	 * could read one, a second file would add no columns and no new id here, and a yes for the first file would cover it.
	 */
	@Test
	public void coreAndLearningReadTheSameNotes() throws Exception {
		assumeCoreKeepsTheNote();
		String[] texts = { "{\"version\": 1, \"columns\": [\"A\", \"n\u00e3o\"], \"id\": \"x\"}",
				"{\"id\": \"x\", \"new\": true, \"columns\": [\"A\", \"A\"], \"version\": 1}",
				"{\"version\": 1.0, \"columns\": [\"A\"], \"id\": \"x\"}", "{\"version\": 1.5, \"columns\": [\"A\"], \"id\": \"x\"}",
				"{\"version\": 2, \"columns\": [\"A\"], \"id\": \"x\"}", "{\"version\": \"1\", \"columns\": [\"A\"], \"id\": \"x\"}",
				"{\"columns\": [\"A\"], \"id\": \"x\"}", "{\"version\": 1, \"id\": \"x\"}", "{\"version\": 1, \"columns\": [\"A\"]}",
				"{\"version\": 1, \"columns\": [], \"id\": \"x\"}", "{\"version\": 1, \"columns\": [\"A\", null], \"id\": \"x\"}",
				"{\"version\": 1, \"columns\": [\"A\"], \"id\": \"\"}", "{\"version\": 1, \"columns\": [\"A\"], \"id\": 7}",
				"{\"version\": 1, \"columns\": [\"A\"], \"id\": \"x\"} more", "not JSON", "" };
		int readable = 0;
		for (String text : texts) {
			ProbabilisticNetwork net = new ProbabilisticNetwork("net");
			net.addProperty(LearnedFromFileNote.PROPERTY, text);
			List<Object> expected = new ArrayList<Object>((List<?>) core(net, "getColumns"));
			Object coreReadsIt = core(net, "isReadable");
			LearnedFromFileNote.write(net, Collections.singletonList("B"));
			boolean read = !text.equals(net.getProperty(LearnedFromFileNote.PROPERTY));
			assertEquals(text, coreReadsIt, read);
			if (read) {
				expected.add("B");
				assertEquals(text, new ArrayList<Object>(new LinkedHashSet<Object>(expected)), core(net, "getColumns"));
				readable++;
			}
		}
		assertEquals(3, readable);
	}

	/** A name with a comma, quotes, a backslash, a letter outside ASCII and what ends a comment in XML. */
	@Test
	public void theNoteIsThereAfterSavingAndOpening() throws Exception {
		assumeCoreKeepsTheNote();
		ProbabilisticNetwork net = new ProbabilisticNetwork("net");
		net.addNode(node("Kind", "a", "b"));
		((ProbabilisticNode) net.getNode("Kind")).getProbabilityFunction().setValue(0, 0.5f);
		((ProbabilisticNode) net.getNode("Kind")).getProbabilityFunction().setValue(1, 0.5f);
		List<String> columns = Arrays.asList("Idade, anos", "Diz \"n\u00e3o\"", "a\\b", "c --> d", "% e");
		LearnedFromFileNote.write(net, columns);
		assertSavedAndOpened(net, columns, folder.getRoot());
	}

	/** On the core that a release is built with, the class isn't there yet (pom.xml); everywhere else it must be. */
	static void assumeCoreKeepsTheNote() {
		Assume.assumeFalse("the released core doesn't save the note",
				"false".equals(System.getProperty("unbbayes.core.expectLearnedFromFile")));
	}

	/** Saves the network in Core's two main formats and opens it: Core reads the same columns and the same id. */
	static void assertSavedAndOpened(ProbabilisticNetwork net, List<String> columns, File folder) throws Exception {
		for (Object[] format : new Object[][] { { "learned.net", new NetIO() }, { "learned.xml", new XMLBIFIO() } }) {
			File file = new File(folder, (String) format[0]);
			((BaseIO) format[1]).save(file, net);
			ProbabilisticNetwork opened = (ProbabilisticNetwork) ((BaseIO) format[1]).load(file);
			assertEquals(file.getName(), columns, core(opened, "getColumns"));
			assertEquals(file.getName(), note(net).getString("id"), core(opened, "getId"));
		}
	}

	/** Asks unbbayes.prs.LearnedFromFile by name, so that this compiles with the released core. */
	private static Object core(ProbabilisticNetwork net, String question) throws Exception {
		Class<?> type = Class.forName("unbbayes.prs.LearnedFromFile");
		return type.getMethod(question).invoke(type.getMethod("of", Graph.class).invoke(null, net));
	}

	@Test
	public void noNetworkIsNoError() {
		LearnedFromFileNote.write(null, Collections.singletonList("A"));
	}

	/** The reader changes these names for the nodes; the note has them as the file does. */
	@Test
	public void theNamesOfACsvFileAreThoseOfTheFile() throws Exception {
		File csv = file("data.csv", "\uFEFF\n\"Age, years\", My smoking ,Cancer\nold,yes,no\nyoung,no,no\n");
		ConstructionController data = new ConstructionController(csv);
		assertEquals("Age_years", data.getVariables().get(0).getName());
		assertEquals(Arrays.asList("Age, years", "My smoking", "Cancer"), data.getLearnedColumns(csv));
		assertEquals(Arrays.asList("Age, years", "My smoking", "Cancer"), CsvDataSet.readColumns(csv));
	}

	@Test
	public void theNamesOfATextFileAreItsWords() throws Exception {
		File text = file("data.txt", "Age Smoking\nold yes\nyoung no\n");
		assertNull(CsvDataSet.readColumns(text));
		assertEquals(Arrays.asList("Age", "Smoking"), new ConstructionController(text).getLearnedColumns(text));
	}

	/** Incremental Learning gives the variables only, and the algorithm window can change their order. */
	@Test
	public void withoutColumnsTheNoteHasTheVariablesInTheFilesOrder() throws Exception {
		File text = file("data.txt", "C A B\n1 1 1\n2 2 2\n");
		List<Node> variables = new ArrayList<Node>(new ConstructionController(text).getVariables());
		Collections.reverse(variables);
		assertEquals(Arrays.asList("C", "A", "B"), ProbabilisticController.namesInFileOrder(variables));
	}

	/** Virtual Evidence Learning fills the tables of a network that the user has. */
	@Test
	public void fillingTheTablesWritesTheNote() throws Exception {
		ProbabilisticNetwork net = kindWithTwoClues();
		// the reader ignores the case of the header, and sorts its names
		String data = "kind,Clue,Alarm\na,0.9,0.2\nb,0.1,0.7\n";
		CSVLikelihoodEvidenceParameterLearning
				.getInstance(net, new ByteArrayInputStream(data.getBytes(StandardCharsets.UTF_8))).run();
		assertEquals(Arrays.<Object>asList("kind", "Clue", "Alarm"), columns(net));
		assertEquals(3, net.getNodeCount());
	}

	/** The rows before the one that fails are in the tables already, so the network needs the note. */
	@Test
	public void aRunThatStopsHalfwayWritesTheNote() throws Exception {
		ProbabilisticNetwork net = kindWithTwoClues();
		stops(net, "Kind,Clue,Alarm\nzzz,0.9,0.2\na,0.1,0.7\n");
		assertEquals("no table changed yet", 0.5f, ((ProbabilisticNode) net.getNode("Clue")).getProbabilityFunction().getValue(0), 0);
		assertNull(net.getProperty(LearnedFromFileNote.PROPERTY));

		stops(net, "Kind,Clue,Alarm\na,0.1,0.2\nzzz,0.9,0.7\n");
		assertTrue(((ProbabilisticNode) net.getNode("Clue")).getProbabilityFunction().getValue(0) > 0.6f);
		assertEquals(Arrays.<Object>asList("Kind", "Clue", "Alarm"), columns(net));
	}

	private static void stops(ProbabilisticNetwork net, String data) {
		try {
			CSVLikelihoodEvidenceParameterLearning
					.getInstance(net, new ByteArrayInputStream(data.getBytes(StandardCharsets.UTF_8))).run();
			fail("zzz is no state");
		} catch (IllegalArgumentException e) {
			assertTrue(e.getMessage(), e.getMessage().contains("zzz"));
		}
	}

	/** It uses the code that learns, but learns nothing: the network has the note it had, or none. */
	@Test
	public void testingANetworkWritesNoNote() throws Exception {
		for (String before : new String[] { null, "{\"version\":1,\"columns\":[\"Kind\"],\"id\":\"x\"}" }) {
			ProbabilisticNetwork net = kindWithTwoClues();
			if (before != null) {
				net.addProperty(LearnedFromFileNote.PROPERTY, before);
			}
			int[] saved = new int[1];
			CSVLikelihoodEvidenceTesting testing = new CSVLikelihoodEvidenceTesting() {
				@Override
				public void saveEvidence(File file, Graph graph) {
					saved[0]++; // the class itself can't write its result file
				}
			};
			testing.setNet(net);
			testing.setData(new ByteArrayInputStream("Kind,Clue,Alarm\na,0.9,0.2\nb,0.1,0.7\n".getBytes(StandardCharsets.UTF_8)));
			testing.run();
			assertEquals(2, saved[0]);
			assertEquals(before, net.getProperty(LearnedFromFileNote.PROPERTY));
		}
	}

	/** Every table is 0.5 everywhere. */
	private static ProbabilisticNetwork kindWithTwoClues() throws Exception {
		ProbabilisticNetwork net = new ProbabilisticNetwork("net");
		ProbabilisticNode kind = node("Kind", "a", "b"), clue = node("Clue", "false", "true"),
				other = node("Alarm", "false", "true");
		for (ProbabilisticNode node : Arrays.asList(kind, clue, other)) {
			net.addNode(node);
		}
		net.addEdge(new Edge(kind, clue));
		net.addEdge(new Edge(kind, other));
		for (ProbabilisticNode node : Arrays.asList(kind, clue, other)) {
			for (int i = 0; i < node.getProbabilityFunction().tableSize(); i++) {
				node.getProbabilityFunction().setValue(i, 0.5f);
			}
		}
		return net;
	}

	private static ProbabilisticNode node(String name, String... states) {
		ProbabilisticNode node = new ProbabilisticNode();
		node.setName(name);
		for (String state : states) {
			node.appendState(state);
		}
		node.getProbabilityFunction().addVariable(node);
		return node;
	}
}
