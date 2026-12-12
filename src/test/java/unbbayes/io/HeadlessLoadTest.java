package unbbayes.io;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.io.BufferedReader;
import java.io.File;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;

import org.junit.Test;

import unbbayes.prs.Node;
import unbbayes.prs.bn.JunctionTreeAlgorithm;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;

/**
 * Phase 0 of the web platform design (issue #712, docs/design/web-platform.md, "Headless"): a
 * {@code .net} file loads, compiles and propagates in a JVM started with
 * {@code java.awt.headless=true}, although {@link NetIO} and the network classes use Swing tree
 * classes. The tests themselves run under Xvfb, so the check runs in a child JVM.
 */
public class HeadlessLoadTest {

	private static final String NETWORK = "examples/bn/net/asia.net";

	/** Loads, compiles and propagates {@code args[0]}; prints the headless flag and every marginal. */
	public static void main(String[] args) throws Exception {
		System.out.println("headless=" + java.awt.GraphicsEnvironment.isHeadless());
		for (String line : marginals(args[0])) {
			System.out.println(line);
		}
	}

	private static List<String> marginals(String path) throws Exception {
		ProbabilisticNetwork net = (ProbabilisticNetwork) new NetIO().load(new File(path));
		JunctionTreeAlgorithm algorithm = new JunctionTreeAlgorithm(net);
		algorithm.run();
		ProbabilisticNode first = (ProbabilisticNode) net.getNodes().get(0);
		first.addFinding(0);
		net.updateEvidences();
		List<String> lines = new ArrayList<String>();
		for (Node node : net.getNodes()) {
			StringBuilder line = new StringBuilder(node.getName());
			ProbabilisticNode p = (ProbabilisticNode) node;
			for (int i = 0; i < p.getStatesSize(); i++) {
				line.append(' ').append(p.getMarginalAt(i));
			}
			lines.add(line.toString());
		}
		return lines;
	}

	/** The child JVM gives the marginals this JVM computes, and exits normally. */
	@Test(timeout = 120000)
	public void loadsCompilesAndPropagatesHeadless() throws Exception {
		String java = System.getProperty("java.home") + File.separator + "bin" + File.separator + "java";
		ProcessBuilder builder = new ProcessBuilder(java, "-Djava.awt.headless=true", "-cp",
				System.getProperty("java.class.path"), HeadlessLoadTest.class.getName(),
				new File(NETWORK).getAbsolutePath());
		builder.redirectErrorStream(true);
		builder.environment().remove("DISPLAY"); // no X server either
		Process process = builder.start();
		List<String> output = new ArrayList<String>();
		BufferedReader reader = new BufferedReader(new InputStreamReader(process.getInputStream(), StandardCharsets.UTF_8));
		try {
			for (String line = reader.readLine(); line != null; line = reader.readLine()) {
				output.add(line);
			}
		} finally {
			reader.close();
		}
		assertTrue("child JVM did not finish", process.waitFor(60, TimeUnit.SECONDS));
		assertEquals("child JVM failed: " + output, 0, process.exitValue());
		assertTrue("child JVM was not headless: " + output, output.contains("headless=true"));
		List<String> expected = marginals(new File(NETWORK).getAbsolutePath());
		List<String> got = new ArrayList<String>();
		for (String line : output) {
			for (String name : new String[] { "A", "S", "T", "L", "B", "E", "X", "D" }) {
				if (line.startsWith(name + " ")) {
					got.add(line);
				}
			}
		}
		assertEquals(expected.size(), 8);
		assertTrue("marginals differ: expected " + expected + " in " + output, got.containsAll(expected));
	}
}
