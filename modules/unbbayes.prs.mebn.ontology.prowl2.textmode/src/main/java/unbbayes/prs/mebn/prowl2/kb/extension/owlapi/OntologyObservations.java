package unbbayes.prs.mebn.prowl2.kb.extension.owlapi;

import java.text.MessageFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import org.semanticweb.owlapi.model.OWLAxiom;
import org.semanticweb.owlapi.model.OWLDataPropertyAssertionAxiom;
import org.semanticweb.owlapi.model.OWLObjectPropertyAssertionAxiom;
import org.semanticweb.owlapi.model.OWLOntology;
import org.semanticweb.owlapi.reasoner.OWLReasoner;

import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.RandomVariableFinding;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.entity.Entity;
import unbbayes.prs.mebn.entity.ObjectEntityInstance;
import unbbayes.util.Debug;
import unbbayes.util.ResourceController;

/**
 * The ontology holds the observations of its model, so one that the user removed or changed has to come out of it (#4947).
 * Only the statements of such an observation go: the rest of the ontology is the user's.
 */
class OntologyObservations {

	/** An observation that counted in a question, and the axioms that the knowledge base writes for it. */
	private static final class Counted {
		private final RandomVariableFinding finding;
		private final Set<OWLAxiom> axioms;
		private final List<Object> arguments;

		private Counted(RandomVariableFinding finding, Set<OWLAxiom> axioms) {
			this.finding = finding;
			this.axioms = axioms;
			this.arguments = argumentTypes(finding.getNode());
		}
	}

	/** The node, entities and value of an observation as objects, which a rename keeps. */
	private static final class Key {
		private final List<Object> parts = new ArrayList<Object>();

		private Key(RandomVariableFinding finding) {
			parts.add(finding.getNode());
			parts.addAll(Arrays.asList(finding.getArguments()));
			parts.add(finding.getState());
		}

		@Override
		public boolean equals(Object other) {
			if (!(other instanceof Key) || ((Key) other).parts.size() != parts.size()) {
				return false;
			}
			for (int i = 0; i < parts.size(); i++) {
				if (((Key) other).parts.get(i) != parts.get(i)) {
					return false;
				}
			}
			return true;
		}

		@Override
		public int hashCode() {
			return parts.stream().mapToInt(System::identityHashCode).reduce(1, (all, one) -> 31 * all + one);
		}
	}

	private final Map<Key, Counted> counted = new LinkedHashMap<Key, Counted>();
	private final OntologyStatements statements = new OntologyStatements();
	/** For each node read in this pass, the entities for which it has two values. */
	private final Map<ResidentNode, Set<String>> twoValued = new IdentityHashMap<ResidentNode, Set<String>>();

	/** Called before the observations of a model are used again, which the user may have changed since. */
	void startPass() {
		twoValued.clear();
	}

	void clear() {
		counted.clear();
	}

	/**
	 * Notes an observation, unless the model has two values for its node and entities: a load then keeps one and says that the
	 * other was left out, which has to stay in the ontology. It is noted when the model has one.
	 *
	 * @return whether the ontology states the observation already, or it follows from the ontology
	 */
	boolean count(RandomVariableFinding finding, Set<OWLAxiom> axioms, OWLReasoner reasoner) {
		if (!twoValued.computeIfAbsent(finding.getNode(), OntologyObservations::entitiesWithTwoValues).contains(argumentsOf(finding))) {
			counted.put(new Key(finding), new Counted(finding, axioms));
		}
		return holds(axioms, reasoner);
	}

	private static Set<String> entitiesWithTwoValues(ResidentNode node) {
		Map<String, String> values = new HashMap<String, String>();
		Set<String> two = new HashSet<String>();
		for (RandomVariableFinding finding : node.getRandomVariableFindingList()) {
			String value = values.putIfAbsent(argumentsOf(finding), finding.getState().getName());
			if (value != null && !value.equals(finding.getState().getName())) {
				two.add(argumentsOf(finding));
			}
		}
		return two;
	}

	/**
	 * Takes out of the ontology what states an observation that the model no longer has.
	 *
	 * @param changed run after the ontology changed, to drop what was read from it before
	 * @throws IllegalStateException if one still holds, because it is stated in an imported ontology or follows from other facts.
	 *         A removed one is back in the model. The old value of a changed one stops every question and save while it holds.
	 */
	void takeOutRemoved(MultiEntityBayesianNetwork mebn, OWLReasoner reasoner, Runnable changed) {
		startPass();
		Set<Object> now = new HashSet<Object>();
		for (ResidentNode resident : mebn.getDomainResidentNodes()) {
			for (RandomVariableFinding finding : resident.getRandomVariableFindingList()) {
				now.add(new Key(finding));
				now.add(describe(finding));
			}
		}
		List<Counted> removed = new ArrayList<Counted>();
		for (Key key : new ArrayList<Key>(counted.keySet())) {
			if (!now.contains(key) && !now.contains(describe(counted.get(key).finding))) {
				Counted one = counted.remove(key);
				// with a deleted or redefined node the user removed no observation, so its facts stay
				if (!isRedefined(one, mebn)) {
					removed.add(one);
				}
			}
		}
		if (removed.isEmpty()) {
			return;
		}
		OWLOntology ontology = reasoner.getRootOntology();
		Set<OWLAxiom> out = new HashSet<OWLAxiom>();
		for (Counted one : removed) {
			out.addAll(statements.of(ontology, one.axioms));
		}
		for (Counted one : counted.values()) {
			out.removeAll(statements.of(ontology, one.axioms));
		}
		ontology.getOWLOntologyManager().removeAxioms(ontology, out);
		reasoner.flush();
		changed.run();
		List<Counted> back = new ArrayList<Counted>();
		List<Counted> changedOnes = new ArrayList<Counted>();
		List<Counted> gone = new ArrayList<Counted>();
		for (Counted one : removed) {
			if (holds(one.axioms, reasoner)) {
				(hasValue(one.finding) ? changedOnes : hasEntities(one.finding, mebn) ? back : gone).add(one);
			}
		}
		if (!changedOnes.isEmpty()) { // all stay noted, so the next try stops again
			for (List<Counted> ones : Arrays.asList(changedOnes, back, gone)) {
				ones.forEach(one -> counted.put(new Key(one.finding), one));
			}
			throw new IllegalStateException(stillHolds("OLD_VALUE_STILL_STATED", changedOnes));
		}
		List<String> said = new ArrayList<String>();
		if (!back.isEmpty()) {
			back.forEach(one -> one.finding.getNode().addRandomVariableFinding(one.finding));
			said.add(stillHolds("STILL_COUNTS", back));
		}
		if (!gone.isEmpty()) {
			said.add(stillHolds("STILL_STATED_OF_REMOVED", gone));
		}
		if (!said.isEmpty()) {
			throw new IllegalStateException(String.join(" ", said));
		}
	}

	private static boolean isRedefined(Counted one, MultiEntityBayesianNetwork mebn) {
		ResidentNode node = one.finding.getNode();
		Entity state = one.finding.getState();
		return mebn.getDomainResidentNodes().stream().noneMatch(other -> other == node) || !argumentTypes(node).equals(one.arguments)
				|| !(state instanceof ObjectEntityInstance) && !node.getPossibleValueListIncludingEntityInstances().contains(state);
	}

	private static List<Object> argumentTypes(ResidentNode node) {
		return node.getArgumentList().stream().map(argument -> (Object) argument.getOVariable().getValueType())
				.collect(Collectors.toList());
	}

	private static boolean hasEntities(RandomVariableFinding finding, MultiEntityBayesianNetwork mebn) {
		List<Entity> entities = new ArrayList<Entity>(Arrays.asList(finding.getArguments()));
		entities.add(finding.getState());
		return entities.stream().filter(entity -> entity instanceof ObjectEntityInstance)
				.allMatch(entity -> mebn.getObjectEntityContainer().getEntityInstanceByName(entity.getName()) != null);
	}

	private static String stillHolds(String key, List<Counted> ones) {
		return MessageFormat.format(text(key), list(ones.stream().map(one -> describe(one.finding)).collect(Collectors.toList())));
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
