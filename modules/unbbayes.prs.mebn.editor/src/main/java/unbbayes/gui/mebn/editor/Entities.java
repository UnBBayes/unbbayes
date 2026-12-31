package unbbayes.gui.mebn.editor;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;
import java.util.stream.Collectors;

import unbbayes.controller.exception.InvalidOperationException;
import unbbayes.controller.mebn.ModelController;
import unbbayes.prs.Node;
import unbbayes.prs.mebn.ContextNode;
import unbbayes.prs.mebn.MFrag;
import unbbayes.prs.mebn.OrdinaryVariable;
import unbbayes.prs.mebn.RandomVariableFinding;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.context.NodeFormulaTree;
import unbbayes.prs.mebn.entity.Entity;
import unbbayes.prs.mebn.entity.ObjectEntity;
import unbbayes.prs.mebn.entity.ObjectEntityContainer;
import unbbayes.prs.mebn.entity.ObjectEntityInstance;
import unbbayes.prs.mebn.entity.ObjectEntityInstanceOrdereable;
import unbbayes.prs.mebn.entity.Type;
import unbbayes.prs.mebn.entity.StateLink;
import unbbayes.prs.mebn.entity.exception.EntityInstanceAlreadyExistsException;
import unbbayes.prs.mebn.entity.exception.ObjectEntityHasInstancesException;
import unbbayes.prs.mebn.entity.exception.TypeAlreadyExistsException;
import unbbayes.prs.mebn.entity.exception.TypeException;
import unbbayes.prs.mebn.exception.ReservedWordException;

/**
 * The entity types of a model and their entities, as the editor's <i>Entities</i> tab and its inspector need them (#2879): what
 * there is, who uses it, and the commands. The commands of {@link ModelController} do the work. Unlike the classic editor,
 * these refuse a name that is taken instead of joining two types, and leave no observation of an entity that is gone.
 * <p>
 * It has no window and no words of its own but the reasons why a name can't be used.
 */
class Entities {

	/** ST2 comes before ST10. */
	static final Comparator<String> BY_NAME = Entities::compareNames;

	private final ModelController commands;
	private final Words words;

	Entities(ModelController commands, Words words) {
		this.commands = commands;
		this.words = words;
	}

	private ObjectEntityContainer all() {
		return commands.getModel().getObjectEntityContainer();
	}

	private static int compareNames(String one, String other) {
		int i = 0, j = 0;
		while (i < one.length() && j < other.length()) {
			int a = digits(one, i), b = digits(other, j);
			int order;
			if (a > i && b > j) { // as numbers: the longer one is greater, without the zeros before it
				String x = one.substring(i, a).replaceFirst("^0+", ""), y = other.substring(j, b).replaceFirst("^0+", "");
				order = x.length() != y.length() ? Integer.compare(x.length(), y.length()) : x.compareTo(y);
				i = a;
				j = b;
			} else {
				order = Character.compare(Character.toLowerCase(one.charAt(i++)), Character.toLowerCase(other.charAt(j++)));
			}
			if (order != 0) {
				return order;
			}
		}
		int rest = Integer.compare(one.length() - i, other.length() - j);
		return rest != 0 ? rest : one.compareTo(other);
	}

	/** @return where the digits that begin at a place end */
	private static int digits(String text, int from) {
		int end = from;
		while (end < text.length() && text.charAt(end) >= '0' && text.charAt(end) <= '9') {
			end++;
		}
		return end;
	}

	// ---- what there is ----

	/** @return the types directly below a type, or the topmost ones for null, by name */
	List<ObjectEntity> typesUnder(ObjectEntity parent) {
		List<ObjectEntity> found = all().getChildrenOfObjectEntity(parent == null ? all().getRootObjectEntity() : parent);
		List<ObjectEntity> types = found == null ? new ArrayList<ObjectEntity>() : new ArrayList<ObjectEntity>(found);
		types.sort(Comparator.comparing(ObjectEntity::getName, BY_NAME));
		return types;
	}

	/** @return the name as the knowledge base has it: the engine can write an entity in other letters (#3389) */
	String asEntered(String name) {
		for (ObjectEntityInstance entity : all().getListEntityInstances()) {
			if (entity.getName().equalsIgnoreCase(name)) {
				return entity.getName();
			}
		}
		return name;
	}

	/** @return a type's own entities: by name, or in the order of an ordered type; those without a place in it come last */
	List<ObjectEntityInstance> entitiesOf(ObjectEntity type) {
		if (type.isOrdereable()) {
			return new ArrayList<ObjectEntityInstance>(ObjectEntityInstanceOrdereable.inOrder(type));
		}
		List<ObjectEntityInstance> named = new ArrayList<ObjectEntityInstance>(type.getInstanceList());
		named.sort(Comparator.comparing(ObjectEntityInstance::getName, BY_NAME));
		return named;
	}

	/** @return the entities of a type and then those of the types below it, for a question about any of them */
	List<ObjectEntityInstance> entitiesWithin(ObjectEntity type) {
		List<ObjectEntityInstance> found = entitiesOf(type);
		for (ObjectEntity subtype : typesUnder(type)) {
			found.addAll(entitiesWithin(subtype));
		}
		return found;
	}

	/** @return the type of an argument; null if the model has none by that name */
	ObjectEntity typeFor(OrdinaryVariable argument) {
		return all().getObjectEntityByType(argument.getValueType());
	}

	/** @return the entity with this name, whatever its capitals; null for none */
	ObjectEntityInstance find(String name) {
		for (ObjectEntityInstance entity : all().getListEntityInstances()) {
			if (entity.getName().equalsIgnoreCase(name)) {
				return entity;
			}
		}
		return null;
	}

	/** @return how many entities the model has, of all types */
	int count() {
		return all().getListEntityInstances().size();
	}

	/** @return whether the model has this very type or entity */
	boolean has(Object element) {
		Collection<?> known = element instanceof ObjectEntity ? all().getListEntity() : all().getListEntityInstances();
		return known.stream().anyMatch(one -> one == element);
	}

	/** @return the type of an entity, or the type itself */
	static ObjectEntity typeOf(Object element) {
		return element instanceof ObjectEntity ? (ObjectEntity) element : ((ObjectEntityInstance) element).getInstanceOf();
	}

	/** @return a type with everything below it, in no order */
	private Set<Entity> within(Object element) {
		Set<Entity> found = Collections.newSetFromMap(new java.util.IdentityHashMap<Entity, Boolean>());
		if (element instanceof ObjectEntity) {
			for (ObjectEntity type : all().getDescendantsAndSelf((ObjectEntity) element)) {
				found.add(type);
				found.addAll(type.getInstanceList());
			}
		} else {
			found.add((Entity) element);
		}
		return found;
	}

	/** @return how many of a type's own entities and of the ones below it, or of its subtypes, are lost with it */
	int countWithin(ObjectEntity type, boolean types) {
		return (int) within(type).stream().filter(one -> one != type && one instanceof ObjectEntity == types).count();
	}

	/**
	 * @param element a type or an entity
	 * @param below   whether what uses its subtypes and entities counts too
	 * @return the nodes that use it: the resident nodes with an argument or a state of the type, the context nodes that name
	 *         it, and the variables of the type that no resident node here has as an argument
	 */
	List<Node> usersOf(Object element, boolean below) {
		Set<Entity> wanted = below ? within(element) : Collections.singleton((Entity) element);
		List<Node> users = new ArrayList<Node>();
		List<Node> contexts = new ArrayList<Node>();
		List<Node> variables = new ArrayList<Node>();
		for (MFrag mfrag : commands.getModel().getDomainMFragList()) {
			List<OrdinaryVariable> shown = new ArrayList<OrdinaryVariable>();
			for (ResidentNode node : mfrag.getResidentNodeList()) {
				boolean uses = false;
				for (OrdinaryVariable argument : node.getOrdinaryVariableList()) {
					if (argument != null && isOf(argument, wanted)) {
						uses = true;
						shown.add(argument);
					}
				}
				for (StateLink link : node.getPossibleValueLinkList()) {
					uses |= has(wanted, link.getState());
				}
				if (uses) {
					users.add(node);
				}
			}
			for (ContextNode node : mfrag.getContextNodeList()) {
				if (names(node.getFormulaTree(), wanted)) {
					contexts.add(node);
				}
			}
			for (OrdinaryVariable variable : mfrag.getOrdinaryVariableList()) {
				if (isOf(variable, wanted) && shown.stream().noneMatch(one -> one == variable)) {
					variables.add(variable);
				}
			}
		}
		users.sort(Comparator.comparing(Node::getName, BY_NAME));
		users.addAll(contexts);
		users.addAll(variables);
		return users;
	}

	private static boolean isOf(OrdinaryVariable variable, Set<Entity> wanted) {
		for (Entity one : wanted) {
			if (one instanceof ObjectEntity && one.getType() == variable.getValueType()) {
				return true;
			}
		}
		return false;
	}

	/** By identity: a state and a type with the same name aren't the same. */
	private static boolean has(Set<Entity> wanted, Object one) {
		return wanted.stream().anyMatch(other -> other == one);
	}

	/** @return whether a type is another one, or below it */
	boolean isWithin(Type type, Type other) {
		ObjectEntity above = all().getObjectEntityByType(other);
		return type == other || above != null
				&& within(above).stream().anyMatch(one -> one instanceof ObjectEntity && one.getType() == type);
	}

	/** @return whether a formula names one of some entities or states */
	static boolean names(NodeFormulaTree formula, Collection<? extends Entity> states) {
		Set<Entity> wanted = Collections.newSetFromMap(new java.util.IdentityHashMap<Entity, Boolean>());
		wanted.addAll(states);
		return names(formula, wanted);
	}

	private static boolean names(NodeFormulaTree formula, Set<Entity> wanted) {
		return formula != null && (has(wanted, formula.getNodeVariable())
				|| formula.getChildren() != null && formula.getChildren().stream().anyMatch(child -> names(child, wanted)));
	}

	/** @return how many observations name an entity, or any entity of a type and its subtypes */
	int observationsOf(Object element) {
		Predicate<RandomVariableFinding> about = about(within(element));
		int found = 0;
		for (ResidentNode node : residents()) {
			found += node.getRandomVariableFindingList().stream().filter(about).count();
		}
		return found;
	}

	private static Predicate<RandomVariableFinding> about(Set<Entity> entities) {
		return finding -> {
			Entity state = finding.getState();
			boolean about = has(entities, state);
			if (state instanceof UncertainEvidence) {
				about = entities.stream().anyMatch(((UncertainEvidence) state)::names);
			}
			for (ObjectEntityInstance argument : finding.getArguments()) {
				about |= has(entities, argument);
			}
			return about;
		};
	}

	private List<ResidentNode> residents() {
		List<ResidentNode> found = new ArrayList<ResidentNode>();
		for (MFrag mfrag : commands.getModel().getDomainMFragList()) {
			found.addAll(mfrag.getResidentNodeList());
		}
		return found;
	}

	// ---- the commands ----

	/** @param parent the type it goes under, or null. @return a new type with a name that nothing has */
	ObjectEntity addType(ObjectEntity parent) {
		try {
			return commands.createObjectEntity(parent);
		} catch (TypeException e) {
			throw new IllegalStateException(e); // its name was free
		}
	}

	/** Adds an entity, to an ordered type as the last one. @return why not, in words; null if it was added */
	String addEntity(ObjectEntity type, String name) {
		String problem = problem(name, null);
		if (problem != null) {
			return problem;
		}
		try {
			if (type.isOrdereable()) {
				List<ObjectEntityInstance> entities = entitiesOf(type);
				commands.createOrderableEntityInstance(type, name, entities.isEmpty() ? null
						: (ObjectEntityInstanceOrdereable) entities.get(entities.size() - 1));
			} else {
				commands.createEntityInstance(type, name);
			}
			return null;
		} catch (ReservedWordException e) {
			return words.get("nameReserved", name);
		} catch (EntityInstanceAlreadyExistsException | InvalidOperationException e) {
			throw new IllegalStateException(e); // both were just checked
		}
	}

	/** Renames a type or an entity. @return why not, in words; null if it has the name now */
	String rename(Entity element, String name) {
		String problem = problem(name, element);
		if (problem != null) {
			return problem;
		}
		try {
			if (element instanceof ObjectEntity) {
				commands.renameObjectEntity((ObjectEntity) element, name);
				for (MFrag mfrag : commands.getModel().getDomainMFragList()) {
					for (OrdinaryVariable variable : mfrag.getOrdinaryVariableList()) {
						if (variable.getValueType() == element.getType()) {
							variable.updateLabel(); // the canvas draws it: isA(s, Starship)
						}
					}
				}
			} else {
				commands.renameEntityInstance((ObjectEntityInstance) element, name);
			}
			return null;
		} catch (ReservedWordException e) {
			return words.get("nameReserved", name);
		} catch (TypeAlreadyExistsException | EntityInstanceAlreadyExistsException e) {
			return words.get("nameTaken", name);
		}
	}

	/** @param element what gets the name; null for something new. @return why it can't have it, but for reserved words */
	private String problem(String name, Entity element) {
		String problem = Names.problem(name, words);
		if (problem != null) {
			return problem;
		}
		ObjectEntityInstance entity = all().getEntityInstanceByName(name); // in small or capital letters: PowerLoom sees no difference
		boolean own = entity != null && entity == element;
		boolean taken = entity != null && !own || !own && commands.getModel().getNamesUsed().contains(name)
				|| all().getObjectEntityByName(name) != null || all().getTypeContainer().getType(name + "_label") != null;
		for (ObjectEntity type : all().getListEntity()) { // PowerLoom would give each the other's entities; its own capitals may change
			taken |= type != element && type.getName().equalsIgnoreCase(name);
		}
		if (entity != null && !own) {
			return words.get("nameOfEntity", name, entity.getInstanceOf().getName());
		}
		return taken ? words.get("nameTaken", name) : null;
	}

	/** Gives a type an order, or takes it away. It must have no entities. */
	void setOrdered(ObjectEntity type, boolean ordered) {
		try {
			type.setOrdereable(ordered);
		} catch (ObjectEntityHasInstancesException e) {
			throw new IllegalStateException(e);
		}
	}

	/** Moves an entity of an ordered type one place up or down. At the end it stays. */
	void move(ObjectEntityInstance entity, boolean up) {
		if (up) {
			ObjectEntityInstanceOrdereable.upEntityInstance((ObjectEntityInstanceOrdereable) entity);
		} else {
			ObjectEntityInstanceOrdereable.downEntityInstance((ObjectEntityInstanceOrdereable) entity);
		}
	}

	/**
	 * Deletes an entity, or a type with its subtypes and entities. The observations about them go too: they would name something
	 * that isn't there. Nothing in the model may use it; see {@link #usersOf}.
	 */
	void delete(Entity element) {
		Set<Entity> gone = within(element);
		Predicate<RandomVariableFinding> about = about(gone);
		for (ResidentNode node : residents()) {
			node.getRandomVariableFindingList().stream().filter(about).collect(Collectors.toList()).forEach(commands::removeFinding);
		}
		for (Entity one : gone) {
			if (one instanceof ObjectEntityInstanceOrdereable) {
				commands.removeOrderableEntityInstance((ObjectEntityInstanceOrdereable) one);
			} else if (one instanceof ObjectEntityInstance) {
				commands.removeEntityInstance((ObjectEntityInstance) one);
			}
		}
		if (element instanceof ObjectEntity) {
			try {
				commands.removeObjectEntity((ObjectEntity) element);
			} catch (Exception e) {
				throw new IllegalStateException(e);
			}
		}
	}
}
