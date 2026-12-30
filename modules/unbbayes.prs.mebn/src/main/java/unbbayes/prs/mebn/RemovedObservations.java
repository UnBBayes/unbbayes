package unbbayes.prs.mebn;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.stream.Collectors;

import unbbayes.prs.mebn.entity.Entity;
import unbbayes.prs.mebn.entity.ObjectEntityInstance;
import unbbayes.prs.mebn.entity.SoftEvidenceEntity;

/**
 * The observations that the user removed or changed in a model, for a knowledge base that keeps observations of its own, such as
 * an ontology. Only what the user does is recorded, so a way of emptying the lists that isn't recorded loses nothing (#4947).
 * <p>
 * The record stays with the model, so it outlives a change of knowledge base. It isn't saved.
 */
public final class RemovedObservations {

	private static final String PROPERTY = RemovedObservations.class.getName();

	/** A removed observation, and the arguments that its node had then. */
	private static final class Removed {
		private final RandomVariableFinding finding;
		private final List<Object> arguments;

		private Removed(RandomVariableFinding finding) {
			this.finding = finding;
			this.arguments = argumentTypes(finding.getNode());
		}
	}

	private final MultiEntityBayesianNetwork model;
	private final List<Removed> removed = new ArrayList<Removed>();

	private RemovedObservations(MultiEntityBayesianNetwork model) {
		this.model = model;
	}

	/** @return the record of the model; the first call starts it */
	public static synchronized RemovedObservations of(MultiEntityBayesianNetwork model) {
		Object record = model.getProperty(PROPERTY);
		if (record == null) {
			record = new RemovedObservations(model);
			model.addProperty(PROPERTY, record);
		}
		return (RemovedObservations) record;
	}

	/** Records an observation that the user takes out of the model. */
	public void record(RandomVariableFinding finding) {
		if (removed.stream().noneMatch(one -> isSame(one.finding, finding))) {
			removed.add(new Removed(finding));
		}
	}

	/** Forgets what a load that the user asked for has read, whether it put it in the model or left it out. */
	public void forget(Collection<RandomVariableFinding> read) {
		removed.removeIf(one -> read.stream().anyMatch(finding -> isSame(one.finding, finding)));
	}

	/**
	 * @return the recorded observations that the model doesn't have now. One that is back keeps its record, so an Undo and a Redo
	 *         need nothing else. One of a node that was deleted, or got other arguments or states, is left out.
	 */
	public List<RandomVariableFinding> get() {
		return removed.stream().filter(one -> !isRedefined(one)
				&& one.finding.getNode().getRandomVariableFindingList().stream().noneMatch(finding -> isSame(one.finding, finding)))
				.map(one -> one.finding).collect(Collectors.toList());
	}

	private boolean isRedefined(Removed one) {
		ResidentNode node = one.finding.getNode();
		Entity state = one.finding.getState();
		if (model.getDomainResidentNodes().stream().noneMatch(other -> other == node) || !argumentTypes(node).equals(one.arguments)
				|| NumberFindings.refusal(node, state) != null) { // a number for a node with states, or the other way round
			return true;
		}
		return !NumberFindings.isNumber(node) && !(state instanceof ObjectEntityInstance) && !(state instanceof SoftEvidenceEntity)
				&& !node.getPossibleValueListIncludingEntityInstances().contains(state);
	}

	private static List<Object> argumentTypes(ResidentNode node) {
		return node.getArgumentList().stream().map(argument -> (Object) argument.getOVariable().getValueType())
				.collect(Collectors.toList());
	}

	/** By the names, so that an observation the user adds again is the same, and so is one of an entity made again. */
	private static boolean isSame(RandomVariableFinding one, RandomVariableFinding other) {
		if (one.getNode() != other.getNode() || one.getArguments().length != other.getArguments().length
				|| !one.getState().getName().equals(other.getState().getName())) {
			return false;
		}
		for (int i = 0; i < one.getArguments().length; i++) {
			if (!one.getArguments()[i].getName().equals(other.getArguments()[i].getName())) {
				return false;
			}
		}
		return true;
	}
}
