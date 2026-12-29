import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import java.util.stream.IntStream;

import unbbayes.io.msbn.impl.DefaultMSBNIO;
import unbbayes.prs.Edge;
import unbbayes.prs.Node;
import unbbayes.prs.bn.ImpossibleEvidenceException;
import unbbayes.prs.bn.JunctionTreeAlgorithm;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.bn.TreeVariable;
import unbbayes.prs.msbn.SectionAlgorithm;
import unbbayes.prs.msbn.SingleAgentMSBN;
import unbbayes.prs.msbn.SubNetwork;

/**
 * An MSBN: the network of the case, cut into one to three sections, with the calls of the MSBN window. A shared node is in several sections
 * under the same name. One of them has its table, and in the others it has a uniform one, as the examples of UnBBayes do it.
 * <p>
 * The numbers are those of every section: first the nodes of the first section, then the nodes of the second, and so on.
 */
class SectionMethod extends UnBBayesMethod {

	/** The nodes of each section. */
	protected List<List<Integer>> sections;
	/** The section that has the table of each node. */
	private int[] owner;
	protected SingleAgentMSBN msbn;
	private SectionAlgorithm algorithm;
	/** What is entered now, to know whether a message about it is true. */
	private RandomCase.Evidence[] entered;

	/** Whether an arc between two shared nodes is in every section with both; otherwise only in the one with the table. */
	private final boolean areArcsShared;

	SectionMethod(boolean areArcsShared) {
		this(areArcsShared ? "msbn" : "msbn-arc-in-one-section", areArcsShared);
	}

	protected SectionMethod(String name, boolean areArcsShared) {
		super(name);
		this.areArcsShared = areArcsShared;
	}

	/** The name of a node in every section that has it. */
	protected String nameOf(int number) {
		return "N" + number;
	}

	@Override
	protected ProbabilisticNode node(int number) {
		return (ProbabilisticNode) network.getNode(nameOf(number));
	}

	@Override
	protected TreeVariable variable(int number) {
		return node(number);
	}

	/** The window of a section doesn't offer new probabilities. */
	@Override
	public boolean takes(Kind kind) {
		return kind != Kind.NEW_PROBABILITIES;
	}

	@Override
	public boolean has(Situation situation) {
		return situation != Situation.NEW_PROBABILITIES && situation != Situation.EARLY;
	}

	// ---- the sections, without UnBBayes ----

	/**
	 * A section gets the nodes from some number on, and their parents. All shared nodes are then in one earlier section, together with
	 * their own parents, as an MSBN needs it. Where that doesn't work out there are fewer sections.
	 */
	private void cut() {
		sections = new ArrayList<>();
		int nodes = of.states.length;
		int[] starts = IntStream.of(random.nextInt(nodes), random.nextInt(nodes)).filter(i -> i > 0).distinct().sorted().toArray();
		int start = 0;
		for (int next : starts) {
			if (isPossible(start, next) && isPossible(next, nodes, start, next)) {
				sections.add(section(start, next));
				start = next;
			}
		}
		sections.add(section(start, nodes));
		Collections.shuffle(sections, random);
		owner = new int[nodes];
		for (int i = 0; i < nodes; i++) {
			int node = i;
			int[] possible = IntStream.range(0, sections.size()).filter(s -> isComplete(s, node)).toArray();
			owner[i] = possible[random.nextInt(possible.length)];
		}
	}

	private List<Integer> section(int from, int to) {
		List<Integer> ret = new ArrayList<>();
		for (int i = from; i < to; i++) {
			ret.add(i);
			for (int parent : of.parents[i]) {
				if (parent < from && !ret.contains(parent)) {
					ret.add(parent);
				}
			}
		}
		return ret;
	}

	/** @return whether this section would share nodes with one of those before it, and all shared ones with the same */
	private boolean isPossible(int from, int to) {
		return from == 0 || isShared(section(from, to), sections, from);
	}

	/** The same if the nodes from {@code lastFrom} to {@code lastTo} were a section too. */
	private boolean isPossible(int from, int to, int lastFrom, int lastTo) {
		List<List<Integer>> all = new ArrayList<>(sections);
		all.add(section(lastFrom, lastTo));
		return isShared(section(from, to), all, from);
	}

	private static boolean isShared(List<Integer> section, List<List<Integer>> before, int from) {
		List<Integer> shared = section.stream().filter(i -> i < from).toList();
		return !shared.isEmpty() && before.stream().anyMatch(each -> each.containsAll(shared));
	}

	/** @return whether this section has the node and all its parents, so that it can have its table */
	private boolean isComplete(int section, int node) {
		return sections.get(section).contains(node) && Arrays.stream(of.parents[node]).allMatch(sections.get(section)::contains);
	}

	@Override
	public RandomCase.Answer right(RandomCase now, RandomCase.Evidence[] evidence) {
		RandomCase.Answer ret = now.answer(evidence);
		if (ret.probabilities != null) {
			double[][] all = ret.probabilities;
			ret.probabilities = sections.stream().flatMap(List::stream).map(node -> all[node]).toArray(double[][]::new);
		}
		return ret;
	}

	/** Which nodes each section has, in the order of the lines that are compared, and where the tables are. */
	@Override
	public String describe() {
		StringBuilder ret = new StringBuilder();
		int line = 0;
		for (int s = 0; sections != null && s < sections.size(); s++) {
			ret.append("  section ").append(s).append(", from line ").append(line).append(':');
			for (int node : sections.get(s)) {
				ret.append(' ').append(nameOf(node)).append(owner != null && owner[node] == s ? " (its table)" : "");
			}
			ret.append('\n');
			line += sections.get(s).size();
		}
		return ret.toString();
	}

	// ---- the calls of UnBBayes ----

	@Override
	public void open(RandomCase newCase, Random newRandom) throws Exception {
		of = newCase;
		random = newRandom;
		cut();
		msbn = new SingleAgentMSBN("random");
		for (int s = 0; s < sections.size(); s++) {
			SubNetwork section = new SubNetwork("section " + s);
			for (int number : sections.get(s)) {
				ProbabilisticNode node = new ProbabilisticNode();
				node.setName("N" + number);
				for (int i = 0; i < of.states[number]; i++) {
					node.appendState("s" + i);
				}
				node.getProbabilityFunction().addVariable(node);
				section.addNode(node);
			}
			edit(section, s);
			msbn.addNetwork(section);
		}
		network = msbn.getNetAt(random.nextInt(sections.size()));
		compile();
	}

	/** Gives this section the arcs and tables of the case. */
	private void edit(SubNetwork section, int number) throws Exception {
		network = section; // the methods of the superclass work on it
		for (int node : sections.get(number)) {
			for (int parent = 0; parent < node; parent++) {
				int each = parent;
				if (!sections.get(number).contains(parent)) {
					continue;
				}
				Edge edge = section.getEdge((Node) variable(parent), (Node) variable(node));
				boolean isWanted = (areArcsShared || owner[node] == number) && Arrays.stream(of.parents[node]).anyMatch(p -> p == each);
				if (isWanted && edge == null) {
					section.addEdge(new Edge((Node) variable(parent), (Node) variable(node)));
				} else if (!isWanted && edge != null) {
					section.removeEdge(edge);
				}
			}
			if (owner[node] == number) {
				fill(node);
			} else {
				PotentialTable table = node(node).getProbabilityFunction();
				for (int i = 0; i < table.tableSize(); i++) {
					table.setValue(i, 1f / of.states[node]);
				}
			}
		}
	}

	@Override
	protected void compile() throws Exception {
		entered = new RandomCase.Evidence[of.states.length];
		msbn.compile((SubNetwork) network);
		look((SubNetwork) network);
	}

	@Override
	protected void compileAgain() throws Exception {
		compile();
	}

	/** Each section gets its own window, and that its own algorithm. */
	private void look(SubNetwork section) {
		network = section;
		algorithm = new SectionAlgorithm();
		algorithm.setNetwork(section);
	}

	private void go(SubNetwork section) throws Exception {
		if (section == network) {
			return;
		}
		try {
			msbn.shiftAttention(section);
		} finally {
			look(section); // the window opens it also after a message
		}
	}

	/**
	 * Opens a section with this node, often another one than before. UnBBayes calculates on the way, and may rightly say here that the
	 * findings from before can't all be true: the next one can still be entered, or one taken back. If they can, the message is wrong.
	 */
	private void goTo(int node) throws Exception {
		int[] possible = IntStream.range(0, sections.size()).filter(s -> sections.get(s).contains(node)).toArray();
		try {
			go(msbn.getNetAt(possible[random.nextInt(possible.length)]));
		} catch (ImpossibleEvidenceException e) {
			if (of.answer(entered).total > 0) {
				throw new Refused(e);
			}
		}
	}

	@Override
	public void enter(int node, Kind kind, int state, float[] numbers) throws Exception {
		goTo(node);
		super.enter(node, kind, state, numbers);
		entered[node] = new RandomCase.Evidence(IntStream.range(0, numbers.length).mapToDouble(i -> numbers[i]).toArray(), false);
	}

	@Override
	public void takeBack(int node) throws Exception {
		goTo(node);
		super.takeBack(node);
		algorithm.removeVirtualNodes(node(node));
		entered[node] = null;
	}

	@Override
	public void clear() throws Exception {
		msbn.clearFindings();
		algorithm.reset();
		Arrays.fill(entered, null);
	}

	/** If the new arc doesn't fit into the sections, a user has to make them anew. */
	@Override
	public void change(RandomCase to) throws Exception {
		of = to;
		if (!IntStream.range(0, owner.length).allMatch(node -> isComplete(owner[node], node))) {
			open(to, random);
			return;
		}
		msbn.clearFindings();
		SubNetwork last = (SubNetwork) network;
		for (int s = 0; s < sections.size(); s++) {
			edit(msbn.getNetAt(s), s);
		}
		network = last;
		compileAgain();
	}

	@Override
	public void saveAndOpen() throws Exception {
		File folder = java.nio.file.Files.createTempDirectory("wrong-answers").toFile();
		try {
			DefaultMSBNIO.newInstance().save(folder, msbn);
			msbn = (SingleAgentMSBN) DefaultMSBNIO.newInstance().load(folder);
		} finally {
			for (File each : folder.listFiles()) {
				each.delete();
			}
			folder.delete();
		}
		network = msbn.getNetAt(0);
		compile();
	}

	/** Calculates in the open section, and then looks at each of them. */
	@Override
	public Shown calculate(long samples) throws Refused, Exception {
		try {
			algorithm.propagate();
			JunctionTreeAlgorithm.checkEvidence(algorithm);
			double[][][] each = new double[sections.size()][][];
			int first = random.nextInt(sections.size());
			for (int i = 0; i < each.length; i++) {
				int s = (first + i) % each.length;
				go(msbn.getNetAt(s));
				each[s] = marginals(s);
			}
			return new Shown(Arrays.stream(each).flatMap(Arrays::stream).toArray(double[][]::new), null, 0);
		} catch (ImpossibleEvidenceException e) {
			throw new Refused(e);
		}
	}

	@Override
	public Shown shown() {
		return new Shown(IntStream.range(0, sections.size()).mapToObj(this::marginals).flatMap(Arrays::stream).toArray(double[][]::new), null, 0);
	}

	private double[][] marginals(int section) {
		return sections.get(section).stream().map(node -> {
			ProbabilisticNode each = (ProbabilisticNode) msbn.getNetAt(section).getNode(nameOf(node));
			return IntStream.range(0, of.states[node]).mapToDouble(each::getMarginalAt).toArray();
		}).toArray(double[][]::new);
	}
}
