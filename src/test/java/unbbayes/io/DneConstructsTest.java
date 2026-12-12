package unbbayes.io;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;
import static unbbayes.io.InfluenceDiagramRoundTripTest.names;
import static unbbayes.io.InfluenceDiagramRoundTripTest.resource;
import static unbbayes.io.InfluenceDiagramRoundTripTest.tempFile;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;

import org.junit.Test;

import unbbayes.io.exception.LoadException;
import unbbayes.prs.Node;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;

/**
 * Constructs of the Netica .dne format found in files saved by Netica (issue #113). The fixtures
 * are written by hand (see src/test/resources/testCases/dne/README.md); each is also loaded with
 * CRLF line breaks, as Netica writes on Windows.
 */
public class DneConstructsTest {

	static final String USER_BLOCK = "/testCases/dne/netica-user-block.dne";

	static final String STATE_TITLES = "/testCases/dne/netica-statetitles.dne";

	static final String TIME_DELAY = "/testCases/dne/netica-time-delay.dne";

	static final String PARAM = "/testCases/dne/netica-param.dne";

	/** Loads a fixture as it is (LF) and with CRLF line breaks. */
	static ProbabilisticNetwork[] loadBoth(String fixture) throws Exception {
		File lf = resource(fixture);
		String text = new String(Files.readAllBytes(lf.toPath()), StandardCharsets.ISO_8859_1)
				.replace("\r\n", "\n").replace("\n", "\r\n");
		File crlf = tempFile(".dne");
		Files.write(crlf.toPath(), text.getBytes(StandardCharsets.ISO_8859_1));
		return new ProbabilisticNetwork[] {new DneIO().load(lf), new DneIO().load(crlf)};
	}

	static String values(Node node) {
		PotentialTable table = ((ProbabilisticNode) node).getProbabilityFunction();
		StringBuilder values = new StringBuilder();
		for (int i = 0; i < table.tableSize(); i++) {
			values.append(i > 0 ? " " : "").append(table.getValue(i));
		}
		return values.toString();
	}

	/**
	 * A "user" block (user-defined fields) inside a node is skipped: the node does not end at its
	 * closing brace, so the attributes after it (title, parents, table, position) are read.
	 */
	@Test
	public void testUserBlockInsideNode() throws Exception {
		for (ProbabilisticNetwork net : loadBoth(USER_BLOCK)) {
			assertEquals("UserFields", net.getName());
			assertEquals("[A, B]", names(net.getNodes()).toString());
			Node a = net.getNode("A");
			assertEquals("Node A", a.getDescription());
			assertEquals(100, (int) a.getPosition().getX());
			assertEquals(120, (int) a.getPosition().getY());
			assertEquals("0.3 0.7", values(a));
			Node b = net.getNode("B");
			assertEquals("Node B", b.getDescription());
			assertEquals("[A]", names(b.getParents()).toString());
			assertEquals(3, b.getStatesSize());
			assertEquals("0.2 0.3 0.5 0.6 0.3 0.1", values(b));
			assertEquals(200, (int) b.getPosition().getX());
			assertEquals(240, (int) b.getPosition().getY());
		}
	}

	/**
	 * With both "states" and "statetitles", the titles are the names of the states, as when there
	 * is no "states" line (the names UnBBayes writes in "statetitles" come back). A state without a
	 * title keeps its identifier, and so do all the states of a node whose titles are not unique.
	 * A "functable" refers to the identifiers.
	 */
	@Test
	public void testStatesAndStateTitles() throws Exception {
		for (ProbabilisticNetwork net : loadBoth(STATE_TITLES)) {
			Node a = net.getNode("A");
			assertEquals("[Visited, not visited]", a.getStatesCopy().toString());
			assertEquals("0.4 0.6", values(a));
			Node b = net.getNode("B");
			assertEquals("[None, Irrigation and fertilizer application, Other]", b.getStatesCopy().toString());
			assertEquals("0.2 0.3 0.5 0.6 0.3 0.1", values(b));
			Node c = net.getNode("C");
			assertEquals("[low, high]", c.getStatesCopy().toString());
			assertEquals("0.0 1.0 1.0 0.0", values(c));
		}
	}

	/** Loads a fixture as it is (LF) and with CRLF line breaks, expecting the load to fail. */
	static List<String> loadErrors(File lf) throws Exception {
		String text = new String(Files.readAllBytes(lf.toPath()), StandardCharsets.ISO_8859_1)
				.replace("\r\n", "\n").replace("\n", "\r\n");
		File crlf = tempFile(".dne");
		Files.write(crlf.toPath(), text.getBytes(StandardCharsets.ISO_8859_1));
		List<String> messages = new ArrayList<String>();
		for (File file : new File[] {lf, crlf}) {
			try {
				new DneIO().load(file);
				fail("loaded " + file);
			} catch (LoadException e) {
				messages.add(e.getMessage());
			}
		}
		return messages;
	}

	/**
	 * A dynamic network (a node that is its own parent through a time-delay link) cannot be
	 * represented: the load fails with a message that names the construct and the node.
	 */
	@Test
	public void testTimeDelaySelfParent() throws Exception {
		for (String message : loadErrors(resource(TIME_DELAY))) {
			assertTrue(message, message.contains("time-delay"));
			assertTrue(message, message.contains("node pos"));
		}
	}

	/**
	 * A time-delay link from a node declared before is not loaded as an ordinary link: the load
	 * fails with a message that names the construct and the node.
	 */
	@Test
	public void testTimeDelayLinkFromEarlierNode() throws Exception {
		String text = "bnet Delayed {\n"
				+ "node A {\n\tkind = NATURE;\n\tdiscrete = TRUE;\n\tstates = (yes, no);\n\tparents = ();\n"
				+ "\tprobs = (0.5, 0.5);\n\t};\n"
				+ "node B {\n\tkind = NATURE;\n\tdiscrete = TRUE;\n\tstates = (yes, no);\n\tparents = (A);\n"
				+ "\tprobs = ((0.9, 0.1), (0.2, 0.8));\n\tdelays = (\n\t\t(1));\n\t};\n"
				+ "};\n";
		File file = tempFile(".dne");
		Files.write(file.toPath(), text.getBytes(StandardCharsets.US_ASCII));
		for (String message : loadErrors(file)) {
			assertTrue(message, message.contains("time-delay"));
			assertTrue(message, message.contains("node B"));
		}
	}

	/** A "delays" with no delay (all 0) is an ordinary network. */
	@Test
	public void testZeroDelays() throws Exception {
		String text = "bnet Delayed {\n"
				+ "node A {\n\tkind = NATURE;\n\tdiscrete = TRUE;\n\tstates = (yes, no);\n\tparents = ();\n"
				+ "\tprobs = (0.5, 0.5);\n\t};\n"
				+ "node B {\n\tkind = NATURE;\n\tdiscrete = TRUE;\n\tstates = (yes, no);\n\tparents = (A);\n"
				+ "\tprobs = ((0.9, 0.1), (0.2, 0.8));\n\tdelays = (\n\t\t(0));\n\t};\n"
				+ "};\n";
		File file = tempFile(".dne");
		Files.write(file.toPath(), text.getBytes(StandardCharsets.US_ASCII));
		ProbabilisticNetwork net = new DneIO().load(file);
		assertEquals("[A]", names(net.getNode("B").getParents()).toString());
		assertEquals("0.9 0.1 0.2 0.8", values(net.getNode("B")));
	}

	/**
	 * A "param" block (a disconnected input node of a network fragment, e.g. an evidence model of
	 * RNetica) has no table, so the fragment is not a Bayesian network: the load fails with a
	 * message that names the construct and the param.
	 */
	@Test
	public void testParamBlock() throws Exception {
		for (String message : loadErrors(resource(PARAM))) {
			assertTrue(message, message.contains("param X_Skill_1"));
			assertTrue(message, message.contains("disconnected"));
		}
	}

	/** The same in the older syntax (files of RNetica saved in 2006): a "param" block with states only. */
	@Test
	public void testOldParamBlock() throws Exception {
		String text = "bnet Easy {\n"
				+ "param Param1 {\n\tdiscrete = TRUE;\n\tstates = (High, Medium, Low);\n\t};\n"
				+ "node X {\n\tkind = NATURE;\n\tdiscrete = TRUE;\n\tchance = CHANCE;\n\tstates = (True, False);\n"
				+ "\tinputs = (theta);\n\tparents = (Param1);\n"
				+ "\tprobs = ((0.9, 0.1), (0.7, 0.3), (0.5, 0.5));\n\t};\n"
				+ "};\n";
		File file = tempFile(".dne");
		Files.write(file.toPath(), text.getBytes(StandardCharsets.US_ASCII));
		for (String message : loadErrors(file)) {
			assertTrue(message, message.contains("param Param1"));
		}
	}

	/** A word "param" that does not start a "param" block (e.g. a state) is not one. */
	@Test
	public void testParamAsName() throws Exception {
		String text = "bnet param {\n"
				+ "node param {\n\tkind = NATURE;\n\tdiscrete = TRUE;\n\tstates = (param, other);\n\tparents = ();\n"
				+ "\tprobs = (0.5, 0.5);\n\t};\n"
				+ "};\n";
		File file = tempFile(".dne");
		Files.write(file.toPath(), text.getBytes(StandardCharsets.US_ASCII));
		ProbabilisticNetwork net = new DneIO().load(file);
		assertEquals("[param, other]", net.getNode("param").getStatesCopy().toString());
	}
}
