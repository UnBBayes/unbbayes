package unbbayes.prs.oobn.compiler;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

import org.junit.Test;

import unbbayes.io.oobn.impl.DefaultOOBNIO;
import unbbayes.prs.bn.JunctionTreeAlgorithm;
import unbbayes.prs.Node;
import unbbayes.prs.bn.TreeVariable;
import unbbayes.prs.msbn.SingleAgentMSBN;
import unbbayes.prs.msbn.SubNetwork;
import unbbayes.prs.oobn.IOOBNClass;
import unbbayes.prs.oobn.IObjectOrientedBayesianNetwork;
import unbbayes.prs.oobn.compiler.impl.OOBNToSingleAgentMSBNCompiler;
import unbbayes.prs.oobn.impl.ObjectOrientedBayesianNetwork;

/**
 * An OOBN window calculates with the window of the MSBN that the class becomes. Findings in two of its sections give the same
 * probabilities in either order, and none is left after all are taken back (#4269, #3093).
 */
public class OOBNFindingsTest {

	private static SingleAgentMSBN compiled() throws Exception {
		File file = new File(OOBNFindingsTest.class.getResource("/StarTrek/HarmPotentialST4T3.oobn").toURI());
		IObjectOrientedBayesianNetwork oobn = (IObjectOrientedBayesianNetwork) DefaultOOBNIO
				.newInstance(ObjectOrientedBayesianNetwork.newInstance("")).load(file);
		for (IOOBNClass each : oobn.getOOBNClassList()) {
			if (each.getClassName().equalsIgnoreCase("HarmPotentialST4T3")) {
				SingleAgentMSBN msbn = (SingleAgentMSBN) OOBNToSingleAgentMSBNCompiler.newInstance().compile(oobn, each);
				msbn.compile();
				return msbn;
			}
		}
		throw new AssertionError("no such class");
	}

	/** Opens the section that has a node which no other one has, and finds the first possible state of it. */
	private static void find(SingleAgentMSBN msbn, String name) throws Exception {
		SubNetwork section = null;
		for (int i = 0; i < msbn.getNetCount(); i++) {
			section = msbn.getNetAt(i).getNode(name) == null ? section : msbn.getNetAt(i);
		}
		msbn.shiftAttention(section);
		TreeVariable node = (TreeVariable) section.getNode(name);
		int state = 0;
		while (node.getMarginalAt(state) < 0.01) {
			state++;
		}
		node.addFinding(state);
		new JunctionTreeAlgorithm(section).propagate();
	}

	private static List<Float> probabilities(SingleAgentMSBN msbn, List<String> names) {
		List<Float> ret = new ArrayList<Float>();
		for (String name : names) {
			for (int i = 0; i < msbn.getNetCount(); i++) {
				Node node = msbn.getNetAt(i).getNode(name);
				for (int state = 0; node != null && state < node.getStatesSize(); state++) {
					ret.add(((TreeVariable) node).getMarginalAt(state));
				}
			}
		}
		return ret;
	}

	private static void assertSame(String when, List<Float> expected, List<Float> actual) {
		assertEquals(expected.size(), actual.size());
		for (int i = 0; i < expected.size(); i++) {
			assertEquals(when, expected.get(i), actual.get(i), 1e-4);
		}
	}

	@Test
	public void theOrderOfFindingsDoesntMatter() throws Exception {
		SingleAgentMSBN one = compiled();
		assertTrue(one.getNetCount() > 1);
		List<String> all = new ArrayList<String>();
		List<String> found = new ArrayList<String>();
		for (int i = 0; i < one.getNetCount(); i++) {
			String last = null;
			for (Node node : one.getNetAt(i).getNodes()) {
				if (!all.contains(node.getName())) {
					all.add(node.getName());
					last = node.getName();
				}
			}
			if (last != null) {
				found.add(last);
			}
		}
		List<Float> before = probabilities(one, all);
		SingleAgentMSBN other = compiled();
		find(one, found.get(0));
		find(one, found.get(1));
		find(other, found.get(1));
		find(other, found.get(0));
		assertSame("in either order", probabilities(one, all), probabilities(other, all));

		boolean isChanged = false;
		List<Float> after = probabilities(one, all);
		for (int i = 0; i < before.size(); i++) {
			isChanged |= Math.abs(before.get(i) - after.get(i)) > 0.01;
		}
		assertTrue("the findings say something", isChanged);
		one.clearFindings();
		assertSame("taken back", before, probabilities(one, all));
	}
}
