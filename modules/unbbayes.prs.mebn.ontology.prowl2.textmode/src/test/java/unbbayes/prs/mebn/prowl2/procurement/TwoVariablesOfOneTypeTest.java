package unbbayes.prs.mebn.prowl2.procurement;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;

import java.util.Collections;

import org.junit.Test;

import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.mebn.MFrag;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.OrdinaryVariable;
import unbbayes.prs.mebn.RandomVariableFinding;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.entity.Entity;
import unbbayes.prs.mebn.entity.ObjectEntityInstance;
import unbbayes.prs.mebn.kb.powerloom.PowerLoomKB;
import unbbayes.prs.mebn.ssbn.MEBNQueryService;
import unbbayes.prs.mebn.ssbn.SSBN;
import unbbayes.prs.mebn.ssbn.laskeyalgorithm.LaskeyAlgorithmParameters;
import unbbayes.prs.mebn.ssbn.laskeyalgorithm.LaskeySSBNGenerator;
import unbbayes.util.Debug;

/**
 * Issue #2192: two ordinary variables of one type (here {@code o1} and {@code o2}, both Organisation), each bound by its own
 * context node ({@code o1 = TendererOf(k1)}, {@code o2 = TendererOf(k2)}), must be filled independently when the context nodes
 * are evaluated. Before the fix the evaluation of {@code o1 = TendererOf(k1)} also ran for the values of {@code k2}, and the
 * entity tree held paths where an ordinary variable was never filled, so the query threw "Ordinary Variable fault!!!".
 *
 * <p>The MTheory is the smallest that shows it: one lot, two tenders, two organisations, one node {@code Collusion(l)}.</p>
 */
public class TwoVariablesOfOneTypeTest {

	/** One lot L1 with tenders K1 (by O1) and K2 (by O2); MFrag {@code Rig_MF} with the five context nodes of the issue. */
	private static MultiEntityBayesianNetwork scene() throws Exception {
		Debug.setDebug(false);
		MTheoryDsl d = new MTheoryDsl("TwoVariablesOfOneType");
		d.type("Lot");
		d.type("Tender");
		d.type("Organisation");

		// the facts, each in an MFrag of its own
		MFrag inLotFrag = d.mfrag("InLot_MF");
		ResidentNode inLot = d.bool(d.resident(inLotFrag, "InLot", d.ov(inLotFrag, "k", "Tender"), d.ov(inLotFrag, "l", "Lot")));
		MFrag tendererFrag = d.mfrag("TendererOf_MF");
		ResidentNode tendererOf = d.entity(d.resident(tendererFrag, "TendererOf", d.ov(tendererFrag, "k", "Tender")), "Organisation");

		// the MFrag under test: Collusion(l) with two tenders k1, k2 of the lot and their tenderers o1, o2 (o1 <> o2)
		MFrag rig = d.mfrag("Rig_MF");
		OrdinaryVariable l = d.ov(rig, "l", "Lot"), k1 = d.ov(rig, "k1", "Tender"), k2 = d.ov(rig, "k2", "Tender"),
				o1 = d.ov(rig, "o1", "Organisation"), o2 = d.ov(rig, "o2", "Organisation");
		ResidentNode collusion = d.bool(d.resident(rig, "Collusion", l));
		collusion.setTableFunction("[ true = 0.3000, false = 0.7000, absurd = 0 ]");
		d.ctxHolds(rig, "Rig_K1", inLot, k1, l);
		d.ctxHolds(rig, "Rig_K2", inLot, k2, l);
		d.ctxEquals(rig, "Rig_O1", o1, tendererOf, k1);
		d.ctxEquals(rig, "Rig_O2", o2, tendererOf, k2);
		d.ctxDifferent(rig, "Rig_Different", o1, o2);

		MultiEntityBayesianNetwork mebn = d.mebn;
		ObjectEntityInstance lot1 = inst(mebn, "Lot", "L1"), t1 = inst(mebn, "Tender", "K1"), t2 = inst(mebn, "Tender", "K2"),
				org1 = inst(mebn, "Organisation", "O1"), org2 = inst(mebn, "Organisation", "O2");
		Entity yes = mebn.getBooleanStatesEntityContainer().getTrueStateEntity();
		finding(mebn, "InLot", new ObjectEntityInstance[] { t1, lot1 }, yes);
		finding(mebn, "InLot", new ObjectEntityInstance[] { t2, lot1 }, yes);
		finding(mebn, "TendererOf", new ObjectEntityInstance[] { t1 }, org1);
		finding(mebn, "TendererOf", new ObjectEntityInstance[] { t2 }, org2);
		return mebn;
	}

	/** The query {@code Collusion(L1)} runs and gives the table's own number (the node has no parents). */
	@Test
	public void twoVariablesOfOneTypeAreFilledBySeparateContextNodes() throws Exception {
		MultiEntityBayesianNetwork mebn = scene();
		LaskeyAlgorithmParameters parameters = new LaskeyAlgorithmParameters();
		for (int step : new int[] { LaskeyAlgorithmParameters.DO_INITIALIZATION, LaskeyAlgorithmParameters.DO_BUILDER,
				LaskeyAlgorithmParameters.DO_PRUNE, LaskeyAlgorithmParameters.DO_CPT_GENERATION }) {
			parameters.setParameterValue(step, "true");
		}
		MEBNQueryService service = new MEBNQueryService();
		SSBN ssbn = service.executeQuery(mebn, PowerLoomKB.getNewInstanceKB(), new LaskeySSBNGenerator(parameters),
				Collections.singletonList(service.createQuery(mebn, "Collusion", "L1")));
		assertNotNull(ssbn);
		ProbabilisticNetwork net = ssbn.getProbabilisticNetwork();
		ProbabilisticNode node = (ProbabilisticNode) net.getNode("Collusion__L1");
		assertNotNull("Collusion__L1 in " + net.getNodes(), node);
		for (int i = 0; i < node.getStatesSize(); i++) {
			if (node.getStateAt(i).equals("true")) {
				assertEquals(0.30, node.getMarginalAt(i), 1e-6);
				return;
			}
		}
		throw new AssertionError("no state true");
	}

	private static ObjectEntityInstance inst(MultiEntityBayesianNetwork mebn, String type, String name) throws Exception {
		ObjectEntityInstance i = mebn.getObjectEntityContainer().getObjectEntityByName(type).addInstance(name);
		mebn.getObjectEntityContainer().addEntityInstance(i);
		return i;
	}

	private static void finding(MultiEntityBayesianNetwork mebn, String node, ObjectEntityInstance[] args, Entity value) throws Exception {
		ResidentNode n = mebn.getDomainResidentNode(node);
		n.addRandomVariableFinding(new RandomVariableFinding(n, args, value, mebn));
	}
}
