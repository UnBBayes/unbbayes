package unbbayes.io;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import unbbayes.prs.Edge;
import unbbayes.prs.Node;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.bn.numeric.NumericParser;
import unbbayes.prs.bn.numeric.NumericPart;
import unbbayes.prs.bn.numeric.NumericTables;
import unbbayes.prs.bn.numeric.NumericType;
import unbbayes.prs.bn.numeric.ParentTypes;

/** Numbers and calculated tables in files (issue #2803, part 6). */
public class NumericNodeFilesTest {

	private static final List<String> YES_NO = Arrays.asList("true", "false");
	private static final String[] FORMATS = { "net", "xml" };

	@Rule
	public TemporaryFolder folder = new TemporaryFolder();

	private static ProbabilisticNode add(ProbabilisticNetwork network, String name, List<String> states, ProbabilisticNode... parents)
			throws Exception {
		ProbabilisticNode node = new ProbabilisticNode();
		node.setName(name);
		node.setDescription(name);
		states.forEach(node::appendState);
		PotentialTable table = node.getProbabilityFunction();
		table.addVariable(node);
		network.addNode(node);
		for (ProbabilisticNode parent : parents) {
			network.addEdge(new Edge(parent, node));
		}
		for (int i = 0; i < table.tableSize(); i++) {
			table.setValue(i, 1f / states.size());
		}
		return node;
	}

	private static ParentTypes parents(ProbabilisticNode node) {
		Map<String, NumericType> numbers = new HashMap<String, NumericType>();
		Map<String, List<String>> others = new HashMap<String, List<String>>();
		for (Node parent : node.getParents()) {
			NumericPart part = ((ProbabilisticNode) parent).getNumericPart();
			if (part != null && part.isNumeric()) {
				numbers.put(parent.getName(), part.getType());
			} else {
				others.put(parent.getName(), states(parent));
			}
		}
		return ParentTypes.of(numbers, others);
	}

	private static void number(ProbabilisticNode node, NumericType type, String text, int bins, Double... edges) {
		node.setNumericPart(NumericPart.numeric(type, NumericParser.numeric(text, type, parents(node)), Arrays.asList(edges), bins));
	}

	private static void calculated(ProbabilisticNode node, String text) {
		node.setNumericPart(NumericPart.discrete(NumericParser.discrete(text, states(node), parents(node))));
	}

	private static List<String> states(Node node) {
		List<String> states = new ArrayList<String>();
		for (int i = 0; i < node.getStatesSize(); i++) {
			states.add(node.getStateAt(i));
		}
		return states;
	}

	/** An oven: a number with a unit and its own edge, a limit, a formula, and a child whose table was filled in by hand. */
	private static ProbabilisticNetwork oven() throws Exception {
		ProbabilisticNetwork network = new ProbabilisticNetwork("oven");
		ProbabilisticNode faulty = add(network, "Faulty", YES_NO);
		faulty.getProbabilityFunction().setValue(0, 0.05f);
		faulty.getProbabilityFunction().setValue(1, 0.95f);
		ProbabilisticNode temperature = add(network, "Temperature", Arrays.asList("?"), faulty);
		number(temperature, NumericType.parse("Real[0..200]").withUnit("\u00b0C \"in\" \\ --"),
				"case { Faulty = true -> truncate(normal(85, 10), 0, 200); else -> truncate(normal(60, 5), 0, 200) }", 12, 100.5);
		ProbabilisticNode alarm = add(network, "Alarm", YES_NO, temperature);
		calculated(alarm, "case { Temperature >= 80 -> true; else -> false }");
		ProbabilisticNode smoke = add(network, "Smoke", YES_NO, faulty, temperature);
		calculated(smoke, "bernoulli(logistic(0.2 * Temperature - 18))");
		ProbabilisticNode people = add(network, "People", Arrays.asList("?"), alarm);
		number(people, NumericType.parse("Int[0..6]"),
				"case { Alarm = true -> bins { 0..1: 0.5, 1..4: 0.25, 4..6: 0.25 }; else -> bins { 0..1: 0.1, 1..4: 0.6, 4..6: 0.3 } }", 32);
		NumericTables.compute(network);
		ProbabilisticNode typed = add(network, "Typed", YES_NO, temperature);
		typed.getProbabilityFunction().setValue(0, 0.25f); // not the same for every bin, so it holds the bins
		typed.getProbabilityFunction().setValue(1, 0.75f);
		return network;
	}

	private static BaseIO io(String format) {
		return format.equals("xml") ? new XMLBIFIO() : new NetIO();
	}

	private ProbabilisticNetwork copy(ProbabilisticNetwork network, String format, List<String> codes) throws Exception {
		File file = folder.newFile("n" + System.nanoTime() + "." + format);
		BaseIO io = io(format);
		io.save(file, network);
		return open(file, codes);
	}

	private static ProbabilisticNetwork open(File file, List<String> codes) throws Exception {
		BaseIO io = io(file.getName().substring(file.getName().lastIndexOf('.') + 1));
		ProbabilisticNetwork network = (ProbabilisticNetwork) io.load(file);
		for (LoadWarning warning : io.getLoadWarnings()) {
			codes.add(warning.getCode());
		}
		return network;
	}

	private static float[] cells(Node node) {
		PotentialTable table = ((ProbabilisticNode) node).getProbabilityFunction();
		return Arrays.copyOf(table.getValues(), table.tableSize());
	}

	private static void assertSameNetwork(String text, ProbabilisticNetwork expected, ProbabilisticNetwork actual) {
		assertEquals(text, expected.getNodeCount(), actual.getNodeCount());
		for (Node node : expected.getNodes()) {
			Node copy = actual.getNode(node.getName());
			assertNotNull(text, copy);
			assertEquals(text, states(node), states(copy));
			assertEquals(text + " " + node, ((ProbabilisticNode) node).getNumericPart(), ((ProbabilisticNode) copy).getNumericPart());
			assertArrayEquals(text, cells(node), cells(copy), 0f);
		}
	}

	private static byte[] bytes(File file) throws Exception {
		return Files.readAllBytes(file.toPath());
	}

	private static String text(File file) throws Exception {
		return new String(bytes(file), StandardCharsets.UTF_8);
	}

	/** Everything comes back, without a warning, and saving again writes the same file. */
	@Test
	public void everythingComesBack() throws Exception {
		ProbabilisticNetwork oven = oven();
		assertEquals("\u00b0C \"in\" \\ --", ((ProbabilisticNode) oven.getNode("Temperature")).getNumericPart().getType().getUnit());
		for (String format : FORMATS) {
			File first = folder.newFile("first." + format);
			File second = folder.newFile("second." + format);
			io(format).save(first, oven);
			List<String> warnings = new ArrayList<String>();
			ProbabilisticNetwork copy = open(first, warnings);
			assertEquals(Collections.emptyList(), warnings);
			assertSameNetwork(format, oven, copy);
			io(format).save(second, copy);
			// the first load also gives positions and a tree to a network that had none, so the third file is the one to compare
			File third = folder.newFile("third." + format);
			io(format).save(third, open(second, warnings));
			assertEquals(Collections.emptyList(), warnings);
			assertEquals(format, text(second), text(third));
		}
	}

	/** A network without a distribution is written as before. */
	@Test
	public void aNetworkWithoutNumbersSaysNothingNew() throws Exception {
		ProbabilisticNetwork network = new ProbabilisticNetwork("plain");
		add(network, "A", YES_NO);
		for (String format : FORMATS) {
			File file = folder.newFile("plain." + format);
			io(format).save(file, network);
			assertFalse(format, text(file).contains("UnBBayes_Number") || text(file).contains("UnBBayes_Distribution")
					|| text(file).contains("UnBBayes_Numeric"));
		}
	}

	/** Names that the language or a file has to quote. */
	@Test
	public void namesThatNeedQuotes() throws Exception {
		ProbabilisticNetwork network = new ProbabilisticNetwork("names");
		ProbabilisticNode parent = add(network, "Is it \"on\", (really)?", Arrays.asList("yes -- sure", "n\u00e3o \\ else"));
		ProbabilisticNode number = add(network, "\u00d3leo & temp", Arrays.asList("?"), parent);
		number(number, NumericType.REAL, "case { `Is it \"on\", (really)?` = `n\u00e3o \\ else` -> normal(1, 1); else -> uniform(-2, 1e-7) }", 5);
		ProbabilisticNode child = add(network, "case", Arrays.asList("a;b", "else"), number);
		calculated(child, "case { `\u00d3leo & temp` > 0.1 -> `a;b`; else -> `else` }");
		NumericTables.compute(network);
		for (String format : FORMATS) {
			List<String> warnings = new ArrayList<String>();
			assertSameNetwork(format, network, copy(network, format, warnings));
			assertEquals(format, Collections.emptyList(), warnings);
		}
	}

	/** Random networks: a chain of numbers with formulas, limits, own edges and hand-written children, in every format. */
	@Test
	public void randomNetworks() throws Exception {
		for (int seed = 0; seed < 60; seed++) {
			Random random = new Random(seed * 0x9E3779B97F4A7C15L);
			ProbabilisticNetwork network = new ProbabilisticNetwork("random");
			ProbabilisticNode switched = add(network, "S", Arrays.asList("a", "b"));
			float p = random.nextFloat();
			switched.getProbabilityFunction().setValue(0, p);
			switched.getProbabilityFunction().setValue(1, 1 - p);
			ProbabilisticNode above = switched;
			for (int i = 0; i < 3; i++) {
				String value = above == switched ? "0" : (random.nextGaussian() + " * " + above.getName()).replace("- ", "-");
				ProbabilisticNode node = above == switched ? add(network, "N" + i, Arrays.asList("?"), switched)
						: add(network, "N" + i, Arrays.asList("?"), switched, above);
				String body = "normal(" + value + " + " + 10 * random.nextDouble() + ", " + (0.1 + random.nextDouble()) + ")";
				Double[] own = random.nextBoolean() ? new Double[0] : new Double[] { 10 * random.nextGaussian() };
				number(node, NumericType.REAL, "case { S = a -> " + body + "; else -> normal(3, 1) }", 1 + random.nextInt(9), own);
				if (random.nextBoolean()) {
					calculated(add(network, "C" + i, YES_NO, node),
							"case { N" + i + " < " + 10 * random.nextDouble() + " -> true; else -> false }");
				}
				above = node;
			}
			NumericTables.compute(network);
			if (random.nextBoolean()) {
				add(network, "Typed", YES_NO, above);
			}
			for (String format : FORMATS) {
				List<String> warnings = new ArrayList<String>();
				assertSameNetwork(format + " " + seed, network, copy(network, format, warnings));
				assertEquals(format + " " + seed, Collections.emptyList(), warnings);
			}
		}
	}

	/** Opens the oven's .net file after a change of its text. */
	private ProbabilisticNetwork changed(String from, String to, List<String> codes) throws Exception {
		File file = folder.newFile("changed" + System.nanoTime() + ".net");
		new NetIO().save(file, oven());
		String text = text(file);
		assertTrue(from, text.contains(from));
		Files.write(file.toPath(), text.replace(from, to).getBytes(StandardCharsets.UTF_8));
		return open(file, codes);
	}

	private static NumericPart part(ProbabilisticNetwork network, String node) {
		return ((ProbabilisticNode) network.getNode(node)).getNumericPart();
	}

	/** A distribution of a later version: the node and those that use it as a number are nodes with states, as in an older version. */
	@Test
	public void aDistributionThatIsNotKnown() throws Exception {
		List<String> codes = new ArrayList<String>();
		ProbabilisticNetwork network = changed("Real[0..200]\"", "Complex\"", codes);
		assertEquals(Arrays.asList(LoadWarning.NUMERIC_LEFT_OUT, LoadWarning.NUMERIC_LEFT_OUT, LoadWarning.NUMERIC_LEFT_OUT), codes);
		for (String node : new String[] { "Temperature", "Alarm", "Smoke" }) {
			assertNull(node, part(network, node));
			assertEquals(states(oven().getNode(node)), states(network.getNode(node)));
			assertArrayEquals(cells(oven().getNode(node)), cells(network.getNode(node)), 0f);
		}
		assertNotNull("it compares only a state", part(network, "People"));

		codes.clear();
		network = changed("truncate(normal(mean: 85", "lognormal(normal(mean: 85", codes);
		assertNull(part(network, "Temperature"));
		assertNull(part(network, "Alarm"));
		assertEquals(3, codes.size());
	}

	/** Damaged texts never stop a file from opening. */
	@Test
	public void damagedTexts() throws Exception {
		String[][] changes = { { "UnBBayes_Number_Bins = \"12\"", "UnBBayes_Number_Bins = \"twelve\"" },
				{ "UnBBayes_Number_Bins = \"12\"", "UnBBayes_Number_Bins = \"-1\"" },
				{ "80:threshold", "80:other" }, { "80:threshold", "NaN" }, { "80:threshold", "250" },
				{ " 100.5:user", "" }, { "Own_Edges = \"100.5\"", "Own_Edges = \"x\"" }, { "Own_Edges = \"100.5\"", "Own_Edges = \"300\"" },
				{ "UnBBayes_Number_Edges = \"0 ", "UnBBayes_Number_Edges = \"1 " } };
		for (String[] change : changes) {
			List<String> codes = new ArrayList<String>();
			ProbabilisticNetwork network = changed(change[0], change[1], codes);
			assertNull(change[1], part(network, "Temperature"));
			assertEquals(change[1], LoadWarning.NUMERIC_LEFT_OUT, codes.get(0));
			assertEquals(change[1], states(oven().getNode("Temperature")), states(network.getNode("Temperature")));
		}
	}

	/** Somebody changed the distribution in the file and not the table: the table follows, and a warning says so. */
	@Test
	public void aTableThatDoesNotFitIsCalculatedAgain() throws Exception {
		List<String> codes = new ArrayList<String>();
		ProbabilisticNetwork network = changed("0.2 * Temperature", "0.1 * Temperature", codes);
		assertEquals(Collections.singletonList(LoadWarning.NUMERIC_CALCULATED_AGAIN), codes);
		float[] cells = cells(network.getNode("Smoke"));
		assertFalse(Arrays.equals(cells, cells(oven().getNode("Smoke"))));
		NumericTables.compute(network);
		assertArrayEquals(cells, cells(network.getNode("Smoke")), 0f);
	}

	/** Numbers that another computer rounded in another way stay as they are, without a warning. */
	@Test
	public void roundingIsNotAChange() throws Exception {
		ProbabilisticNetwork network = new ProbabilisticNetwork("rounding");
		ProbabilisticNode number = add(network, "Number", Arrays.asList("?"));
		number(number, NumericType.REAL, "normal(3, 2)", 8);
		NumericTables.compute(network);
		File file = folder.newFile("rounding.net");
		new NetIO().save(file, network);
		String edge = Double.toString(number.getNumericPart().getEdges().getEdge(1));
		String rounded = edge.substring(0, edge.length() - 4);
		Files.write(file.toPath(), text(file).replace(edge, rounded).getBytes(StandardCharsets.UTF_8));
		List<String> codes = new ArrayList<String>();
		ProbabilisticNetwork copy = open(file, codes);
		assertEquals(Collections.emptyList(), codes);
		assertEquals(Double.parseDouble(rounded), part(copy, "Number").getEdges().getEdge(1), 0);
		assertTrue(copy.getNode("Number").getStateAt(1).startsWith(rounded + ".."));
	}

	/** A child that the file has before its parent is left out with it too. */
	@Test
	public void aChildBeforeItsParent() throws Exception {
		ProbabilisticNetwork network = new ProbabilisticNetwork("order");
		ProbabilisticNode child = add(network, "Child", YES_NO);
		ProbabilisticNode parent = add(network, "Parent", Arrays.asList("?"));
		network.addEdge(new Edge(parent, child));
		number(parent, NumericType.REAL, "normal(3, 2)", 4);
		calculated(child, "case { Parent > 4 -> true; else -> false }");
		NumericTables.compute(network);
		File file = folder.newFile("order.net");
		new NetIO().save(file, network);
		Files.write(file.toPath(), text(file).replace("normal(", "unknown(").getBytes(StandardCharsets.UTF_8));
		List<String> codes = new ArrayList<String>();
		ProbabilisticNetwork copy = open(file, codes);
		assertEquals(Arrays.asList(LoadWarning.NUMERIC_LEFT_OUT, LoadWarning.NUMERIC_LEFT_OUT), codes);
		assertNull(part(copy, "Child"));
		assertNull(part(copy, "Parent"));
	}

	/** The bins depend on how probable the parents' states are, so they wait until all counts are probabilities. */
	@Test
	public void columnsWithDifferentTotals() throws Exception {
		ProbabilisticNetwork network = new ProbabilisticNetwork("totals");
		ProbabilisticNode first = add(network, "First", YES_NO);
		ProbabilisticNode second = add(network, "Second", YES_NO, first);
		float[] cells = { 0.25f, 0.75f, 0.75f, 0.25f };
		for (int i = 0; i < cells.length; i++) {
			second.getProbabilityFunction().setValue(i, cells[i]);
		}
		ProbabilisticNode number = add(network, "Number", Arrays.asList("?"), second);
		number(number, NumericType.REAL, "case { Second = true -> normal(0, 1); else -> normal(9, 1) }", 8);
		NumericTables.compute(network);
		File file = folder.newFile("totals.net");
		new NetIO().save(file, network);
		String text = text(file);
		String counts = text.replaceFirst("0\\.25\\s+0\\.75", "1 3").replaceFirst("0\\.75\\s+0\\.25", "300 100");
		assertFalse(text.equals(counts));
		Files.write(file.toPath(), counts.getBytes(StandardCharsets.UTF_8));
		CountCompatibleNetIO io = new CountCompatibleNetIO();
		ProbabilisticNetwork copy = (ProbabilisticNetwork) io.load(file);
		assertTrue(io.getLoadWarnings().toString(), io.getLoadWarnings().isEmpty());
		assertSameNetwork("totals", network, copy);
	}

	/** A model that can't be calculated, here because a limit moved under a hand-written table, opens as the file has it. */
	@Test
	public void aModelThatCanNotBeCalculated() throws Exception {
		File file = folder.newFile("moved.net");
		new NetIO().save(file, oven());
		Files.write(file.toPath(), text(file).replace("Temperature >= 80", "Temperature >= 81").getBytes(StandardCharsets.UTF_8));
		NetIO io = new NetIO();
		ProbabilisticNetwork network = (ProbabilisticNetwork) io.load(file);
		assertEquals(1, io.getLoadWarnings().size());
		LoadWarning warning = io.getLoadWarnings().get(0);
		assertEquals(LoadWarning.NUMERIC_NOT_CALCULATED, warning.getCode());
		assertTrue(warning.getMessage(), warning.getMessage().contains("Typed"));
		assertFalse(warning.getMessage(new Locale("pt")).equals(warning.getMessage()));
		assertEquals("case { Temperature >= 81 -> true; else -> false }", part(network, "Alarm").getDistribution().toString());
		assertArrayEquals(cells(oven().getNode("Alarm")), cells(network.getNode("Alarm")), 0f);
	}

	/** A node that was renamed in an XMLBIF file, but not in the note: its distribution is lost, and a warning says so. */
	@Test
	public void aNoteAboutANodeThatIsNotThere() throws Exception {
		String[][] changes = { { "\"People\":", "\"Persons\":", LoadWarning.NUMERIC_NO_NODE, "Persons" },
				{ "\"People\":", "\"People\":3,\"Persons\":", LoadWarning.NUMERIC_LEFT_OUT, "People" } };
		for (String[] change : changes) {
			File file = folder.newFile("renamed" + System.nanoTime() + ".xml");
			new XMLBIFIO().save(file, oven());
			String text = text(file);
			assertTrue(text, text.contains(change[0]));
			Files.write(file.toPath(), text.replace(change[0], change[1]).getBytes(StandardCharsets.UTF_8));
			XMLBIFIO io = new XMLBIFIO();
			ProbabilisticNetwork network = (ProbabilisticNetwork) io.load(file);
			assertNull(part(network, "People"));
			assertNotNull(part(network, "Temperature"));
			assertArrayEquals(cells(oven().getNode("People")), cells(network.getNode("People")), 0f);
			LoadWarning warning = io.getLoadWarnings().get(0);
			assertEquals(change[2], warning.getCode());
			assertTrue(warning.getMessage(), warning.getMessage().contains("node " + change[3]));
			LoadWarning last = io.getLoadWarnings().get(io.getLoadWarnings().size() - 1);
			assertEquals(LoadWarning.NUMERIC_NO_NODE, last.getCode());
			assertFalse(last.getMessage(new Locale("pt")).equals(last.getMessage()));
		}
	}

	/** A damaged note in an XMLBIF file. */
	@Test
	public void aDamagedNote() throws Exception {
		File file = folder.newFile("damaged.xml");
		new XMLBIFIO().save(file, oven());
		String text = text(file);
		assertTrue(text.contains("UnBBayes_Numeric_Nodes {"));
		Files.write(file.toPath(), text.replace("UnBBayes_Numeric_Nodes {", "UnBBayes_Numeric_Nodes ").getBytes(StandardCharsets.UTF_8));
		List<String> codes = new ArrayList<String>();
		ProbabilisticNetwork network = open(file, codes);
		assertEquals(Collections.singletonList(LoadWarning.NUMERIC_NOT_READ), codes);
		assertNull(part(network, "Temperature"));
		assertEquals(states(oven().getNode("Temperature")), states(network.getNode("Temperature")));
	}

	/** The reader for files with counts: a calculated table has none, also if the ones above it are counts. */
	@Test
	public void filesWithCounts() throws Exception {
		File file = folder.newFile("counts.net");
		new NetIO().save(file, oven());
		Files.write(file.toPath(), text(file).replaceFirst("0\\.05\\s+0\\.95", "5 95").getBytes(StandardCharsets.UTF_8));
		CountCompatibleNetIO io = new CountCompatibleNetIO();
		ProbabilisticNetwork network = (ProbabilisticNetwork) io.load(file);
		assertTrue(io.getLoadWarnings().toString(), io.getLoadWarnings().isEmpty());
		assertSameNetwork("counts", oven(), network);
		assertNotNull(network.getProperty(CountCompatibleNetIO.DEFAULT_COUNT_TABLE_PREFIX + "Faulty"));
		assertNull(network.getProperty(CountCompatibleNetIO.DEFAULT_COUNT_TABLE_PREFIX + "Smoke"));

		// a node that had counts and became a number
		network.addProperty(CountCompatibleNetIO.DEFAULT_COUNT_TABLE_PREFIX + "Smoke",
				((ProbabilisticNode) network.getNode("Faulty")).getProbabilityFunction());
		File again = folder.newFile("again.net");
		io.save(again, network);
		assertTrue(text(again), text(again).contains("UnBBayes_Count_Tables = \"Faulty,Typed\""));
		assertSameNetwork("saved with counts", oven(), (ProbabilisticNetwork) new CountCompatibleNetIO().load(again));
	}

	/** A reader that loads several files forgets what one that failed left behind. */
	@Test
	public void oneReaderForSeveralFiles() throws Exception {
		File good = folder.newFile("good.net");
		File cut = folder.newFile("cut.net");
		NetIO io = new NetIO();
		io.save(good, oven());
		Files.write(cut.toPath(), text(good).substring(0, text(good).indexOf("potential (Alarm")).concat("potential (").getBytes(
				StandardCharsets.UTF_8));
		try {
			io.load(cut);
			fail("the file is cut");
		} catch (java.io.IOException e) {
			// expected
		}
		assertSameNetwork("after a failure", oven(), (ProbabilisticNetwork) io.load(good));
		assertTrue(io.getLoadWarnings().isEmpty());
	}

	/** Netica's format has no place for a distribution, so it is refused until somebody says that the states are enough. */
	@Test
	public void netica() throws Exception {
		File file = new File(folder.getRoot(), "oven.dne");
		DneIO io = new DneIO();
		try {
			io.save(file, oven());
			fail("a distribution would be lost");
		} catch (IllegalArgumentException e) {
			assertTrue(e.getMessage(), e.getMessage().contains("Temperature") && e.getMessage().contains(".net"));
		}
		assertFalse(file.exists());
		io.setStatesOnly(true);
		io.save(file, oven());
		ProbabilisticNetwork states = (ProbabilisticNetwork) new DneIO().load(file);
		assertEquals(states(oven().getNode("Temperature")), states(states.getNode("Temperature")));
		assertNull(part(states, "Temperature"));
	}
}
