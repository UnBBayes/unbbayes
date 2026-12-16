package unbbayes.prs.mebn.prowl2.procurement;

import java.io.File;
import java.nio.file.Files;
import java.util.Collections;

import org.junit.Test;

import unbbayes.io.mebn.prowl2.UbfIO2Simple;
import unbbayes.prs.Node;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.kb.powerloom.PowerLoomKB;
import unbbayes.prs.mebn.ssbn.MEBNQueryService;
import unbbayes.prs.mebn.ssbn.SSBN;
import unbbayes.prs.mebn.ssbn.laskeyalgorithm.LaskeyAlgorithmParameters;
import unbbayes.prs.mebn.ssbn.laskeyalgorithm.LaskeySSBNGenerator;
import unbbayes.util.Debug;

public class ProcurementRedFlagsTest {

	@Test
	public void buildSaveLoadQuery() throws Exception {
		Debug.setDebug(false);
		MultiEntityBayesianNetwork built = new ProcurementRedFlagsBuilder().build();
		File dir = Files.createTempDirectory("procurement").toFile();
		File ubf = new File(dir, "ProcurementRedFlags.ubf");
		UbfIO2Simple.getInstance().save(ubf, built);
		MultiEntityBayesianNetwork mebn = (MultiEntityBayesianNetwork) UbfIO2Simple.getInstance().load(ubf);
		System.out.println("PROC loaded: " + mebn.getDomainMFragList().size() + " mfrags");
		ProcurementRedFlagsBuilder.addScene(mebn);
		LaskeyAlgorithmParameters parameters = new LaskeyAlgorithmParameters();
		for (int step : new int[] { LaskeyAlgorithmParameters.DO_INITIALIZATION, LaskeyAlgorithmParameters.DO_BUILDER,
				LaskeyAlgorithmParameters.DO_PRUNE, LaskeyAlgorithmParameters.DO_CPT_GENERATION }) {
			parameters.setParameterValue(step, "true");
		}
		String[][] queries = { { "CartelActive", "M1", "Q3" }, { "Steers", "B1", "Q3" }, { "Related", "O1", "O2" },
				{ "SharesAddress", "O1", "O2" }, { "NameMatch", "O1", "O2" }, { "RecordedOwner", "H1", "O1" }, { "PriceBand", "K1" },
				{ "CoverBid", "K1" }, { "Awarded", "K1" }, { "ShortTenderPeriod", "P1" }, { "SingleBidder", "L1" },
				{ "Collusion", "L1" }, { "ContractState", "L1", "Q3" } };
		for (String[] qy : queries) {
			Debug.setDebug(false);
			try {
				MEBNQueryService svc = new MEBNQueryService();
				SSBN ss = svc.executeQuery(mebn, PowerLoomKB.getNewInstanceKB(), new LaskeySSBNGenerator(parameters),
						Collections.singletonList(svc.createQuery(mebn, qy[0], java.util.Arrays.copyOfRange(qy, 1, qy.length))));
				System.out.println("PROC ok " + qy[0] + " nodes=" + ss.getProbabilisticNetwork().getNodes().size());
			} catch (Throwable t) {
				System.out.println("PROC FAIL " + qy[0] + ": " + t);
			}
		}
	}
}
