package unbbayes.prs.oobn.compiler;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.io.File;

import org.junit.Test;

import unbbayes.io.oobn.impl.DefaultOOBNIO;
import unbbayes.prs.Node;
import unbbayes.prs.bn.JunctionTreeAlgorithm;
import unbbayes.prs.bn.TreeVariable;
import unbbayes.prs.msbn.AbstractMSBN;
import unbbayes.prs.msbn.SubNetwork;
import unbbayes.prs.oobn.IOOBNClass;
import unbbayes.prs.oobn.IObjectOrientedBayesianNetwork;
import unbbayes.prs.oobn.compiler.impl.OOBNToSingleAgentMSBNCompiler;
import unbbayes.prs.oobn.impl.ObjectOrientedBayesianNetwork;

/** A class without instances of other classes becomes an MSBN with one section, whose probabilities were wrong (#201). */
public class OOBNOneInstanceTest {

	@Test
	public void itHasTheProbabilitiesOfAPlainNetwork() throws Exception {
		File file = new File(getClass().getResource("/StarTrek/HarmPotentialST4T3.oobn").toURI());
		IObjectOrientedBayesianNetwork oobn = (IObjectOrientedBayesianNetwork) DefaultOOBNIO
				.newInstance(ObjectOrientedBayesianNetwork.newInstance("")).load(file);
		int compared = 0;
		for (IOOBNClass each : oobn.getOOBNClassList()) {
			AbstractMSBN msbn = (AbstractMSBN) OOBNToSingleAgentMSBNCompiler.newInstance().compile(oobn, each);
			if (msbn.getNetCount() != 1) {
				continue;
			}
			msbn.compile();
			SubNetwork plain = ((AbstractMSBN) OOBNToSingleAgentMSBNCompiler.newInstance().compile(oobn, each)).getNetAt(0);
			new JunctionTreeAlgorithm(plain).run();
			for (Node node : msbn.getNetAt(0).getNodes()) {
				for (int i = 0; i < node.getStatesSize(); i++) {
					assertEquals(each.getClassName() + ": " + node.getName() + " = " + node.getStateAt(i),
							((TreeVariable) plain.getNode(node.getName())).getMarginalAt(i), ((TreeVariable) node).getMarginalAt(i), 1e-5);
				}
			}
			compared += plain.getNodeCount() > 1 ? 1 : 0;
		}
		assertTrue("classes without instances: " + compared, compared > 0);
	}
}
