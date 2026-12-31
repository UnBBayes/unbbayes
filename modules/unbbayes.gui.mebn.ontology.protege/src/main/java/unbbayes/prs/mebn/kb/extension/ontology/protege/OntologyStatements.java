package unbbayes.prs.mebn.kb.extension.ontology.protege;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.semanticweb.owlapi.model.AxiomType;
import org.semanticweb.owlapi.model.OWLAxiom;
import org.semanticweb.owlapi.model.OWLClassAssertionAxiom;
import org.semanticweb.owlapi.model.OWLDataPropertyAssertionAxiom;
import org.semanticweb.owlapi.model.OWLIndividual;
import org.semanticweb.owlapi.model.OWLObjectPropertyAssertionAxiom;
import org.semanticweb.owlapi.model.OWLOntology;
import org.semanticweb.owlapi.model.OWLOntologyChange;
import org.semanticweb.owlapi.model.OWLOntologyManager;

/**
 * Finds the axioms of an ontology that state what some axioms state. The object property assertions of an ontology are read once
 * and then kept up to date, or every observation would read all of them again.
 */
// a copy of the text mode's class of this name, which is on OWL API 4: change both together
class OntologyStatements {

	/**
	 * For each ontology: property and one individual (first key true: the subject) to the assertions for each other individual. By
	 * manager first, because two ontologies with one IRI, such as a model's and a file of its evidence, are equal. Not by the
	 * ontology object: a manager may hand out more than one for an ontology.
	 */
	private final Map<Object, Map<OWLOntology, Map<List<Object>, Map<OWLIndividual, Set<OWLObjectPropertyAssertionAxiom>>>>> indexes =
			new IdentityHashMap<Object, Map<OWLOntology, Map<List<Object>, Map<OWLIndividual, Set<OWLObjectPropertyAssertionAxiom>>>>>();

	/** @return the axioms of one ontology that state what these axioms state; empty if it doesn't state all of it */
	Set<OWLAxiom> of(OWLOntology ontology, Set<OWLAxiom> axioms) {
		OWLIndividual tuple = tupleOf(axioms);
		if (tuple != null) {
			return tuple(ontology, axioms, tuple);
		}
		Set<OWLAxiom> found = new HashSet<OWLAxiom>();
		for (OWLAxiom axiom : axioms) {
			Set<OWLAxiom> same = new HashSet<OWLAxiom>();
			for (OWLAxiom stated : candidates(ontology, axiom)) {
				if (stated.equalsIgnoreAnnotations(axiom)) {
					same.add(stated);
				}
			}
			if (same.isEmpty()) {
				return new HashSet<OWLAxiom>();
			}
			found.addAll(same);
		}
		return found;
	}

	private Set<? extends OWLAxiom> candidates(OWLOntology ontology, OWLAxiom axiom) {
		if (axiom instanceof OWLObjectPropertyAssertionAxiom) {
			OWLObjectPropertyAssertionAxiom said = (OWLObjectPropertyAssertionAxiom) axiom;
			return find(ontology, true, said.getProperty(), said.getSubject()).getOrDefault(said.getObject(),
					Collections.<OWLObjectPropertyAssertionAxiom>emptySet());
		}
		if (axiom instanceof OWLDataPropertyAssertionAxiom) {
			return ontology.getDataPropertyAssertionAxioms(((OWLDataPropertyAssertionAxiom) axiom).getSubject());
		}
		return ontology.getAxiomsIgnoreAnnotations(axiom);
	}

	/** @return the individual that stands for an observation with more arguments, or null */
	static OWLIndividual tupleOf(Set<OWLAxiom> axioms) {
		for (OWLAxiom axiom : axioms) {
			if (axiom instanceof OWLClassAssertionAxiom) {
				return ((OWLClassAssertionAxiom) axiom).getIndividual();
			}
		}
		return null;
	}

	/** The file may give the individual any name, so it is found by what is said about it. */
	private Set<OWLAxiom> tuple(OWLOntology ontology, Set<OWLAxiom> axioms, OWLIndividual tuple) {
		List<Map<OWLIndividual, Set<OWLObjectPropertyAssertionAxiom>>> said =
				new ArrayList<Map<OWLIndividual, Set<OWLObjectPropertyAssertionAxiom>>>();
		for (OWLAxiom axiom : axioms) {
			if (axiom instanceof OWLObjectPropertyAssertionAxiom) {
				OWLObjectPropertyAssertionAxiom wanted = (OWLObjectPropertyAssertionAxiom) axiom;
				boolean isSubject = tuple.equals(wanted.getSubject());
				said.add(find(ontology, !isSubject, wanted.getProperty(), isSubject ? wanted.getObject() : wanted.getSubject()));
			}
		}
		Set<OWLAxiom> found = new HashSet<OWLAxiom>();
		if (said.isEmpty()) {
			return found;
		}
		// from the fewest, because a value or an argument may be shared by all observations of the node
		said.sort(Comparator.comparingInt(Map::size));
		for (OWLIndividual individual : said.get(0).keySet()) {
			if (said.stream().allMatch(one -> one.containsKey(individual))) {
				said.forEach(one -> found.addAll(one.get(individual)));
			}
		}
		return found;
	}

	private Map<OWLIndividual, Set<OWLObjectPropertyAssertionAxiom>> find(OWLOntology ontology, boolean bySubject, Object property,
			OWLIndividual individual) {
		return of(ontology.getOWLOntologyManager()).computeIfAbsent(ontology, o -> {
			Map<List<Object>, Map<OWLIndividual, Set<OWLObjectPropertyAssertionAxiom>>> index =
					new HashMap<List<Object>, Map<OWLIndividual, Set<OWLObjectPropertyAssertionAxiom>>>();
			o.getAxioms(AxiomType.OBJECT_PROPERTY_ASSERTION).forEach(axiom -> put(index, axiom, true));
			return index;
		}).getOrDefault(Arrays.asList(bySubject, property, individual),
				Collections.<OWLIndividual, Set<OWLObjectPropertyAssertionAxiom>>emptyMap());
	}

	/** The indexes of a manager, kept up to date from the first call. */
	private Map<OWLOntology, Map<List<Object>, Map<OWLIndividual, Set<OWLObjectPropertyAssertionAxiom>>>> of(
			OWLOntologyManager manager) {
		return indexes.computeIfAbsent(manager, m -> {
			manager.addOntologyChangeListener(changes -> changes.forEach(this::update));
			return new HashMap<OWLOntology, Map<List<Object>, Map<OWLIndividual, Set<OWLObjectPropertyAssertionAxiom>>>>();
		});
	}

	private void update(OWLOntologyChange change) {
		Map<List<Object>, Map<OWLIndividual, Set<OWLObjectPropertyAssertionAxiom>>> index = of(change.getOntology().getOWLOntologyManager())
				.get(change.getOntology());
		if (index != null && change.isAxiomChange() && change.getAxiom() instanceof OWLObjectPropertyAssertionAxiom) {
			put(index, (OWLObjectPropertyAssertionAxiom) change.getAxiom(), change instanceof org.semanticweb.owlapi.model.AddAxiom);
		}
	}

	private static void put(Map<List<Object>, Map<OWLIndividual, Set<OWLObjectPropertyAssertionAxiom>>> index,
			OWLObjectPropertyAssertionAxiom axiom, boolean add) {
		put(index, Arrays.asList(true, axiom.getProperty(), axiom.getSubject()), axiom.getObject(), axiom, add);
		put(index, Arrays.asList(false, axiom.getProperty(), axiom.getObject()), axiom.getSubject(), axiom, add);
	}

	private static void put(Map<List<Object>, Map<OWLIndividual, Set<OWLObjectPropertyAssertionAxiom>>> index, List<Object> key,
			OWLIndividual other, OWLObjectPropertyAssertionAxiom axiom, boolean add) {
		Map<OWLIndividual, Set<OWLObjectPropertyAssertionAxiom>> here = index.computeIfAbsent(key,
				k -> new HashMap<OWLIndividual, Set<OWLObjectPropertyAssertionAxiom>>());
		Set<OWLObjectPropertyAssertionAxiom> ones = here.computeIfAbsent(other,
				k -> new HashSet<OWLObjectPropertyAssertionAxiom>());
		if (add) {
			ones.add(axiom);
		} else {
			ones.remove(axiom);
		}
		if (ones.isEmpty()) {
			here.remove(other);
		}
	}
}
