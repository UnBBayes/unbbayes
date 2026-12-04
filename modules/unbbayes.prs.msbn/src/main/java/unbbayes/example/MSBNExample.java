package unbbayes.example;

import java.io.File;

import unbbayes.io.BaseIO;
import unbbayes.io.msbn.impl.DefaultMSBNIO;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.msbn.SingleAgentMSBN;
import unbbayes.prs.msbn.SubNetwork;

/**
 * Sample code for MSBN API
 * @author Michael
 * @author Rommel
 * @deprecated see {@link unbbayes.msbn.MSBNExampleTest} instead.
 * @see unbbayes.msbn.MSBNExampleTest
 */
public class MSBNExample {

	/**
	 * Sample code for MSBN API
	 * @author Michael
	 * @author Rommel
	 * @deprecated see {@link unbbayes.msbn.MSBNExampleTest} instead.
	 * @see unbbayes.msbn.MSBNExampleTest
	 */
	public static void main(String[] args) throws Exception {
		SingleAgentMSBN msbn = null;
		
		BaseIO io = DefaultMSBNIO.newInstance();
		msbn = (SingleAgentMSBN)io.load(new File("src/test/resources/testCases/msbn/5partc/"));
		
		msbn.compile();
		
		SubNetwork net = msbn.getNetAt(0);
		ProbabilisticNode node = (ProbabilisticNode) net.getNode("var_1");
		node.addFinding(1);
		net.updateEvidences();
		
		net = msbn.getNetAt(2);
		msbn.shiftAttention(net);
	}
}
