package unbbayes.prs.mebn.compiler.lpd;

import java.text.MessageFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

import unbbayes.io.mebn.SaverPrOwlIO;
import unbbayes.prs.mebn.IResidentNode;
import unbbayes.prs.mebn.InputNode;
import unbbayes.prs.mebn.MFrag;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.MultiEntityNode;
import unbbayes.prs.mebn.NodeNumber;
import unbbayes.prs.mebn.OrdinaryVariable;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.ResidentNodePointer;
import unbbayes.prs.mebn.entity.Entity;
import unbbayes.prs.mebn.entity.ObjectEntity;
import unbbayes.prs.mebn.entity.ObjectEntityInstance;

/**
 * What {@link Lpd2Checker} knows of the node that a script belongs to (#3163): its type, its parents, and the variables and types it can
 * use. It is a copy, so the checker can't change the model.
 */
public final class Lpd2Model {

	/** What a value is: a number, an entity of a type, or one of the states of a node. */
	public static final class ValueType {
		/** any number, such as the value of a formula */
		public static final ValueType NUMBER = new ValueType(null, Collections.<String>emptyList(), Collections.<String>emptySet());

		/** the type of a node that stands for a number; null for states, entities and {@link #NUMBER}, so also for a node whose type isn't known */
		public final NodeNumber number;

		/** the entity type; null for a number or states */
		public final String entity;
		/** the states, or the entities of the type that the model has, in the model's order; empty for a number */
		public final List<String> values;
		/** the entity type with the types below it */
		private final Set<String> kinds;

		private ValueType(String entity, Collection<String> values, Set<String> kinds) {
			this(entity, values, kinds, null);
		}

		private ValueType(String entity, Collection<String> values, Set<String> kinds, NodeNumber number) {
			this.number = number;
			this.entity = entity;
			this.values = Collections.unmodifiableList(new ArrayList<String>(values));
			this.kinds = kinds;
		}

		/** @return the type of a node that stands for a number */
		public static ValueType number(NodeNumber number) {
			return new ValueType(null, Collections.<String>emptyList(), Collections.<String>emptySet(), number);
		}

		/** @return the type of a node with these states */
		public static ValueType states(String... states) {
			return new ValueType(null, Arrays.asList(states), Collections.<String>emptySet());
		}

		/** @return an entity type without types below it */
		public static ValueType entity(String type, String... entities) {
			return new ValueType(type, Arrays.asList(entities), Collections.singleton(type));
		}

		/** @return whether it is a number */
		public boolean isNumber() {
			return this == NUMBER || number != null;
		}

		/** @return whether it has the states {@code true} and {@code false}; it may have {@code absurd} too */
		public boolean isBoolean() {
			return entity == null && values.contains("true") && values.contains("false");
		}

		/** @return whether every entity of the other type is one of this type */
		boolean includes(ValueType other) {
			return other != null && kinds.contains(other.entity);
		}

		/** @return whether values of the two types can be equal: both numbers, one entity type within the other, or a state in common */
		boolean canEqual(ValueType other) {
			if (isNumber() || other.isNumber() || entity == null != (other.entity == null)) {
				return isNumber() && other.isNumber();
			}
			return entity != null ? kinds.contains(other.entity) || other.kinds.contains(entity)
					: !Collections.disjoint(values, other.values);
		}
	}

	/** A parent, with the variables that its MFrag writes as its arguments. */
	public static final class Parent {
		/** its name, without the MFrag's prefix */
		public final String name;
		/** what it can be */
		public final ValueType type;
		/** its arguments, in order; a variable can be there twice */
		public final List<String> arguments;
		/** the edges of each {@code bins { ... }} in its own script; empty if it has none */
		final List<List<Double>> bins;
		/** whether it is the node that has the script, at an earlier time */
		final boolean itself;

		/** @param arguments the names of its arguments, which are variables of the MFrag */
		public Parent(String name, ValueType type, List<String> arguments) {
			this(name, type, arguments, Collections.<List<Double>>emptyList(), false);
		}

		/**
		 * @param bins   the edges of each {@code bins { ... }} in its own script
		 * @param itself whether it is the node that has the script
		 */
		Parent(String name, ValueType type, List<String> arguments, List<List<Double>> bins, boolean itself) {
			this.itself = itself;
			this.bins = bins;
			this.name = name;
			this.type = type;
			this.arguments = Collections.unmodifiableList(new ArrayList<String>(arguments));
		}

		/** @return the parent as a script writes it */
		@Override
		public String toString() {
			List<String> names = new ArrayList<String>();
			for (String argument : arguments) {
				names.add(Lpd2Formatter.name(argument));
			}
			return Lpd2Formatter.name(name) + "(" + String.join(", ", names) + ")";
		}
	}

	/** the node's name */
	public final String name;
	/** what it can be */
	public final ValueType type;
	/** the node's own arguments, which have one value in the whole script */
	public final Map<String, ValueType> arguments;
	/** all the variables of the MFrag */
	public final Map<String, ValueType> variables;
	/** the entity types of the model */
	public final Map<String, ValueType> entityTypes;
	/** the parents; two can have the same name and other arguments */
	public final List<Parent> parents;
	/** the names of the model's nodes and MFrags, with what each is: a key of the compiler's texts */
	private final Map<String, String> others;

	/** @param variables all the variables of the MFrag; the names in {@code arguments} are among them */
	public Lpd2Model(String name, ValueType type, Collection<String> arguments, Map<String, ValueType> variables,
			Collection<ValueType> entityTypes, Collection<Parent> parents) {
		this(name, type, arguments, variables, entityTypes, parents, Collections.<String, String>emptyMap());
	}

	private Lpd2Model(String name, ValueType type, Collection<String> arguments, Map<String, ValueType> variables,
			Collection<ValueType> entityTypes, Collection<Parent> parents, Map<String, String> others) {
		this.others = others;
		this.name = name;
		this.type = type;
		this.variables = Collections.unmodifiableMap(new LinkedHashMap<String, ValueType>(variables));
		Map<String, ValueType> own = new LinkedHashMap<String, ValueType>(variables);
		own.keySet().retainAll(arguments);
		this.arguments = Collections.unmodifiableMap(own);
		Map<String, ValueType> types = new LinkedHashMap<String, ValueType>();
		for (ValueType each : entityTypes) {
			types.put(each.entity, each);
		}
		this.entityTypes = Collections.unmodifiableMap(types);
		this.parents = Collections.unmodifiableList(new ArrayList<Parent>(parents));
	}

	/** @return the model as the scripts of this node see it */
	public static Lpd2Model of(ResidentNode node) {
		MultiEntityBayesianNetwork mebn = node.getMFrag().getMultiEntityBayesianNetwork();
		List<ValueType> types = new ArrayList<ValueType>();
		for (ObjectEntity each : mebn.getObjectEntityContainer().getListEntity()) {
			types.add(entityType(mebn, each));
		}
		List<Parent> parents = new ArrayList<Parent>();
		for (ResidentNode parent : node.getResidentNodeFatherList()) {
			if (parent != null) {
				parents.add(parent(mebn, parent, parent, parent == node));
			}
		}
		for (InputNode input : node.getParentInputNodesList()) {
			ResidentNodePointer pointer = input == null ? null : input.getResidentNodePointer();
			if (pointer != null && pointer.getResidentNode() != null) {
				parents.add(parent(mebn, pointer.getResidentNode(), input, pointer.getResidentNode() == node));
			}
		}
		return new Lpd2Model(withoutPrefix(node.getName()), typeOf(mebn, node), variables(mebn, node.getOrdinaryVariableList()).keySet(),
				variables(mebn, node.getMFrag().getOrdinaryVariableList()), types, parents, others(mebn));
	}

	private static Map<String, String> others(MultiEntityBayesianNetwork mebn) {
		Map<String, String> out = new LinkedHashMap<String, String>();
		for (MFrag mfrag : mebn.getDomainMFragList()) {
			out.put(mfrag.getName(), "AnMFrag");
			for (ResidentNode resident : mfrag.getResidentNodeList()) {
				out.put(withoutPrefix(resident.getName()), "ANode");
			}
		}
		return out;
	}

	/**
	 * @param name a name that is not an entity of the type where it is written
	 * @return what else in the model has the name, in the user's language: an entity of another type, an entity type, a node or an MFrag;
	 *         null if nothing has
	 */
	String whatIs(String name) {
		ValueType closest = null; // the types above it have the entity too
		for (ValueType each : entityTypes.values()) {
			if (each.values.contains(name) && (closest == null || each.kinds.size() < closest.kinds.size())) {
				closest = each;
			}
		}
		if (closest != null) {
			return MessageFormat.format(LpdDiagnostic.text("AnEntityOf"), closest.entity);
		}
		String key = entityTypes.containsKey(name) ? "ATypeOfEntity" : others.get(name);
		return key == null ? null : LpdDiagnostic.text(key);
	}

	private static Parent parent(MultiEntityBayesianNetwork mebn, ResidentNode node, MultiEntityNode use, boolean itself) {
		List<String> arguments = new ArrayList<String>();
		for (OrdinaryVariable variable : use.getOrdinaryVariablesInArgument()) {
			if (variable != null) {
				arguments.add(variable.getName());
			}
		}
		return new Parent(withoutPrefix(node.getName()), typeOf(mebn, node), arguments,
				node.getNumber() == null ? Collections.<List<Double>>emptyList() : bins(node.getTableFunction()), itself);
	}

	/** @return the edges of each {@code bins} in a script; empty if it has none or can't be read */
	static List<List<Double>> bins(String script) {
		List<List<Double>> bins = new ArrayList<List<Double>>();
		Lpd2Tree.Script tree = Lpd2Parser.isLpd2(script) ? Lpd2Parser.parse(script).getScript() : null;
		if (tree != null) {
			addBins(tree.body, bins);
		}
		return bins;
	}

	/** Adds the edges of each {@code bins} in a part of a script. */
	static void addBins(LpdTree.Body body, List<List<Double>> bins) {
		if (body instanceof Lpd2Tree.Block) {
			addBins(((Lpd2Tree.Block) body).distribution, bins);
		} else if (body instanceof Lpd2Tree.Case) {
			for (Lpd2Tree.Arm arm : ((Lpd2Tree.Case) body).arms) {
				addBins(arm.body, bins);
			}
			addBins(((Lpd2Tree.Case) body).otherwise, bins);
		} else if (body instanceof Lpd2Tree.Bins) {
			List<Double> edges = new ArrayList<Double>();
			for (Lpd2Tree.Bin bin : ((Lpd2Tree.Bins) body).bins) {
				if (edges.isEmpty()) {
					edges.add(Lpd2Checker.limit(bin.low));
				}
				edges.add(Lpd2Checker.limit(bin.high));
			}
			bins.add(edges);
		}
	}

	private static Map<String, ValueType> variables(MultiEntityBayesianNetwork mebn, List<OrdinaryVariable> variables) {
		Map<String, ValueType> out = new LinkedHashMap<String, ValueType>();
		for (OrdinaryVariable variable : variables) {
			if (variable != null) {
				ObjectEntity type = variable.getValueType() == null ? null
						: mebn.getObjectEntityContainer().getObjectEntityByType(variable.getValueType());
				out.put(variable.getName(), type == null ? null : entityType(mebn, type)); // null: the model doesn't say
			}
		}
		return out;
	}

	private static ValueType typeOf(MultiEntityBayesianNetwork mebn, ResidentNode node) {
		if (node.getNumber() != null) {
			return ValueType.number(node.getNumber());
		}
		if (node.isNumberWithoutType()) {
			return ValueType.NUMBER; // only the .owl file was opened, so nobody knows its limits
		}
		if (node.getTypeOfStates() == IResidentNode.OBJECT_ENTITY) {
			for (Entity value : node.getPossibleValueList()) {
				if (value instanceof ObjectEntity) {
					return entityType(mebn, (ObjectEntity) value);
				}
			}
		}
		List<String> states = new ArrayList<String>();
		for (Entity value : node.getPossibleValueListIncludingEntityInstances()) {
			states.add(value.getName());
		}
		return ValueType.states(states.toArray(new String[0]));
	}

	private static ValueType entityType(MultiEntityBayesianNetwork mebn, ObjectEntity type) {
		Set<String> kinds = new LinkedHashSet<String>();
		Set<String> entities = new TreeSet<String>(); // the entities have no order of their own, and a message lists them
		for (ObjectEntity each : mebn.getObjectEntityContainer().getDescendantsAndSelf(type)) {
			kinds.add(each.getName());
			for (ObjectEntityInstance instance : each.getInstanceList()) {
				entities.add(instance.getInstanceName());
			}
		}
		return new ValueType(type.getName(), entities, kinds);
	}

	/** @return the name of a node without its MFrag */
	static String withoutPrefix(String name) {
		int at = name.lastIndexOf(SaverPrOwlIO.SCOPE_SEPARATOR);
		return at < 0 ? name : name.substring(at + SaverPrOwlIO.SCOPE_SEPARATOR.length());
	}
}
