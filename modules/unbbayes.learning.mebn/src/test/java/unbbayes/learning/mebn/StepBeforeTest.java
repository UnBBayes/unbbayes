package unbbayes.learning.mebn;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.File;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.function.ToDoubleFunction;

import org.junit.Test;

import unbbayes.io.mebn.UbfIO;
import unbbayes.prs.Edge;
import unbbayes.prs.INode;
import unbbayes.prs.Node;
import unbbayes.prs.mebn.ContextNode;
import unbbayes.prs.mebn.IResidentNode;
import unbbayes.prs.mebn.InputNode;
import unbbayes.prs.mebn.MFrag;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.OrdinaryVariable;
import unbbayes.prs.mebn.RandomVariableFinding;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.ResidentNodePointer;
import unbbayes.prs.mebn.builtInRV.BuiltInRVEqualTo;
import unbbayes.prs.mebn.builtInRV.BuiltInRVNot;
import unbbayes.prs.mebn.context.EnumSubType;
import unbbayes.prs.mebn.context.EnumType;
import unbbayes.prs.mebn.context.NodeFormulaTree;
import unbbayes.prs.mebn.entity.CategoricalStateEntity;
import unbbayes.prs.mebn.entity.Entity;
import unbbayes.prs.mebn.entity.ObjectEntity;
import unbbayes.prs.mebn.entity.ObjectEntityInstance;
import unbbayes.prs.mebn.entity.ObjectEntityInstanceOrdereable;
import unbbayes.prs.mebn.kb.powerloom.PowerLoomKB;
import unbbayes.prs.mebn.ssbn.BuilderStructureImpl;
import unbbayes.prs.mebn.ssbn.HeadlessMebn;
import unbbayes.prs.mebn.ssbn.MEBNQueryService;
import unbbayes.prs.mebn.ssbn.SSBN;
import unbbayes.prs.mebn.ssbn.SSBNWarning;
import unbbayes.prs.mebn.ssbn.exception.ImplementationRestrictionException;
import unbbayes.prs.mebn.ssbn.laskeyalgorithm.LaskeyAlgorithmParameters;
import unbbayes.prs.mebn.ssbn.laskeyalgorithm.LaskeySSBNGenerator;

/**
 * What UnBBayes answers when a variable depends on the step before (#3042). Two MTheories written by hand, each checked against the sum over
 * all worlds, at steps 1, 2 and 3 and with evidence before and after the step that is asked about:
 * <ul>
 * <li><b>The variable itself:</b> S(x, t) depends on S(x, t-1), as a recursive MFrag over ordered steps, and on W(t).</li>
 * <li><b>Another variable:</b> A(t) depends on B(t-1), through the relation Before, which is given as findings, and on W(t). B(t) depends on A(t).</li>
 * </ul>
 * The results are in python/mebn-learning/docs/step-before.md. Tests named {@code ...IsWrong} or {@code ...HasNoAnswer} record what UnBBayes
 * does today with a way of writing the first step that must not be exported; when one of them fails because UnBBayes changed, update that page.
 */
public class StepBeforeTest {

	static final String[] STEPS = { "t1", "t2", "t3" };

	/** An MTheory built by hand, one call for each part. */
	static class Theory {
		final MultiEntityBayesianNetwork mebn;

		Theory() {
			this(new MultiEntityBayesianNetwork("S"));
		}

		Theory(MultiEntityBayesianNetwork mebn) {
			this.mebn = mebn;
		}

		ObjectEntity type(String name, boolean ordered) throws Exception {
			ObjectEntity e = mebn.getObjectEntityContainer().createObjectEntity(name, mebn.getObjectEntityContainer().getRootObjectEntity());
			mebn.getNamesUsed().add(name);
			e.setOrdereable(ordered);
			return e;
		}

		void instances(ObjectEntity type, boolean linked, String... names) throws Exception {
			ObjectEntityInstance last = null;
			for (String n : names) {
				ObjectEntityInstance i = type.addInstance(n);
				mebn.getObjectEntityContainer().addEntityInstance(i);
				if (linked && last != null) {
					((ObjectEntityInstanceOrdereable) i).setPrev((ObjectEntityInstanceOrdereable) last);
					((ObjectEntityInstanceOrdereable) last).setProc((ObjectEntityInstanceOrdereable) i);
				}
				last = i;
			}
		}

		MFrag mfrag(String name) {
			MFrag m = new MFrag(name, mebn);
			mebn.getNamesUsed().add(name);
			mebn.addDomainMFrag(m);
			return m;
		}

		OrdinaryVariable variable(MFrag m, String name, ObjectEntity type) {
			OrdinaryVariable v = new OrdinaryVariable(name, type.getType(), m);
			m.addOrdinaryVariable(v);
			return v;
		}

		ResidentNode resident(MFrag m, String name, int states, OrdinaryVariable... arguments) throws Exception {
			ResidentNode node = new ResidentNode(name, m);
			mebn.getNamesUsed().add(name);
			m.addResidentNode(node);
			for (OrdinaryVariable a : arguments) {
				node.addArgument(a, true);
			}
			for (int k = 0; k < states; k++) {
				CategoricalStateEntity s = mebn.getCategoricalStatesEntityContainer().createCategoricalEntity(name + "_s" + k);
				node.addPossibleValueLink(s);
				s.addNodeToListIsPossibleValueOf(node);
			}
			return node;
		}

		ResidentNode relation(String name, ObjectEntity from, ObjectEntity to) throws Exception {
			MFrag m = mfrag(name + "_MFrag");
			ResidentNode node = resident(m, name, 0, variable(m, "x", from));
			node.setTypeOfStates(IResidentNode.OBJECT_ENTITY);
			node.addPossibleValueLink(to);
			to.addNodeToListIsPossibleValueOf(node);
			return node;
		}

		void input(String name, ResidentNode child, ResidentNode parent, OrdinaryVariable... arguments) throws Exception {
			InputNode in = new InputNode(name, child.getMFrag());
			child.getMFrag().addInputNode(in);
			in.setInputInstanceOf(parent);
			for (int i = 0; i < arguments.length; i++) {
				in.getResidentNodePointer().addOrdinaryVariable(arguments[i], i);
			}
			child.getMFrag().addEdge(new Edge(in, child));
		}

		/** The context node {@code target = relation(source)}. */
		void linked(String name, MFrag m, OrdinaryVariable target, ResidentNode relation, OrdinaryVariable source) throws Exception {
			ContextNode ctx = new ContextNode(name, m);
			BuiltInRVEqualTo eq = new BuiltInRVEqualTo();
			NodeFormulaTree root = new NodeFormulaTree(eq.getName(), EnumType.SIMPLE_OPERATOR, EnumSubType.EQUALTO, eq);
			root.setMnemonic(eq.getMnemonic());
			root.addChild(new NodeFormulaTree(target.getName(), EnumType.OPERAND, EnumSubType.OVARIABLE, target));
			ResidentNodePointer p = new ResidentNodePointer(relation, ctx);
			p.addOrdinaryVariable(source, 0);
			root.addChild(new NodeFormulaTree(relation.getName(), EnumType.OPERAND, EnumSubType.NODE, p));
			ctx.setFormulaTree(root);
			m.addContextNode(ctx);
		}

		/** The context node {@code not(a = b)}. */
		void different(String name, MFrag m, OrdinaryVariable a, OrdinaryVariable b) {
			ContextNode ctx = new ContextNode(name, m);
			BuiltInRVNot not = new BuiltInRVNot();
			BuiltInRVEqualTo eq = new BuiltInRVEqualTo();
			NodeFormulaTree root = new NodeFormulaTree(not.getName(), EnumType.SIMPLE_OPERATOR, EnumSubType.NOT, not);
			root.setMnemonic(not.getMnemonic());
			NodeFormulaTree equal = new NodeFormulaTree(eq.getName(), EnumType.SIMPLE_OPERATOR, EnumSubType.EQUALTO, eq);
			equal.setMnemonic(eq.getMnemonic());
			equal.addChild(new NodeFormulaTree(a.getName(), EnumType.OPERAND, EnumSubType.OVARIABLE, a));
			equal.addChild(new NodeFormulaTree(b.getName(), EnumType.OPERAND, EnumSubType.OVARIABLE, b));
			root.addChild(equal);
			ctx.setFormulaTree(root);
			m.addContextNode(ctx);
		}

		void finding(String node, String value, String... arguments) throws Exception {
			ResidentNode r = mebn.getDomainResidentNode(node);
			ObjectEntityInstance[] of = new ObjectEntityInstance[arguments.length];
			for (int i = 0; i < of.length; i++) {
				of[i] = instance(arguments[i]);
			}
			Entity v = null;
			for (Entity s : r.getPossibleValueList()) {
				v = s.getName().equals(value) ? s : v;
			}
			r.addRandomVariableFinding(new RandomVariableFinding(r, of, v == null ? instance(value) : v, mebn));
		}

		ObjectEntityInstance instance(String name) {
			for (ObjectEntityInstance i : mebn.getObjectEntityContainer().getListEntityInstances()) {
				if (i.getName().equals(name)) {
					return i;
				}
			}
			throw new IllegalArgumentException(name);
		}
	}

	static String row(String node, double... p) {
		List<String> states = new ArrayList<String>();
		for (int k = 0; k < p.length; k++) {
			states.add(node + "_s" + k);
		}
		return LpdScript.table(states, p);
	}

	// S(x,t) given S(x,t-1) and W(t). The last line of S is for step 1, which has no step before
	static final double[] W = { 0.3, 0.7 };
	static final double[][][] S = { { { .8, .15, .05 }, { .5, .3, .2 } }, { { .1, .7, .2 }, { .25, .35, .4 } },
			{ { .05, .25, .7 }, { .3, .1, .6 } }, { { .6, .3, .1 }, { .15, .2, .65 } } };

	enum Script { WRITTEN_OUT, WRITTEN_OUT_OTHER_PARENT_FIRST, LAST_STATE_IS_ELSE, OTHER_FIRST_LAST_STATE_IS_ELSE }

	static String script(Script how) {
		StringBuilder b = new StringBuilder();
		boolean out = how == Script.WRITTEN_OUT || how == Script.WRITTEN_OUT_OTHER_PARENT_FIRST;
		if (how == Script.WRITTEN_OUT || how == Script.LAST_STATE_IS_ELSE) {
			for (int s = 0; s < (out ? 3 : 2); s++) {
				b.append("if any tp have ( S = S_s" + s + " ) [ " + byW(s) + " ] else ");
			}
			return b + byW(out ? 3 : 2);
		}
		return "if any t have ( W = W_s0 ) [ " + byS(0, out) + " ] else " + byS(1, out);
	}

	private static String byW(int s) {
		return "if any t have ( W = W_s0 ) " + row("S", S[s][0]) + " else " + row("S", S[s][1]);
	}

	private static String byS(int w, boolean out) {
		StringBuilder b = new StringBuilder();
		for (int s = 0; s < (out ? 3 : 2); s++) {
			b.append("if any tp have ( S = S_s" + s + " ) " + row("S", S[s][w]) + " else ");
		}
		return b + row("S", S[out ? 3 : 2][w]);
	}

	static Theory itself(Script how) throws Exception {
		Theory y = new Theory();
		ObjectEntity thing = y.type("Thing", false), step = y.type("Step", true);
		MFrag mw = y.mfrag("W_MFrag"), ms = y.mfrag("S_MFrag");
		ResidentNode w = y.resident(mw, "W", 2, y.variable(mw, "t", step));
		w.setTableFunction(row("W", W));
		OrdinaryVariable x = y.variable(ms, "x", thing), t = y.variable(ms, "t", step), tp = y.variable(ms, "tp", step);
		ResidentNode s = y.resident(ms, "S", 3, x, t);
		y.input("S_in", s, s, x, tp);
		y.input("W_in", s, w, t);
		s.setTableFunction(script(how));
		TheoryExporter.checkScript(s);
		return y;
	}

	/** The sum over all worlds. A world is w1 w2 w3, then S of x1 at the three steps, then of x2. {@code first}: the line of S used at step 1. */
	static double[] itselfByEnumeration(int first, int asked, int... evidence) {
		int[] sizes = { 2, 2, 2, 3, 3, 3, 3, 3, 3 };
		return enumerate(sizes, asked, evidence, v -> {
			double p = W[v[0]] * W[v[1]] * W[v[2]];
			for (int x = 3; x <= 6; x += 3) {
				for (int k = 0; k < 3; k++) {
					p *= S[k == 0 ? first : v[x + k - 1]][v[k]][v[x + k]];
				}
			}
			return p;
		});
	}

	static double[] enumerate(int[] sizes, int asked, int[] evidence, ToDoubleFunction<int[]> p) {
		double[] sum = new double[sizes[asked]];
		int[] v = new int[sizes.length];
		while (true) {
			boolean fits = true;
			for (int e = 0; e < evidence.length; e += 2) {
				fits &= v[evidence[e]] == evidence[e + 1];
			}
			if (fits) {
				sum[v[asked]] += p.applyAsDouble(v);
			}
			int i = 0;
			while (i < v.length && ++v[i] == sizes[i]) {
				v[i++] = 0;
			}
			if (i == v.length) {
				break;
			}
		}
		double all = 0;
		for (double d : sum) {
			all += d;
		}
		for (int i = 0; i < sum.length; i++) {
			sum[i] /= all;
		}
		return sum;
	}

	static final String[][] NODES = { { "W", "t1" }, { "W", "t2" }, { "W", "t3" }, { "S", "x1", "t1" }, { "S", "x1", "t2" }, { "S", "x1", "t3" },
			{ "S", "x2", "t1" }, { "S", "x2", "t2" }, { "S", "x2", "t3" } };

	// A(t) given B(t-1) and W(t), and B(t) given A(t). The last line of A is for step 1
	static final double[][][] A = { { { .85, .1, .05 }, { .4, .35, .25 } }, { { .1, .3, .6 }, { .2, .7, .1 } }, { { .55, .15, .3 }, { .05, .45, .5 } } };
	static final double[][] B = { { .9, .1 }, { .35, .65 }, { .2, .8 } };

	/** What the data say about the step before the first one, and how A reads it. */
	enum First { NOTHING, ITSELF, ITSELF_WITH_HELPERS }

	static String scriptA(First first, boolean writtenOut) {
		if (first == First.ITSELF_WITH_HELPERS) {
			return "if any t have ( H0 = H0_s1 ) [ " + a(0) + " ] else "
					+ (writtenOut ? "if any t have ( H1 = H1_s1 ) [ " + a(1) + " ] else " + a(2) : a(1));
		}
		StringBuilder b = new StringBuilder("if any tp have ( B = B_s0 ) [ " + a(0) + " ] else ");
		return b + (writtenOut ? "if any tp have ( B = B_s1 ) [ " + a(1) + " ] else " + a(2) : a(1));
	}

	private static String a(int b) {
		return "if any t have ( W = W_s0 ) " + row("A", A[b][0]) + " else " + row("A", A[b][1]);
	}

	static Theory another(First first, boolean ordered, boolean writtenOut) throws Exception {
		return dated(anotherWithoutData(first, ordered, writtenOut), first, ordered);
	}

	/** The three steps and which one comes before which. */
	static Theory dated(Theory y, First first, boolean ordered) throws Exception {
		y.instances(y.mebn.getObjectEntityContainer().getObjectEntityByName("Step"), ordered, STEPS);
		if (first != First.NOTHING) {
			y.finding("Before", "t1", "t1");
		}
		y.finding("Before", "t1", "t2");
		y.finding("Before", "t2", "t3");
		return y;
	}

	static Theory anotherWithoutData(First first, boolean ordered, boolean writtenOut) throws Exception {
		Theory y = new Theory();
		ObjectEntity step = y.type("Step", ordered);
		ResidentNode before = y.relation("Before", step, step);
		MFrag mw = y.mfrag("W_MFrag"), ma = y.mfrag("A_MFrag"), mb = y.mfrag("B_MFrag");
		ResidentNode w = y.resident(mw, "W", 2, y.variable(mw, "t", step));
		w.setTableFunction(row("W", W));
		OrdinaryVariable t = y.variable(ma, "t", step), tp = first == First.ITSELF_WITH_HELPERS ? null : y.variable(ma, "tp", step), tb = y.variable(mb, "t", step);
		ResidentNode a = y.resident(ma, "A", 3, t), b = y.resident(mb, "B", 2, tb);
		if (first == First.ITSELF_WITH_HELPERS) {
			for (int k = 0; k < 2; k++) {
				MFrag mh = y.mfrag("H" + k + "_MFrag");
				OrdinaryVariable th = y.variable(mh, "t", step), tph = y.variable(mh, "tp", step);
				ResidentNode h = y.resident(mh, "H" + k, 2, th);
				y.linked("H" + k + "_ctx", mh, tph, before, th);
				y.different("H" + k + "_neq", mh, tph, th);
				y.input("BH" + k + "_in", h, b, tph);
				h.setTableFunction("if any tp have ( B = B_s" + k + " ) " + row("H" + k, 0, 1) + " else " + row("H" + k, 1, 0));
				TheoryExporter.checkScript(h);
				y.input("H" + k + "_in", a, h, t);
			}
		} else {
			y.linked("A_ctx", ma, tp, before, t);
			if (first == First.ITSELF) {
				y.different("A_neq", ma, tp, t);
			}
			y.input("B_in", a, b, tp);
		}
		y.input("W_in", a, w, t);
		y.input("A_in", b, a, tb);
		a.setTableFunction(scriptA(first, writtenOut));
		b.setTableFunction("if any t have ( A = A_s0 ) " + row("B", B[0]) + " else if any t have ( A = A_s1 ) " + row("B", B[1]) + " else " + row("B", B[2]));
		TheoryExporter.checkScript(a);
		TheoryExporter.checkScript(b);
		return y;
	}

	/** A world is w1 w2 w3 a1 a2 a3 b1 b2 b3. */
	static double[] anotherByEnumeration(double[][] atFirst, int asked, int... evidence) {
		return enumerate(new int[] { 2, 2, 2, 3, 3, 3, 2, 2, 2 }, asked, evidence, v -> {
			double p = 1;
			for (int k = 0; k < 3; k++) {
				p *= W[v[k]] * (k == 0 ? atFirst : A[v[6 + k - 1]])[v[k]][v[3 + k]] * B[v[3 + k]][v[6 + k]];
			}
			return p;
		});
	}

	static final String[][] NODES2 = { { "W", "t1" }, { "W", "t2" }, { "W", "t3" }, { "A", "t1" }, { "A", "t2" }, { "A", "t3" }, { "B", "t1" }, { "B", "t2" },
			{ "B", "t3" } };

	// --- asking -------------------------------------------------------------------------------------------------------------

	/** Each: the node that is asked about, then pairs of a node and its observed state, as numbers in {@link #NODES}. */
	static final int[][] ITSELF = { { 3 }, { 4 }, { 5 }, { 5, 3, 0 }, { 3, 5, 0 }, { 4, 5, 2, 3, 1 }, { 5, 0, 0 }, { 0, 5, 2 }, { 8, 5, 0, 3, 1 },
			{ 1, 4, 2, 3, 0 } };
	/** The same, as numbers in {@link #NODES2}. */
	static final int[][] ANOTHER = { { 3 }, { 4 }, { 5 }, { 8 }, { 8, 3, 0 }, { 3, 8, 0 }, { 4, 8, 1, 3, 2 }, { 5, 0, 0 }, { 3, 0, 0 }, { 3, 0, 1 },
			{ 0, 5, 2 }, { 7, 6, 0, 2, 1 }, { 5, 7, 1 } };

	static RoundTrip.Result ask(MultiEntityBayesianNetwork mebn, String[][] nodes, int... question) throws Exception {
		Theory y = new Theory(mebn);
		for (int e = 1; e < question.length; e += 2) {
			String[] n = nodes[question[e]];
			y.finding(n[0], n[0] + "_s" + question[e + 1], Arrays.copyOfRange(n, 1, n.length));
		}
		String[] q = nodes[question[0]];
		return RoundTrip.query(mebn, Collections.<String, String>emptyMap(), q[0], Arrays.copyOfRange(q, 1, q.length));
	}

	static int[] evidence(int[] question) {
		return Arrays.copyOfRange(question, 1, question.length);
	}

	static double difference(double[] a, double[] b) {
		assertEquals(a.length, b.length);
		double most = 0;
		for (int i = 0; i < a.length; i++) {
			most = Math.max(most, Math.abs(a[i] - b[i]));
		}
		return most;
	}

	static Theory withThings(Theory y, boolean linked) throws Exception {
		y.instances(y.mebn.getObjectEntityContainer().getObjectEntityByName("Thing"), false, "x1", "x2");
		y.instances(y.mebn.getObjectEntityContainer().getObjectEntityByName("Step"), linked, STEPS);
		return y;
	}

	/** The parents of each node of the network that answers the question. */
	static Map<String, Set<String>> parents(Theory y, String[][] nodes, int... question) throws Exception {
		Map<String, Set<String>> found = new TreeMap<String, Set<String>>();
		RoundTrip.networkProbe = net -> {
			for (Node n : net.getNodes()) {
				Set<String> of = new TreeSet<String>();
				for (INode p : n.getParentNodes()) {
					of.add(p.getName());
				}
				found.put(n.getName(), of);
			}
		};
		try {
			ask(y.mebn, nodes, question);
		} finally {
			RoundTrip.networkProbe = null;
		}
		return found;
	}

	/** The codes of UnBBayes' own warnings about a question ({@link SSBNWarning#getCode()}). {@link RoundTrip.Result#warnings} has only this module's checks. */
	static List<Integer> engineWarnings(MultiEntityBayesianNetwork mebn, String... node) throws Exception {
		LaskeySSBNGenerator generator = new LaskeySSBNGenerator(new LaskeyAlgorithmParameters());
		generator.setBuilderStructure(BuilderStructureImpl.newInstance());
		MEBNQueryService service = new MEBNQueryService();
		PowerLoomKB kb = PowerLoomKB.getNewInstanceKB();
		try {
			SSBN ssbn = service.executeQuery(mebn, kb, generator,
					Collections.singletonList(service.createQuery(mebn, node[0], Arrays.copyOfRange(node, 1, node.length))));
			List<Integer> all = new ArrayList<Integer>();
			if (ssbn.getWarningList() != null) {
				for (SSBNWarning w : ssbn.getWarningList()) {
					all.add(w.getCode());
				}
			}
			return all;
		} finally {
			RoundTrip.destroyQuietly(kb);
		}
	}

	static MultiEntityBayesianNetwork savedAndLoaded(MultiEntityBayesianNetwork mebn) throws Exception {
		File folder = Files.createTempDirectory("step-before").toFile();
		try {
			File ubf = new File(folder, "S.ubf");
			new TheoryExporter().save(mebn, ubf);
			return UbfIO.getInstance().loadMebn(ubf);
		} finally {
			for (File f : folder.listFiles()) {
				f.delete();
			}
			folder.delete();
		}
	}

	// --- the variable itself ------------------------------------------------------------------------------------------------

	@Test
	public void itselfIsRightWhenTheTableWritesTheFirstStepOut() throws Exception {
		for (Script how : new Script[] { Script.WRITTEN_OUT, Script.WRITTEN_OUT_OTHER_PARENT_FIRST }) {
			for (int[] q : ITSELF) {
				RoundTrip.Result got = ask(withThings(itself(how), true).mebn, NODES, q);
				assertArrayEquals(how + " " + Arrays.toString(q), itselfByEnumeration(3, q[0], evidence(q)), got.marginals, 1e-6);
				assertEquals(Collections.emptyList(), got.contextFailures);
			}
		}
	}

	@Test
	public void theFirstStepHasNoStepBeforeAndKeepsItsOtherParent() throws Exception {
		Map<String, Set<String>> of = parents(withThings(itself(Script.WRITTEN_OUT), true), NODES, 5);
		assertEquals(new TreeSet<String>(Arrays.asList("W__t1")), of.get("S__x1_t1"));
		assertEquals(new TreeSet<String>(Arrays.asList("S__x1_t1", "W__t2")), of.get("S__x1_t2"));
		assertEquals(new TreeSet<String>(Arrays.asList("S__x1_t2", "W__t3")), of.get("S__x1_t3"));
	}

	/** The else that stands for the last state is also what the first step gets, with nothing to warn about it. */
	@Test
	public void itselfIsWrongWhenTheLastStateIsTheElse() throws Exception {
		for (Script how : new Script[] { Script.LAST_STATE_IS_ELSE, Script.OTHER_FIRST_LAST_STATE_IS_ELSE }) {
			for (int[] q : ITSELF) {
				Theory y = withThings(itself(how), true);
				RoundTrip.Result got = ask(y.mebn, NODES, q);
				assertArrayEquals(how + " " + Arrays.toString(q), itselfByEnumeration(2, q[0], evidence(q)), got.marginals, 1e-6);
				assertEquals(Collections.emptyList(), got.contextFailures);
				assertEquals(Collections.emptyList(), got.warnings);
				assertEquals("UnBBayes says nothing", Collections.emptyList(), engineWarnings(y.mebn, NODES[q[0]]));
			}
			double[] first = ask(withThings(itself(how), true).mebn, NODES, 3).marginals;
			assertEquals(0.145, difference(itselfByEnumeration(3, 3), first), 1e-6);
		}
	}

	/** Steps that were added without saying which comes before which all looked like the first one, and the answer was wrong (#3550). */
	@Test
	public void itselfHasNoAnswerWhenTheOrderOfTheStepsIsNotSet() throws Exception {
		assertEquals("the answer was the first step's", 0.081, difference(itselfByEnumeration(3, 5), itselfByEnumeration(3, 3)), 0.001);
		Theory y = withThings(itself(Script.WRITTEN_OUT), false);
		try {
			fail(Arrays.toString(ask(y.mebn, NODES, 5).marginals));
		} catch (ImplementationRestrictionException e) {
			assertTrue(e.getMessage(), e.getMessage().contains("The steps of Step have no order") && e.getMessage().contains("t1, t2, t3"));
		}
		assertArrayEquals("W doesn't need the step before", W, ask(y.mebn, NODES, 2).marginals, 1e-6);
	}

	/** The steps can come with the question, some or all of them; they get the order of the call, after the model's own (#3550). */
	@Test
	public void itselfIsRightWhenTheStepsComeWithTheQuestion() throws Exception {
		for (int inTheFile = 0; inTheFile <= STEPS.length; inTheFile++) {
			Theory y = itself(Script.WRITTEN_OUT);
			ObjectEntity step = y.mebn.getObjectEntityContainer().getObjectEntityByName("Step");
			y.instances(step, true, Arrays.copyOf(STEPS, inTheFile));
			HeadlessMebn.Model model = headless(y.mebn);
			Map<String, List<String>> call = new TreeMap<String, List<String>>();
			call.put("Thing", Arrays.asList("x1", "x2"));
			call.put("Step", Arrays.asList(STEPS).subList(inTheFile, STEPS.length));
			for (int[] q : ITSELF) {
				List<HeadlessMebn.Finding> findings = new ArrayList<HeadlessMebn.Finding>();
				for (int e = 1; e < q.length; e += 2) {
					String[] n = NODES[q[e]];
					findings.add(new HeadlessMebn.Finding(n[0], Arrays.copyOfRange(n, 1, n.length), n[0] + "_s" + q[e + 1]));
				}
				String[] n = NODES[q[0]];
				HeadlessMebn.Answer got = HeadlessMebn.query(model, call, findings, Collections.singletonList(
						new HeadlessMebn.Question(n[0], Arrays.copyOfRange(n, 1, n.length))), null).getAnswers().get(0);
				double[] right = itselfByEnumeration(3, q[0], evidence(q));
				for (int k = 0; k < right.length; k++) {
					assertEquals(inTheFile + " in the file, " + Arrays.toString(q), right[k], got.getMarginals()[got.getStates().indexOf(n[0] + "_s" + k)], 1e-6);
				}
			}
		}
	}

	/** Steps without an order that were saved are all in the file, in the order they were added. */
	@Test
	public void savingKeepsTheStepsThatHaveNoOrder() throws Exception {
		Theory y = withThings(itself(Script.WRITTEN_OUT), false);
		List<String> told = new ArrayList<String>();
		y.mebn.setSaveNotices(told::add);
		assertArrayEquals(itselfByEnumeration(3, 5), ask(savedAndLoaded(y.mebn), NODES, 5).marginals, 1e-6);
		assertEquals(told.toString(), 1, told.size());
		assertTrue(told.get(0), told.get(0).contains("t1, t2, t3"));
	}

	private static HeadlessMebn.Model headless(MultiEntityBayesianNetwork mebn) throws Exception {
		File folder = Files.createTempDirectory("step-before").toFile();
		try {
			File ubf = new File(folder, "S.ubf");
			new TheoryExporter().save(mebn, ubf);
			return HeadlessMebn.load(ubf);
		} finally {
			for (File f : folder.listFiles()) {
				f.delete();
			}
			folder.delete();
		}
	}

	@Test
	public void itselfIsRightAfterSavingAndLoading() throws Exception {
		for (int[] q : ITSELF) {
			Theory y = withThings(new Theory(savedAndLoaded(itself(Script.WRITTEN_OUT).mebn)), true);
			assertArrayEquals(Arrays.toString(q), itselfByEnumeration(3, q[0], evidence(q)), ask(y.mebn, NODES, q).marginals, 1e-6);
		}
	}

	// --- another variable ---------------------------------------------------------------------------------------------------

	@Test
	public void anotherIsRightWithHelpersAndAFirstStepThatPointsToItself() throws Exception {
		for (boolean ordered : new boolean[] { false, true }) {
			for (boolean writtenOut : new boolean[] { true, false }) {
				for (int[] q : ANOTHER) {
					RoundTrip.Result got = ask(another(First.ITSELF_WITH_HELPERS, ordered, writtenOut).mebn, NODES2, q);
					assertArrayEquals(ordered + " " + writtenOut + " " + Arrays.toString(q),
							anotherByEnumeration(A[writtenOut ? 2 : 1], q[0], evidence(q)), got.marginals, 1e-6);
				}
			}
		}
	}

	/** The right way gives the same warning as the wrong one, once for each helper of step 1, so the warning alone isn't a sign of the error. */
	@Test
	public void theHelpersOfTheFirstStepGiveAWarningToo() throws Exception {
		for (int[] q : ANOTHER) {
			for (First first : new First[] { First.ITSELF_WITH_HELPERS, First.ITSELF }) {
				Theory y = another(first, true, true);
				ask(y.mebn, NODES2, q);
				assertEquals(first + " " + Arrays.toString(q), Collections.nCopies(first == First.ITSELF ? 1 : 2, SSBNWarning.CONTEXT_NODE_FAILURE),
						engineWarnings(y.mebn, NODES2[q[0]]));
			}
		}
	}

	@Test
	public void theParentIsTheOneOfThePreviousStep() throws Exception {
		for (boolean ordered : new boolean[] { false, true }) {
			Map<String, Set<String>> of = parents(another(First.ITSELF_WITH_HELPERS, ordered, true), NODES2, 5);
			assertEquals(new TreeSet<String>(Arrays.asList("H0__t3", "H1__t3", "W__t3")), of.get("A__t3"));
			for (String h : new String[] { "H0__", "H1__" }) {
				assertEquals(Collections.singleton("B__t2"), of.get(h + "t3"));
				assertEquals(Collections.singleton("B__t1"), of.get(h + "t2"));
				assertEquals(Collections.emptySet(), of.get(h + "t1"));
			}
			of = parents(another(First.ITSELF, ordered, true), NODES2, 5);
			assertEquals(new TreeSet<String>(Arrays.asList("B__t2", "W__t3")), of.get("A__t3"));
			assertEquals(new TreeSet<String>(Arrays.asList("B__t1", "W__t2")), of.get("A__t2"));
		}
	}

	/** Without a finding, the step before the first one is unknown, so it could be any step, and A would depend on itself. */
	@Test
	public void anotherHasNoAnswerWhenTheFirstStepHasNoFinding() throws Exception {
		for (boolean ordered : new boolean[] { false, true }) {
			for (int[] q : ANOTHER) {
				try {
					fail(Arrays.toString(ask(another(First.NOTHING, ordered, true).mebn, NODES2, q).marginals));
				} catch (unbbayes.prs.mebn.ssbn.exception.SSBNNodeGeneralException e) {
					assertTrue(e.getMessage(), e.getMessage().startsWith("Before(t1) is unknown") && e.getMessage().contains("depend on itself"));
				}
			}
		}
	}

	/** The first step's condition fails, so UnBBayes takes the last line of the table, and the other parent is lost too. */
	@Test
	public void anotherIsWrongWhenTheFirstStepPointsToItselfWithoutHelpers() throws Exception {
		double[][] lastLine = { A[2][1], A[2][1] };
		for (boolean ordered : new boolean[] { false, true }) {
			for (int[] q : ANOTHER) {
				RoundTrip.Result got = ask(another(First.ITSELF, ordered, true).mebn, NODES2, q);
				assertArrayEquals(Arrays.toString(q), anotherByEnumeration(lastLine, q[0], evidence(q)), got.marginals, 1e-6);
				assertTrue("it is reported", !got.contextFailures.isEmpty());
			}
			assertEquals(0.5, difference(anotherByEnumeration(A[2], 3, 0, 0), ask(another(First.ITSELF, ordered, true).mebn, NODES2, 3, 0, 0).marginals), 1e-6);
		}
	}

	@Test
	public void anotherIsRightAfterSavingAndLoading() throws Exception {
		for (int[] q : ANOTHER) {
			Theory y = new Theory(savedAndLoaded(anotherWithoutData(First.ITSELF_WITH_HELPERS, false, true).mebn));
			dated(y, First.ITSELF_WITH_HELPERS, false);
			assertArrayEquals(Arrays.toString(q), anotherByEnumeration(A[2], q[0], evidence(q)), ask(y.mebn, NODES2, q).marginals, 1e-6);
		}
	}
}
