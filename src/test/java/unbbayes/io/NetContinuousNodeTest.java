package unbbayes.io;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;
import static unbbayes.io.InfluenceDiagramRoundTripTest.resource;
import static unbbayes.io.InfluenceDiagramRoundTripTest.tempFile;

import java.io.File;

import org.junit.Test;

import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.hybridbn.ContinuousNode;

/**
 * Continuous nodes in .net files (issue #102).
 * <br/><br/>
 * Saving examples/bn/xml-bif/CN.xml (a copy is in src/test/resources/testCases/net) as .net threw
 * ArrayIndexOutOfBoundsException and left a partly written file. NetIO cannot read the
 * distribution of a continuous node back from a .net file, so it now refuses to save continuous
 * nodes, with a message that names the node, and writes nothing (as DneIO does, #85).
 */
public class NetContinuousNodeTest {

	static final String CN = "/testCases/net/CN.xml";

	/**
	 * Saves the network with the given writer, expecting a refusal that names a continuous node
	 * and no file written.
	 */
	static void assertRefused(NetIO io, ProbabilisticNetwork net, String suffix, String... continuousNames) throws Exception {
		File file = tempFile(suffix);
		assertTrue(file.delete());
		try {
			io.save(file, net);
			fail("a continuous node was saved by " + io.getClass().getSimpleName());
		} catch (IllegalArgumentException expected) {
			String message = expected.getMessage();
			assertTrue(message, message.contains("continuous"));
			boolean namesNode = false;
			for (String name : continuousNames) {
				namesNode |= message.contains(" " + name + " ");
			}
			assertTrue(message, namesNode);
			assertTrue(message, message.contains("XMLBIF"));
		}
		assertFalse("a file was written", file.exists());
	}

	/** CN.xml (continuous nodes with continuous and discrete parents) is refused. */
	@Test
	public void testCnExampleIsRefused() throws Exception {
		ProbabilisticNetwork net = new XMLBIFIO().load(resource(CN));
		assertRefused(new NetIO(), net, ".net", "C0", "C1", "C2");
	}

	/** The subclasses refuse it too; GZIPNetIO without wrapping the refusal or opening the file. */
	@Test
	public void testSubclassesRefuse() throws Exception {
		ProbabilisticNetwork net = new XMLBIFIO().load(resource(CN));
		assertRefused(new GZIPNetIO(), net, ".net", "C0", "C1", "C2");
		assertRefused(new CountCompatibleNetIO(), net, ".net", "C0", "C1", "C2");
	}

	/**
	 * A continuous node without parents, which NetIO used to write (and then read back without
	 * its distribution), is refused as well.
	 */
	@Test
	public void testContinuousNodeWithoutParentsIsRefused() throws Exception {
		ProbabilisticNetwork net = (ProbabilisticNetwork) new NetIO()
				.load(resource("/testCases/asia.net"));
		ContinuousNode continuous = new ContinuousNode();
		continuous.setName("Temperature");
		net.addNode(continuous);
		assertRefused(new NetIO(), net, ".net", "Temperature");
	}
}
