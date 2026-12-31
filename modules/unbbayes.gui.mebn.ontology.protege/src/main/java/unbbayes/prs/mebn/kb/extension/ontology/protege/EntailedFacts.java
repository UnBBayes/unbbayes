package unbbayes.prs.mebn.kb.extension.ontology.protege;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

import org.semanticweb.HermiT.Reasoner;
import org.semanticweb.HermiT.model.Atom;
import org.semanticweb.HermiT.model.AtomicConcept;
import org.semanticweb.HermiT.model.AtomicRole;
import org.semanticweb.HermiT.model.DLOntology;
import org.semanticweb.HermiT.model.Individual;
import org.semanticweb.HermiT.tableau.ExtensionTable;
import org.semanticweb.HermiT.tableau.Node;
import org.semanticweb.HermiT.tableau.ReasoningTaskDescription;
import org.semanticweb.HermiT.tableau.Tableau;
import org.semanticweb.owlapi.model.IRI;
import org.semanticweb.owlapi.model.OWLClass;
import org.semanticweb.owlapi.model.OWLDataFactory;
import org.semanticweb.owlapi.model.OWLNamedIndividual;
import org.semanticweb.owlapi.model.OWLObjectInverseOf;
import org.semanticweb.owlapi.model.OWLObjectProperty;
import org.semanticweb.owlapi.model.OWLObjectPropertyExpression;
import org.semanticweb.owlapi.reasoner.InconsistentOntologyException;
import org.semanticweb.owlapi.reasoner.OWLReasoner;

/**
 * The members of a named class, and the individuals with a given value of an object property, each of them tested (#3855, #3856).
 * <p>
 * Why: HermiT 1.3.1 keeps its own lists of both. If the ontology leaves open which individuals are the same, a list can hold one that is
 * only possible, or miss one, and it can depend on the questions asked before. HermiT's <code>isEntailed</code> for a named class reads
 * the same list, so it can't check it.
 * <p>
 * How, for each ontology that a reasoner has read:
 * <ol>
 * <li>One model of the ontology. What isn't true in it doesn't have to be true, so it needs no test.</li>
 * <li>What HermiT put into the model without choosing between possibilities is true in every model, so it needs no test either. In an
 * ordinary ontology that is nearly everything.</li>
 * <li>One test for each fact that is left: it follows only if the ontology together with its opposite contradicts itself.</li>
 * </ol>
 */
public final class EntailedFacts {

	/** What is known about each ontology that a reasoner has read. HermiT makes a new {@link DLOntology} when it reads changes. */
	private static final Map<DLOntology, EntailedFacts> KNOWN = Collections.synchronizedMap(new WeakHashMap<DLOntology, EntailedFacts>());

	/** For each class and each individual that is a member in the model: does it have to be one? Null if that isn't tested yet. */
	private final Map<AtomicConcept, Map<Individual, Boolean>> members = new HashMap<AtomicConcept, Map<Individual, Boolean>>();
	/** The same for each property: subject, then object. */
	private final Map<AtomicRole, Map<Individual, Map<Individual, Boolean>>> values =
			new HashMap<AtomicRole, Map<Individual, Map<Individual, Boolean>>>();
	/** The same as {@link #values}, from the object to the subjects, to look them up. */
	private final Map<AtomicRole, Map<Individual, Set<Individual>>> subjects = new HashMap<AtomicRole, Map<Individual, Set<Individual>>>();

	private EntailedFacts(Reasoner reasoner) {
		readModel(reasoner);
	}

	/**
	 * @return the named individuals that have to be members of the class, or null if this class can't say
	 * @throws RuntimeException if the ontology contradicts itself; the caller then leaves its whole question to the reasoner
	 */
	static Set<OWLNamedIndividual> membersOf(OWLClass type, OWLReasoner reasoner) {
		if (!(reasoner instanceof Reasoner) || type.isOWLThing() || type.isOWLNothing()) {
			return null;
		}
		try {
			EntailedFacts facts = of((Reasoner) reasoner);
			return facts.named(facts.members(AtomicConcept.create(type.getIRI().toString()), (Reasoner) reasoner), reasoner);
		} catch (LinkageError e) {
			return null; // another version of HermiT, without these methods
		}
	}

	/**
	 * @return whether the individual has to be a member of the class, or null if this class can't say. Only this individual is
	 *         tested, so that asking about each one costs one test each.
	 * @throws RuntimeException if the ontology contradicts itself; the caller then leaves its whole question to the reasoner
	 */
	public static Boolean isMember(OWLNamedIndividual individual, OWLClass type, OWLReasoner reasoner) {
		if (!(reasoner instanceof Reasoner) || type.isOWLThing() || type.isOWLNothing()) {
			return null;
		}
		try {
			EntailedFacts facts = of((Reasoner) reasoner);
			Individual one = Individual.create(individual.getIRI().toString());
			if (!((Reasoner) reasoner).getDLOntology().containsIndividual(one)) {
				return null;
			}
			return facts.isMember(AtomicConcept.create(type.getIRI().toString()), one, (Reasoner) reasoner);
		} catch (LinkageError e) {
			return null; // another version of HermiT, without these methods
		}
	}

	/**
	 * @return the named individuals x for which <code>property(x, value)</code> has to be true, or null if this class can't say
	 * @throws RuntimeException if the ontology contradicts itself; the caller then leaves its whole question to the reasoner
	 */
	static Set<OWLNamedIndividual> having(OWLObjectPropertyExpression property, OWLNamedIndividual value, OWLReasoner reasoner) {
		OWLObjectPropertyExpression simple = property.getSimplified();
		if (!(reasoner instanceof Reasoner) || simple.isOWLTopObjectProperty() || simple.isOWLBottomObjectProperty()) {
			return null;
		}
		boolean inverse = simple instanceof OWLObjectInverseOf;
		OWLObjectPropertyExpression named = inverse ? ((OWLObjectInverseOf) simple).getInverse() : simple;
		if (!(named instanceof OWLObjectProperty) || named.isOWLTopObjectProperty() || named.isOWLBottomObjectProperty()) {
			return null;
		}
		try {
			EntailedFacts facts = of((Reasoner) reasoner);
			DLOntology ontology = ((Reasoner) reasoner).getDLOntology();
			AtomicRole role = AtomicRole.create(((OWLObjectProperty) named).getIRI().toString());
			Individual individual = Individual.create(value.getIRI().toString());
			if (!ontology.containsIndividual(individual)) {
				return null;
			}
			if (ontology.isComplexObjectRole(role) || ontology.isComplexObjectRole(role.getInverse())) {
				// a chain or a transitive property is part of it, and HermiT doesn't write all values of such a property into the model
				return JointInstanceCheck.tested(reasoner.getRootOntology().getOWLOntologyManager().getOWLDataFactory()
						.getOWLObjectHasValue(property, value), reasoner);
			}
			return facts.named(facts.partners(role, individual, inverse, (Reasoner) reasoner), reasoner);
		} catch (LinkageError e) {
			return null; // another version of HermiT, without these methods
		}
	}

	private static EntailedFacts of(Reasoner reasoner) {
		if (!reasoner.isConsistent()) { // this also reads changes, if the reasoner does that by itself
			throw new InconsistentOntologyException();
		}
		EntailedFacts ret = KNOWN.get(reasoner.getDLOntology());
		if (ret == null) {
			ret = new EntailedFacts(reasoner);
			KNOWN.put(reasoner.getDLOntology(), ret);
		}
		return ret;
	}

	private synchronized Set<Individual> members(AtomicConcept type, Reasoner reasoner) {
		Set<Individual> ret = new LinkedHashSet<Individual>();
		Map<Individual, Boolean> some = members.get(type);
		if (some != null) {
			for (Map.Entry<Individual, Boolean> each : some.entrySet()) {
				if (each.getValue() == null) {
					each.setValue(follows(Atom.create(type, each.getKey()), reasoner));
				}
				if (each.getValue()) {
					ret.add(each.getKey());
				}
			}
		}
		return ret;
	}

	private synchronized boolean isMember(AtomicConcept type, Individual individual, Reasoner reasoner) {
		Map<Individual, Boolean> some = members.get(type);
		if (some == null || !some.containsKey(individual)) {
			return false; // not even a member in one model
		}
		Boolean known = some.get(individual);
		if (known == null) {
			known = follows(Atom.create(type, individual), reasoner);
			some.put(individual, known);
		}
		return known;
	}

	/** @return the subjects with this object, or the objects of this subject */
	private synchronized Set<Individual> partners(AtomicRole role, Individual individual, boolean ofSubject, Reasoner reasoner) {
		Set<Individual> ret = new LinkedHashSet<Individual>();
		Map<Individual, Map<Individual, Boolean>> bySubject = values.get(role);
		if (bySubject == null) {
			return ret;
		}
		Set<Individual> some;
		if (ofSubject) {
			some = bySubject.containsKey(individual) ? bySubject.get(individual).keySet() : null;
		} else {
			some = subjects.get(role).get(individual);
		}
		if (some == null) {
			return ret;
		}
		for (Individual partner : some) {
			Individual subject = ofSubject ? individual : partner, object = ofSubject ? partner : individual;
			Map<Individual, Boolean> objects = bySubject.get(subject);
			Boolean known = objects.get(object);
			if (known == null) {
				known = follows(Atom.create(role, subject, object), reasoner);
				objects.put(object, known); // the key is there already, so the set that is read here doesn't change
			}
			if (known) {
				ret.add(partner);
			}
		}
		return ret;
	}

	/** @return whether the ontology contradicts itself if this isn't true */
	private static boolean follows(Atom fact, Reasoner reasoner) {
		// getTableau() clears what a question before added to the ontology; it would count as stated here
		return !reasoner.getTableau().isSatisfiable(true, true, null, Collections.singleton(fact), null, null, null,
				new ReasoningTaskDescription(true, "does {0} follow", fact));
	}

	private Set<OWLNamedIndividual> named(Set<Individual> individuals, OWLReasoner reasoner) {
		OWLDataFactory factory = reasoner.getRootOntology().getOWLOntologyManager().getOWLDataFactory();
		Set<OWLNamedIndividual> ret = new LinkedHashSet<OWLNamedIndividual>();
		for (Individual individual : individuals) {
			if (!individual.isAnonymous()) {
				ret.add(factory.getOWLNamedIndividual(IRI.create(individual.getIRI())));
			}
		}
		return ret;
	}

	/** Copies what is true in one model for the individuals of the ontology, before the next question overwrites the model. */
	private void readModel(Reasoner reasoner) {
		Map<Individual, Node> nodes = new LinkedHashMap<Individual, Node>();
		for (Individual individual : reasoner.getDLOntology().getAllIndividuals()) {
			nodes.put(individual, null);
		}
		Tableau tableau = reasoner.getTableau();
		if (!tableau.isSatisfiable(true, true, null, null, null, null, nodes, ReasoningTaskDescription.isABoxSatisfiable())) {
			throw new InconsistentOntologyException();
		}
		Map<Node, List<Individual>> names = new HashMap<Node, List<Individual>>(); // individuals that are one in the model share a node
		Set<Individual> chosen = new LinkedHashSet<Individual>(); // those that HermiT made one with another by choice
		for (Map.Entry<Individual, Node> each : nodes.entrySet()) {
			Node node = each.getValue().getCanonicalNode();
			if (!each.getValue().getCanonicalNodeDependencySet().isEmpty()) {
				chosen.add(each.getKey());
			}
			List<Individual> here = names.get(node);
			if (here == null) {
				here = new ArrayList<Individual>();
				names.put(node, here);
			}
			here.add(each.getKey());
		}
		ExtensionTable.Retrieval types = tableau.getExtensionManager().getBinaryExtensionTable()
				.createRetrieval(new boolean[] { false, false }, ExtensionTable.View.TOTAL);
		for (types.open(); !types.afterLast(); types.next()) {
			Object type = types.getTupleBuffer()[0];
			List<Individual> here = names.get(types.getTupleBuffer()[1]);
			if (here != null && type instanceof AtomicConcept) {
				Map<Individual, Boolean> some = members.get(type);
				if (some == null) {
					some = new LinkedHashMap<Individual, Boolean>();
					members.put((AtomicConcept) type, some);
				}
				for (Individual individual : here) {
					some.put(individual, isCertain(types, chosen.contains(individual)));
				}
			}
		}
		ExtensionTable.Retrieval pairs = tableau.getExtensionManager().getTernaryExtensionTable()
				.createRetrieval(new boolean[] { false, false, false }, ExtensionTable.View.TOTAL);
		for (pairs.open(); !pairs.afterLast(); pairs.next()) {
			Object role = pairs.getTupleBuffer()[0];
			List<Individual> from = names.get(pairs.getTupleBuffer()[1]), to = names.get(pairs.getTupleBuffer()[2]);
			if (from != null && to != null && role instanceof AtomicRole) {
				for (Individual subject : from) {
					for (Individual object : to) {
						putValue((AtomicRole) role, subject, object, isCertain(pairs, chosen.contains(subject) || chosen.contains(object)));
					}
				}
			}
		}
	}

	/** @return true if HermiT wrote it into the model without a choice, so that it is true in every model; null if it needs a test */
	private static Boolean isCertain(ExtensionTable.Retrieval fact, boolean chosen) {
		return !chosen && fact.getDependencySet().isEmpty() ? Boolean.TRUE : null;
	}

	private void putValue(AtomicRole role, Individual subject, Individual object, Boolean certain) {
		Map<Individual, Map<Individual, Boolean>> bySubject = values.get(role);
		if (bySubject == null) {
			bySubject = new HashMap<Individual, Map<Individual, Boolean>>();
			values.put(role, bySubject);
			subjects.put(role, new HashMap<Individual, Set<Individual>>());
		}
		Map<Individual, Boolean> objects = bySubject.get(subject);
		if (objects == null) {
			objects = new LinkedHashMap<Individual, Boolean>();
			bySubject.put(subject, objects);
		}
		objects.put(object, certain);
		Set<Individual> back = subjects.get(role).get(object);
		if (back == null) {
			back = new LinkedHashSet<Individual>();
			subjects.get(role).put(object, back);
		}
		back.add(subject);
	}
}
