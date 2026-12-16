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

	/** Does an entity-valued variable with parents (WinnerOf(l), parents the price bands of the lot's tenders) build and compile? */
	@Test
	public void winnerOfLot() throws Exception {
		Debug.setDebug(false);
		MTheoryDsl d = new MTheoryDsl("WinnerProto");
		d.type("Lot");
		d.type("Tender");
		MFrag lotOf = d.mfrag("LotOf_MF");
		OrdinaryVariable k0 = d.ov(lotOf, "k", "Tender");
		ResidentNode lotOfNode = d.entity(d.resident(lotOf, "LotOf", k0), "Lot");
		MFrag band = d.mfrag("Tender_MF");
		OrdinaryVariable kb = d.ov(band, "k", "Tender");
		ResidentNode price = d.resident(band, "PriceBand", kb);
		List<String> ps = d.states(price, "Low", "Near", "High");
		price.setTableFunction("[ " + ps.get(0) + " = 0.3, " + ps.get(1) + " = 0.4, " + ps.get(2) + " = 0.3 ]");
		MFrag award = d.mfrag("Award_MF");
		OrdinaryVariable l = d.ov(award, "l", "Lot");
		OrdinaryVariable k = d.ov(award, "k", "Tender");
		ResidentNode winner = d.entity(d.resident(award, "WinnerOf", l), "Tender");
		d.input(award, winner, price, "PriceBand_in", k);
		d.ctxEquals(award, "kInLot", l, lotOfNode, k);
		winner.setTableFunction("if any k have ( PriceBand = PriceBand_Low ) [ " + "t1 = 0.5, t2 = 0.5 ] else [ t1 = 0.5, t2 = 0.5 ]");
		File dir = Files.createTempDirectory("proto2").toFile();
		File ubf = new File(dir, "WinnerProto.ubf");
		UbfIO2Simple.getInstance().save(ubf, d.mebn);
		System.out.println("PROTO2 saved");
		MultiEntityBayesianNetwork loaded = (MultiEntityBayesianNetwork) UbfIO2Simple.getInstance().load(ubf);
		System.out.println("PROTO2 loaded " + loaded.getDomainMFragList().size());
		unbbayes.prs.mebn.entity.ObjectEntityContainer c = loaded.getObjectEntityContainer();
		unbbayes.prs.mebn.entity.ObjectEntityInstance lot1 = c.getObjectEntityByName("Lot").addInstance("Lot1");
		c.addEntityInstance(lot1);
		ResidentNode lo = loaded.getDomainResidentNode("LotOf");
		for (String t : new String[] { "t1", "t2" }) {
			unbbayes.prs.mebn.entity.ObjectEntityInstance ti = c.getObjectEntityByName("Tender").addInstance(t);
			c.addEntityInstance(ti);
			lo.addRandomVariableFinding(new unbbayes.prs.mebn.RandomVariableFinding(lo,
					new unbbayes.prs.mebn.entity.ObjectEntityInstance[] { ti }, lot1, loaded));
		}
		unbbayes.prs.mebn.ssbn.laskeyalgorithm.LaskeyAlgorithmParameters parameters = new unbbayes.prs.mebn.ssbn.laskeyalgorithm.LaskeyAlgorithmParameters();
		for (int step : new int[] { unbbayes.prs.mebn.ssbn.laskeyalgorithm.LaskeyAlgorithmParameters.DO_INITIALIZATION,
				unbbayes.prs.mebn.ssbn.laskeyalgorithm.LaskeyAlgorithmParameters.DO_BUILDER,
				unbbayes.prs.mebn.ssbn.laskeyalgorithm.LaskeyAlgorithmParameters.DO_PRUNE,
				unbbayes.prs.mebn.ssbn.laskeyalgorithm.LaskeyAlgorithmParameters.DO_CPT_GENERATION }) {
			parameters.setParameterValue(step, "true");
		}
		unbbayes.prs.mebn.ssbn.MEBNQueryService service = new unbbayes.prs.mebn.ssbn.MEBNQueryService();
		unbbayes.prs.mebn.ssbn.SSBN ssbn = service.executeQuery(loaded, unbbayes.prs.mebn.kb.powerloom.PowerLoomKB.getNewInstanceKB(),
				new unbbayes.prs.mebn.ssbn.laskeyalgorithm.LaskeySSBNGenerator(parameters),
				Collections.singletonList(service.createQuery(loaded, "WinnerOf", "Lot1")));
		for (Node n : ssbn.getProbabilisticNetwork().getNodes()) {
			ProbabilisticNode pn = (ProbabilisticNode) n;
			StringBuilder sb = new StringBuilder();
			for (int i = 0; i < pn.getStatesSize(); i++) {
				sb.append(" ").append(pn.getStateAt(i)).append("=").append(pn.getMarginalAt(i));
			}
			System.out.println("PROTO2 node " + pn.getName() + sb);
		}
	}
}
