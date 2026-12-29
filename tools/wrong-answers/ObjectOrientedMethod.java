import java.io.File;
import java.io.PrintWriter;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.TreeSet;

import unbbayes.io.oobn.impl.DefaultOOBNIO;
import unbbayes.prs.Edge;
import unbbayes.prs.Node;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.bn.SingleEntityNetwork;
import unbbayes.prs.msbn.SingleAgentMSBN;
import unbbayes.prs.msbn.SubNetwork;
import unbbayes.prs.oobn.IOOBNClass;
import unbbayes.prs.oobn.IObjectOrientedBayesianNetwork;
import unbbayes.prs.oobn.compiler.impl.OOBNToSingleAgentMSBNCompiler;
import unbbayes.prs.oobn.impl.ObjectOrientedBayesianNetwork;

/**
 * An object-oriented network (OOBN): random classes in files, opened and compiled into an MSBN as the window does it. A class has input
 * nodes, nodes of its own and instances of other classes, and two instances can have the same class.
 * <p>
 * The right answers come from one ordinary network, which {@link #flatten} makes from the classes without UnBBayes.
 */
final class ObjectOrientedMethod extends SectionMethod {

	/** What a class consists of: an input node, a node of its own, or an instance. */
	private static final class Part {
		final String name;
		/** 0 for an instance. */
		int states;
		boolean isInput;
		/** The class of an instance; null for a node. */
		Type type;
		/** The parents of a node, or for each input of an instance what it is connected to, null where it isn't. */
		List<Reference> parents = new ArrayList<>();
		/** An input node has one too. It counts where nothing is connected to the input. */
		float[] table;

		Part(String name) {
			this.name = name;
		}
	}

	/** A node of the same class, or a node of an instance in it ({@code inside}). */
	private record Reference(Part part, Part inside) {
		String name() {
			return inside == null ? part.name : part.name + "_" + inside.name;
		}

		int states() {
			return inside == null ? part.states : inside.states;
		}
	}

	/** A class. */
	private static final class Type {
		final String name;
		final List<Part> parts = new ArrayList<>();

		Type(String name) {
			this.name = name;
		}

		List<Part> inputs() {
			return parts.stream().filter(p -> p.isInput).toList();
		}

		/** The nodes that aren't inputs. */
		List<Part> own() {
			return parts.stream().filter(p -> p.type == null && !p.isInput).toList();
		}

		/** What a part at this place can have as a parent. */
		List<Reference> before(int place) {
			List<Reference> ret = new ArrayList<>();
			for (Part each : parts.subList(0, place)) {
				if (each.type == null) {
					ret.add(new Reference(each, null));
				} else {
					each.type.own().forEach(inside -> ret.add(new Reference(each, inside)));
				}
			}
			return ret;
		}
	}

	/** The nodes of the ordinary network, while {@link #flatten} makes it. */
	private static final class Flat {
		final List<String> names = new ArrayList<>();
		final List<Integer> states = new ArrayList<>();
		final List<int[]> parents = new ArrayList<>();
		final List<float[]> tables = new ArrayList<>();
		/** The nodes that hang together in one instance; a node alone isn't a section of the MSBN. */
		final List<Set<Integer>> sections = new ArrayList<>();

		/** The nodes that are alone in their own instance: UnBBayes leaves that section out. */
		final Set<Integer> alone = new TreeSet<>();
		/** Whether two inputs of an instance are the same node. UnBBayes has a message for it. */
		boolean isTwice;

		int add(String name, Part part, int[] itsParents) {
			names.add(name);
			states.add(part.states);
			parents.add(itsParents);
			tables.add(part.table);
			return names.size() - 1;
		}
	}

	/** Every class comes after those that it uses; the last one is compiled. */
	private List<Type> types;
	private Flat flat;
	private IObjectOrientedBayesianNetwork oobn;

	/** Also classes that UnBBayes is known to get wrong (#4275), see {@link #isPlain}. */
	private final boolean isAny;

	/** @param isAny also equal node names in two classes, nodes that are alone in their class, and instances in a circle */
	ObjectOrientedMethod(boolean isAny) {
		super(isAny ? "oobn-any" : "oobn", false);
		this.isAny = isAny;
	}

	// ---- random classes, without UnBBayes ----

	@Override
	public RandomCase suited(RandomCase of, Random newRandom) throws Exception {
		random = newRandom;
		while (true) {
			types = new ArrayList<>();
			for (int i = 0, count = 2 + random.nextInt(2); i < count; i++) {
				types.add(randomType("C" + i, i == count - 1));
			}
			flat = flatten();
			boolean isSmall = flat.names.size() >= 3 && flat.names.size() <= 9 && flat.states.stream().reduce(1, (a, b) -> a * b) <= 20000;
			if (!isSmall || flat.sections.isEmpty() || flat.isTwice) {
				continue;
			}
			if (isPlain() || isAny && (isTree() || isAccepted())) {
				return toCase();
			}
		}
	}

	private Type randomType(String name, boolean isLast) {
		Type ret = new Type(name);
		String letter = isAny ? "" : name.toLowerCase();
		int inputs = isLast ? 0 : random.nextInt(3);
		int nodes = 1 + random.nextInt(3);
		int instances = types.isEmpty() ? 0 : isLast ? 1 + random.nextInt(2) : random.nextInt(2);
		for (int i = 0; i < inputs; i++) {
			Part input = new Part(letter + "i" + i);
			input.states = 2 + random.nextInt(2);
			input.isInput = true;
			input.table = RandomCase.randomTable(input.states, input.states, random);
			ret.parts.add(input);
		}
		for (int nodesLeft = nodes, instancesLeft = instances; nodesLeft + instancesLeft > 0;) {
			List<Reference> before = ret.before(ret.parts.size());
			java.util.Collections.shuffle(before, random);
			if (random.nextInt(nodesLeft + instancesLeft) < nodesLeft) {
				Part node = new Part(letter + "n" + nodesLeft--);
				node.states = 2 + random.nextInt(2);
				node.parents.addAll(before.subList(0, Math.min(before.size(), random.nextInt(4))));
				fill(node);
				ret.parts.add(node);
			} else {
				Part instance = new Part("x" + instancesLeft--);
				instance.type = types.get(random.nextInt(types.size()));
				for (Part input : instance.type.inputs()) {
					boolean isConnected = random.nextInt(5) > 0;
					instance.parents.add(before.stream().filter(r -> isConnected && r.states() == input.states).findFirst().orElse(null));
					java.util.Collections.shuffle(before, random);
				}
				ret.parts.add(instance);
			}
		}
		return ret;
	}

	private void fill(Part node) {
		int size = node.parents.stream().mapToInt(Reference::states).reduce(node.states, (a, b) -> a * b);
		node.table = RandomCase.randomTable(node.states, size, random);
	}

	/** Makes one ordinary network: a connected input is the node that it is connected to, and an instance has its own copy of the rest. */
	private Flat flatten() {
		Flat ret = new Flat();
		flatten(types.get(types.size() - 1), "", List.of(), ret);
		return ret;
	}

	/** @param inputs the number of the node that each input is connected to, null where there is none @return the number of each node */
	private static Map<Part, Integer> flatten(Type type, String prefix, List<Integer> inputs, Flat to) {
		Map<Part, Integer> ret = new HashMap<>();
		Map<Part, Map<Part, Integer>> inside = new HashMap<>();
		List<Set<Integer>> together = new ArrayList<>();
		int input = 0;
		for (Part each : type.parts) {
			List<Integer> parents = new ArrayList<>();
			for (Reference parent : each.parents) {
				parents.add(parent == null ? null : parent.inside == null ? ret.get(parent.part) : inside.get(parent.part).get(parent.inside));
			}
			if (each.type != null) {
				List<Integer> connected = parents.stream().filter(i -> i != null).toList();
				to.isTwice |= connected.stream().distinct().count() < connected.size();
				inside.put(each, flatten(each.type, prefix + each.name + "_", parents, to));
				continue;
			}
			Integer connected = each.isInput ? inputs.get(input++) : null;
			ret.put(each, connected != null ? connected : to.add(prefix + each.name, each, parents.stream().mapToInt(i -> i).toArray()));
			// join the parts that this node connects
			Set<Integer> joined = new TreeSet<>(parents);
			joined.add(ret.get(each));
			together.removeIf(part -> part.stream().anyMatch(joined::contains) && joined.addAll(part) | true);
			together.add(joined);
		}
		for (Part each : type.own()) {
			if (together.contains(Set.of(ret.get(each)))) {
				to.alone.add(ret.get(each));
			}
		}
		together.stream().filter(part -> part.size() > 1).forEach(to.sections::add);
		return ret;
	}

	/** @return whether no node is alone in its class and shared with another, and the instances are in no circle */
	private boolean isPlain() {
		return !flat.sections.isEmpty() && flat.alone.stream().noneMatch(this::isInSection) && isTree();
	}

	/** @return whether the sections can stand in a tree where each node is in connected ones. An MSBN needs that */
	private boolean isTree() {
		List<Set<Integer>> left = new ArrayList<>(flat.sections);
		List<Set<Integer>> done = new ArrayList<>(List.of(left.remove(0)));
		int shared = 0;
		while (!left.isEmpty()) {
			Set<Integer> best = null;
			int most = 0;
			for (Set<Integer> each : left) {
				for (Set<Integer> other : done) {
					int common = (int) each.stream().filter(other::contains).count();
					if (common > most) {
						most = common;
						best = each;
					}
				}
			}
			if (best == null) {
				return false;
			}
			left.remove(best);
			done.add(best);
			shared += most;
		}
		// the largest tree has every node in connected sections exactly if nothing is lost here
		return shared == done.stream().mapToInt(Set::size).sum() - done.stream().flatMap(Set::stream).distinct().count();
	}

	/** @return whether UnBBayes compiles it all the same. Then its numbers have to be right too */
	private boolean isAccepted() throws Exception {
		load();
		try {
			((SingleAgentMSBN) OOBNToSingleAgentMSBNCompiler.newInstance().compile(oobn, last())).compile();
			return true;
		} catch (Exception e) {
			return false; // the window shows this message
		}
	}

	private RandomCase toCase() {
		return new RandomCase(flat.states.stream().mapToInt(i -> i).toArray(), flat.parents.toArray(int[][]::new), flat.tables.toArray(float[][]::new));
	}

	/** Another table or arc in a class, so in each of its instances. */
	@Override
	public RandomCase another(Situation situation, RandomCase now, Random newRandom) throws Exception {
		for (int attempt = 0; attempt < 200; attempt++) {
			Type type = types.get(random.nextInt(types.size()));
			Part node = type.own().get(random.nextInt(type.own().size()));
			List<Reference> before = type.before(type.parts.indexOf(node));
			List<Reference> old = new ArrayList<>(node.parents);
			if (situation == Situation.ARC) {
				if (before.isEmpty()) {
					continue;
				}
				Reference parent = before.get(random.nextInt(before.size()));
				if (!node.parents.remove(parent)) {
					node.parents.add(parent);
				}
			}
			float[] oldTable = node.table;
			fill(node);
			flat = flatten();
			boolean isUsed = flat.tables.contains(node.table);
			// another table changes no arc, and UnBBayes took these arcs before
			if (isUsed && (situation == Situation.TABLE || isPlain() || isAny && !flat.sections.isEmpty() && isTree())) {
				return toCase();
			}
			node.parents = old;
			node.table = oldTable;
			flat = flatten();
		}
		return null;
	}

	/** A node without any arc isn't in the MSBN, so nothing can be entered there. */
	@Override
	public boolean allows(RandomCase now, RandomCase.Evidence[] evidence) {
		for (int i = 0; i < evidence.length; i++) {
			if (evidence[i] != null && !isInSection(i)) {
				return false;
			}
		}
		return true;
	}

	private boolean isInSection(int node) {
		return flat.sections.stream().anyMatch(section -> section.contains(node));
	}

	// ---- the calls of UnBBayes ----

	@Override
	protected String nameOf(int number) {
		return flat.names.get(number);
	}

	@Override
	public void open(RandomCase newCase, Random newRandom) throws Exception {
		of = newCase;
		load();
		compile();
	}

	/** Writes the classes as files, and opens the last one. */
	private void load() throws Exception {
		File folder = Files.createTempDirectory("wrong-answers").toFile();
		try {
			for (Type type : types) {
				try (PrintWriter to = new PrintWriter(new File(folder, type.name + ".oobn"), "UTF-8")) {
					write(type, to);
				}
			}
			load(folder);
		} finally {
			delete(folder);
		}
	}

	private void load(File folder) throws Exception {
		oobn = ObjectOrientedBayesianNetwork.newInstance("");
		DefaultOOBNIO.newInstance(oobn).loadOOBN(new File(folder, types.get(types.size() - 1).name + ".oobn"));
	}

	private static void delete(File folder) {
		for (File each : folder.listFiles()) {
			each.delete();
		}
		folder.delete();
	}

	private static void write(Type type, PrintWriter to) {
		to.println("class " + type.name + "\n{");
		to.println("inputs = ( " + String.join(" ", type.inputs().stream().map(p -> p.name).toList()) + " );");
		to.println("outputs = ( " + String.join(" ", type.own().stream().map(p -> p.name).toList()) + " );");
		to.println("node_size = (40 40);\nname = \"" + type.name + "\";\ntree = \"()\";");
		for (Part each : type.parts) {
			if (each.type == null) {
				String states = "";
				for (int s = 0; s < each.states; s++) {
					states += " \"s" + s + "\"";
				}
				to.println("node " + each.name + "\n{\nlabel = \"" + each.name + "\";\nposition = (100 100);\nstates = (" + states + " );\n}");
			}
		}
		for (Part each : type.parts) {
			if (each.type != null) {
				List<String> connected = new ArrayList<>();
				for (int i = 0; i < each.parents.size(); i++) {
					if (each.parents.get(i) != null) {
						connected.add(each.type.inputs().get(i).name + " = " + each.parents.get(i).name());
					}
				}
				String outputs = String.join(", ", each.type.own().stream().map(p -> each.name + "_" + p.name + " = " + p.name).toList());
				to.println("instance " + each.name + " : " + each.type.name + " (" + String.join(", ", connected) + "; " + outputs + ")\n{");
				to.println("label = \"" + each.name + "\";\nposition = (200 200);\n}");
			}
		}
		for (Part each : type.parts) {
			if (each.type == null) {
				String names = String.join(" ", each.parents.stream().map(Reference::name).toList());
				to.println("potential (" + each.name + (names.isEmpty() ? "" : " | " + names) + ")\n{\ndata = (" + numbers(each) + " );\n}");
			}
		}
		to.println("}");
	}

	/** In a file the first parent changes slowest; in {@link Part#table} it changes fastest. */
	private static String numbers(Part node) {
		StringBuilder ret = new StringBuilder();
		int columns = node.table.length / node.states;
		for (int column = 0; column < columns; column++) {
			int rest = column;
			int size = columns;
			int place = 0;
			int step = 1;
			for (Reference parent : node.parents) {
				size /= parent.states();
				place += step * (rest / size);
				step *= parent.states();
				rest %= size;
			}
			for (int s = 0; s < node.states; s++) {
				ret.append(' ').append(node.table[place * node.states + s]);
			}
		}
		return ret.toString();
	}

	private IOOBNClass last() {
		return find(types.get(types.size() - 1));
	}

	private IOOBNClass find(Type type) {
		return oobn.getOOBNClassList().stream().filter(c -> c.getClassName().equals(type.name)).findFirst().orElseThrow();
	}

	@Override
	protected void compile() throws Exception {
		sections = null; // those of the network before, if this one can't be compiled
		msbn = (SingleAgentMSBN) OOBNToSingleAgentMSBNCompiler.newInstance().compile(oobn, last());
		sections = new ArrayList<>();
		for (int s = 0; s < msbn.getNetCount(); s++) {
			List<Integer> numbers = new ArrayList<>();
			for (Node each : msbn.getNetAt(s).getNodes()) {
				if (!flat.names.contains(each.getName())) {
					throw new IllegalStateException("a node that isn't in the classes: " + each.getName());
				}
				numbers.add(flat.names.indexOf(each.getName()));
			}
			sections.add(numbers);
		}
		for (int i = 0; i < flat.names.size(); i++) {
			int node = i;
			if (isInSection(i) != sections.stream().anyMatch(s -> s.contains(node))) {
				throw new IllegalStateException(flat.names.get(i) + " is in the MSBN: " + !isInSection(i));
			}
		}
		network = msbn.getNetAt(random.nextInt(msbn.getNetCount()));
		super.compile();
	}

	/** Edits the classes, and compiles the last one again. The window makes a new MSBN each time. */
	@Override
	public void change(RandomCase to) throws Exception {
		of = to;
		for (Type type : types) {
			if (oobn.getOOBNClassList().stream().noneMatch(c -> c.getClassName().equals(type.name))) {
				continue; // no instance has this class, so no file names it
			}
			SingleEntityNetwork edited = (SingleEntityNetwork) find(type).getNetwork();
			for (Part each : type.own()) {
				edit(edited, each);
			}
		}
		compile();
	}

	private static void edit(SingleEntityNetwork edited, Part part) throws Exception {
		Node node = edited.getNode(part.name);
		Set<String> wanted = new TreeSet<>(part.parents.stream().map(Reference::name).toList());
		for (Node parent : new ArrayList<>(node.getParents())) {
			if (!wanted.remove(parent.getName())) {
				edited.removeEdge(edited.getEdge(parent, node));
			}
		}
		for (String each : wanted) {
			edited.addEdge(new Edge(edited.getNode(each), node));
		}
		PotentialTable table = ((ProbabilisticNode) node).getProbabilityFunction();
		int[] coordinate = new int[part.parents.size() + 1];
		for (int cell = 0; cell < part.table.length; cell++) {
			int rest = cell;
			coordinate[table.indexOfVariable(node)] = rest % part.states;
			rest /= part.states;
			for (Reference parent : part.parents) {
				coordinate[table.indexOfVariable(edited.getNode(parent.name()))] = rest % parent.states();
				rest /= parent.states();
			}
			table.setValue(coordinate, part.table[cell]);
		}
	}

	/** Saves each class in its own file, as the window does. */
	@Override
	public void saveAndOpen() throws Exception {
		File folder = Files.createTempDirectory("wrong-answers").toFile();
		try {
			for (IOOBNClass each : oobn.getOOBNClassList()) {
				DefaultOOBNIO.newInstance(oobn).saveOOBNClass(new File(folder, each.getClassName() + ".oobn"), each);
			}
			load(folder);
		} finally {
			delete(folder);
		}
		compile();
	}

	/** The name of each node of the ordinary network, the sections, and the classes as they are written in the files. */
	@Override
	public String describe() {
		java.io.StringWriter ret = new java.io.StringWriter();
		for (int i = 0; i < flat.names.size(); i++) {
			ret.append("  N" + i + " is " + flat.names.get(i) + "\n");
		}
		ret.append(super.describe());
		types.forEach(type -> {
			PrintWriter to = new PrintWriter(ret);
			write(type, to);
			to.flush();
		});
		return ret.toString();
	}
}
