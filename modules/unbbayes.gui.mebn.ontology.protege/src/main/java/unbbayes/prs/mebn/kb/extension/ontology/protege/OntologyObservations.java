package unbbayes.prs.mebn.kb.extension.ontology.protege;

import java.text.MessageFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.Function;
import java.util.function.UnaryOperator;
import java.util.stream.Collectors;

import org.semanticweb.owlapi.model.OWLAxiom;
import org.semanticweb.owlapi.model.OWLDataPropertyAssertionAxiom;
import org.semanticweb.owlapi.model.OWLObjectPropertyAssertionAxiom;
import org.semanticweb.owlapi.model.OWLOntology;
import org.semanticweb.owlapi.reasoner.OWLReasoner;

import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.RandomVariableFinding;
import unbbayes.prs.mebn.RemovedObservations;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.entity.Entity;
import unbbayes.prs.mebn.entity.ObjectEntityInstance;
import unbbayes.util.Debug;
import unbbayes.util.ResourceController;

/**
 * The ontology holds the observations of its model, so one that the user removed has to come out of it (#4947). Only what states
 * such an observation goes: the rest of the ontology is the user's.
 */
// a copy of the text mode's class of this name, which is on OWL API 4: change both together
class OntologyObservations {

	final OntologyStatements statements = new OntologyStatements();
	private boolean takenOut;

	/** @return whether facts came out of the ontology since it was last read */
	boolean hasTakenOut() {
		return takenOut;
	}

	/** The ontology was read from a file again, so each removal is dealt with again. */
	void readAnew() {
		takenOut = false;
	}

	/**
	 * Takes out of the ontology what states the removed observations, as far as no observation of the model says the same.
	 *
	 * @param removed what the user removed and the model doesn't have now
	 * @param axiomsOf what the knowledge base writes for an observation
	 * @param changed run after the ontology changed, to drop what was read from it before
	 * @throws IllegalStateException if one still holds, because it is stated in an imported ontology or follows from other facts.
	 *         A removed one is back in the model. The old value of a changed one stops every question and save while it holds.
	 */
	void takeOut(MultiEntityBayesianNetwork mebn, List<RandomVariableFinding> removed,
			UnaryOperator<RandomVariableFinding> original, Function<RandomVariableFinding, Set<OWLAxiom>> axiomsOf, OWLReasoner reasoner,
			Runnable changed) {
		OWLOntology ontology = reasoner.getRootOntology();
		Set<RandomVariableFinding> done = RemovedObservations.of(mebn).settledIn(ontology);
		Set<RandomVariableFinding> saved = RemovedObservations.of(mebn).takenOutOf(ontology);
		List<RandomVariableFinding> pending = removed.stream().filter(one -> !done.contains(one)).collect(Collectors.toList());
		if (pending.isEmpty()) {
			return;
		}
		List<Set<OWLAxiom>> axioms = pending.stream().map(original.andThen(axiomsOf)).collect(Collectors.toList());
		// what a save took out isn't taken out again, but the reasoner hasn't been asked about it
		List<RandomVariableFinding> here = new ArrayList<RandomVariableFinding>();
		List<Set<OWLAxiom>> ofHere = new ArrayList<Set<OWLAxiom>>();
		for (int i = 0; i < pending.size(); i++) {
			if (!saved.contains(pending.get(i))) {
				here.add(pending.get(i));
				ofHere.add(axioms.get(i));
			}
		}
		// what comes out for a cleared observation is kept, one by one, to be put back before a save
		RemovedObservations record = RemovedObservations.of(mebn);
		boolean out = false;
		for (int i = here.size() - 1; i >= 0; i--) {
			if (record.isCleared(here.get(i))) {
				Set<OWLAxiom> came = remove(ontology, Collections.singletonList(here.get(i)), Collections.singletonList(ofHere.get(i)),
						axiomsOf);
				record.setAside(ontology, here.get(i), came);
				out |= !came.isEmpty();
				here.remove(i);
				ofHere.remove(i);
			}
		}
		if (remove(ontology, here, ofHere, axiomsOf).size() > 0 | out | here.size() < pending.size()) {
			takenOut = true;
			reasoner.flush();
			changed.run();
		}
		List<RandomVariableFinding> back = new ArrayList<RandomVariableFinding>();
		List<RandomVariableFinding> changedOnes = new ArrayList<RandomVariableFinding>();
		List<RandomVariableFinding> gone = new ArrayList<RandomVariableFinding>();
		for (int i = 0; i < pending.size(); i++) {
			RandomVariableFinding one = pending.get(i);
			if (!holds(axioms.get(i), reasoner)) {
				done.add(one);
			} else if (!isWrittenForTheModel(one, axioms.get(i), axiomsOf, reasoner)) {
				(hasValue(one) ? changedOnes : hasEntities(one, mebn) ? back : gone).add(one);
			}
		}
		if (!changedOnes.isEmpty()) {
			throw new IllegalStateException(stillHolds("OLD_VALUE_STILL_STATED", changedOnes));
		}
		List<String> said = new ArrayList<String>();
		if (!back.isEmpty()) {
			back.forEach(one -> one.getNode().addRandomVariableFinding(original.apply(one)));
			said.add(stillHolds("STILL_COUNTS", back));
		}
		if (!gone.isEmpty()) {
			done.addAll(gone); // said once
			said.add(stillHolds("STILL_STATED_OF_REMOVED", gone));
		}
		if (!said.isEmpty()) {
			throw new IllegalStateException(String.join(" ", said));
		}
	}

	/**
	 * Removes from one ontology what states the removed observations and no observation of the model says.
	 *
	 * @param axioms what the knowledge base writes for each of them
	 * @return what came out
	 */
	Set<OWLAxiom> remove(OWLOntology ontology, List<RandomVariableFinding> removed, List<Set<OWLAxiom>> axioms,
			Function<RandomVariableFinding, Set<OWLAxiom>> axiomsOf) {
		Set<OWLAxiom> out = new HashSet<OWLAxiom>();
		axioms.forEach(one -> out.addAll(statements.of(ontology, one)));
		for (ResidentNode node : removed.stream().map(RandomVariableFinding::getNode).collect(Collectors.toCollection(
				() -> Collections.newSetFromMap(new IdentityHashMap<ResidentNode, Boolean>())))) {
			for (RandomVariableFinding finding : node.getRandomVariableFindingList()) {
				out.removeAll(statements.of(ontology, axiomsOf.apply(finding)));
			}
		}
		if (!out.isEmpty()) {
			ontology.getOWLOntologyManager().removeAxioms(ontology, out);
		}
		return out;
	}

	/**
	 * Says whether what is written for a removed observation is also written for what the model has for its node and entities now,
	 * such as "true" for uncertain evidence: there is nothing to take out then, and nothing to report.
	 */
	private boolean isWrittenForTheModel(RandomVariableFinding removed, Set<OWLAxiom> axioms,
			Function<RandomVariableFinding, Set<OWLAxiom>> axiomsOf, OWLReasoner reasoner) {
		Set<OWLAxiom> written = new HashSet<OWLAxiom>();
		Set<OWLAxiom> stated = new HashSet<OWLAxiom>();
		for (RandomVariableFinding now : removed.getNode().getRandomVariableFindingList()) {
			if (argumentsOf(now).equals(argumentsOf(removed))) {
				Set<OWLAxiom> ofNow = axiomsOf.apply(now);
				written.addAll(ofNow);
				stated.addAll(statedOf(ofNow, reasoner));
			}
		}
		Set<OWLAxiom> before = statedOf(axioms, reasoner);
		// by the statements too: the individual of a group has a new name each time
		return !written.isEmpty() && (written.containsAll(axioms) || !before.isEmpty() && stated.containsAll(before));
	}

	private Set<OWLAxiom> statedOf(Set<OWLAxiom> axioms, OWLReasoner reasoner) {
		Set<OWLAxiom> stated = new HashSet<OWLAxiom>();
		for (OWLOntology ontology : reasoner.getRootOntology().getImportsClosure()) {
			stated.addAll(statements.of(ontology, axioms));
		}
		return stated;
	}

	private static boolean hasEntities(RandomVariableFinding finding, MultiEntityBayesianNetwork mebn) {
		List<Entity> entities = new ArrayList<Entity>(Arrays.asList(finding.getArguments()));
		entities.add(finding.getState());
		return entities.stream().filter(entity -> entity instanceof ObjectEntityInstance)
				.allMatch(entity -> mebn.getObjectEntityContainer().getEntityInstanceByName(entity.getName()) != null);
	}

	private static String stillHolds(String key, List<RandomVariableFinding> ones) {
		return MessageFormat.format(text(key), list(ones.stream().map(OntologyObservations::describe).collect(Collectors.toList())));
	}

	/** Names the first five and counts the rest, because Clear all can leave hundreds; six are all named. */
	static String list(List<String> names) {
		if (names.size() <= 6) {
			return String.join("; ", names);
		}
		return String.join("; ", names.subList(0, 5)) + "; " + MessageFormat.format(text("AND_MORE"), names.size() - 5);
	}

	private static String text(String key) {
		return ResourceController.newInstance().getBundle(ConditionResources.class.getName(), Locale.getDefault(),
				OntologyObservations.class.getClassLoader()).getString(key);
	}

	/** @return whether the model has a value for the node and entities of the finding */
	private static boolean hasValue(RandomVariableFinding finding) {
		return finding.getNode().getRandomVariableFindingList().stream().anyMatch(one -> argumentsOf(one).equals(argumentsOf(finding)));
	}

	private boolean holds(Set<OWLAxiom> axioms, OWLReasoner reasoner) {
		for (OWLOntology ontology : reasoner.getRootOntology().getImportsClosure()) {
			if (!statements.of(ontology, axioms).isEmpty()) {
				return true;
			}
		}
		if (OntologyStatements.tupleOf(axioms) != null) {
			return false;
		}
		try {
			return !axioms.isEmpty() && axioms.stream().allMatch(axiom -> follows(axiom, reasoner));
		} catch (RuntimeException e) {
			Debug.println(OntologyObservations.class, "Could not ask whether " + axioms + " follows", e);
			return false;
		}
	}

	/** Asks the reasoner for the values: not every reasoner can say whether an axiom is entailed. */
	private static boolean follows(OWLAxiom axiom, OWLReasoner reasoner) {
		if (axiom instanceof OWLObjectPropertyAssertionAxiom) {
			OWLObjectPropertyAssertionAxiom said = (OWLObjectPropertyAssertionAxiom) axiom;
			return said.getSubject().isNamed() && said.getObject().isNamed()
					&& reasoner.getObjectPropertyValues(said.getSubject().asOWLNamedIndividual(), said.getProperty())
							.containsEntity(said.getObject().asOWLNamedIndividual());
		}
		if (axiom instanceof OWLDataPropertyAssertionAxiom) {
			OWLDataPropertyAssertionAxiom said = (OWLDataPropertyAssertionAxiom) axiom;
			return said.getSubject().isNamed() && reasoner
					.getDataPropertyValues(said.getSubject().asOWLNamedIndividual(), said.getProperty().asOWLDataProperty())
					.contains(said.getObject());
		}
		return false;
	}

	private static String argumentsOf(RandomVariableFinding finding) {
		StringBuilder names = new StringBuilder();
		for (ObjectEntityInstance argument : finding.getArguments()) {
			names.append(names.length() > 0 ? ", " : "").append(argument.getName());
		}
		return names.toString();
	}

	private static String describe(RandomVariableFinding finding) {
		return finding.getNode().getName() + "(" + argumentsOf(finding) + ") = " + finding.getState().getName();
	}
}
