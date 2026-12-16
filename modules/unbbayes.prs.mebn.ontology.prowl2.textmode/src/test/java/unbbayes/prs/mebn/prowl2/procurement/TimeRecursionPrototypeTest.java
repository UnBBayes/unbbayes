package unbbayes.prs.mebn.prowl2.procurement;

import java.io.File;
import java.io.PrintWriter;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import org.junit.Test;

import unbbayes.io.mebn.prowl2.UbfIO2Simple;
import unbbayes.prs.Node;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.mebn.MFrag;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.OrdinaryVariable;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.kb.KnowledgeBase;
import unbbayes.prs.mebn.prowl2.PROWL2TextModeRunner;
import unbbayes.prs.mebn.prowl2.kb.extension.owlapi.PROWL2KnowledgeBaseBuilder;
import unbbayes.util.Debug;

/** Scratch prototype for #1983: does time recursion over Previous(q) build, save, load and query? */
public class TimeRecursionPrototypeTest {

	@Test
	public void cartelOverPeriods() throws Exception {
		Debug.setDebug(false);
		MTheoryDsl d = new MTheoryDsl("ProcurementProto");
		d.type("Market");
		d.type("Period");

		MFrag prev = d.mfrag("Previous_MF");
		OrdinaryVariable pq = d.ov(prev, "q", "Period");
		ResidentNode previous = d.entity(d.resident(prev, "Previous", pq), "Period");

		MFrag f = d.mfrag("Cartel_MF");
		OrdinaryVariable m = d.ov(f, "m", "Market");
		OrdinaryVariable q = d.ov(f, "q", "Period");
		OrdinaryVariable qPrev = d.ov(f, "qPrev", "Period");
		ResidentNode cartel = d.bool(d.resident(f, "CartelActive", m, q));
		d.input(f, cartel, cartel, "CartelActive_prev", m, qPrev);
		d.ctxEquals(f, "qPrevIsPrevious", qPrev, previous, q);
		cartel.setTableFunction("if any qPrev have ( CartelActive = true ) [ true = 0.9, false = 0.1 ] else [ true = 0.2, false = 0.8 ]");

		File dir = Files.createTempDirectory("proto").toFile();
		File ubf = new File(dir, "ProcurementProto.ubf");
		UbfIO2Simple.getInstance().save(ubf, d.mebn);
		MultiEntityBayesianNetwork loaded = (MultiEntityBayesianNetwork) UbfIO2Simple.getInstance().load(ubf);
		System.out.println("PROTO loaded " + loaded.getDomainMFragList().size() + " mfrags");
		d = new MTheoryDsl(loaded);
		previous = loaded.getDomainResidentNode("Previous");
		// entities and findings, in memory
		unbbayes.prs.mebn.entity.ObjectEntityInstance m1 = d.mebn.getObjectEntityContainer().getObjectEntityByName("Market").addInstance("M1");
		d.mebn.getObjectEntityContainer().addEntityInstance(m1);
		unbbayes.prs.mebn.entity.ObjectEntityInstance[] qs = new unbbayes.prs.mebn.entity.ObjectEntityInstance[3];
		for (int k = 0; k < 3; k++) {
			qs[k] = d.mebn.getObjectEntityContainer().getObjectEntityByName("Period").addInstance("Q" + (k + 1));
			d.mebn.getObjectEntityContainer().addEntityInstance(qs[k]);
		}
		for (int k = 0; k < 3; k++) {
			previous.addRandomVariableFinding(new unbbayes.prs.mebn.RandomVariableFinding(previous,
					new unbbayes.prs.mebn.entity.ObjectEntityInstance[] { qs[k] }, qs[Math.max(0, k - 1)], d.mebn));
		}
		KnowledgeBase kb = unbbayes.prs.mebn.kb.powerloom.PowerLoomKB.getNewInstanceKB();
		unbbayes.prs.mebn.ssbn.laskeyalgorithm.LaskeyAlgorithmParameters parameters = new unbbayes.prs.mebn.ssbn.laskeyalgorithm.LaskeyAlgorithmParameters();
		for (int step : new int[] { unbbayes.prs.mebn.ssbn.laskeyalgorithm.LaskeyAlgorithmParameters.DO_INITIALIZATION,
				unbbayes.prs.mebn.ssbn.laskeyalgorithm.LaskeyAlgorithmParameters.DO_BUILDER,
				unbbayes.prs.mebn.ssbn.laskeyalgorithm.LaskeyAlgorithmParameters.DO_PRUNE,
				unbbayes.prs.mebn.ssbn.laskeyalgorithm.LaskeyAlgorithmParameters.DO_CPT_GENERATION }) {
			parameters.setParameterValue(step, "true");
		}
		unbbayes.prs.mebn.ssbn.MEBNQueryService service = new unbbayes.prs.mebn.ssbn.MEBNQueryService();
		unbbayes.prs.mebn.ssbn.SSBN ssbn = service.executeQuery(loaded, kb,
				new unbbayes.prs.mebn.ssbn.laskeyalgorithm.LaskeySSBNGenerator(parameters),
				Collections.singletonList(service.createQuery(loaded, "CartelActive", "M1", "Q3")));
		ProbabilisticNetwork net = ssbn.getProbabilisticNetwork();
		for (Node n : net.getNodes()) {
			ProbabilisticNode pn = (ProbabilisticNode) n;
			System.out.println("PROTO node " + pn.getName() + " P(" + pn.getStateAt(0) + ")=" + pn.getMarginalAt(0));
		}
	}
}
