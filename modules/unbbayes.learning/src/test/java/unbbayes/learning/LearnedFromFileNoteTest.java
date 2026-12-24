package unbbayes.learning;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;

import java.io.ByteArrayInputStream;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

import org.json.JSONObject;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import unbbayes.learning.io.CsvDataSet;
import unbbayes.learning.virtualevidence.CSVLikelihoodEvidenceParameterLearning;
import unbbayes.prs.Edge;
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
		// the reader ignores the case of the header, and sorts its names
		String data = "kind,Clue,Alarm\na,0.9,0.2\nb,0.1,0.7\n";
		CSVLikelihoodEvidenceParameterLearning
				.getInstance(net, new ByteArrayInputStream(data.getBytes(StandardCharsets.UTF_8))).run();
		assertEquals(Arrays.<Object>asList("kind", "Clue", "Alarm"), columns(net));
		assertEquals(3, net.getNodeCount());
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
