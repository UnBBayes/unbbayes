import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Random;

import unbbayes.prs.Edge;
import unbbayes.prs.Node;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.mebn.ContextNode;
import unbbayes.prs.mebn.IResidentNode;
import unbbayes.prs.mebn.InputNode;
import unbbayes.prs.mebn.MFrag;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.RandomVariableFinding;
import unbbayes.prs.mebn.OrdinaryVariable;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.ResidentNodePointer;
import unbbayes.prs.mebn.builtInRV.BuiltInRVEqualTo;
import unbbayes.prs.mebn.context.EnumSubType;
import unbbayes.prs.mebn.context.EnumType;
import unbbayes.prs.mebn.context.NodeFormulaTree;
import unbbayes.prs.mebn.entity.ObjectEntity;
import unbbayes.prs.mebn.kb.KnowledgeBase;
import unbbayes.prs.mebn.kb.powerloom.PowerLoomKB;
import unbbayes.prs.mebn.simulation.sampling.GibbsSamplingSSBNGenerator;
import unbbayes.prs.mebn.simulation.sampling.GibbsSamplingWarning;
import unbbayes.prs.mebn.ssbn.HeadlessMebn;
import unbbayes.prs.mebn.ssbn.ISSBNGenerator;
import unbbayes.prs.mebn.ssbn.MEBNQueryService;
import unbbayes.prs.mebn.ssbn.Query;
import unbbayes.prs.mebn.ssbn.SSBN;
import unbbayes.prs.mebn.ssbn.SSBNWarning;
import unbbayes.prs.mebn.ssbn.extension.noisyMax.NoisyMaxSSBNAlgorithmBuilder;
import unbbayes.prs.mebn.ssbn.extension.ssmsbn.SSMSBNAlgorithmBuilder;

/**
 * MEBN, asked as the tools ask it ({@code HeadlessMebn}). Random models over one type with 2 or 3 entities: A(x); B(x) from A(x);
 * C(x) from A(y), and sometimes B(y), of every y with a known Boolean link Rel(x,y); E(p), of the one entity of a second type, from every C(x); and either D(x) from B(x)
 * and C(x), or F(x) from A(z) where z = Of(x), a link that may be unknown, or both with 2 entities. Tables use <i>any</i> and
 * <i>all</i> with <i>and</i>, <i>or</i> and <i>not</i>. The right answers come from the ground network, which this class writes out.
 * Every run asks all nodes at once or one node alone. The other ways ({@link Way}) build the network with their own generator;
 * {@code HeadlessMebn} only reads the answers, so its own check for findings that can't all be true is not part of them.
 */
final class MebnMethod implements Method {

	/** The other ways that MEBN has to calculate, which its editor offers in place of the default. */
	enum Way {
		DEFAULT, NOISY_MAX, GIBBS, MSBN
	}

	private final Way way;

	MebnMethod(Way way) {
		this.way = way;
	}

	/** A table of a Boolean node: "if any/all v have (condition) [..] else [..]". */
	static final class Table {
		boolean all;
		int[] causes; // indexes of the parent kinds in the condition
		boolean[] negated;
		boolean or;
		double yes;
		double otherwise;

		static Table random(Random random, int parents) {
			Table ret = new Table();
			ret.all = random.nextBoolean();
			ret.causes = parents == 1 || random.nextBoolean() ? new int[] { random.nextInt(parents) } : new int[] { 0, 1 };
			ret.negated = new boolean[ret.causes.length];
			for (int i = 0; i < ret.negated.length; i++) {
				ret.negated[i] = random.nextInt(4) == 0;
			}
			ret.or = random.nextBoolean();
			ret.yes = chance(random);
			ret.otherwise = chance(random);
			return ret;
		}

		static double chance(Random random) {
			int kind = random.nextInt(8);
			return kind == 0 ? 0 : kind == 1 ? 1 : (1 + random.nextInt(99)) / 100.0;
		}

		String script(String variable, String... names) {
			StringBuilder condition = new StringBuilder();
			for (int i = 0; i < causes.length; i++) {
				condition.append(i == 0 ? "" : or ? " | " : " & ").append(negated[i] ? "~ " : "").append(names[causes[i]]).append(" = true");
			}
			return "if " + (all ? "all " : "any ") + variable + " have ( " + condition + " ) " + column(yes) + " else " + column(otherwise);
		}

		static String column(double p) {
			return String.format(Locale.ROOT, "[ true = %.2f, false = %.2f ]", p, 1 - p);
		}

		/** @param values for each instance of the parents, the value of each parent kind */
		double pTrue(List<boolean[]> values) {
			boolean any = false;
			boolean every = !values.isEmpty();
			for (boolean[] instance : values) {
				boolean holds = !or;
				for (int i = 0; i < causes.length; i++) {
					boolean value = instance[causes[i]] != negated[i];
					holds = or ? holds | value : holds & value;
				}
				any |= holds;
				every &= holds;
			}
			return (all ? every : any) ? yes : otherwise;
		}
	}

	private int things;
	private boolean withD;
	private boolean withF;
	private boolean[][] rel;
	private double a;
	private Table b;
	private Table c;
	private int cParents;
	private Table d;
	private Table e;
	private Table f;

	/** The ground nodes, by the number in the case: the name of the node and of its entity. */
	private final List<String[]> ground = new ArrayList<>();
	private MultiEntityBayesianNetwork mebn;
	private RandomCase of;
	private Random random;
	private final Integer[] found = new Integer[64];
	/** The node asked alone, or -1 when the last run asked all nodes. */
	private int only;

	@Override
	public String name() {
		return way == Way.DEFAULT ? "mebn" : "mebn-" + way.name().toLowerCase(Locale.ROOT).replace('_', '-');
	}

	@Override
	public boolean takes(Kind kind) {
		return kind == Kind.STATE;
	}

	@Override
	public boolean has(Situation situation) {
		return situation == Situation.NOTHING || situation == Situation.STATE || situation == Situation.SEVERAL || situation == Situation.TAKEN_BACK
				|| situation == Situation.CLEARED || situation == Situation.CONTRADICTION && way == Way.DEFAULT;
	}

	@Override
	public RandomCase suited(RandomCase ignored, Random random) {
		things = 2 + random.nextInt(2);
		int which = things == 2 ? random.nextInt(3) : random.nextInt(2);
		withD = which != 1;
		withF = which != 0;
		rel = new boolean[things][things];
		int density = 1 + random.nextInt(3);
		for (boolean[] row : rel) {
			for (int y = 0; y < things; y++) {
				row[y] = random.nextInt(4) < density;
			}
		}
		a = Table.chance(random);
		b = Table.random(random, 1);
		cParents = 1 + random.nextInt(2);
		c = Table.random(random, cParents);
		d = Table.random(random, 2);
		e = Table.random(random, 1);
		f = Table.random(random, 1);
		ground.clear();
		List<Integer> states = new ArrayList<>();
		List<int[]> parents = new ArrayList<>();
		List<float[]> tables = new ArrayList<>();
		for (int x = 0; x < things; x++) {
			add(states, parents, tables, "A", x, 2, new int[0], new float[] { (float) a, (float) (1 - a) });
		}
		for (int x = 0; x < things; x++) {
			add(states, parents, tables, "B", x, 2, new int[] { at("A", x) }, table(b, 1, 1));
		}
		for (int x = 0; x < things && withF; x++) {
			float[] uniform = new float[things];
			Arrays.fill(uniform, 1f / things);
			add(states, parents, tables, "Of", x, things, new int[0], uniform);
		}
		for (int x = 0; x < things; x++) {
			List<Integer> related = new ArrayList<>();
			for (int y = 0; y < things; y++) {
				if (rel[x][y]) {
					related.add(y);
				}
			}
			int[] of = new int[related.size() * cParents];
			for (int i = 0; i < related.size(); i++) {
				of[i * cParents] = at("A", related.get(i));
				if (cParents == 2) {
					of[i * cParents + 1] = at("B", related.get(i));
				}
			}
			add(states, parents, tables, "C", x, 2, of, table(c, related.size(), cParents));
		}
		for (int x = 0; x < things && withF; x++) {
			int[] of = new int[1 + things];
			of[0] = at("Of", x);
			for (int z = 0; z < things; z++) {
				of[1 + z] = at("A", z);
			}
			float[] values = new float[2 * things << things];
			for (int cell = 0; cell < values.length; cell += 2) {
				int column = cell / 2;
				boolean isTrue = (column / things >> column % things & 1) == 0;
				double p = f.pTrue(Arrays.asList(new boolean[][] { { isTrue } }));
				values[cell] = (float) p;
				values[cell + 1] = (float) (1 - p);
			}
			add(states, parents, tables, "F", x, 2, of, values);
		}
		for (int x = 0; x < things && withD; x++) {
			add(states, parents, tables, "D", x, 2, new int[] { at("B", x), at("C", x) }, table(d, 1, 2));
		}
		int[] all = new int[things];
		for (int x = 0; x < things; x++) {
			all[x] = at("C", x);
		}
		add(states, parents, tables, "E", -1, 2, all, table(e, things, 1));
		return new RandomCase(states.stream().mapToInt(Integer::intValue).toArray(), parents.toArray(new int[0][]), tables.toArray(new float[0][]));
	}

	private void add(List<Integer> states, List<int[]> parents, List<float[]> tables, String node, int thing, int count, int[] of, float[] table) {
		ground.add(new String[] { node, thing < 0 ? "P0" : "T" + thing });
		states.add(count);
		parents.add(of);
		tables.add(table);
	}

	private int at(String node, int thing) {
		for (int i = 0; i < ground.size(); i++) {
			if (ground.get(i)[0].equals(node) && ("T" + thing).equals(ground.get(i)[1])) {
				return i;
			}
		}
		throw new AssertionError(node + thing);
	}

	/** A table over {@code instances} times {@code kinds} Boolean parents, state 0 meaning true. */
	static float[] table(Table table, int instances, int kinds) {
		int columns = 1 << instances * kinds;
		float[] ret = new float[2 * columns];
		for (int column = 0; column < columns; column++) {
			List<boolean[]> values = new ArrayList<>();
			for (int i = 0; i < instances; i++) {
				boolean[] instance = new boolean[kinds];
				for (int k = 0; k < kinds; k++) {
					instance[k] = (column >> i * kinds + k & 1) == 0;
				}
				values.add(instance);
			}
			double p = table.pTrue(values);
			ret[2 * column] = (float) p;
			ret[2 * column + 1] = (float) (1 - p);
		}
		return ret;
	}

	// ---- the model

	private MFrag fragment(String name) throws Exception {
		MFrag ret = new MFrag(name, mebn);
		mebn.addDomainMFrag(ret);
		return ret;
	}

	private OrdinaryVariable variable(MFrag fragment, String name) throws Exception {
		OrdinaryVariable ret = new OrdinaryVariable(name, mebn.getObjectEntityContainer().getObjectEntityByName("Thing").getType(), fragment);
		fragment.addOrdinaryVariable(ret);
		return ret;
	}

	private ResidentNode resident(MFrag fragment, String name, boolean isBoolean, OrdinaryVariable... arguments) throws Exception {
		ResidentNode ret = new ResidentNode(name, fragment);
		fragment.addResidentNode(ret);
		for (OrdinaryVariable argument : arguments) {
			ret.addArgument(argument, true);
		}
		if (isBoolean) {
			ret.setTypeOfStates(IResidentNode.BOOLEAN_RV_STATES);
			ret.addPossibleValueLink(mebn.getBooleanStatesEntityContainer().getTrueStateEntity());
			ret.addPossibleValueLink(mebn.getBooleanStatesEntityContainer().getFalseStateEntity());
		} else {
			ret.setTypeOfStates(IResidentNode.OBJECT_ENTITY);
			ret.addPossibleValueLink(mebn.getObjectEntityContainer().getObjectEntityByName("Thing"));
		}
		return ret;
	}

	private void input(MFrag fragment, ResidentNode child, String name, OrdinaryVariable argument) throws Exception {
		InputNode input = new InputNode("I_" + name + "_" + argument.getName() + "_" + fragment.getName(), fragment);
		fragment.addInputNode(input);
		input.setInputInstanceOf(mebn.getDomainResidentNode(name));
		input.getResidentNodePointer().addOrdinaryVariable(argument, 0);
		input.updateLabel();
		fragment.addEdge(new Edge(input, child));
	}

	private void context(MFrag fragment, NodeFormulaTree formula) {
		ContextNode context = new ContextNode("CX_" + fragment.getName(), fragment);
		fragment.addContextNode(context);
		context.setFormulaTree(formula);
	}

	private NodeFormulaTree node(String name, OrdinaryVariable... arguments) throws Exception {
		ResidentNodePointer pointer = new ResidentNodePointer(mebn.getDomainResidentNode(name), null);
		for (int i = 0; i < arguments.length; i++) {
			pointer.addOrdinaryVariable(arguments[i], i);
		}
		return new NodeFormulaTree(name, EnumType.OPERAND, EnumSubType.NODE, pointer);
	}

	private void build() throws Exception {
		mebn = new MultiEntityBayesianNetwork("Random");
		ObjectEntity type = mebn.getObjectEntityContainer().createObjectEntity("Thing");
		for (int x = 0; x < things; x++) {
			mebn.getObjectEntityContainer().addEntityInstance(type.addInstance("T" + x));
		}
		MFrag fa = fragment("FA");
		resident(fa, "A", true, variable(fa, "x")).setTableFunction(Table.column(a));
		MFrag fr = fragment("FR");
		resident(fr, "Rel", true, variable(fr, "x"), variable(fr, "y")).setTableFunction(Table.column(0.5));
		MFrag fb = fragment("FB");
		OrdinaryVariable x = variable(fb, "x");
		ResidentNode bNode = resident(fb, "B", true, x);
		input(fb, bNode, "A", x);
		bNode.setTableFunction(b.script("x", "A"));
		MFrag fc = fragment("FC");
		x = variable(fc, "x");
		OrdinaryVariable y = variable(fc, "y");
		ResidentNode cNode = resident(fc, "C", true, x);
		context(fc, node("Rel", x, y));
		input(fc, cNode, "A", y);
		if (cParents == 2) {
			input(fc, cNode, "B", y);
		}
		cNode.setTableFunction(c.script("y", "A", "B"));
		if (withF) {
			MFrag fo = fragment("FO");
			resident(fo, "Of", false, variable(fo, "x"));
			MFrag ff = fragment("FF");
			x = variable(ff, "x");
			OrdinaryVariable z = variable(ff, "z");
			ResidentNode fNode = resident(ff, "F", true, x);
			BuiltInRVEqualTo equals = new BuiltInRVEqualTo();
			NodeFormulaTree link = new NodeFormulaTree(equals.getName(), EnumType.SIMPLE_OPERATOR, EnumSubType.EQUALTO, equals);
			link.setMnemonic(equals.getMnemonic());
			link.addChild(new NodeFormulaTree("z", EnumType.OPERAND, EnumSubType.OVARIABLE, z));
			link.addChild(node("Of", x));
			context(ff, link);
			input(ff, fNode, "A", z);
			fNode.setTableFunction(f.script("z", "A"));
		}
		if (withD) {
			MFrag fd = fragment("FD");
			x = variable(fd, "x");
			ResidentNode dNode = resident(fd, "D", true, x);
			input(fd, dNode, "B", x);
			input(fd, dNode, "C", x);
			dNode.setTableFunction(d.script("x", "B", "C"));
		}
		MFrag fe = fragment("FE");
		x = variable(fe, "x");
		ObjectEntity place = mebn.getObjectEntityContainer().createObjectEntity("Place");
		mebn.getObjectEntityContainer().addEntityInstance(place.addInstance("P0"));
		OrdinaryVariable p = new OrdinaryVariable("p", place.getType(), fe);
		fe.addOrdinaryVariable(p);
		ResidentNode eNode = resident(fe, "E", true, p);
		input(fe, eNode, "C", x);
		eNode.setTableFunction(e.script("x", "C"));
	}

	// ---- asking

	@Override
	public void open(RandomCase newCase, Random newRandom) throws Exception {
		of = newCase;
		random = newRandom;
		Arrays.fill(found, null);
		build();
	}

	@Override
	public void enter(int node, Kind kind, int state, float[] numbers) {
		found[node] = state;
	}

	@Override
	public void takeBack(int node) {
		found[node] = null;
	}

	@Override
	public void clear() {
		Arrays.fill(found, null);
	}

	@Override
	public void change(RandomCase to) {
		throw new UnsupportedOperationException();
	}

	@Override
	public void saveAndOpen() {
		throw new UnsupportedOperationException();
	}

	private String[] arguments(int node) {
		return new String[] { ground.get(node)[1] };
	}

	private String stateName(int node, int state) {
		return ground.get(node)[0].equals("Of") ? "T" + state : state == 0 ? "true" : "false";
	}

	@Override
	public Shown calculate(long samples) throws Refused, Unsure, Exception {
		List<HeadlessMebn.Finding> findings = new ArrayList<>();
		for (int x = 0; x < things; x++) {
			for (int y = 0; y < things; y++) {
				findings.add(new HeadlessMebn.Finding("Rel", new String[] { "T" + x, "T" + y }, rel[x][y] ? "true" : "false"));
			}
		}
		for (int i = 0; i < ground.size(); i++) {
			if (found[i] != null) {
				findings.add(new HeadlessMebn.Finding(ground.get(i)[0], arguments(i), stateName(i, found[i])));
			}
		}
		java.util.Collections.shuffle(findings, random);
		List<Integer> asked = new ArrayList<>();
		only = random.nextBoolean() ? random.nextInt(ground.size()) : -1;
		List<HeadlessMebn.Question> questions = new ArrayList<>();
		for (int i = 0; i < ground.size(); i++) {
			if (only < 0 || only == i) {
				asked.add(i);
				questions.add(new HeadlessMebn.Question(ground.get(i)[0], arguments(i)));
			}
		}
		if (way != Way.GIBBS) {
			return new Shown(ask(findings, questions, asked), null, 0);
		}
		// Gibbs samples: the error comes from several runs, as for the sampler of the core
		double[][] sum = null;
		double[][] squares = null;
		int runs = SamplerMethods.RUNS;
		for (int run = 0; run < runs; run++) {
			double[][] each = ask(findings, questions, asked);
			if (sum == null) {
				sum = new double[each.length][];
				squares = new double[each.length][];
				for (int i = 0; i < each.length; i++) {
					sum[i] = new double[each[i].length];
					squares[i] = new double[each[i].length];
				}
			}
			for (int i = 0; i < each.length; i++) {
				for (int s = 0; s < each[i].length; s++) {
					sum[i][s] += each[i][s];
					squares[i][s] += each[i][s] * each[i][s];
				}
			}
		}
		for (int i = 0; i < sum.length; i++) {
			for (int s = 0; s < sum[i].length; s++) {
				if (sum[i][s] / runs <= NOT_JUDGED / 2) {
					sum[i][s] = NOT_JUDGED; // the node wasn't asked
					squares[i][s] = 0;
					continue;
				}
				sum[i][s] /= runs;
				squares[i][s] = Math.sqrt(Math.max(0, squares[i][s] / runs - sum[i][s] * sum[i][s]) / (runs - 1));
			}
		}
		return new Shown(sum, squares, 0);
	}

	private double[][] read(HeadlessMebn.Result result, List<Integer> asked) {
		double[][] ret = new double[of.states.length][];
		for (int i = 0; i < ret.length; i++) {
			ret[i] = new double[of.states[i]];
			Arrays.fill(ret[i], NOT_JUDGED);
		}
		for (int q = 0; q < asked.size(); q++) {
			int i = asked.get(q);
			HeadlessMebn.Answer answer = result.getAnswers().get(q);
			for (int s = 0; s < of.states[i]; s++) {
				int position = answer.getStates().indexOf(stateName(i, s));
				ret[i][s] = position < 0 ? 0 : answer.getMarginals()[position];
			}
		}
		return ret;
	}

	private double[][] ask(List<HeadlessMebn.Finding> findings, List<HeadlessMebn.Question> questions, List<Integer> asked)
			throws Refused, Unsure, Exception {
		if (way == Way.DEFAULT) {
			try {
				return read(HeadlessMebn.query(model(), null, findings, questions, new HeadlessMebn.Options()), asked);
			} catch (HeadlessMebn.HeadlessMebnException error) {
				throw new Refused(error);
			}
		}
		// The steps of HeadlessMebn, with another generator; a fresh model, since the findings stay on its nodes
		build();
		MEBNQueryService service = new MEBNQueryService();
		KnowledgeBase knowledge = PowerLoomKB.getNewInstanceKB();
		try {
			service.fillKnowledgeBase(mebn, knowledge);
			java.lang.reflect.Method toFinding = HeadlessMebn.class.getDeclaredMethod("toFinding", MultiEntityBayesianNetwork.class, HeadlessMebn.Finding.class);
			toFinding.setAccessible(true);
			for (HeadlessMebn.Finding finding : findings) {
				RandomVariableFinding made = (RandomVariableFinding) toFinding.invoke(null, mebn, finding);
				made.getNode().addRandomVariableFinding(made);
				knowledge.insertRandomVariableFinding(made);
			}
			List<Query> queries = new ArrayList<>();
			for (HeadlessMebn.Question question : questions) {
				Field node = HeadlessMebn.Question.class.getDeclaredField("node");
				Field arguments = HeadlessMebn.Question.class.getDeclaredField("arguments");
				node.setAccessible(true);
				arguments.setAccessible(true);
				queries.add(service.createQuery(mebn, (String) node.get(question), (String[]) arguments.get(question)));
			}
			SSBN ssbn;
			try {
				ssbn = service.generateSSBN(queries, knowledge, generator());
			} catch (Exception error) {
				throw new Refused(error);
			}
			if (ssbn.getWarningList() != null) {
				for (SSBNWarning warning : ssbn.getWarningList()) {
					if (warning instanceof GibbsSamplingWarning) {
						throw new Unsure(warning.toString());
					}
				}
			}
			// The marginals are read off the network's nodes: HeadlessMebn's reading asks for a junction tree, which Gibbs doesn't have
			ProbabilisticNetwork network = ssbn.getProbabilisticNetwork();
			double[][] ret = new double[of.states.length][];
			for (int i = 0; i < ret.length; i++) {
				ret[i] = new double[of.states[i]];
				Arrays.fill(ret[i], NOT_JUDGED);
			}
			for (int i : asked) {
				Node node = network.getNode(ground.get(i)[0] + "__" + ground.get(i)[1]);
				if (!(node instanceof ProbabilisticNode)) {
					throw new Refused(new IllegalStateException("no node was built for " + ground.get(i)[0] + " of " + ground.get(i)[1]));
				}
				ProbabilisticNode found = (ProbabilisticNode) node;
				for (int s = 0; s < of.states[i]; s++) {
					int position = -1;
					for (int k = 0; k < found.getStatesSize(); k++) {
						position = found.getStateAt(k).equals(stateName(i, s)) ? k : position;
					}
					ret[i][s] = position < 0 ? 0 : found.getMarginalAt(position);
				}
			}
			return ret;
		} finally {
			knowledge.clearKnowledgeBase();
		}
	}

	private ISSBNGenerator generator() throws Exception {
		if (way == Way.NOISY_MAX) {
			return new NoisyMaxSSBNAlgorithmBuilder().buildSSBNGenerator();
		}
		if (way == Way.MSBN) {
			return new SSMSBNAlgorithmBuilder().buildSSBNGenerator();
		}
		return new GibbsSamplingSSBNGenerator();
	}

	/** The model as {@code HeadlessMebn.load} gives it; its constructor isn't public. */
	private HeadlessMebn.Model model() throws Exception {
		java.lang.reflect.Constructor<?> constructor = HeadlessMebn.Model.class.getDeclaredConstructors()[0];
		constructor.setAccessible(true);
		return (HeadlessMebn.Model) constructor.newInstance(mebn, null, "", "");
	}

	@Override
	public String describe() {
		StringBuilder ret = new StringBuilder("  asked " + (only < 0 ? "all nodes" : ground.get(only)[0] + "_" + ground.get(only)[1]) + "\n  ground " + ground.stream().map(n -> n[0] + "_" + n[1]).collect(java.util.stream.Collectors.joining(",")));
		ret.append("\n  Rel ").append(Arrays.deepToString(rel)).append("\n  A ").append(a).append("\n  B ").append(b.script("x", "A"));
		ret.append("\n  C ").append(c.script("y", "A", "B"));
		ret.append(withD ? "\n  D " + d.script("x", "B", "C") : "").append(withF ? "\n  F " + f.script("z", "A") : "");
		return ret.append("\n  E ").append(e.script("x", "C")).append('\n').toString();
	}
}
