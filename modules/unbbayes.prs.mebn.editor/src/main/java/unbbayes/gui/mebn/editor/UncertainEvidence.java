package unbbayes.gui.mebn.editor;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.entity.Entity;
import unbbayes.prs.mebn.entity.SoftEvidenceEntity;

/**
 * An uncertain observation (#3319): a percentage for each value of a node, instead of one value.
 * <p>
 * The engine reads the numbers by their place among the node's states. That place isn't the form's: <i>absurd</i>, which the form
 * leaves out, can be the first state, and an entity can be added or deleted later. So the numbers are kept by value, and put in the
 * engine's order each time it asks.
 */
class UncertainEvidence extends SoftEvidenceEntity {

	private final ResidentNode node;
	private final Map<Entity, Double> percents;
	private final boolean likelihood;

	/**
	 * @param name       what the classic editor shows for it
	 * @param percents   a number for each value, not negative, and at least one above 0
	 * @param likelihood true if a number says how often the sign would be seen in that state; false if it says how probable the state should be
	 *                   in the answer
	 */
	UncertainEvidence(String name, ResidentNode node, Map<Entity, Double> percents, boolean likelihood) {
		super(name, null, likelihood);
		this.node = node;
		this.percents = new LinkedHashMap<Entity, Double>(percents);
		this.likelihood = likelihood;
	}

	/** @return the numbers as they were typed, in the form's order */
	Map<Entity, Double> getPercents() {
		return Collections.unmodifiableMap(percents);
	}

	/** @return whether a value has a number above 0 here */
	boolean names(Entity value) {
		return percents.entrySet().stream().anyMatch(one -> one.getKey() == value && one.getValue() > 0);
	}

	/**
	 * @return a number for each state the node has now, in the engine's order; 0 for one without a number. Probabilities add up to 1.
	 *         The largest likelihood is 1: only their ratio matters, and the engine puts them in a table of probabilities
	 */
	@Override
	public List<Float> getSoftEvidence() {
		List<Double> found = new ArrayList<Double>();
		double sum = 0, largest = 0;
		for (Entity state : node.getPossibleValueListIncludingEntityInstances()) {
			double percent = percentOf(state);
			found.add(percent);
			sum += percent;
			largest = Math.max(largest, percent);
		}
		double whole = likelihood ? largest : sum;
		List<Float> numbers = new ArrayList<Float>();
		for (double percent : found) {
			numbers.add((float) (whole == 0 ? 0 : percent / whole));
		}
		return numbers;
	}

	private double percentOf(Entity state) {
		for (Map.Entry<Entity, Double> one : percents.entrySet()) {
			// a state can be another object with the same name after the node's states were edited
			if (one.getKey() == state || one.getKey().getName().equals(state.getName())) {
				return one.getValue();
			}
		}
		return 0;
	}
}
