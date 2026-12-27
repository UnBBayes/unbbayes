package unbbayes.io;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import unbbayes.prs.Node;
import unbbayes.prs.bn.JunctionTreeAlgorithm;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;

/**
 * A {@code .net} file with tables of counts (#4250): the network gets the probabilities, and opening and saving the file doesn't
 * lose the counts.
 */
public class CountTablesTest {

	private static final String NAMES = "UnBBayes_Count_Tables";

	@Rule
	public TemporaryFolder folder = new TemporaryFolder();

	/** Rain was seen in 2 of 10 nights. Wet: 1 of 8 without rain, and with rain nothing was counted. Third has probabilities. */
	private static final String NET = "net\n{\n     name = \"nights\";\n     %s\n}\n"
			+ "node Rain\n{\n     label = \"Rain\";\n     position = (10 10);\n     states = (\"no\" \"yes\");\n}\n"
			+ "node Wet\n{\n     label = \"Wet\";\n     position = (10 90);\n     states = (\"no\" \"yes\");\n}\n"
			+ "node Third\n{\n     label = \"Third\";\n     position = (90 90);\n     states = (\"a\" \"b\");\n}\n"
			+ "potential (Rain)\n{\n data = ( 8.0 2.0 );\n}\n"
			+ "potential (Wet | Rain)\n{\n data = (( 7.0 1.0 )\n( 0.0 0.0 ));\n}\n"
			+ "potential (Third)\n{\n data = ( 0.3 0.7 );\n}\n";

	@Test
	public void theTablesHaveTheProbabilities() throws Exception {
		ProbabilisticNetwork net = open(new NetIO(), file("Rain,Wet"));
		assertTable(net, "Rain", .8f, .2f);
		assertTable(net, "Wet", .875f, .125f, .5f, .5f);
		assertTable(net, "Third", .3f, .7f);
		assertCounts(net, "Rain", 8, 2);
		assertCounts(net, "Wet", 7, 1, 0, 0);
		assertNull("not named in the file", counts(net, "Third"));
	}

	@Test
	public void onlyTheTablesThatTheFileNames() throws Exception {
		ProbabilisticNetwork net = open(new NetIO(), file("Rain"));
		assertTable(net, "Rain", .8f, .2f);
		assertTable(net, "Wet", 7, 1, 0, 0);
		assertTable(open(new NetIO(), file(null)), "Rain", 8, 2);
	}

	@Test
	public void openAndSave() throws Exception {
		assertKept(save(new NetIO(), open(new NetIO(), file("Rain,Wet"))));
	}

	@Test
	public void openCompileAndSave() throws Exception {
		ProbabilisticNetwork net = open(new NetIO(), file("Rain,Wet"));
		new JunctionTreeAlgorithm(net).run();
		assertKept(save(new NetIO(), net));
	}

	@Test
	public void changeATableAndSave() throws Exception {
		ProbabilisticNetwork net = open(new NetIO(), file("Rain,Wet"));
		table(net, "Rain").setValue(0, .6f);
		table(net, "Rain").setValue(1, .4f);
		File saved = save(new NetIO(), net);
		assertTrue(text(saved).contains(NAMES + " = \"Wet\""));
		ProbabilisticNetwork again = open(new NetIO(), saved);
		assertTable(again, "Rain", .6f, .4f);
		assertNull(counts(again, "Rain"));
		assertCounts(again, "Wet", 7, 1, 0, 0);

		// what is changed back, as with Undo, has its counts again
		table(net, "Rain").setValue(0, .8f);
		table(net, "Rain").setValue(1, .2f);
		assertKept(save(new NetIO(), net));
	}

	@Test
	public void changeAParentOrTheStatesAndSave() throws Exception {
		ProbabilisticNetwork net = open(new NetIO(), file("Rain,Wet"));
		net.removeEdge(net.getEdges().get(0));
		ProbabilisticNetwork again = open(new NetIO(), save(new NetIO(), net));
		assertNull("the table has no parent any more", counts(again, "Wet"));
		assertCounts(again, "Rain", 8, 2);

		net = open(new NetIO(), file("Rain,Wet"));
		net.getNode("Rain").appendState("snow");
		again = open(new NetIO(), save(new NetIO(), net));
		assertNull("the table has another size", counts(again, "Rain"));
	}

	@Test
	public void renameANodeAndSave() throws Exception {
		ProbabilisticNetwork net = open(new NetIO(), file("Rain,Wet"));
		Node rain = net.getNode("Rain");
		Node third = net.getNode("Third");
		rain.setName("Shower");
		third.setName("Rain"); // it takes the name that the counts were read with
		File saved = save(new NetIO(), net);
		assertTrue(text(saved), text(saved).contains(NAMES + " = \"Shower,Wet\""));
		ProbabilisticNetwork again = open(new NetIO(), saved);
		assertCounts(again, "Shower", 8, 2);
		assertTable(again, "Rain", .3f, .7f);
	}

	/** Counts that are fractions with the sum 1, such as those that say "I know nothing yet", are still counts. */
	@Test
	public void countsThatAddUpToOne() throws Exception {
		ProbabilisticNetwork net = open(new NetIO(), file("Third"));
		File saved = save(new NetIO(), net);
		assertTrue(text(saved).contains(NAMES + " = \"Third\""));
		assertCounts(open(new NetIO(), saved), "Third", .3f, .7f);
	}

	/** {@link CountCompatibleNetIO} takes the tables of a file without the attribute as counts, which are only their copies. */
	@Test
	public void probabilitiesDontBecomeCounts() throws Exception {
		File plain = file(null, NET.replace("8.0 2.0", "0.8 0.2").replace("7.0 1.0", "0.875 0.125").replace("0.0 0.0", "0.5 0.5"));
		ProbabilisticNetwork net = open(new CountCompatibleNetIO(), plain);
		assertNotNull(counts(net, "Rain"));
		assertFalse(text(save(new NetIO(), net)).contains(NAMES));
	}

	@Test
	public void theReaderOfCountsKeepsThemToo() throws Exception {
		ProbabilisticNetwork net = open(new CountCompatibleNetIO(), file("Rain,Wet"));
		assertKept(save(new NetIO(), net));
		File saved = save(new CountCompatibleNetIO(), net);
		assertKept(saved);
		String text = text(saved);
		assertEquals("the attribute is there once", text.indexOf(NAMES), text.lastIndexOf(NAMES));
	}

	@Test
	public void theSameReaderReadsTwoFiles() throws Exception {
		CountCompatibleNetIO io = new CountCompatibleNetIO();
		open(io, file("Rain"));
		assertEquals("[Rain]", io.getNodesWithCounts().toString());
		ProbabilisticNetwork second = open(io, file(null));
		assertNull(io.getNodesWithCounts());
		assertCounts(second, "Wet", 7, 1, 0, 0);

		NetIO plain = new NetIO();
		open(plain, file("Rain"));
		assertTable(open(plain, file(null)), "Rain", 8, 2);
	}

	private void assertKept(File saved) throws Exception {
		String text = text(saved);
		assertTrue(text, text.contains(NAMES + " = \"Rain,Wet\""));
		assertTrue(text, text.contains("8.0 2.0"));
		ProbabilisticNetwork again = open(new NetIO(), saved);
		assertCounts(again, "Rain", 8, 2);
		assertCounts(again, "Wet", 7, 1, 0, 0);
		assertTable(again, "Rain", .8f, .2f);
		assertTable(again, "Wet", .875f, .125f, .5f, .5f);
		assertTable(again, "Third", .3f, .7f);
	}

	private File file(String names) throws Exception {
		return file(names, NET);
	}

	private File file(String names, String net) throws Exception {
		File file = folder.newFile("n" + System.nanoTime() + ".net");
		Files.write(file.toPath(), String.format(net, names == null ? "" : NAMES + " = \"" + names + "\";").getBytes(StandardCharsets.ISO_8859_1));
		return file;
	}

	private File save(NetIO io, ProbabilisticNetwork net) throws Exception {
		File file = new File(folder.getRoot(), "s" + System.nanoTime() + ".net");
		io.save(file, net);
		return file;
	}

	private static String text(File file) throws Exception {
		return new String(Files.readAllBytes(file.toPath()), StandardCharsets.ISO_8859_1);
	}

	private static ProbabilisticNetwork open(NetIO io, File file) throws Exception {
		return (ProbabilisticNetwork) io.load(file);
	}

	private static PotentialTable table(ProbabilisticNetwork net, String node) {
		return ((ProbabilisticNode) net.getNode(node)).getProbabilityFunction();
	}

	private static PotentialTable counts(ProbabilisticNetwork net, String node) {
		return (PotentialTable) net.getProperty(CountCompatibleNetIO.DEFAULT_COUNT_TABLE_PREFIX + node);
	}

	private static void assertTable(ProbabilisticNetwork net, String node, float... cells) {
		assertCells(node, table(net, node), cells);
	}

	private static void assertCounts(ProbabilisticNetwork net, String node, float... cells) {
		assertNotNull("the counts of " + node, counts(net, node));
		assertCells("the counts of " + node, counts(net, node), cells);
	}

	private static void assertCells(String what, PotentialTable table, float... cells) {
		assertEquals(what, cells.length, table.tableSize());
		for (int i = 0; i < cells.length; i++) {
			assertEquals(what + ", cell " + i, cells[i], table.getValue(i), 1e-6f);
		}
	}
}
