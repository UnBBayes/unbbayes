package unbbayes.prs;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.util.Arrays;
import java.util.Collections;

import org.json.JSONObject;
import org.junit.Test;

import unbbayes.prs.bn.JunctionTreeAlgorithm;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.bn.inference.extension.edge.AbstractEdgeStrengthAlgorithm;

/** The note that a network was learned from a file (issue #3408): what is in it, when it can be read and what keeps it. */
public class LearnedFromFileTest {

	private final ProbabilisticNetwork net = new ProbabilisticNetwork("Clinic");

	/** Exactly three keys, so no file name, folder, number of cases or agreement can slip in. */
	@Test
	public void theNoteHasTheColumnsAndARandomNumber() {
		assertNull(LearnedFromFile.of(net));
		LearnedFromFile.add(net, Arrays.asList("Smoking", "Café", "肺"));
		LearnedFromFile note = LearnedFromFile.of(net);
		assertTrue(note.isReadable());
		assertEquals(Arrays.asList("Smoking", "Café", "肺"), note.getColumns());
		JSONObject text = new JSONObject((String) net.getProperty("unbbayes.learnedFromFile"));
		assertEquals(new java.util.HashSet<>(Arrays.asList("version", "columns", "id")), text.keySet());
		assertEquals(1, text.getInt("version"));
		assertEquals(text.getString("id"), note.getId());
		assertTrue(note.getId(), note.getId().matches("[0-9a-f]{8}(-[0-9a-f]{4}){3}-[0-9a-f]{12}"));
	}

	/** So an agreement for one file is never used for another that happens to have the same columns. */
	@Test
	public void twoFilesWithTheSameColumnsHaveDifferentNotes() {
		ProbabilisticNetwork other = new ProbabilisticNetwork("Other");
		LearnedFromFile.add(net, Arrays.asList("A", "B"));
		LearnedFromFile.add(other, Arrays.asList("A", "B"));
		assertNotEquals(LearnedFromFile.of(net).getId(), LearnedFromFile.of(other).getId());
	}

	@Test
	public void aSecondFileAddsItsColumnsAndChangesTheNumber() {
		LearnedFromFile.add(net, Arrays.asList("B", "A"));
		String first = LearnedFromFile.of(net).getId();
		LearnedFromFile.add(net, Arrays.asList("C", "A"));
		assertEquals(Arrays.asList("B", "A", "C"), LearnedFromFile.of(net).getColumns());
		assertNotEquals(first, LearnedFromFile.of(net).getId());
		// also when it has the same columns
		String second = LearnedFromFile.of(net).getId();
		LearnedFromFile.add(net, Arrays.asList("C"));
		assertNotEquals(second, LearnedFromFile.of(net).getId());
	}

	@Test
	public void keysThatThisVersionDoesntKnowAreIgnored() {
		LearnedFromFile.setText(net, "{\"id\": \"any text\", \"later\": [1], \"columns\": [\"A\"], \"version\": 1}");
		assertTrue(LearnedFromFile.of(net).isReadable());
		assertEquals("any text", LearnedFromFile.of(net).getId());
	}

	/** Anything else still says that the network was learned from a file, and a second file leaves it as it is. */
	@Test
	public void aNoteThatCantBeRead() {
		String[] texts = { "", "yes", "[]", "null", "{}", "{\"version\": 1", "{\"version\":2,\"columns\":[\"A\"],\"id\":\"x\"}",
				"{\"version\":1.5,\"columns\":[\"A\"],\"id\":\"x\"}", "{\"version\":\"1\",\"columns\":[\"A\"],\"id\":\"x\"}",
				"{\"columns\":[\"A\"],\"id\":\"x\"}", "{\"version\":1,\"id\":\"x\"}", "{\"version\":1,\"columns\":\"A\",\"id\":\"x\"}",
				"{\"version\":1,\"columns\":[],\"id\":\"x\"}", "{\"version\":1,\"columns\":[\"A\",2],\"id\":\"x\"}",
				"{\"version\":1,\"columns\":[\"A\",null],\"id\":\"x\"}", "{\"version\":1,\"columns\":[\"A\"]}",
				"{\"version\":1,\"columns\":[\"A\"],\"id\":\"\"}", "{\"version\":1,\"columns\":[\"A\"],\"id\":7}",
				"{\"version\":1,\"columns\":[\"A\"],\"id\":\"x\"} and more" };
		for (String text : texts) {
			LearnedFromFile.setText(net, text);
			LearnedFromFile note = LearnedFromFile.of(net);
			assertFalse(text, note.isReadable());
			assertEquals(text, Collections.emptyList(), note.getColumns());
			assertNull(text, note.getId());
			LearnedFromFile.add(net, Arrays.asList("B"));
			assertEquals(text, LearnedFromFile.textOf(net));
		}
		net.addProperty(LearnedFromFile.PROPERTY, 42); // not even a text
		assertFalse(LearnedFromFile.of(net).isReadable());
	}

	/** Nodes from another network bring its numbers along. */
	@Test
	public void partOfAnotherNetwork() {
		ProbabilisticNetwork other = new ProbabilisticNetwork("Other");
		LearnedFromFile.addFrom(net, LearnedFromFile.textOf(other));
		assertNull(LearnedFromFile.of(net));

		LearnedFromFile.add(other, Arrays.asList("A", "B"));
		String theirs = LearnedFromFile.textOf(other);
		LearnedFromFile.addFrom(net, theirs);
		assertEquals(Arrays.asList("A", "B"), LearnedFromFile.of(net).getColumns());
		assertNotEquals(LearnedFromFile.of(other).getId(), LearnedFromFile.of(net).getId());

		LearnedFromFile.addFrom(other, theirs); // from the same network: nothing new
		assertEquals(theirs, LearnedFromFile.textOf(other));

		LearnedFromFile.addFrom(net, "damaged"); // now nobody knows all the columns
		assertEquals("damaged", LearnedFromFile.textOf(net));
		LearnedFromFile.addFrom(net, "damaged too");
		assertEquals("damaged", LearnedFromFile.textOf(net));
		LearnedFromFile.addFrom(net, theirs);
		assertEquals("damaged", LearnedFromFile.textOf(net));
	}

	/** With the clearing of properties on or off, a changed structure keeps the note; clear() removes it. */
	@Test
	public void theNoteStaysWhenTheStructureChanges() throws Exception {
		for (boolean clearing : new boolean[] { false, true }) {
			net.setClearPropertiesOnStructureChange(clearing);
			LearnedFromFile.add(net, Arrays.asList("A", "B"));
			String note = LearnedFromFile.textOf(net);
			ProbabilisticNode a = node("A");
			ProbabilisticNode b = node("B");
			net.addNode(a);
			net.addProperty("other", "x");
			net.addNode(b);
			assertEquals(clearing ? null : "x", net.getProperty("other"));
			assertEquals(note, LearnedFromFile.textOf(net));
			Edge arc = new Edge(a, b);
			net.addEdge(arc);
			assertEquals(note, LearnedFromFile.textOf(net));
			net.removeEdge(arc);
			assertEquals(note, LearnedFromFile.textOf(net));
			net.removeNode(b);
			assertEquals(note, LearnedFromFile.textOf(net));
			net.clear();
			assertNull(LearnedFromFile.of(net));
		}
	}

	/** The copies of a network that code outside a calculation can get. */
	@Test
	public void aCopyKeepsTheNote() throws Exception {
		net.addNode(node("A"));
		LearnedFromFile.add(net, Arrays.asList("A"));
		assertEquals(LearnedFromFile.textOf(net), LearnedFromFile.textOf(new JunctionTreeAlgorithm().new ProbabilisticNetworkClone(net)));
		AbstractEdgeStrengthAlgorithm strengths = new Strengths();
		assertEquals(LearnedFromFile.textOf(net),
				LearnedFromFile.textOf(strengths.new ProbabilisticNetworkClone(net)));
	}

	private static ProbabilisticNode node(String name) {
		ProbabilisticNode node = new ProbabilisticNode();
		node.setName(name);
		node.appendState("yes");
		node.appendState("no");
		node.getProbabilityFunction().addVariable(node);
		return node;
	}

	/** Calculates nothing: only its copy of a network matters here. */
	private static class Strengths extends AbstractEdgeStrengthAlgorithm {
		public void run() { }
		public void reset() { }
		public void propagate() { }
		public String getName() { return "none"; }
		public String getDescription() { return "none"; }
	}

	/** The junction tree as a network: its tables are made of the same numbers. */
	@Test
	public void theJunctionTreeAsANetworkKeepsTheNote() throws Exception {
		ProbabilisticNode a = node("A");
		a.getProbabilityFunction().setValues(new float[] { 0.5f, 0.5f });
		net.addNode(a);
		JunctionTreeAlgorithm algorithm = new JunctionTreeAlgorithm(net);
		algorithm.run();
		assertNull("no note, none in the copy", LearnedFromFile.textOf(algorithm.getTranslatedFormat()));
		LearnedFromFile.add(net, Arrays.asList("A"));
		assertEquals(LearnedFromFile.textOf(net), LearnedFromFile.textOf(algorithm.getTranslatedFormat()));
	}
}
