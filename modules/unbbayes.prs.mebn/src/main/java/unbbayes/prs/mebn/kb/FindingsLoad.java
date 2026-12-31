package unbbayes.prs.mebn.kb;

import java.io.File;
import java.text.MessageFormat;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import unbbayes.util.ResourceController;
import unbbayes.io.exception.UBIOException;
import unbbayes.prs.mebn.IResidentNode;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.NumberFindings;
import unbbayes.prs.mebn.OrdinaryVariable;
import unbbayes.prs.mebn.RandomVariableFinding;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.entity.BooleanStatesEntityContainer;
import unbbayes.prs.mebn.entity.Entity;
import unbbayes.prs.mebn.entity.NumberEntity;
import unbbayes.prs.mebn.entity.ObjectEntity;
import unbbayes.prs.mebn.entity.ObjectEntityContainer;
import unbbayes.prs.mebn.entity.ObjectEntityInstance;
import unbbayes.prs.mebn.entity.ObjectEntityInstanceOrdereable;
import unbbayes.prs.mebn.entity.SoftEvidenceEntity;
import unbbayes.prs.mebn.kb.FindingsFile.Statement;
import unbbayes.prs.mebn.ssbn.MEBNQueryService;
import unbbayes.util.Debug;

/**
 * Loads findings in two steps, so that nothing is left out and no value is replaced without a word (#3388).
 * <ol>
 * <li>{@link #read(MultiEntityBayesianNetwork, KnowledgeBase, File)} reads them by themselves, without the model's own
 * findings. The model stays as it was.</li>
 * <li>{@link #getDifferences()} are the findings that have another value in the model. {@link #apply(Choice)} puts what was read
 * into the model; with differences, the caller has to say which values win. Without this call nothing is loaded.</li>
 * </ol>
 * {@link #getProblems()} says what couldn't be used, and why. {@link #complete(KnowledgeBase)} joins the model's own findings with
 * what was read in the knowledge base too.
 * <p>
 * PowerLoom is one engine for the whole program: the caller holds {@link unbbayes.prs.mebn.ssbn.EngineLock} during the first step.
 * The model must not change between the two steps.
 */
public final class FindingsLoad {

	/** Which value wins where the model has another one. */
	public enum Choice {
		/** The model's. */
		KEEP,
		/** The one that was read. */
		REPLACE
	}

	/** Why a line isn't in the model as the file has it. */
	public enum Reason {
		/** The value isn't one of the node's states. No details. */
		NOT_A_STATE,
		/** The node stands for a number and the value isn't one (#2595). No details. */
		NOT_A_NUMBER,
		/** The value is a number that the node's type doesn't have. Details: the type, such as Real[-50..150] with its unit. */
		NOT_IN_TYPE,
		/** An entity is of another type. Details: the entity, the type it should have. */
		WRONG_TYPE,
		/** The model has no such node. Details: the node. */
		NO_NODE,
		/** Details: the node, how many arguments it takes, how many the line has. */
		ARGUMENTS,
		/** The file has two values for the same entities, so neither is used. No details. */
		TWO_VALUES,
		/** The knowledge base refused the line because of its value. Details: the value. */
		REFUSED,
		/** The knowledge base keeps the name of an entity for itself, so it has nothing about that entity. Details: the name. */
		REFUSED_NAME,
		/** The knowledge base has nothing of the line, and nobody knows why. No details. */
		NOT_READ,
		/** Not left out: an entity that no line declares was added. Details: the entity. */
		NOT_DECLARED,
		/**
		 * Not left out: the file has two entities whose names differ only in capitals, and the model takes them for one. Details: the
		 * two names.
		 */
		SAME_NAME,
		/** Not left out: the entity is loaded, but a question that reaches it fails (#4424). Details: the name. */
		CANT_BE_ASKED,
		/** The line has a name that starts with ?, which the knowledge base reads as a variable (#4424). Details: the line's number. */
		VARIABLE
	}

	/** Something in the file that isn't in the model as it stands there. */
	public static final class Problem {

		private final Reason reason;
		private final List<Integer> lines;
		private final String observation;
		private final List<String> details;

		Problem(Reason reason, List<Integer> lines, String observation, String... details) {
			this.reason = reason;
			this.lines = lines;
			this.observation = observation;
			this.details = Arrays.asList(details);
		}

		public Reason getReason() {
			return reason;
		}

		/** @return the lines of the file, from 1; empty if the knowledge base has none */
		public List<Integer> getLines() {
			return lines;
		}

		/** @return what the line says, such as "StarshipClass(ST1) = TUGBOAT", without the value if there are two */
		public String getObservation() {
			return observation;
		}

		/** @return the words that belong to the reason; see {@link Reason} */
		public List<String> getDetails() {
			return details;
		}

		/** @return whether the line was left out; false for an entity that was added */
		public boolean isLeftOut() {
			return reason != Reason.NOT_DECLARED && reason != Reason.SAME_NAME && reason != Reason.CANT_BE_ASKED;
		}

		/** @return the problem in English, for a program without a window */
		@Override
		public String toString() {
			switch (reason) {
			case NOT_A_STATE:
				return observation + ": not one of its states";
			case NOT_A_NUMBER:
				return observation + ": not a number";
			case NOT_IN_TYPE:
				return observation + ": doesn't fit " + details.get(0);
			case WRONG_TYPE:
				return observation + ": " + details.get(0) + " isn't a " + details.get(1);
			case NO_NODE:
				return observation + ": this model has no node " + details.get(0);
			case ARGUMENTS:
				return observation + ": " + details.get(0) + " takes " + details.get(1) + ("1".equals(details.get(1)) ? " argument" : " arguments")
						+ ", not " + details.get(2);
			case TWO_VALUES:
				return observation + ": the file has two values for it";
			case REFUSED:
				return observation + ": the knowledge base can't store the value " + details.get(0);
			case REFUSED_NAME:
				return observation + ": the knowledge base can't store an entity called " + details.get(0);
			case NOT_READ:
				return observation + ": the knowledge base couldn't read this";
			case SAME_NAME:
				return details.get(0) + " and " + details.get(1) + " are one entity here: their names differ only in capitals";
			case CANT_BE_ASKED:
				return details.get(0) + ": loaded, but a question that reaches it fails; give it another name";
			case VARIABLE:
				return "Line " + details.get(0) + ", " + observation + ": a name that starts with ? is a variable, so the line wasn't loaded";
			default:
				return details.get(0) + " was added: no line declares it";
			}
		}
	}

	/** An observation that has another value in the model. */
	public static final class Difference {

		private final List<RandomVariableFinding> here;
		private final RandomVariableFinding read;

		Difference(List<RandomVariableFinding> here, RandomVariableFinding read) {
			this.here = here;
			this.read = read;
		}

		/** @return the model's; it can be uncertain evidence */
		public RandomVariableFinding getHere() {
			return here.get(0);
		}

		/** @return the one that was read */
		public RandomVariableFinding getRead() {
			return read;
		}

		@Override
		public String toString() {
			return getHere() + " here, " + read.getState() + " in the file";
		}
	}

	/** The findings, the entities and their order in a model, to put them back. */
	private static final class Content {

		private final MultiEntityBayesianNetwork model;
		private final Map<ResidentNode, List<RandomVariableFinding>> findings =
				new IdentityHashMap<ResidentNode, List<RandomVariableFinding>>();
		private final List<ObjectEntityInstance> instances;
		private final Map<ObjectEntity, List<ObjectEntityInstance>> byType =
				new IdentityHashMap<ObjectEntity, List<ObjectEntityInstance>>();
		private final Map<ObjectEntityInstanceOrdereable, ObjectEntityInstanceOrdereable[]> neighbours =
				new IdentityHashMap<ObjectEntityInstanceOrdereable, ObjectEntityInstanceOrdereable[]>();
		private final Set<String> names;

		Content(MultiEntityBayesianNetwork model) {
			this.model = model;
			for (ResidentNode node : model.getDomainResidentNodes()) {
				findings.put(node, new ArrayList<RandomVariableFinding>(node.getRandomVariableFindingList()));
			}
			ObjectEntityContainer container = model.getObjectEntityContainer();
			instances = new ArrayList<ObjectEntityInstance>(container.getListEntityInstances());
			for (ObjectEntity type : container.getListEntity()) {
				byType.put(type, new ArrayList<ObjectEntityInstance>(type.getInstanceList()));
				for (ObjectEntityInstance instance : type.getInstanceList()) {
					if (instance instanceof ObjectEntityInstanceOrdereable) {
						ObjectEntityInstanceOrdereable ordered = (ObjectEntityInstanceOrdereable) instance;
						neighbours.put(ordered, new ObjectEntityInstanceOrdereable[] {ordered.getPrev(), ordered.getProc()});
					}
				}
			}
			names = new HashSet<String>(model.getNamesUsed());
		}

		void putBack() {
			for (Map.Entry<ResidentNode, List<RandomVariableFinding>> one : findings.entrySet()) {
				one.getKey().getRandomVariableFindingList().clear();
				one.getKey().getRandomVariableFindingList().addAll(one.getValue());
			}
			List<ObjectEntityInstance> known = model.getObjectEntityContainer().getListEntityInstances();
			known.clear();
			known.addAll(instances);
			for (Map.Entry<ObjectEntity, List<ObjectEntityInstance>> one : byType.entrySet()) {
				one.getKey().getInstanceList().clear();
				one.getKey().getInstanceList().addAll(one.getValue());
			}
			for (Map.Entry<ObjectEntityInstanceOrdereable, ObjectEntityInstanceOrdereable[]> one : neighbours.entrySet()) {
				one.getKey().setPrev(one.getValue()[0]);
				one.getKey().setProc(one.getValue()[1]);
			}
			model.getNamesUsed().clear();
			model.getNamesUsed().addAll(names);
		}
	}

	private final MultiEntityBayesianNetwork model;
	private final List<Problem> problems = new ArrayList<Problem>();
	private final List<ResidentNode> unread = new ArrayList<ResidentNode>();
	private final List<Difference> differences = new ArrayList<Difference>();
	private final Set<Statement> leftOut = Collections.newSetFromMap(new IdentityHashMap<Statement, Boolean>());
	/** The observations that are expected after the load, by their node and entities, and the lines that say so. */
	private final Map<String, List<Statement>> expected = new LinkedHashMap<String, List<Statement>>();
	private final List<Statement> declarations = new ArrayList<Statement>();
	/** The types of each entity, by its name in small letters: the model's, then the file's too. */
	private final Map<String, Set<ObjectEntity>> types = new LinkedHashMap<String, Set<ObjectEntity>>();
	private Content before, after;
	private final List<RandomVariableFinding> allRead = new ArrayList<RandomVariableFinding>();
	/** The file; null for a knowledge base that isn't in one. */
	private FindingsFile source;
	/** The names of the entities that the file has, by the name in small letters: the first way it writes each. */
	private final Map<String, String> namesInFile = new LinkedHashMap<String, String>();
	private final Set<String> saidSameName = new HashSet<String>();

	private FindingsLoad(MultiEntityBayesianNetwork model) {
		this.model = model;
	}

	/**
	 * A question can't reach an entity called true or false, which PowerLoom takes for its own, or one that reads as a full address, such as {@code a:#7}, which the generated network cuts at
	 * its {@code #} (#4424).
	 *
	 * @param entity the name of an entity
	 * @return whether questions work with it
	 */
	public static boolean canBeAsked(String entity) {
		return unbbayes.prs.mebn.ssbn.SSBNNode.localName(entity).equals(entity) && !"true".equalsIgnoreCase(entity) && !"false".equalsIgnoreCase(entity);
	}

	/**
	 * For a load in one step, which doesn't compare: the entities that the file declares and that the model can't use.
	 *
	 * @param model  the model after the load
	 * @param base   the knowledge base that loaded the file
	 * @param source the lines of the file, as {@link KnowledgeBase#readFindings(File)} gave them
	 * @return a problem for each entity that wasn't loaded, or that {@link #canBeAsked(String)} refuses; by line
	 */
	public static List<Problem> unusableNames(MultiEntityBayesianNetwork model, KnowledgeBase base, FindingsFile source) {
		Set<String> types = new HashSet<String>();
		for (ObjectEntity type : model.getObjectEntityContainer().getListEntity()) {
			types.add(key(type.getType().getName()));
		}
		for (ResidentNode node : model.getDomainResidentNodes()) {
			types.remove(key(node.getName()));
		}
		Map<String, Problem> unusable = new LinkedHashMap<String, Problem>();
		for (Statement statement : source.getStatements()) {
			if (statement.isVariable()) {
				unusable.put("?" + statement.getLine(), problem(Reason.VARIABLE, statement, String.valueOf(statement.getLine())));
				continue;
			}
			if (statement.getName() == null || !types.contains(key(statement.getName())) || statement.getArguments().size() != 1
					|| !"true".equals(statement.getValue())) {
				continue;
			}
			String entity = statement.getArguments().get(0);
			if (model.getObjectEntityContainer().getEntityInstanceByName(entity) == null) {
				unusable.putIfAbsent(key(entity), problem(base.refuses(entity) ? Reason.REFUSED_NAME : Reason.NOT_READ, statement, entity));
			} else if (!canBeAsked(entity)) {
				unusable.putIfAbsent(key(entity), problem(Reason.CANT_BE_ASKED, statement, entity));
			}
		}
		return new ArrayList<Problem>(unusable.values());
	}

	/** A file that gives one name to entities of two types (#4413). */
	public static final class SharedNameException extends UBIOException {
		private static final long serialVersionUID = 1L;

		SharedNameException(String message) {
			super(message);
		}
	}

	/**
	 * Refuses a file that would give one name to entities of two types, in itself or with the model's: an entity is known by its name
	 * alone, so one of the two would be lost, and questions would get wrong numbers with no message (#4413). Capitals don't tell names
	 * apart.
	 *
	 * @param model  the model the file is loaded into
	 * @param source the lines of the file, as {@link KnowledgeBase#readFindings(File)} gave them
	 * @throws SharedNameException with a message that names the entity and both types
	 */
	public static void refuseSharedNames(MultiEntityBayesianNetwork model, FindingsFile source) throws UBIOException {
		refuseSharedNames(model, source, false);
	}

	/**
	 * @param toldLater whether a line that uses a declared entity as another type is left out and reported afterwards, so it is no reason
	 *                  to refuse the file
	 */
	private static void refuseSharedNames(MultiEntityBayesianNetwork model, FindingsFile source, boolean toldLater)
			throws UBIOException {
		ObjectEntityContainer entities = model.getObjectEntityContainer();
		Map<String, ObjectEntity> labels = new HashMap<String, ObjectEntity>(); // a type, by its label as the file writes it
		Map<String, List<ObjectEntity>> declared = new HashMap<String, List<ObjectEntity>>(); // by the entity's name
		for (ObjectEntity type : entities.getListEntity()) {
			labels.put(key(type.getType().getName()), type);
			for (ObjectEntityInstance instance : type.getInstanceList()) {
				declared.computeIfAbsent(key(instance.getName()), k -> new ArrayList<ObjectEntity>(1)).add(type);
			}
		}
		Map<String, ResidentNode> nodes = new HashMap<String, ResidentNode>();
		for (ResidentNode node : model.getDomainResidentNodes()) {
			nodes.put(key(node.getName()), node);
			labels.remove(key(node.getName()));
		}
		for (Statement statement : source.getStatements()) {
			if (statement.isVariable() || statement.getName() == null || statement.getArguments().size() != 1
					|| !"true".equals(statement.getValue())) {
				continue;
			}
			ObjectEntity type = labels.get(key(statement.getName()));
			if (type != null) {
				addType(entities, declared, statement.getArguments().get(0), type);
			}
		}
		// a finding gives its entities a type too, with or without a line that declares them
		Map<String, List<ObjectEntity>> used = toldLater ? new HashMap<String, List<ObjectEntity>>() : declared;
		for (Statement statement : source.getStatements()) {
			ResidentNode node = statement.getName() == null || statement.isVariable() ? null : nodes.get(key(statement.getName()));
			if (node == null) {
				continue;
			}
			Statement line = withNodesWords(statement, node);
			for (int i = 0; i < line.getArguments().size() && i < node.getArgumentList().size(); i++) {
				String entity = line.getArguments().get(i);
				ObjectEntity type = typeOfArgument(entities, node, i);
				if (type != null && !(toldLater && declared.containsKey(key(entity)))) {
					addType(entities, used, entity, type);
				}
			}
			String value = line.getValue();
			ObjectEntity type = typeOfValue(node);
			if (type != null && value != null && !"ABSURD".equalsIgnoreCase(value)
					&& !(toldLater && declared.containsKey(key(value)))) {
				addType(entities, used, value, type);
			}
		}
	}

	/** Adds a type of a name, and refuses one that is neither above nor below every other. */
	private static void addType(ObjectEntityContainer entities, Map<String, List<ObjectEntity>> types, String entity, ObjectEntity type)
			throws SharedNameException {
		List<ObjectEntity> known = types.computeIfAbsent(key(entity), k -> new ArrayList<ObjectEntity>(1));
		for (ObjectEntity other : known) {
			// an entity of a type is of the types above it too
			if (!entities.getDescendantsAndSelf(other).contains(type) && !entities.getDescendantsAndSelf(type).contains(other)) {
				throw new SharedNameException(MessageFormat.format(ResourceController.newInstance()
						.getBundle(unbbayes.controller.mebn.resources.Resources.class.getName()).getString("sharedEntityName"), entity,
						other.getName(), type.getName()));
			}
		}
		known.add(type);
	}

	/**
	 * Reads findings and compares them with the model, which stays as it was.
	 *
	 * @param model the model
	 * @param base  the knowledge base. It is emptied, and keeps what was read; if the model had findings, call {@link #complete(KnowledgeBase)} or fill
	 *              it again from the model before the next use
	 * @param file  the file, or null for a knowledge base that isn't in a file
	 * @return what was read; call {@link #apply(Choice)} to load it
	 * @throws FindingsFile.UnreadableException if the file stops making sense
	 * @throws UBIOException                    if it can't be read
	 */
	public static FindingsLoad read(MultiEntityBayesianNetwork model, KnowledgeBase base, File file) throws UBIOException {
		FindingsLoad load = new FindingsLoad(model);
		FindingsFile source = file == null ? null : base.readFindings(file);
		load.source = source;
		if (source != null) {
			refuseSharedNames(model, source, true); // here too: a knowledge base may not know the model
			load.check(source);
		}
		load.before = new Content(model);
		try {
			model.addProperty(PREVIEW_PROPERTY, Boolean.TRUE);
			load.read(base, file, source);
			load.after = new Content(model);
		} finally {
			load.before.putBack(); // also when it stopped halfway
			model.removeProperty(PREVIEW_PROPERTY);
		}
		return load;
	}

	/**
	 * Finds the findings for which a file has more than one value. A knowledge base keeps one of them without a word (#3873).
	 *
	 * @param source   the file, as {@link KnowledgeBase#readFindings(File)} gave it
	 * @param findings the findings of a model, with one for each node and entities
	 * @return those with several values in the file, in the order given; each with these values, in the file's order and each once
	 */
	public static Map<RandomVariableFinding, List<String>> severalValues(FindingsFile source, Collection<RandomVariableFinding> findings) {
		Map<String, ResidentNode> nodes = new HashMap<String, ResidentNode>();
		for (RandomVariableFinding finding : findings) {
			nodes.put(key(finding.getNode().getName()), finding.getNode());
		}
		// one pass over the lines and one over the findings: a file can have tens of thousands of each
		Map<String, List<String>> values = new HashMap<String, List<String>>();
		for (Statement statement : source.getStatements()) {
			ResidentNode node = statement.getName() == null ? null : nodes.get(key(statement.getName()));
			Statement line = node == null ? null : withNodesWords(statement, node);
			if (line == null || line.getValue() == null) {
				continue;
			}
			List<String> known = values.computeIfAbsent(key(line.getName(), line.getArguments()), any -> new ArrayList<String>(1));
			if (known.stream().noneMatch(line.getValue()::equalsIgnoreCase)) {
				known.add(line.getValue());
			}
		}
		Map<RandomVariableFinding, List<String>> several = new LinkedHashMap<RandomVariableFinding, List<String>>();
		for (RandomVariableFinding finding : findings) {
			List<String> found = values.get(key(finding));
			if (found != null && found.size() > 1) {
				several.put(finding, found);
			}
		}
		return several;
	}

	/**
	 * A property of the model, set while {@link #read(MultiEntityBayesianNetwork, KnowledgeBase, File)} takes its findings out to
	 * read a file: they aren't removed, and what is read isn't in the model. A knowledge base that follows removals looks at it (#4947).
	 */
	public static final String PREVIEW_PROPERTY = "unbbayes.prs.mebn.kb.FindingsLoad.preview";

	/**
	 * A property of the model with the findings it has after a load of what was read, as a list: the next user of the knowledge base
	 * may take them as read from it, and removes the property.
	 */
	public static final String LOADED_PROPERTY = "unbbayes.prs.mebn.kb.FindingsLoad.loaded";

	private void read(KnowledgeBase base, File file, FindingsFile source) throws UBIOException {
		List<ResidentNode> nodes = model.getDomainResidentNodes();
		for (ResidentNode node : nodes) {
			node.cleanRandomVariableFindingList(); // with them, PowerLoom would drop a line that says something else
		}
		new MEBNQueryService().fillKnowledgeBase(model, base);
		if (source == null) {
			base.loadModule(file, true);
		} else {
			loadRest(base, source);
		}
		Set<ObjectEntityInstance> declared = Collections.newSetFromMap(new IdentityHashMap<ObjectEntityInstance, Boolean>());
		declared.addAll(model.getObjectEntityContainer().getListEntityInstances());
		for (ResidentNode node : nodes) {
			try {
				base.fillFindings(node);
			} catch (RuntimeException e) {
				Debug.println(FindingsLoad.class, "Could not read the findings of " + node, e);
				unread.add(node);
			}
		}
		for (ObjectEntityInstance instance : model.getObjectEntityContainer().getListEntityInstances()) {
			if (!declared.contains(instance) && !types.containsKey(key(instance.getName()))) {
				notDeclared(instance.getName(), Collections.<Integer>emptyList());
			}
		}
		checkWhatWasRead(base, nodes);
	}

	private void loadRest(KnowledgeBase base, FindingsFile source) throws UBIOException {
		File rest = null;
		try {
			rest = File.createTempFile("unbbayes-findings-", ".tmp");
			source.write(rest, leftOut);
			base.loadModule(rest, true);
		} catch (IOException e) {
			throw new UBIOException(UBIOException.ED_CREATE_FILE, e);
		} finally {
			if (rest != null && !rest.delete()) {
				rest.deleteOnExit();
			}
		}
	}

	private static String key(String name) {
		return name.toLowerCase(Locale.ROOT); // the model and PowerLoom don't tell capitals apart
	}

	private static String key(String node, List<String> arguments) {
		return key(node + "\n" + String.join("\n", arguments));
	}

	private static List<String> argumentsOf(RandomVariableFinding finding) {
		List<String> names = new ArrayList<String>();
		for (ObjectEntityInstance argument : finding.getArguments()) {
			names.add(String.valueOf(argument == null ? null : argument.getName()));
		}
		return names;
	}

	private static String key(RandomVariableFinding finding) {
		return key(finding.getNode().getName(), argumentsOf(finding));
	}

	// the file against the model

	private void check(FindingsFile source) {
		Map<String, ObjectEntity> labels = new LinkedHashMap<String, ObjectEntity>();
		for (ObjectEntity type : model.getObjectEntityContainer().getListEntity()) {
			labels.put(key(type.getType().getName()), type);
			for (ObjectEntityInstance instance : type.getInstanceList()) {
				typesOf(instance.getName()).add(type);
			}
		}
		Map<String, ResidentNode> nodes = new LinkedHashMap<String, ResidentNode>();
		for (ResidentNode node : model.getDomainResidentNodes()) {
			nodes.put(key(node.getName()), node);
		}
		// the entities first: a line can use one that a later line declares
		List<Statement> observations = new ArrayList<Statement>();
		for (Statement statement : source.getStatements()) {
			if (statement.getName() == null) {
				continue;
			}
			if (statement.isVariable()) {
				leaveOut(problem(Reason.VARIABLE, statement, String.valueOf(statement.getLine())), statement);
				continue;
			}
			ObjectEntity type = labels.get(key(statement.getName()));
			if (type == null || nodes.containsKey(key(statement.getName()))) {
				observations.add(statement);
			} else if (statement.getArguments().size() == 1 && "true".equals(statement.getValue())) {
				declare(statement, type);
			}
		}
		Map<String, List<Statement>> usable = new LinkedHashMap<String, List<Statement>>();
		for (Statement statement : observations) {
			ResidentNode node = nodes.get(key(statement.getName()));
			Statement read = node == null ? statement : withNodesWords(statement, node);
			Problem problem = problemOf(read, node);
			if (problem != null) {
				leaveOut(problem, statement);
			} else {
				usable.computeIfAbsent(key(read.getName(), read.getArguments()), k -> new ArrayList<Statement>()).add(read);
				if (read != statement) {
					originals.put(read, statement);
				}
			}
		}
		for (Map.Entry<String, List<Statement>> one : usable.entrySet()) {
			List<Statement> lines = one.getValue();
			Statement first = lines.get(0);
			if (lines.stream().anyMatch(line -> !line.getValue().equalsIgnoreCase(first.getValue()))) {
				List<Integer> numbers = new ArrayList<Integer>();
				for (Statement line : lines) {
					numbers.add(line.getLine());
					leftOut.add(originals.getOrDefault(line, line));
				}
				problems.add(new Problem(Reason.TWO_VALUES, numbers, withoutValue(first)));
			} else {
				expected.put(one.getKey(), lines);
				useEntities(first, nodes.get(key(first.getName())));
			}
		}
	}

	/** The file's statement for one that was put in the node's words. */
	private final Map<Statement, Statement> originals = new IdentityHashMap<Statement, Statement>();

	private Set<ObjectEntity> typesOf(String entity) {
		return types.computeIfAbsent(key(entity), k -> new LinkedHashSet<ObjectEntity>());
	}

	private void leaveOut(Problem problem, Statement statement) {
		problems.add(problem);
		leftOut.add(statement);
	}

	private static Problem problem(Reason reason, Statement statement, String... details) {
		return new Problem(reason, Collections.singletonList(statement.getLine()), statement.toString(), details);
	}

	private static String withoutValue(Statement statement) {
		return statement.getName() + "(" + String.join(", ", statement.getArguments()) + ")";
	}

	private void notDeclared(String entity, List<Integer> lines) {
		problems.add(new Problem(Reason.NOT_DECLARED, lines, entity, entity));
	}

	private void declare(Statement statement, ObjectEntity type) {
		String entity = statement.getArguments().get(0);
		Set<ObjectEntity> known = typesOf(entity);
		for (ObjectEntity other : known) {
			if (!isA(other, type) && !isA(type, other)) {
				leaveOut(new Problem(Reason.WRONG_TYPE, Collections.singletonList(statement.getLine()), entity, entity, type.getName()),
						statement);
				return;
			}
		}
		known.add(type);
		declarations.add(statement);
		checkCapitals(statement, entity);
	}

	/** @return whether everything of a type is of another type too: they are the same, or it is below it */
	private boolean isA(ObjectEntity type, ObjectEntity other) {
		return model.getObjectEntityContainer().getDescendantsAndSelf(other).contains(type);
	}

	/** Gives the node its own capitals, and takes the value from the end: (STARSHIPCLASS ST1 FREIGHTER) is a function's value. */
	private static Statement withNodesWords(Statement statement, ResidentNode node) {
		List<String> arguments = statement.getArguments();
		String value = statement.getValue();
		int wanted = node.getArgumentList().size();
		boolean number = NumberFindings.isNumber(node);
		if ((number || node.getTypeOfStates() != IResidentNode.BOOLEAN_RV_STATES) && "true".equals(value) && arguments.size() == wanted + 1) {
			value = arguments.get(wanted);
			arguments = arguments.subList(0, wanted);
		}
		if (number && NumberEntity.read(value) != null) {
			value = NumberEntity.read(value).getName(); // 28.40 is 28.4, so two such lines don't contradict each other
		}
		return new Statement(statement.getLine(), node.getName(), arguments, value);
	}

	/** @return why a line can't be used; null if it can */
	private Problem problemOf(Statement statement, ResidentNode node) {
		if (node == null) {
			return problem(Reason.NO_NODE, statement, statement.getName());
		}
		List<String> arguments = statement.getArguments();
		int wanted = node.getArgumentList().size();
		if (arguments.size() != wanted) {
			return problem(Reason.ARGUMENTS, statement, node.getName(), String.valueOf(wanted), String.valueOf(arguments.size()));
		}
		for (int i = 0; i < wanted; i++) {
			ObjectEntity type = typeOfArgument(node, i);
			if (!fits(arguments.get(i), type)) {
				return problem(Reason.WRONG_TYPE, statement, arguments.get(i), type.getName());
			}
		}
		String value = statement.getValue();
		if (NumberFindings.isNumber(node)) {
			NumberEntity number = NumberEntity.read(value);
			return number == null ? problem(Reason.NOT_A_NUMBER, statement)
					: NumberFindings.fits(node, number.getValue()) ? null : problem(Reason.NOT_IN_TYPE, statement, NumberFindings.typeOf(node));
		}
		ObjectEntity type = typeOfValue(node);
		if (type != null) {
			return fits(value, type) ? null : problem(Reason.WRONG_TYPE, statement, value, type.getName());
		}
		boolean absurd = new BooleanStatesEntityContainer().getAbsurdStateEntity().getName().equalsIgnoreCase(value);
		return absurd || node.getPossibleValueByName(value) == null ? problem(Reason.NOT_A_STATE, statement) : null;
	}

	private ObjectEntity typeOfArgument(ResidentNode node, int index) {
		return typeOfArgument(model.getObjectEntityContainer(), node, index);
	}

	private static ObjectEntity typeOfArgument(ObjectEntityContainer entities, ResidentNode node, int index) {
		OrdinaryVariable variable = node.getOrdinaryVariableByIndex(index);
		return variable == null ? null : entities.getObjectEntityByType(variable.getValueType());
	}

	/** @return the type whose entities are the node's values; null if it has states */
	private static ObjectEntity typeOfValue(ResidentNode node) {
		if (node.getTypeOfStates() != IResidentNode.OBJECT_ENTITY || node.getPossibleValueLinkList().isEmpty()) { // a number has none
			return null;
		}
		Entity state = node.getPossibleValueLinkList().get(0).getState();
		return state instanceof ObjectEntity ? (ObjectEntity) state : null;
	}

	/** @return whether an entity is of a type, or nothing says what it is */
	private boolean fits(String entity, ObjectEntity type) {
		Set<ObjectEntity> known = types.get(key(entity));
		return type == null || known == null || known.isEmpty() || known.stream().anyMatch(one -> isA(one, type));
	}

	/** Remembers the entities of a line that is loaded; one that nothing declares is said, because it is often a typing error. */
	private void useEntities(Statement statement, ResidentNode node) {
		for (int i = 0; i < statement.getArguments().size(); i++) {
			useEntity(statement, statement.getArguments().get(i), typeOfArgument(node, i));
		}
		ObjectEntity type = typeOfValue(node);
		if (type != null) {
			useEntity(statement, statement.getValue(), type);
		}
	}

	/** Says so if the file has two entities that are one in the model, which doesn't tell capitals apart (#3498). */
	private void checkCapitals(Statement statement, String entity) {
		String first = namesInFile.putIfAbsent(key(entity), entity);
		if (first == null && !canBeAsked(entity)) {
			problems.add(new Problem(Reason.CANT_BE_ASKED, Collections.singletonList(statement.getLine()), entity, entity));
		}
		if (first != null && !source.isSameEntity(first, entity) && saidSameName.add(key(entity))) {
			problems.add(new Problem(Reason.SAME_NAME, Collections.singletonList(statement.getLine()), entity, first, entity));
		}
	}

	private void useEntity(Statement statement, String entity, ObjectEntity type) {
		if (type != null) {
			checkCapitals(statement, entity);
		}
		if (type != null && typesOf(entity).isEmpty()) {
			typesOf(entity).add(type);
			notDeclared(entity, Collections.singletonList(statement.getLine()));
		}
	}

	// what the knowledge base made of it, against the file and against the model

	/** Says why the knowledge base has nothing of a line: a name that it refuses, its value, or an unknown reason (#3264). */
	private Problem refused(KnowledgeBase base, Statement line, String observation, List<String> entities, String value) {
		List<Integer> lines = Collections.singletonList(line.getLine());
		for (String entity : entities) {
			if (base.refuses(entity)) {
				return new Problem(Reason.REFUSED_NAME, lines, observation, entity);
			}
		}
		return value != null && base.refuses(value) ? new Problem(Reason.REFUSED, lines, observation, value)
				: new Problem(Reason.NOT_READ, lines, observation);
	}

	private void checkWhatWasRead(KnowledgeBase base, List<ResidentNode> nodes) {
		Map<String, List<RandomVariableFinding>> read = new LinkedHashMap<String, List<RandomVariableFinding>>();
		for (ResidentNode node : nodes) {
			for (RandomVariableFinding finding : node.getRandomVariableFindingList()) {
				allRead.add(finding); // before the ones with two values are left out
				read.computeIfAbsent(key(finding), k -> new ArrayList<RandomVariableFinding>()).add(finding);
			}
		}
		// a rule, or a knowledge base without lines, can still give two values
		for (List<RandomVariableFinding> same : new ArrayList<List<RandomVariableFinding>>(read.values())) {
			RandomVariableFinding first = same.get(0);
			if (same.size() > 1) {
				first.getNode().getRandomVariableFindingList().removeAll(same);
				read.remove(key(first));
				List<Statement> lines = expected.remove(key(first));
				problems.add(new Problem(Reason.TWO_VALUES,
						lines == null ? Collections.<Integer>emptyList() : Collections.singletonList(lines.get(0).getLine()),
						first.getNode().getName() + "(" + String.join(", ", argumentsOf(first)) + ")"));
			}
		}
		for (Map.Entry<String, List<Statement>> one : expected.entrySet()) {
			Statement line = one.getValue().get(0);
			boolean lost = !read.containsKey(one.getKey());
			if (lost && unread.stream().noneMatch(node -> node.getName().equals(line.getName()))) {
				problems.add(refused(base, line, line.toString(), line.getArguments(), line.getValue()));
			}
		}
		for (Statement line : declarations) {
			String entity = line.getArguments().get(0);
			if (model.getObjectEntityContainer().getEntityInstanceByName(entity) == null) {
				problems.add(refused(base, line, entity, line.getArguments(), null));
			}
		}
		problems.sort((a, b) -> Integer.compare(firstLine(a), firstLine(b)));
		for (List<RandomVariableFinding> own : before.findings.values()) {
			Map<String, List<RandomVariableFinding>> here = new LinkedHashMap<String, List<RandomVariableFinding>>();
			for (RandomVariableFinding finding : own) {
				here.computeIfAbsent(key(finding), k -> new ArrayList<RandomVariableFinding>()).add(finding);
			}
			for (Map.Entry<String, List<RandomVariableFinding>> one : here.entrySet()) {
				List<RandomVariableFinding> found = read.get(one.getKey());
				if (found != null && one.getValue().stream().anyMatch(finding -> !sameValue(finding, found.get(0)))) {
					differences.add(new Difference(one.getValue(), found.get(0)));
				}
			}
		}
		differences.sort((a, b) -> key(a.read).compareTo(key(b.read)));
	}

	private static int firstLine(Problem problem) {
		return problem.lines.isEmpty() ? Integer.MAX_VALUE : problem.lines.get(0);
	}

	/** Uncertain evidence is a state of its own, so it is never the same as a plain value. */
	private static boolean sameValue(RandomVariableFinding one, RandomVariableFinding other) {
		return one.getState().getName().equalsIgnoreCase(other.getState().getName())
				&& one.getState().getClass() == other.getState().getClass();
	}

	/** @return the observations that have another value in the model, by node; empty if none does */
	public List<Difference> getDifferences() {
		return Collections.unmodifiableList(differences);
	}

	/** @return what isn't in the model as the file has it, by line; empty if everything is */
	public List<Problem> getProblems() {
		return Collections.unmodifiableList(problems);
	}

	/** @return the nodes whose findings couldn't be read at all */
	public List<ResidentNode> getUnread() {
		return Collections.unmodifiableList(unread);
	}

	/** @return how many observations were read and can be used, the {@link #getDifferences()} among them */
	public int countObservations() {
		return after.findings.values().stream().mapToInt(Collection::size).sum();
	}

	/** @return whether the model had findings of its own */
	public boolean hadFindings() {
		return before.findings.values().stream().anyMatch(own -> !own.isEmpty());
	}

	/**
	 * @return every observation that was read, also those that are left out, but not those that lose against the model's value with
	 *         {@link Choice#KEEP}
	 */
	public List<RandomVariableFinding> getRead(Choice choice) {
		Set<RandomVariableFinding> lost = Collections.newSetFromMap(new IdentityHashMap<RandomVariableFinding, Boolean>());
		if (choice == Choice.KEEP) {
			differences.forEach(difference -> lost.add(difference.read));
		}
		return allRead.stream().filter(finding -> !lost.contains(finding)).collect(Collectors.toList());
	}

	/** @return the model's observations that {@link #apply(Choice)} replaces with the file's */
	public List<RandomVariableFinding> getReplaced(Choice choice) {
		List<RandomVariableFinding> replaced = new ArrayList<RandomVariableFinding>();
		if (choice == Choice.REPLACE) {
			differences.forEach(difference -> replaced.addAll(difference.here));
		}
		return replaced;
	}

	/**
	 * Puts the entities and the observations that were read into the model.
	 *
	 * @param choice which values win; null only if there are no {@link #getDifferences()}
	 * @throws IllegalArgumentException if there are differences and no choice: it is never made in silence
	 */
	public void apply(Choice choice) {
		if (choice == null && !differences.isEmpty()) {
			throw new IllegalArgumentException("Say which values win: " + differences);
		}
		after.putBack();
		Set<RandomVariableFinding> lost = Collections.newSetFromMap(new IdentityHashMap<RandomVariableFinding, Boolean>());
		for (Difference difference : differences) {
			if (choice == Choice.KEEP) {
				lost.add(difference.read);
			} else {
				lost.addAll(difference.here);
			}
		}
		for (Map.Entry<ResidentNode, List<RandomVariableFinding>> one : before.findings.entrySet()) {
			List<RandomVariableFinding> all = new ArrayList<RandomVariableFinding>(one.getValue());
			Set<String> here = new HashSet<String>();
			for (RandomVariableFinding finding : all) {
				here.add(key(finding));
			}
			all.removeIf(lost::contains);
			for (RandomVariableFinding finding : after.findings.get(one.getKey())) {
				boolean replaces = differences.stream().anyMatch(difference -> difference.read == finding);
				if (!lost.contains(finding) && (replaces || !here.contains(key(finding)))) { // else it is here already
					all.add(finding);
				}
			}
			one.getKey().getRandomVariableFindingList().clear();
			one.getKey().getRandomVariableFindingList().addAll(all);
		}
	}

	/**
	 * After {@link #apply(Choice)}, gives the knowledge base the findings that the model had before, and the model what the rules of
	 * the file conclude from them. The context nodes ask the knowledge base, so a finding that is only on its node doesn't count there.
	 * <p>
	 * Only for a load without {@link #getDifferences()}: the knowledge base has the values that were read, and can't have others too.
	 * The caller holds the engine. {@link #getProblems()} and {@link #getUnread()} can have more after it.
	 *
	 * @param base the knowledge base of {@link #read(MultiEntityBayesianNetwork, KnowledgeBase, File)}, as that call left it
	 * @throws IllegalStateException if there are differences
	 */
	public void complete(KnowledgeBase base) {
		if (!differences.isEmpty()) {
			throw new IllegalStateException("The knowledge base has other values: " + differences);
		}
		boolean more = false;
		for (List<RandomVariableFinding> own : before.findings.values()) {
			for (RandomVariableFinding finding : own) {
				if (!(finding.getState() instanceof SoftEvidenceEntity)) { // as MEBNQueryService.fillKnowledgeBase
					base.insertRandomVariableFinding(finding);
					more = true;
				}
			}
		}
		if (!more) {
			return;
		}
		Set<String> said = new HashSet<String>();
		for (Problem problem : problems) {
			if (problem.reason == Reason.TWO_VALUES) {
				said.add(key(problem.observation));
			}
		}
		for (ResidentNode node : model.getDomainResidentNodes()) {
			if (!unread.contains(node)) {
				addConclusions(base, node, said);
			}
		}
	}

	/** Reads a node again, and keeps what is new and has one value. */
	private void addConclusions(KnowledgeBase base, ResidentNode node, Set<String> said) {
		List<RandomVariableFinding> known = new ArrayList<RandomVariableFinding>(node.getRandomVariableFindingList());
		try {
			base.fillFindings(node);
		} catch (RuntimeException e) {
			Debug.println(FindingsLoad.class, "Could not read the findings of " + node, e);
			unread.add(node);
		}
		Map<String, List<RandomVariableFinding>> all = new LinkedHashMap<String, List<RandomVariableFinding>>();
		for (RandomVariableFinding finding : known) {
			all.computeIfAbsent(key(finding), k -> new ArrayList<RandomVariableFinding>()).add(finding);
		}
		List<RandomVariableFinding> found = new ArrayList<RandomVariableFinding>(node.getRandomVariableFindingList());
		found.removeAll(known);
		Map<String, List<RandomVariableFinding>> conclusions = new LinkedHashMap<String, List<RandomVariableFinding>>();
		for (RandomVariableFinding finding : found) {
			List<RandomVariableFinding> here = all.get(key(finding));
			if (here == null || here.stream().noneMatch(one -> sameValue(one, finding))) {
				conclusions.computeIfAbsent(key(finding), k -> new ArrayList<RandomVariableFinding>()).add(finding);
			}
		}
		node.getRandomVariableFindingList().clear();
		node.getRandomVariableFindingList().addAll(known);
		for (Map.Entry<String, List<RandomVariableFinding>> one : conclusions.entrySet()) {
			RandomVariableFinding first = one.getValue().get(0);
			if (one.getValue().size() == 1 && !all.containsKey(one.getKey())) {
				node.getRandomVariableFindingList().add(first);
				continue;
			}
			String observation = node.getName() + "(" + String.join(", ", argumentsOf(first)) + ")";
			if (said.add(key(observation))) {
				problems.add(new Problem(Reason.TWO_VALUES, Collections.<Integer>emptyList(), observation));
			}
		}
	}
}
