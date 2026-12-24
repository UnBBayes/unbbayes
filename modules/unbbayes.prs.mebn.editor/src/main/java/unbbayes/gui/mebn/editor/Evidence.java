package unbbayes.gui.mebn.editor;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;

import unbbayes.controller.mebn.ModelController;
import unbbayes.prs.mebn.IResidentNode;
import unbbayes.prs.mebn.MFrag;
import unbbayes.prs.mebn.OrdinaryVariable;
import unbbayes.prs.mebn.RandomVariableFinding;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.entity.BooleanStatesEntityContainer;
import unbbayes.prs.mebn.entity.Entity;
import unbbayes.prs.mebn.entity.ObjectEntity;
import unbbayes.prs.mebn.entity.ObjectEntityInstance;
import unbbayes.prs.mebn.entity.StateLink;

/**
 * The observations in a model, which MEBN calls findings, as the editor's <i>Evidence</i> tab and its inspector need them
 * (#2879). It has no window.
 */
class Evidence {

	private final ModelController commands;
	private final Entities entities;
	private final Words words;

	Evidence(ModelController commands, Entities entities, Words words) {
		this.commands = commands;
		this.entities = entities;
		this.words = words;
	}

	/** @return the resident nodes, by name */
	List<ResidentNode> nodes() {
		List<ResidentNode> found = new ArrayList<ResidentNode>();
		for (MFrag mfrag : commands.getModel().getDomainMFragList()) {
			found.addAll(mfrag.getResidentNodeList());
		}
		found.sort(Comparator.comparing(ResidentNode::getName, Entities.BY_NAME));
		return found;
	}

	/** @return whether the model has this very node */
	boolean has(Object node) {
		return nodes().stream().anyMatch(one -> one == node);
	}

	/** @return how many observations the whole model has */
	int count() {
		int found = 0;
		for (ResidentNode node : nodes()) {
			found += node.getRandomVariableFindingList().size();
		}
		return found;
	}

	/** @return a node's observations, by their entities */
	List<RandomVariableFinding> of(ResidentNode node) {
		List<RandomVariableFinding> found = new ArrayList<RandomVariableFinding>(node.getRandomVariableFindingList());
		found.sort(Comparator.comparing(Evidence::about, Entities.BY_NAME));
		return found;
	}

	/** @return the entities an observation is about, such as "ST1, T0"; empty for a node without arguments */
	static String about(RandomVariableFinding observation) {
		return Arrays.stream(observation.getArguments()).map(ObjectEntityInstance::getName).collect(Collectors.joining(", "));
	}

	/** @return the entities that an argument can be */
	List<ObjectEntityInstance> entitiesFor(OrdinaryVariable argument) {
		ObjectEntity type = commands.getModel().getObjectEntityContainer().getObjectEntityByType(argument.getValueType());
		return type == null ? new ArrayList<ObjectEntityInstance>() : entities.entitiesOf(type);
	}

	/** @return what a node can be observed to be: its states without <i>absurd</i>, or the entities of its type */
	List<Entity> valuesOf(ResidentNode node) {
		List<Entity> values = new ArrayList<Entity>();
		String absurd = new BooleanStatesEntityContainer().getAbsurdStateEntity().getName();
		for (StateLink link : node.getPossibleValueLinkList()) {
			Entity state = link.getState();
			if (node.getTypeOfStates() == IResidentNode.OBJECT_ENTITY && state instanceof ObjectEntity) {
				values.addAll(entities.entitiesOf((ObjectEntity) state));
			} else if (!state.getName().equalsIgnoreCase(absurd)) {
				values.add(state);
			}
		}
		return values;
	}

	/**
	 * Adds an observation. A node has one value for the same entities, so a second one is refused.
	 *
	 * @return why not, in words; null if it was added
	 */
	String add(ResidentNode node, List<ObjectEntityInstance> arguments, Entity value) {
		for (RandomVariableFinding known : node.getRandomVariableFindingList()) {
			if (Arrays.asList(known.getArguments()).equals(arguments)) {
				return known.getArguments().length == 0 ? words.get("observedAlreadyAlone", known.getState())
						: words.get("observedAlready", about(known), known.getState());
			}
		}
		commands.addFinding(node, arguments.toArray(new ObjectEntityInstance[0]), value);
		return null;
	}

	void remove(RandomVariableFinding observation) {
		observation.getNode().getRandomVariableFindingList().removeIf(one -> one == observation);
	}
}
