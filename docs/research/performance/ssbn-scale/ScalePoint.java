package unbbayes.research;

import java.io.*;
import java.lang.management.*;
import java.util.*;

import unbbayes.io.mebn.UbfIO;
import unbbayes.prs.Edge;
import unbbayes.prs.INode;
import unbbayes.prs.Node;
import unbbayes.prs.bn.*;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.entity.ObjectEntity;
import unbbayes.prs.mebn.kb.KnowledgeBase;
import unbbayes.prs.mebn.kb.powerloom.PowerLoomKB;
import unbbayes.prs.mebn.ssbn.*;
import unbbayes.prs.mebn.ssbn.extension.noisyMax.NoisyMaxSSBNAlgorithm;
import unbbayes.prs.mebn.ssbn.laskeyalgorithm.*;
import unbbayes.util.Debug;

/**
 * Research harness of the study "How large SSBNs get" (#1218), not product code. It measures one point (model, arm,
 * number of parents) per JVM and prints one CSV line. Run it with run.sh, next to this file.
 *
 * Arguments: model (or, procurement, startrek), arm (default, noisymax, chain, chain-restarts, script), n, and optionally "warm",
 * which first runs the smallest size three times. The chains of "chain" are written by hand from the models' scripts; those of
 * "script" are built by the engine itself (#2593, MEBN 1.24.0), for every node that has one, even where the table is smaller.
 */
public class ScalePoint {
	static final String TOP = "../../";
	static String model;
	static int n;
	static MultiEntityBayesianNetwork mebn;
	static long groundMs;

	public static void main(String[] a) throws Exception {
		Debug.setDebug(false);
		model = a[0]; String arm = a[1]; n = Integer.parseInt(a[2]);
		if (a.length > 3) { warm(arm); }
		PrintStream out = System.out;
		System.setOut(new PrintStream(new ByteArrayOutputStream() { public void write(int b) { } public void write(byte[] b, int o, int l) { } }));
		for (MemoryPoolMXBean p : ManagementFactory.getMemoryPoolMXBeans()) p.resetPeakUsage();
		String row = point(arm);
		long peak = 0;
		for (MemoryPoolMXBean p : ManagementFactory.getMemoryPoolMXBeans())
			if (p.getType() == MemoryType.HEAP) peak += p.getPeakUsage().getUsed();
		out.println("ROW," + model + "," + arm + "," + n + "," + row + "," + (peak >> 20));
		System.exit(0);
	}

	/** Same code at the smallest size first, so class loading and JIT don't dominate small points. */
	static void warm(String arm) throws Exception {
		int keep = n; n = model.equals("or") ? 3 : 2;
		PrintStream o = System.out;
		System.setOut(new PrintStream(new ByteArrayOutputStream()));
		for (int i = 0; i < 3; i++) point(arm);
		System.setOut(o); n = keep;
	}

	static String point(String arm) throws Exception {
		long t0 = System.nanoTime();
		ProbabilisticNetwork net;
		String q = query(), first = parents().get(0);
		if (arm.startsWith("chain")) {
			net = copy(ground("default", parents()));
			groundMs = (System.nanoTime() - t0) / 1000000L;
			if (model.equals("startrek")) starTrekChain(net); else orChain(net);
			JunctionTreeAlgorithm jt = new JunctionTreeAlgorithm();
			jt.setNetwork(net);
			if (arm.equals("chain-restarts")) { jt.setTriangulationRestarts(200); jt.setTriangulationRestartThresholdCells(0); }
			jt.run();
		} else {
			net = ground(arm, Collections.singletonList(q));
			groundMs = -1;
		}
		long ms = (System.nanoTime() - t0) / 1000000L;
		long[] cpt = new long[2], cl = new long[2];
		for (Node x : net.getNodes()) add(cpt, ((ProbabilisticNode) x).getProbabilityFunction().tableSize());
		for (Clique c : net.getJunctionTree().getCliques()) add(cl, c.getProbabilityFunction().tableSize());
		if (System.getenv("CLIQUES") != null) {
			Clique big = null;
			for (Clique c : net.getJunctionTree().getCliques()) if (big == null || c.getProbabilityFunction().tableSize() > big.getProbabilityFunction().tableSize()) big = c;
			System.err.println("LARGEST " + big.getNodesList());
		}
		ProbabilisticNode node = find(net, q), p = find(net, first);
		StringBuilder post = new StringBuilder();
		for (int i = 0; i < node.getStatesSize(); i++) post.append(i > 0 ? ";" : "").append(node.getStateAt(i)).append('=').append(node.getMarginalAt(i));
		node.addFinding(node.getStateIndex(model.equals("startrek") ? "Un" : model.equals("or") ? "Yes" : "true"));
		net.updateEvidences();
		post.append(" | ");
		for (int i = 0; i < p.getStatesSize(); i++) post.append(i > 0 ? ";" : "").append(p.getStateAt(i)).append('=').append(p.getMarginalAt(i));
		return net.getNodeCount() + "," + cpt[0] + "," + cpt[1] + "," + cl[0] + "," + cl[1] + "," + ms + "," + groundMs + "," + post;
	}

	static void add(long[] s, long v) { s[0] += v; s[1] = Math.max(s[1], v); }

	static String query() { return model.equals("or") ? "OR(a)" : model.equals("startrek") ? "DangerToSelf(ST0,T0)" : "hasMemberRelatedToParticipant(procurement1)"; }

	static int members() { return n <= 2 ? 1 : n <= 4 ? 2 : n == 8 ? 2 : 4; }

	/** The query node's ground parents. */
	static List<String> parents() {
		List<String> r = new ArrayList<String>();
		if (model.equals("or")) for (int i = 0; i < n; i++) r.add("Parent(" + orName(i) + ")");
		else if (model.equals("startrek")) for (int i = 1; i <= n; i++) { r.add("OperatorSpecies(ST" + i + ")"); r.add("HarmPotential(ST" + i + ",T0)"); }
		else for (int i = 1; i <= n / members(); i++) for (int j = 1; j <= members(); j++) r.add("isRelated(person" + i + ",member" + j + ")");
		return r;
	}

	static String orName(int i) { return i < 3 ? "" + (char) ('a' + i) : "e" + (i + 1); }

	static ProbabilisticNode find(ProbabilisticNetwork net, String q) {
		String name = q.replace("(", "__").replace(",", "_").replace(")", "");
		for (Node x : net.getNodes()) if (x.getName().equalsIgnoreCase(name)) return (ProbabilisticNode) x;
		throw new IllegalStateException("no " + name + " in " + net.getNodes());
	}

	static ProbabilisticNetwork ground(String arm, List<String> queries) throws Exception {
		String file = model.equals("or") ? "examples/or.ubf" : TOP + (model.equals("startrek") ? "examples/mebn/StarTrek/StarTrek.ubf" : "examples/mebn/CGU/FraudInPublicProcurement-v03.ubf");
		mebn = (MultiEntityBayesianNetwork) UbfIO.getInstance().load(new File(file));
		if (model.equals("or")) {
			ObjectEntity t = mebn.getObjectEntityContainer().getEntityInstanceByName("a").getInstanceOf();
			for (int i = t.getInstanceList().size(); i < n; i++) mebn.getObjectEntityContainer().addEntityInstance(t.addInstance(orName(i)));
		}
		if (model.equals("startrek"))
			for (unbbayes.prs.mebn.entity.ObjectEntityInstance i : new ArrayList<unbbayes.prs.mebn.entity.ObjectEntityInstance>(mebn.getObjectEntityContainer().getListEntityInstances())) {
				String nm = i.getName();
				if (nm.matches("(?i)ST[0-9]+") && Integer.parseInt(nm.substring(2)) > n) {
					i.getInstanceOf().removeInstance(i);
					mebn.getObjectEntityContainer().removeEntityInstance(i);
				}
			}
		MEBNQueryService service = new MEBNQueryService();
		KnowledgeBase kb = PowerLoomKB.getNewInstanceKB();
		LaskeyAlgorithmParameters ps = new LaskeyAlgorithmParameters();
		for (int k : new int[] { LaskeyAlgorithmParameters.DO_INITIALIZATION, LaskeyAlgorithmParameters.DO_BUILDER, LaskeyAlgorithmParameters.DO_PRUNE, LaskeyAlgorithmParameters.DO_CPT_GENERATION }) ps.setParameterValue(k, "true");
		LaskeySSBNGenerator g = arm.equals("noisymax") ? new NoisyMaxSSBNAlgorithm(ps) : new LaskeySSBNGenerator(ps);
		g.setBuilderStructure(BuilderStructureImpl.newInstance());
		g.setCountingChains(arm.equals("script") ? CountingChains.Mode.ALWAYS : CountingChains.Mode.OFF);
		g.setMaxTableCells(0);
		g.setMaxJunctionTreeCells(0);
		List<Query> qs = new ArrayList<Query>();
		if (!model.equals("or")) {
			kb = service.fillKnowledgeBase(mebn, kb);
			kb.loadModule(facts(), true);
			for (String q : queries) qs.add(query(service, q));
			SSBN s = service.generateSSBN(qs, kb, g);
			return s.getProbabilisticNetwork();
		}
		for (String q : queries) qs.add(query(service, q));
		return (ProbabilisticNetwork) service.executeQuery(mebn, kb, g, qs).getNetwork();
	}

	static Query query(MEBNQueryService s, String q) throws Exception {
		return s.createQuery(mebn, q.substring(0, q.indexOf('(')), q.substring(q.indexOf('(') + 1, q.length() - 1).split(","));
	}

	static File facts() throws IOException {
		File f = File.createTempFile("facts", ".plm");
		f.deleteOnExit();
		PrintWriter w = new PrintWriter(f);
		w.println(";;; -*- Mode: Lisp; Package: STELLA; Syntax: COMMON-LISP; Base: 10 -*-\n(CL:IN-PACKAGE \"STELLA\")\n(DEFMODULE \"/PL-KERNEL-KB/PL-USER/GENERATIVE_MODULE/FINDINGS_MODULE\"\n  :CASE-SENSITIVE? FALSE)\n(IN-MODULE \"/PL-KERNEL-KB/PL-USER/GENERATIVE_MODULE/FINDINGS_MODULE\")\n(IN-DIALECT :KIF)");
		if (model.equals("startrek")) {
			w.println("(ASSERT (ZONE_LABEL Z0))\n(ASSERT (TIMESTEP_LABEL T0))\n(ASSERT (STARSHIP_LABEL ST0))\n(ASSERT (ITEXISTS ST0))\n(ASSERT (ISOWNSTARSHIP ST0))\n(ASSERT (= (STARSHIPZONE ST0) Z0))");
			for (int i = 1; i <= n; i++) w.println("(ASSERT (STARSHIP_LABEL ST" + i + "))\n(ASSERT (ITEXISTS ST" + i + "))\n(ASSERT (not (ISOWNSTARSHIP ST" + i + ")))\n(ASSERT (= (STARSHIPZONE ST" + i + ") Z0))");
		} else {
			w.println("(ASSERT (PROCUREMENT_LABEL PROCUREMENT1))");
			for (int i = 1; i <= n / members(); i++) w.println("(ASSERT (ENTERPRISE_LABEL ENTERPRISE" + i + "))\n(ASSERT (PERSON_LABEL PERSON" + i + "))\n(ASSERT (ISPARTICIPANTIN ENTERPRISE" + i + " PROCUREMENT1))\n(ASSERT (ISRESPONSIBLEFOR PERSON" + i + " ENTERPRISE" + i + "))");
			for (int j = 1; j <= members(); j++) w.println("(ASSERT (PERSON_LABEL MEMBER" + j + "))\n(ASSERT (ISMEMBEROFCOMMITTEE MEMBER" + j + " PROCUREMENT1))");
		}
		w.close();
		return f;
	}

	/** The grounded network as a fresh, uncompiled one (same variables order in every table, so the cells copy as they are). */
	static ProbabilisticNetwork copy(ProbabilisticNetwork src) throws Exception {
		ProbabilisticNetwork net = new ProbabilisticNetwork("copy");
		Map<String, ProbabilisticNode> m = new HashMap<String, ProbabilisticNode>();
		for (Node x : src.getNodes()) {
			String[] st = new String[x.getStatesSize()];
			for (int i = 0; i < st.length; i++) st[i] = x.getStateAt(i);
			m.put(x.getName(), node(net, x.getName(), st));
		}
		for (Node x : src.getNodes()) {
			PotentialTable from = ((ProbabilisticNode) x).getProbabilityFunction();
			ProbabilisticNode c = m.get(x.getName());
			for (int i = 1; i < from.variableCount(); i++) net.addEdge(new Edge(m.get(from.getVariableAt(i).getName()), c));
			for (int i = 0; i < from.tableSize(); i++) c.getProbabilityFunction().setValue(i, from.getValue(i));
		}
		return net;
	}

	static ProbabilisticNode node(ProbabilisticNetwork net, String name, String... states) {
		ProbabilisticNode x = new ProbabilisticNode();
		x.setName(name);
		for (String s : states) x.appendState(s);
		x.getProbabilityFunction().addVariable(x);
		net.addNode(x);
		return x;
	}

	static void orChain(ProbabilisticNetwork net) throws Exception {
		String yes = model.equals("or") ? "Yes" : "true", no = model.equals("or") ? "No" : "false";
		String q = query().replace("(", "__").replace(")", "");
		List<String> ps = parents();
		ProbabilisticNode prev = find(net, ps.get(0));
		for (int i = 1; i < ps.size(); i++) {
			ProbabilisticNode p = find(net, ps.get(i)), c = node(net, i == ps.size() - 1 ? q : "C" + i, no, yes);
			net.addEdge(new Edge(prev, c)); net.addEdge(new Edge(p, c));
			for (int x = 0; x < prev.getStatesSize(); x++) for (int y = 0; y < p.getStatesSize(); y++) {
				boolean t = prev.getStateAt(x).equals(yes) || p.getStateAt(y).equals(yes);
				c.getProbabilityFunction().setValue(new int[] { 0, x, y }, t ? 0 : 1);
				c.getProbabilityFunction().setValue(new int[] { 1, x, y }, t ? 1 : 0);
			}
			prev = c;
		}
	}

	// StarTrek: per ship its category; along the chain the best category so far (first true clause wins) and, for the
	// three clauses that use CARDINALITY, how many ships had it, capped where MIN stops changing.
	static final String[] CAT = { "Cardassian", "Romulan", "Unknown", "Klingon", "Low" };
	static final int[] CAP = { 4, 10, 10, 1, 1 };

	static void starTrekChain(ProbabilisticNetwork net) throws Exception {
		List<int[]> run = new ArrayList<int[]>();
		List<String> names = new ArrayList<String>();
		for (int c = 0; c < 5; c++) for (int k = 1; k <= CAP[c]; k++) { run.add(new int[] { c, k }); names.add(CAT[c] + k); }
		String[] rs = names.toArray(new String[0]);
		ProbabilisticNode prev = null;
		for (int i = 1; i <= n; i++) {
			ProbabilisticNode sp = find(net, "OperatorSpecies(ST" + i + ")"), hp = find(net, "HarmPotential(ST" + i + ",T0)");
			ProbabilisticNode cat = node(net, "Cat" + i, CAT);
			net.addEdge(new Edge(sp, cat)); net.addEdge(new Edge(hp, cat));
			for (int x = 0; x < sp.getStatesSize(); x++) for (int y = 0; y < hp.getStatesSize(); y++) {
				int v = 4; // Friend, HarmPotential = false, absurd: these clauses all give the same row
				if (hp.getStateAt(y).equals("true")) for (int c = 0; c < 4; c++) if (sp.getStateAt(x).equals(CAT[c])) v = c;
				for (int c = 0; c < 5; c++) cat.getProbabilityFunction().setValue(new int[] { c, x, y }, c == v ? 1 : 0);
			}
			ProbabilisticNode s = node(net, "S" + i, rs);
			if (prev != null) net.addEdge(new Edge(prev, s));
			net.addEdge(new Edge(cat, s));
			for (int c = 0; c < 5; c++) for (int r = 0; r < (prev == null ? 1 : rs.length); r++) {
				int bc = c, bk = 1;
				if (prev != null) { int[] b = run.get(r); if (b[0] < c) { bc = b[0]; bk = b[1]; } else if (b[0] == c) bk = Math.min(b[1] + 1, CAP[c]); }
				for (int z = 0; z < rs.length; z++) {
					float v = run.get(z)[0] == bc && run.get(z)[1] == bk ? 1 : 0;
					s.getProbabilityFunction().setValue(prev == null ? new int[] { z, c } : new int[] { z, r, c }, v);
				}
			}
			prev = s;
		}
		ProbabilisticNode d = node(net, "DangerToSelf__ST0_T0", "Un", "Hi", "Medium", "Low");
		net.addEdge(new Edge(prev, d));
		for (int r = 0; r < rs.length; r++) {
			int c = run.get(r)[0], k = run.get(r)[1]; double un, hi, me, lo;
			if (c == 0) { un = .90 + Math.min(.10, .025 * k); hi = (1 - un) * .80; me = (1 - un) * .20; lo = 0; }
			else if (c == 1) { un = .70 + Math.min(.30, .03 * k); hi = (1 - un) * .60; me = (1 - un) * .30; lo = (1 - un) * .10; }
			else if (c == 2) { hi = .50 - Math.min(.20, .02 * k); un = .50 - hi; me = hi; lo = .50 - me; }
			else if (c == 3) { un = .10; hi = .15; me = .15; lo = .60; } else { un = 0; hi = 0; me = .01; lo = .99; }
			double[] v = { un, hi, me, lo };
			for (int z = 0; z < 4; z++) d.getProbabilityFunction().setValue(new int[] { z, r }, (float) v[z]);
		}
	}
}
