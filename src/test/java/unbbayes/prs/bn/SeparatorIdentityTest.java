package unbbayes.prs.bn;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.BufferedReader;
import java.io.File;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;

import org.junit.Test;

import unbbayes.io.NetIO;

/**
 * Separators whose internal id is not set yet must not be equal to each other (#760). Before the
 * fix, every new separator had the id Integer.MIN_VALUE and so equalled every other new one;
 * HashSet only noticed when two identity hash codes collided, which -XX:hashCode=2 makes certain,
 * and the junction tree then lost separators and gave alarm.net impossible evidence.
 */
public class SeparatorIdentityTest {

	private static Clique clique() {
		return new Clique();
	}

	@Test
	public void newSeparatorsAreNotEqual() {
		Clique root = clique();
		Separator a = new Separator(root, clique(), false);
		Separator b = new Separator(root, clique(), false);
		assertTrue(a.equals(a));
		assertFalse(a.equals(b));
		assertFalse(b.equals(a));
	}

	@Test
	public void separatorsWithTheSameSetIdAreStillEqual() {
		Separator a = new Separator(clique(), clique(), false);
		Separator b = new Separator(clique(), clique(), false);
		a.setInternalIdentificator(-3);
		b.setInternalIdentificator(-3);
		assertTrue(a.equals(b));
		b.setInternalIdentificator(-4);
		assertFalse(a.equals(b));
	}

	@Test
	public void aCliqueKeepsAllItsSeparators() {
		JunctionTree tree = new JunctionTree();
		Clique root = clique();
		for (int i = 0; i < 5; i++) {
			tree.addSeparator(new Separator(root, clique(), false));
		}
		assertEquals(5, tree.getSeparatorsMap().get(root).size());
	}

	/** P(evidence) and one posterior of alarm with BP = High, printed by a child JVM. */
	public static void main(String[] args) throws Exception {
		ProbabilisticNetwork net = (ProbabilisticNetwork) new NetIO().load(new File(args[0]));
		JunctionTreeAlgorithm algorithm = new JunctionTreeAlgorithm(net);
		algorithm.run();
		TreeVariable bp = (TreeVariable) net.getNode("BP");
		for (int i = 0; i < bp.getStatesSize(); i++) {
			if (bp.getStateAt(i).equals("High")) {
				bp.addFinding(i);
			}
		}
		algorithm.propagate();
		System.out.println("RESULT " + net.PET() + " " + ((TreeVariable) net.getNode("HR")).getMarginalAt(0));
	}

	private static String runChild(String... jvmOptions) throws Exception {
		List<String> command = new ArrayList<String>();
		command.add(new File(System.getProperty("java.home"), "bin/java").getPath());
		for (String option : jvmOptions) {
			command.add(option);
		}
		command.add("-Djava.awt.headless=true");
		command.add("-cp");
		command.add(System.getProperty("java.class.path"));
		command.add(SeparatorIdentityTest.class.getName());
		command.add(new File("examples/bn/net/alarm.net").getAbsolutePath());
		Process process = new ProcessBuilder(command).redirectErrorStream(true).start();
		String result = null;
		StringBuilder all = new StringBuilder();
		BufferedReader out = new BufferedReader(new InputStreamReader(process.getInputStream(), StandardCharsets.UTF_8));
		for (String line = out.readLine(); line != null; line = out.readLine()) {
			all.append(line).append('\n');
			if (line.startsWith("RESULT ")) {
				result = line.substring(7);
			}
		}
		assertTrue("the child JVM did not finish", process.waitFor(120, TimeUnit.SECONDS));
		assertEquals(all.toString(), 0, process.exitValue());
		return result;
	}

	/**
	 * With every identity hash code the same (-XX:hashCode=2), alarm with BP = High gives the same
	 * P(evidence) and posterior as with the JVM's default hash codes.
	 */
	@Test(timeout = 300000)
	public void inferenceDoesNotDependOnIdentityHashCodes() throws Exception {
		String normal = runChild();
		String sameHashes = runChild("-XX:+UnlockExperimentalVMOptions", "-XX:hashCode=2");
		assertFalse("P(BP = High) should be > 0: " + normal, normal.startsWith("0.0 "));
		assertEquals(normal, sameHashes);
	}
}
