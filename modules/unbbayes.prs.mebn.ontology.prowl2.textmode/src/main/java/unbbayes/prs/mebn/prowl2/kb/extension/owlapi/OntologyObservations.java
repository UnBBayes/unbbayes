package unbbayes.prs.mebn.prowl2.kb.extension.owlapi;

import java.text.MessageFormat;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import org.semanticweb.owlapi.model.AxiomType;
import org.semanticweb.owlapi.model.OWLAxiom;
import org.semanticweb.owlapi.model.OWLClassAssertionAxiom;
import org.semanticweb.owlapi.model.OWLDataPropertyAssertionAxiom;
import org.semanticweb.owlapi.model.OWLIndividual;
import org.semanticweb.owlapi.model.OWLObjectPropertyAssertionAxiom;
import org.semanticweb.owlapi.model.OWLOntology;
import org.semanticweb.owlapi.reasoner.OWLReasoner;

import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.RandomVariableFinding;
import unbbayes.prs.mebn.ResidentNode;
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

		private Counted(RandomVariableFinding finding, Set<OWLAxiom> axioms) {
			this.finding = finding;
			this.axioms = axioms;
		}
	}

	private final Map<String, Counted> counted = new LinkedHashMap<String, Counted>();

	void clear() {
		counted.clear();
	}

	/** @return whether the ontology states the observation already, or it follows from the ontology */
	boolean count(RandomVariableFinding finding, Set<OWLAxiom> axioms, OWLReasoner reasoner) {
		counted.put(keyOf(finding), new Counted(finding, axioms));
		return holds(axioms, reasoner);
	}

	/**
	 * Takes out of the ontology what states an observation that the model no longer has.
	 *
	 * @param changed run after the ontology changed, to drop what was read from it before
	 * @throws IllegalStateException if one still holds, because it is stated in an imported ontology or follows from other facts.
	 *         It is back in the model, unless the model has another value for it.
	 */
	void takeOutRemoved(MultiEntityBayesianNetwork mebn, OWLReasoner reasoner, Runnable changed) {
		Set<String> now = new HashSet<String>();
		for (ResidentNode resident : mebn.getDomainResidentNodes()) {
			for (RandomVariableFinding finding : resident.getRandomVariableFindingList()) {
				now.add(keyOf(finding));
			}
		}
		List<Counted> removed = new ArrayList<Counted>();
		for (String key : new ArrayList<String>(counted.keySet())) {
			if (!now.contains(key)) {
				removed.add(counted.remove(key));
			}
		}
		if (removed.isEmpty()) {
			return;
		}
		OWLOntology ontology = reasoner.getRootOntology();
		Set<OWLAxiom> out = new HashSet<OWLAxiom>();
		for (Counted one : removed) {
			out.addAll(statements(ontology, one.axioms));
		}
		for (Counted one : counted.values()) {
			out.removeAll(statements(ontology, one.axioms));
		}
		ontology.getOWLOntologyManager().removeAxioms(ontology, out);
		reasoner.flush();
		changed.run();
		List<String> still = new ArrayList<String>();
		for (Counted one : removed) {
			if (holds(one.axioms, reasoner)) {
				still.add(describe(one.finding));
				putBack(one.finding);
			}
		}
		if (!still.isEmpty()) {
			String pattern = ResourceController.newInstance().getBundle(ConditionResources.class.getName(), Locale.getDefault(),
					OntologyObservations.class.getClassLoader()).getString("STILL_COUNTS");
			throw new IllegalStateException(MessageFormat.format(pattern, String.join("; ", still)));
		}
	}

	private static boolean holds(Set<OWLAxiom> axioms, OWLReasoner reasoner) {
		for (OWLOntology ontology : reasoner.getRootOntology().getImportsClosure()) {
			if (!statements(ontology, axioms).isEmpty()) {
				return true;
			}
		}
		if (tupleOf(axioms) != null) {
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

	/** @return the axioms of one ontology that state what these axioms state; empty if it doesn't state all of it */
	private static Set<OWLAxiom> statements(OWLOntology ontology, Set<OWLAxiom> axioms) {
		OWLIndividual tuple = tupleOf(axioms);
		if (tuple != null) {
			return tupleStatements(ontology, axioms, tuple);
		}
		Set<OWLAxiom> found = new HashSet<OWLAxiom>();
		for (OWLAxiom axiom : axioms) {
			Set<OWLAxiom> same = ontology.getAxiomsIgnoreAnnotations(axiom);
			if (same.isEmpty()) {
				return new HashSet<OWLAxiom>();
			}
			found.addAll(same);
		}
		return found;
	}

	/** @return the individual that stands for an observation with more arguments, or null */
	private static OWLIndividual tupleOf(Set<OWLAxiom> axioms) {
		for (OWLAxiom axiom : axioms) {
			if (axiom instanceof OWLClassAssertionAxiom) {
				return ((OWLClassAssertionAxiom) axiom).getIndividual();
			}
		}
		return null;
	}

	/** The file may give the individual any name, so it is found by what is said about it. */
	private static Set<OWLAxiom> tupleStatements(OWLOntology ontology, Set<OWLAxiom> axioms, OWLIndividual tuple) {
		Map<OWLIndividual, Set<OWLAxiom>> candidates = null;
		for (OWLAxiom axiom : axioms) {
			if (!(axiom instanceof OWLObjectPropertyAssertionAxiom)) {
				continue;
			}
			OWLObjectPropertyAssertionAxiom wanted = (OWLObjectPropertyAssertionAxiom) axiom;
			boolean isSubject = tuple.equals(wanted.getSubject());
			Map<OWLIndividual, Set<OWLAxiom>> here = new LinkedHashMap<OWLIndividual, Set<OWLAxiom>>();
			for (OWLObjectPropertyAssertionAxiom stated : ontology.getAxioms(AxiomType.OBJECT_PROPERTY_ASSERTION)) {
				if (stated.getProperty().equals(wanted.getProperty()) && (isSubject ? stated.getObject().equals(wanted.getObject())
						: stated.getSubject().equals(wanted.getSubject()))) {
					OWLIndividual individual = isSubject ? stated.getSubject() : stated.getObject();
					if (candidates == null || candidates.containsKey(individual)) {
						Set<OWLAxiom> said = here.computeIfAbsent(individual, k -> new HashSet<OWLAxiom>());
						said.add(stated);
						if (candidates != null) {
							said.addAll(candidates.get(individual));
						}
					}
				}
			}
			candidates = here;
		}
		Set<OWLAxiom> found = new HashSet<OWLAxiom>();
		if (candidates != null) {
			candidates.values().forEach(found::addAll);
		}
		return found;
	}

	private static void putBack(RandomVariableFinding finding) {
		ResidentNode node = finding.getNode();
		for (RandomVariableFinding other : node.getRandomVariableFindingList()) {
			if (argumentsOf(other).equals(argumentsOf(finding))) {
				return;
			}
		}
		node.addRandomVariableFinding(finding);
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

	private static String keyOf(RandomVariableFinding finding) {
		return describe(finding);
	}
}
