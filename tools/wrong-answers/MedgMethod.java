import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Random;

import unbbayes.prs.Edge;
import unbbayes.prs.bn.ImpossibleEvidenceException;
import unbbayes.prs.bn.JunctionTreeAlgorithm;
import unbbayes.prs.bn.TreeVariable;
import unbbayes.prs.mebn.ContextNode;
import unbbayes.prs.mebn.IResidentNode;
import unbbayes.prs.mebn.InputNode;
import unbbayes.prs.mebn.MFrag;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.OrdinaryVariable;
import unbbayes.prs.mebn.RandomVariableFinding;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.ResidentNodePointer;
import unbbayes.prs.mebn.context.EnumSubType;
import unbbayes.prs.mebn.context.EnumType;
import unbbayes.prs.mebn.context.NodeFormulaTree;
import unbbayes.prs.mebn.entity.ObjectEntity;
import unbbayes.prs.mebn.entity.ObjectEntityInstance;
import unbbayes.prs.mebn.kb.KnowledgeBase;
import unbbayes.prs.mebn.kb.powerloom.PowerLoomKB;
import unbbayes.prs.mebn.ssbn.MEBNQueryService;
import unbbayes.prs.mebn.ssbn.Query;
import unbbayes.prs.mebn.ssbn.SSBN;
import unbbayes.prs.medg.MultiEntityDecisionNode;
import unbbayes.prs.medg.MultiEntityUtilityNode;
import unbbayes.prs.medg.ssid.SSIDGenerator;
import unbbayes.prs.medg.ssid.SSIDGeneratorBuilder;

/**
 * MEDG: the SSID generator builds an influence diagram from a model and the junction tree calculates it. Random models over 1 to 3 things:
 * A(x); B(x) from A(x); E(p), of the one entity of a second type, from every B(x) with Link(x). A decision G(p) with 2 or 3 options, sometimes
 * one that knows E first, and sometimes a second decision H(p) after it. Utilities: U(x) from G and A(x), W from G and E, and V from G
 * and H. The right answers come from the ground chance network, which this class writes out: the expected utility of each option of G,
 * with the best option of H for what is known by then. Findings are only on A, B and E. Every run asks G, or G and every chance node,
 * or one chance node.
 */
final class MedgMethod implements Method {

	private static final String[] OPTIONS = { "go", "stay", "wait" };
	private static final String[] SECOND = { "left", "right" };

	private int things;
	private int options;
	private boolean isSecond;
	private boolean isEKnownFirst;
	private boolean isEKnownLater;
	private boolean[] linked;
	private double a;
	private MebnMethod.Table b;
	private MebnMethod.Table e;
	/** U(x)[g][a true = 0], W[g][e], V[g][h] */
	private double[][] u;
	private double[][] w;
	private double[][] v;

	private RandomCase of;
	private Random random;
	private final Integer[] found = new Integer[16];
	private MultiEntityBayesianNetwork mebn;
	private String asked;

	@Override
	public String name() {
		return "medg";
	}

	@Override
	public boolean takes(Kind kind) {
		return kind == Kind.STATE;
	}

	@Override
	public boolean has(Situation situation) {
		return situation == Situation.NOTHING || situation == Situation.STATE || situation == Situation.SEVERAL || situation == Situation.TAKEN_BACK
				|| situation == Situation.CLEARED || situation == Situation.CONTRADICTION;
	}

	// ---- the case: A(x) at x, B(x) at things + x, E last ----

	@Override
	public RandomCase suited(RandomCase ignored, Random random) {
		things = 1 + random.nextInt(3);
		options = 2 + random.nextInt(2);
		isSecond = random.nextBoolean();
		isEKnownFirst = random.nextInt(3) == 0;
		isEKnownLater = isSecond && random.nextInt(3) == 0;
		linked = new boolean[things];
		int links = 0;
		for (int x = 0; x < things; x++) {
			linked[x] = random.nextInt(4) > 0;
			links += linked[x] ? 1 : 0;
		}
		a = MebnMethod.Table.chance(random);
		b = MebnMethod.Table.random(random, 1);
		e = MebnMethod.Table.random(random, 1);
		u = numbers(random, options, 2);
		w = numbers(random, options, 2);
		v = numbers(random, options, 2);
		int[] states = new int[2 * things + 1];
		int[][] parents = new int[states.length][];
		float[][] tables = new float[states.length][];
		Arrays.fill(states, 2);
		int[] causes = new int[links];
		for (int x = 0, at = 0; x < things; x++) {
			parents[x] = new int[0];
			tables[x] = new float[] { (float) a, (float) (1 - a) };
			parents[things + x] = new int[] { x };
			tables[things + x] = MebnMethod.table(b, 1, 1);
			if (linked[x]) {
				causes[at++] = things + x;
			}
		}
		parents[2 * things] = causes;
		tables[2 * things] = MebnMethod.table(e, links, 1);
		return new RandomCase(states, parents, tables);
	}

	private static double[][] numbers(Random random, int rows, int columns) {
		double[][] ret = new double[rows][columns];
		for (double[] row : ret) {
			for (int i = 0; i < row.length; i++) {
				row[i] = (random.nextInt(201) - 100) / 100.0;
			}
		}
		return ret;
	}

	// ---- the right answer, without UnBBayes ----

	@Override
	public RandomCase.Answer right(RandomCase now, RandomCase.Evidence[] evidence) {
		RandomCase.Answer ret = now.answer(evidence);
		if (ret.probabilities == null) {
			return ret;
		}
		boolean isKnown = isEKnownFirst || isEKnownLater;
		int seconds = isSecond ? SECOND.length : 1;
		double[] plan = new double[options];
		double all = Arrays.stream(ret.joint).sum();
		for (int g = 0; g < options; g++) {
			double[][] sums = new double[isKnown ? 2 : 1][seconds];
			for (int c = 0; c < ret.joint.length; c++) {
				int[] state = now.stateOf(c);
				double utility = w[g][state[2 * things]];
				for (int x = 0; x < things; x++) {
					utility += u[g][state[x]];
				}
				for (int h = 0; h < seconds; h++) {
					sums[isKnown ? state[2 * things] : 0][h] += ret.joint[c] / all * (utility + (isSecond ? v[g][h] : 0));
				}
			}
			for (double[] each : sums) {
				plan[g] += Arrays.stream(each).max().getAsDouble();
			}
		}
		ret.probabilities = Arrays.copyOf(ret.probabilities, ret.probabilities.length + 1);
		ret.probabilities[now.states.length] = plan;
		return ret;
	}

	// ---- the model ----

	private static String number(double value) {
		return value < 0 ? String.format(Locale.ROOT, "0 - %.2f", -value) : String.format(Locale.ROOT, "%.2f", value);
	}

	private static String utility(double value) {
		return "[ utility = " + number(value) + " ]";
	}

	/** "if any p have (G = go) [ inner for go ] else if ... else [ inner for the last option ]" */
	private static String byOption(String[] names, String node, int count, java.util.function.IntFunction<String> inner) {
		StringBuilder ret = new StringBuilder();
		for (int i = 0; i < count - 1; i++) {
			ret.append(i == 0 ? "if" : " else if").append(" any p have ( ").append(node).append(" = ").append(names[i]).append(" ) [ ").append(inner.apply(i)).append(" ]");
		}
		return ret.append(" else [ ").append(inner.apply(count - 1)).append(" ]").toString();
	}

	private static String byValue(String variable, String node, double yes, double no) {
		return "if any " + variable + " have ( " + node + " = true ) " + utility(yes) + " else " + utility(no);
	}

	private MFrag fragment(String name) throws Exception {
		MFrag ret = new MFrag(name, mebn);
		mebn.addDomainMFrag(ret);
		return ret;
	}

	private OrdinaryVariable variable(MFrag fragment, String name, String type) throws Exception {
		OrdinaryVariable ret = new OrdinaryVariable(name, mebn.getObjectEntityContainer().getObjectEntityByName(type).getType(), fragment);
		fragment.addOrdinaryVariable(ret);
		return ret;
	}

	private ResidentNode chance(MFrag fragment, String name, String table, OrdinaryVariable argument) throws Exception {
		ResidentNode ret = new ResidentNode(name, fragment);
		fragment.addResidentNode(ret);
		ret.addArgument(argument, true);
		ret.setTypeOfStates(IResidentNode.BOOLEAN_RV_STATES);
		ret.addPossibleValueLink(mebn.getBooleanStatesEntityContainer().getTrueStateEntity());
		ret.addPossibleValueLink(mebn.getBooleanStatesEntityContainer().getFalseStateEntity());
		ret.setTableFunction(table);
		return ret;
	}

	private ResidentNode decision(MFrag fragment, String name, String[] states, int count, OrdinaryVariable argument) throws Exception {
		MultiEntityDecisionNode ret = new MultiEntityDecisionNode(name, fragment);
		ret.onAddToMFrag(fragment);
		for (int i = 0; i < count; i++) {
			ret.addPossibleValueLink(mebn.getCategoricalStatesEntityContainer().createCategoricalEntity(states[i]));
		}
		ret.addArgument(argument, true);
		return ret;
	}

	private ResidentNode utilityNode(MFrag fragment, String name, String table, OrdinaryVariable... arguments) throws Exception {
		MultiEntityUtilityNode ret = new MultiEntityUtilityNode(name, fragment);
		ret.onAddToMFrag(fragment);
		ret.setTableFunction(table);
		for (OrdinaryVariable each : arguments) {
			ret.addArgument(each, true);
		}
		return ret;
	}

	private void input(MFrag fragment, ResidentNode child, String name, OrdinaryVariable argument) throws Exception {
		InputNode input = new InputNode("I_" + name + "_" + fragment.getName(), fragment);
		fragment.addInputNode(input);
		input.setInputInstanceOf(mebn.getDomainResidentNode(name));
		input.getResidentNodePointer().addOrdinaryVariable(argument, 0);
		input.updateLabel();
		fragment.addEdge(new Edge(input, child));
	}

	private void build() throws Exception {
		mebn = new MultiEntityBayesianNetwork("Decisions");
		ObjectEntity thing = mebn.getObjectEntityContainer().createObjectEntity("Thing");
		for (int x = 0; x < things; x++) {
			mebn.getObjectEntityContainer().addEntityInstance(thing.addInstance("T" + x));
		}
		ObjectEntity place = mebn.getObjectEntityContainer().createObjectEntity("Place");
		mebn.getObjectEntityContainer().addEntityInstance(place.addInstance("P0"));

		MFrag fragment = fragment("FA");
		chance(fragment, "A", MebnMethod.Table.column(a), variable(fragment, "x", "Thing"));
		fragment = fragment("FL");
		chance(fragment, "Link", MebnMethod.Table.column(0.5), variable(fragment, "x", "Thing"));
		fragment = fragment("FB");
		OrdinaryVariable x = variable(fragment, "x", "Thing");
		input(fragment, chance(fragment, "B", b.script("x", "A"), x), "A", x);
		fragment = fragment("FE");
		x = variable(fragment, "x", "Thing");
		ResidentNode eNode = chance(fragment, "E", e.script("x", "B"), variable(fragment, "p", "Place"));
		ResidentNodePointer pointer = new ResidentNodePointer(mebn.getDomainResidentNode("Link"), null);
		pointer.addOrdinaryVariable(x, 0);
		ContextNode context = new ContextNode("CX_FE", fragment);
		fragment.addContextNode(context);
		context.setFormulaTree(new NodeFormulaTree("Link", EnumType.OPERAND, EnumSubType.NODE, pointer));
		input(fragment, eNode, "B", x);

		fragment = fragment("FG");
		OrdinaryVariable p = variable(fragment, "p", "Place");
		ResidentNode gNode = decision(fragment, "G", OPTIONS, options, p);
		if (isEKnownFirst) {
			input(fragment, gNode, "E", p);
		}
		if (isSecond) {
			fragment = fragment("FH");
			p = variable(fragment, "p", "Place");
			ResidentNode hNode = decision(fragment, "H", SECOND, SECOND.length, p);
			input(fragment, hNode, "G", p);
			if (isEKnownLater) {
				input(fragment, hNode, "E", p);
			}
			fragment = fragment("FV");
			p = variable(fragment, "p", "Place");
			ResidentNode vNode = utilityNode(fragment, "V",
					byOption(OPTIONS, "G", options, g -> byOption(SECOND, "H", 2, h -> "utility = " + number(v[g][h]))), p);
			input(fragment, vNode, "G", p);
			input(fragment, vNode, "H", p);
		}
		fragment = fragment("FU");
		p = variable(fragment, "p", "Place");
		x = variable(fragment, "x", "Thing");
		ResidentNode uNode = utilityNode(fragment, "U", byOption(OPTIONS, "G", options, g -> byValue("x", "A", u[g][0], u[g][1])), x, p);
		input(fragment, uNode, "G", p);
		input(fragment, uNode, "A", x);
		fragment = fragment("FW");
		p = variable(fragment, "p", "Place");
		ResidentNode wNode = utilityNode(fragment, "W", byOption(OPTIONS, "G", options, g -> byValue("p", "E", w[g][0], w[g][1])), p);
		input(fragment, wNode, "G", p);
		input(fragment, wNode, "E", p);
	}

	// ---- asking ----

	@Override
	public void open(RandomCase newCase, Random newRandom) {
		of = newCase;
		random = newRandom;
		Arrays.fill(found, null);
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

	private String name(int node) {
		return node == 2 * things ? "E" : node < things ? "A" : "B";
	}

	private String entity(int node) {
		return node == 2 * things ? "P0" : "T" + node % things;
	}

	private void finding(String node, String entity, boolean value) throws Exception {
		ResidentNode resident = mebn.getDomainResidentNode(node);
		ObjectEntityInstance instance = mebn.getObjectEntityContainer().getEntityInstanceByName(entity);
		resident.addRandomVariableFinding(new RandomVariableFinding(resident, new ObjectEntityInstance[] { instance },
				value ? mebn.getBooleanStatesEntityContainer().getTrueStateEntity() : mebn.getBooleanStatesEntityContainer().getFalseStateEntity(), mebn));
	}

	@Override
	public Shown calculate(long samples) throws Refused, Exception {
		build();
		List<Integer> entered = new ArrayList<>();
		for (int i = 0; i < of.states.length; i++) {
			if (found[i] != null) {
				entered.add(i);
			}
		}
		java.util.Collections.shuffle(entered, random);
		for (int i : entered) {
			finding(name(i), entity(i), found[i] == 0);
		}
		for (int x = 0; x < things; x++) {
			finding("Link", "T" + x, linked[x]);
		}
		int which = random.nextInt(3);
		List<Integer> nodes = new ArrayList<>();
		for (int i = 0; which == 1 && i < of.states.length; i++) {
			nodes.add(i);
		}
		if (which == 2) {
			nodes.add(random.nextInt(of.states.length));
		}
		boolean isG = which != 2;
		asked = (isG ? "G " : "") + nodes.stream().map(i -> name(i) + "_" + entity(i)).collect(java.util.stream.Collectors.joining(" "));
		double[][] ret = new double[of.states.length + 1][];
		for (int i = 0; i < of.states.length; i++) {
			ret[i] = new double[2];
			Arrays.fill(ret[i], NOT_JUDGED);
		}
		ret[of.states.length] = new double[options];
		Arrays.fill(ret[of.states.length], NOT_JUDGED);
		KnowledgeBase kb = PowerLoomKB.getNewInstanceKB();
		try {
			MEBNQueryService service = new MEBNQueryService();
			service.fillKnowledgeBase(mebn, kb);
			List<Query> queries = new ArrayList<>();
			Query first = isG ? service.createQuery(mebn, "G", new String[] { "P0" }) : null;
			if (first != null) {
				queries.add(first);
			}
			List<Query> chance = new ArrayList<>();
			for (int i : nodes) {
				chance.add(service.createQuery(mebn, name(i), new String[] { entity(i) }));
			}
			queries.addAll(chance);
			List<Query> all = new ArrayList<>(queries); // the generator adds the utilities to the list it gets
			SSIDGenerator generator = (SSIDGenerator) new SSIDGeneratorBuilder().buildSSBNGenerator();
			SSBN ssbn = service.executeQuery(mebn, kb, generator, all);
			// the generator gives zeros and no message; the window's Propagate, which the generator presses, then says why
			JunctionTreeAlgorithm.checkEvidence(generator.getSituationSpecificInferenceAlgorithm());
			if (first != null) {
				TreeVariable decision = (TreeVariable) SSIDGenerator.nodeOf(ssbn.getNetwork(), first);
				for (int option = 0; option < options; option++) {
					int position = -1;
					for (int s = 0; s < decision.getStatesSize(); s++) {
						position = decision.getStateAt(s).equals(OPTIONS[option]) ? s : position;
					}
					ret[of.states.length][option] = position < 0 ? Double.NaN : decision.getMarginalAt(position);
				}
			}
			for (int q = 0; q < nodes.size(); q++) {
				TreeVariable node = (TreeVariable) SSIDGenerator.nodeOf(ssbn.getNetwork(), chance.get(q));
				for (int s = 0; s < node.getStatesSize(); s++) {
					ret[nodes.get(q)][node.getStateAt(s).equals("true") ? 0 : 1] = node.getMarginalAt(s);
				}
			}
		} catch (ImpossibleEvidenceException e) {
			throw new Refused(e);
		} finally {
			((PowerLoomKB) kb).destroy();
		}
		return new Shown(ret, null, 0);
	}

	@Override
	public String describe() {
		return "  asked " + asked + "; " + things + " things, linked " + Arrays.toString(linked) + ", " + options + " options"
				+ (isSecond ? ", a second decision" : "") + (isEKnownFirst ? ", E known to G" : "") + (isEKnownLater ? ", E known to H" : "")
				+ "\n  U " + Arrays.deepToString(u) + " W " + Arrays.deepToString(w) + " V " + Arrays.deepToString(v) + "\n";
	}
}
