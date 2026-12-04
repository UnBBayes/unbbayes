package unbbayes.prs.msbn;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.io.File;

import org.junit.Test;

import unbbayes.io.msbn.IMSBNIO;
import unbbayes.io.msbn.impl.DefaultMSBNIO;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.bn.TreeVariable;

/**
 * The MSBN API walk-through that used to be {@code unbbayes.example.MSBNExample} (issue #335):
 * load the 5partc multiply sectioned network, compile it, enter a finding in one subnetwork and
 * shift attention to another. The marginals there must match the monolithic network
 * {@code 5partcmono.net} with the same finding.
 */
public class MSBNExampleTest {

	private static final File FILE_5PARTC = new File("examples/msbn/5partc");
	private static final File FILE_5PARTCMONO = new File("examples/msbn/5partcmono.net");
	private static final double DELTA = 0.001;
	/**
	 * The finding: var_0, in 5part1c, is in its second state. The old example used var_1, but
	 * var_1 is d-separated from 5part3c (its only path goes through the unobserved collider var_2),
	 * so it showed nothing there. var_0 reaches 5part3c through B and D.
	 */
	private static final String EVIDENCE_NODE = "var_0";
	private static final int EVIDENCE_STATE = 1;

	private static SubNetwork subnetwork(SingleAgentMSBN msbn, String id) {
		for (int i = 0; i < msbn.getNetCount(); i++) {
			if (id.equals(msbn.getNetAt(i).getId())) {
				return msbn.getNetAt(i);
			}
		}
		throw new AssertionError("no subnetwork " + id);
	}

	@Test
	public void loadsAndCompilesTheFiveSubnetworks() throws Exception {
		assertTrue("missing " + FILE_5PARTC.getAbsolutePath(), FILE_5PARTC.isDirectory());
		SingleAgentMSBN msbn = DefaultMSBNIO.newInstance().loadMSBN(FILE_5PARTC);
		assertEquals(5, msbn.getNetCount());
		msbn.compile();
		for (int i = 0; i < msbn.getNetCount(); i++) {
			SubNetwork sub = msbn.getNetAt(i);
			assertTrue(sub.getNodeCount() > 0);
			for (int j = 0; j < sub.getNodeCount(); j++) {
				TreeVariable variable = (TreeVariable) sub.getNodeAt(j);
				double sum = 0;
				for (int k = 0; k < variable.getStatesSize(); k++) {
					sum += variable.getMarginalAt(k);
				}
				assertEquals(sub.getId() + "." + variable.getName(), 1.0, sum, DELTA);
			}
		}
	}

	@Test
	public void findingPropagatesWhenAttentionShifts() throws Exception {
		IMSBNIO io = DefaultMSBNIO.newInstance();
		SingleAgentMSBN msbn = io.loadMSBN(FILE_5PARTC);
		msbn.compile();

		// the loader does not keep the file order, so look the subnetworks up by id
		SubNetwork evidenceNet = subnetwork(msbn, "5part1c");
		// findings go into the active subnetwork; compile() makes the first loaded one active
		msbn.shiftAttention(evidenceNet);
		ProbabilisticNode node = (ProbabilisticNode) evidenceNet.getNode(EVIDENCE_NODE);
		assertNotNull(EVIDENCE_NODE + " is not in " + evidenceNet.getId(), node);
		node.addFinding(EVIDENCE_STATE);
		evidenceNet.updateEvidences();

		SubNetwork target = subnetwork(msbn, "5part3c");
		msbn.shiftAttention(target);

		ProbabilisticNetwork prior = (ProbabilisticNetwork) io.load(FILE_5PARTCMONO);
		prior.compile();
		ProbabilisticNetwork mono = (ProbabilisticNetwork) io.load(FILE_5PARTCMONO);
		mono.compile();
		((TreeVariable) mono.getNode(EVIDENCE_NODE)).addFinding(EVIDENCE_STATE);
		mono.updateEvidences();

		boolean findingChangedTarget = false;
		for (int j = 0; j < target.getNodeCount(); j++) {
			TreeVariable variable = (TreeVariable) target.getNodeAt(j);
			TreeVariable monoVariable = (TreeVariable) mono.getNode(variable.getName());
			assertNotNull(variable.getName() + " is not in the monolithic network", monoVariable);
			TreeVariable priorVariable = (TreeVariable) prior.getNode(variable.getName());
			for (int k = 0; k < variable.getStatesSize(); k++) {
				findingChangedTarget |= Math.abs(priorVariable.getMarginalAt(k) - variable.getMarginalAt(k)) > DELTA;
				assertEquals(target.getId() + "." + variable.getName() + " state " + k,
						monoVariable.getMarginalAt(k), variable.getMarginalAt(k), DELTA);
			}
		}
		// otherwise the comparison above would not show that the finding reached this subnetwork
		assertTrue("the finding on " + EVIDENCE_NODE + " did not change " + target.getId(), findingChangedTarget);
	}
}
