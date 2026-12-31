package unbbayes.gui.mebn.editor;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;

import unbbayes.controller.mebn.ModelController;
import unbbayes.prs.bn.ILikelihoodExtractor;
import unbbayes.prs.bn.JeffreyRuleLikelihoodExtractor;
import unbbayes.prs.bn.LikelihoodExtractor;
import unbbayes.prs.mebn.IResidentNode;
import unbbayes.prs.mebn.MFrag;
import unbbayes.prs.mebn.OrdinaryVariable;
import unbbayes.prs.mebn.RandomVariableFinding;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.entity.BooleanStatesEntityContainer;
import unbbayes.prs.mebn.entity.Entity;
import unbbayes.prs.mebn.entity.NumberEntity;
import unbbayes.prs.mebn.entity.ObjectEntity;
import unbbayes.prs.mebn.entity.ObjectEntityInstance;
import unbbayes.prs.mebn.entity.SoftEvidenceEntity;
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

	/** @return what reads a number that was typed */
	NumberEdits getNumbers() {
		return new NumberEdits(commands, words);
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

	/** @return how many observations are uncertain (#3319). A knowledge base doesn't get them, so a file doesn't either */
	int countUncertain() {
		int found = 0;
		for (ResidentNode node : nodes()) {
			found += node.getRandomVariableFindingList().stream().filter(Evidence::isUncertain).count();
		}
		return found;
	}

	/** @return whether an observation has numbers instead of one value. The classic editor can have added it */
	static boolean isUncertain(RandomVariableFinding observation) {
		return observation.getState() instanceof SoftEvidenceEntity;
	}

	/** @return the value of an observation: a state, an entity, a number with its unit, or "uncertain" */
	String valueOf(RandomVariableFinding observation) {
		return valueOf(observation, words);
	}

	static String valueOf(RandomVariableFinding observation, Words words) {
		Entity value = observation.getState();
		if (value instanceof NumberEntity) {
			double number = ((NumberEntity) value).getValue();
			ResidentNode node = observation.getNode();
			return node.getNumber() == null ? words.decimal(number) : NumberEdits.withUnit(number, node.getNumber().getType(), words);
		}
		return isUncertain(observation) ? words.get("uncertain") : value.toString();
	}

	/** @return whether the model has a node that is a number */
	boolean hasNumber() {
		return nodes().stream().anyMatch(NodeEdits::isNumber);
	}

	/**
	 * What to do for a reading of a number that can be wrong, as a number can't have uncertain evidence. The example is the model's own, and
	 * one about this node if there is one.
	 *
	 * @return the advice, or null on a node that is such a reading already: it depends on a number, and no number depends on it
	 */
	String adviceForReadings(ResidentNode node) {
		ResidentNode reading = null, read = null;
		boolean isReading = false;
		for (ResidentNode child : nodes()) {
			for (ResidentNode parent : NodeEdits.isNumber(child) ? nodes() : new ArrayList<ResidentNode>()) {
				if (parent != child && NodeEdits.isNumber(parent) && NodeEdits.isChild(child, parent)) {
					isReading |= child == node;
					if (reading == null || parent == node) { // best an example that is about this node
						reading = child;
						read = parent;
					}
				}
			}
		}
		if (isReading && read != node) {
			return null;
		}
		return reading == null ? words.get("numberReading") : words.get("numberReadingAs", reading.getName(), read.getName());
	}

	/**
	 * @param uncertain the key of the sentence for an uncertain observation
	 * @param plain     the key of the one for a plain observation
	 * @return the sentence with the observation in it, such as "Added StarshipClass(ST3) = Cruiser."
	 */
	String say(RandomVariableFinding observation, String uncertain, String plain) {
		String about = about(observation), node = observation.getNode().getName() + (about.isEmpty() ? "" : "(" + about + ")");
		if (isUncertain(observation)) {
			return words.get(uncertain, node);
		}
		// by name: an entity writes its type after it, as in "Ana (Patient)"
		return words.get(plain, node + " = "
				+ (observation.getState() instanceof NumberEntity ? valueOf(observation) : observation.getState().getName()));
	}

	/** @return the numbers of an uncertain observation and what they say, such as "How probable each state should be in the answer: Cruiser 20%, Frigate 80%" */
	String numbersOf(RandomVariableFinding observation) {
		List<String> numbers = new ArrayList<String>();
		if (observation.getState() instanceof UncertainEvidence) {
			((UncertainEvidence) observation.getState()).getPercents()
					.forEach((value, percent) -> numbers.add(value.getName() + " " + words.percent(percent)));
		} else {
			// from the classic editor: the numbers go with the states by their place, and need not be percentages
			List<Entity> states = observation.getNode().getPossibleValueListIncludingEntityInstances();
			List<Float> typed = ((SoftEvidenceEntity) observation.getState()).getSoftEvidence();
			for (int i = 0; i < Math.min(states.size(), typed.size()); i++) {
				numbers.add(states.get(i).getName() + " " + typed.get(i));
			}
		}
		String all = String.join(", ", numbers), says = kindOf((SoftEvidenceEntity) observation.getState());
		return says == null ? all : says + ": " + all;
	}

	/** @return which of the form's two choices the numbers belong to; null for a way of a plug-in that the form doesn't have */
	private String kindOf(SoftEvidenceEntity evidence) {
		ILikelihoodExtractor way = evidence.getLikelihoodExtractor();
		return way instanceof JeffreyRuleLikelihoodExtractor ? words.get("uncertainProbability")
				: way instanceof LikelihoodExtractor ? words.get("uncertainLikelihood") : null;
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
				if (isUncertain(known)) {
					return known.getArguments().length == 0 ? words.get("observedUncertainAlone")
							: words.get("observedUncertain", about(known));
				}
				return known.getArguments().length == 0 ? words.get("observedAlreadyAlone", valueOf(known))
						: words.get("observedAlready", about(known), valueOf(known));
			}
		}
		if (!(value instanceof SoftEvidenceEntity) && commands.refuses(value.getName())) { // a question would fail later (#3388)
			return words.get("addRefused", value.getName());
		}
		commands.addFinding(node, arguments.toArray(new ObjectEntityInstance[0]), value);
		return null;
	}

	void remove(RandomVariableFinding observation) {
		commands.removeFinding(observation);
	}
}
