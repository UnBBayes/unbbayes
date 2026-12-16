package unbbayes.io;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;

/**
 * #292: the evidence file names a state that holds a space, quoted or not; an unknown node or state, and a state number out
 * of range, are reported with the file line instead of the usage text or nothing. The cases are the rows of the issue's table.
 */
public class EvidenceIOSpacesTest {

	@Rule
	public TemporaryFolder folder = new TemporaryFolder();

	private ProbabilisticNetwork net;
	private ProbabilisticNode transmission;
	private ProbabilisticNode defect;

	private void network() {
		net = new ProbabilisticNetwork("cars");
		transmission = node("D1", "transmission", "engine");
		defect = node("C5", "no defect", "defect");
	}

	private ProbabilisticNode node(String name, String... states) {
		ProbabilisticNode node = new ProbabilisticNode();
		node.setName(name);
		for (String state : states) {
			node.appendState(state);
		}
		node.getProbabilityFunction().addVariable(node);
		net.addNode(node);
		return node;
	}

	private void load(String content) throws IOException {
		File file = folder.newFile();
		Files.write(file.toPath(), content.getBytes(StandardCharsets.UTF_8));
		new EvidenceIO().loadEvidences(file, net);
	}

	/** "C5: no defect": the state is the rest of the line, so both findings are set (the issue's first row). */
	@Test
	public void aStateWithASpaceIsRead() throws Exception {
		network();
		load("D1: transmission\nC5: no defect\n");
		assertEquals(0, transmission.getEvidence());
		assertEquals(0, defect.getEvidence());
	}

	/** A quoted state name works too, and the finding is no longer dropped (the second row). */
	@Test
	public void aQuotedStateIsRead() throws Exception {
		network();
		load("C5: \"no defect\"\nD1: 'engine'\n");
		assertEquals(0, defect.getEvidence());
		assertEquals(1, transmission.getEvidence());
	}

	/** The second state of C5, by name and by index (the last row), with a comment after it. */
	@Test
	public void aNameAndAnIndexGiveTheSameState() throws Exception {
		network();
		load("C5: defect # the second state\n");
		assertEquals(1, defect.getEvidence());
		network();
		load("C5: 2\n");
		assertEquals(1, defect.getEvidence());
	}

	/** An unknown state is reported with the line number and the node's states (the third row). */
	@Test
	public void anUnknownStateIsReportedWithItsLine() throws Exception {
		network();
		try {
			load("# a comment\nD1: transmission\nC5: maybe\n");
			fail("an unknown state must be reported");
		} catch (IOException e) {
			assertTrue(e.getMessage(), e.getMessage().contains("line 3"));
			assertTrue(e.getMessage(), e.getMessage().contains("maybe"));
			assertTrue(e.getMessage(), e.getMessage().contains("no defect, defect"));
		}
	}

	/** An unknown node is reported with its line; it used to be skipped without a word. */
	@Test
	public void anUnknownNodeIsReportedWithItsLine() throws Exception {
		network();
		try {
			load("X: maybe\n");
			fail("an unknown node must be reported");
		} catch (IOException e) {
			assertTrue(e.getMessage(), e.getMessage().contains("line 1"));
			assertTrue(e.getMessage(), e.getMessage().contains("\"X\""));
		}
	}

	/** A state number outside the node's states is reported, not turned into an ArrayIndexOutOfBoundsException later. */
	@Test
	public void aStateNumberOutOfRangeIsReported() throws Exception {
		network();
		try {
			load("C5: 3\n");
			fail("a state number out of range must be reported");
		} catch (IOException e) {
			assertTrue(e.getMessage(), e.getMessage().contains("line 1"));
			assertTrue(e.getMessage(), e.getMessage().contains("out of range"));
		}
	}

	/** A node with no state on its line is reported too. */
	@Test
	public void aMissingStateIsReported() throws Exception {
		network();
		try {
			load("C5:\n");
			fail("a missing state must be reported");
		} catch (IOException e) {
			assertTrue(e.getMessage(), e.getMessage().contains("no state given"));
		}
	}
}
