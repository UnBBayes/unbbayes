package unbbayes.prs.mebn.kb.extension.ontology.protege;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

import org.semanticweb.HermiT.Reasoner;
import org.semanticweb.HermiT.model.Atom;
import org.semanticweb.HermiT.model.DLOntology;
import org.semanticweb.HermiT.model.Individual;
import org.semanticweb.HermiT.model.Inequality;
import org.semanticweb.HermiT.model.Term;
import org.semanticweb.HermiT.tableau.Node;
import org.semanticweb.HermiT.tableau.ReasoningTaskDescription;
import org.semanticweb.owlapi.model.IRI;
import org.semanticweb.owlapi.model.OWLDataFactory;
import org.semanticweb.owlapi.model.OWLNamedIndividual;
import org.semanticweb.owlapi.reasoner.InconsistentOntologyException;
import org.semanticweb.owlapi.reasoner.OWLReasoner;

/**
 * All names of an individual, like {@link OWLReasoner#getSameIndividuals}, which must not be asked of HermiT 1.3.1: asked for several
 * individuals of one ontology, it can run without end (#3807).
 * <p>
 * An ontology can say, or imply, that two names are one individual. This class finds that in HermiT's two steps, and only the lists
 * between them, where HermiT goes wrong, are its own:
 * <ol>
 * <li>One model of the ontology. Two names that are two individuals in it don't have to be one, so they need no test. That settles nearly
 * all pairs, because most models give each individual one name.</li>
 * <li>One test for each pair that is one individual in that model: does the ontology say so, or did only this model choose it?</li>
 * </ol>
 */
final class SameIndividuals {

	/** What is known about each ontology that a reasoner has read. HermiT makes a new {@link DLOntology} when it reads changes. */
	private static final Map<DLOntology, SameIndividuals> KNOWN = Collections.synchronizedMap(new WeakHashMap<DLOntology, SameIndividuals>());

	/** For each individual, those that are the same one in the model, with itself. */
	private final Map<Individual, List<Individual>> together = new HashMap<Individual, List<Individual>>();
	/** For each individual that was asked for, all its names. */
	private final Map<Individual, Set<Individual>> names = new HashMap<Individual, Set<Individual>>();

	private SameIndividuals() {
		// see of(OWLNamedIndividual, OWLReasoner)
	}

	/**
	 * @return the individual and every other name that the ontology gives it
	 * @throws RuntimeException if the ontology contradicts itself, or if this version of HermiT can't be asked; the caller then leaves its
	 *                          whole question to the reasoner
	 */
	static Set<OWLNamedIndividual> of(OWLNamedIndividual individual, OWLReasoner reasoner) {
		Set<OWLNamedIndividual> ret = new LinkedHashSet<OWLNamedIndividual>();
		ret.add(individual);
		if (!(reasoner instanceof Reasoner)) {
			ret.addAll(reasoner.getSameIndividuals(individual).getEntities());
			return ret;
		}
		OWLDataFactory factory = ((Reasoner) reasoner).getRootOntology().getOWLOntologyManager().getOWLDataFactory();
		for (Individual name : inHermiT(individual, (Reasoner) reasoner)) {
			if (!name.isAnonymous()) {
				ret.add(factory.getOWLNamedIndividual(IRI.create(name.getIRI())));
			}
		}
		return ret;
	}

	/** Like {@link #of}, as HermiT writes individuals, and with the anonymous ones: a statement about one of those is one about this too. */
	static Set<Individual> inHermiT(OWLNamedIndividual individual, Reasoner reasoner) {
		try {
			if (!reasoner.isConsistent()) { // this also reads changes, if the reasoner does that by itself
				throw new InconsistentOntologyException();
			}
			reasoner.getTableau(); // clears what the last isEntailed added to the ontology; HermiT's next answer would count it as stated
			SameIndividuals known = KNOWN.get(reasoner.getDLOntology());
			if (known == null) {
				known = new SameIndividuals();
				KNOWN.put(reasoner.getDLOntology(), known);
			}
			return known.namesOf(Individual.create(individual.getIRI().toString()), reasoner);
		} catch (LinkageError e) {
			throw new IllegalStateException("another version of HermiT", e);
		}
	}

	private synchronized Set<Individual> namesOf(Individual individual, Reasoner reasoner) {
		Set<Individual> ret = names.get(individual);
		if (ret != null) {
			return ret;
		}
		if (!together.containsKey(individual)) {
			readModel(individual, reasoner);
		}
		ret = new LinkedHashSet<Individual>();
		ret.add(individual);
		for (Individual other : together.get(individual)) {
			// what has its names already isn't one of these, or this individual would have been among them
			if (!ret.contains(other) && !names.containsKey(other) && isSame(individual, other, reasoner)) {
				ret.add(other);
			}
		}
		ret = Collections.unmodifiableSet(ret);
		for (Individual name : ret) {
			names.put(name, ret);
		}
		return ret;
	}

	/**
	 * Can the two be different? HermiT's <code>isEntailed</code> does this same test, but it takes no anonymous individuals, and it can
	 * answer yes without a reason: a question asked just before it leaves its own axioms in the tableau. {@link Reasoner#getTableau} clears them.
	 */
	private static boolean isSame(Individual one, Individual other, Reasoner reasoner) {
		return !reasoner.getTableau().isSatisfiable(true, true, Collections.singleton(Atom.create(Inequality.INSTANCE, new Term[] { one, other })),
				null, null, null, null, new ReasoningTaskDescription(true, "is {0} same as {1}", one, other));
	}

	/** Finds which individuals are one in a model. The one asked for can be new to the reasoner, if no statement names it. */
	private void readModel(Individual asked, Reasoner reasoner) {
		names.clear(); // the new one can be the same as those
		Map<Individual, Node> nodes = new HashMap<Individual, Node>();
		nodes.put(asked, null);
		for (Individual individual : together.keySet()) { // others that were asked for
			nodes.put(individual, null);
		}
		for (Individual individual : reasoner.getDLOntology().getAllIndividuals()) {
			nodes.put(individual, null);
		}
		if (!reasoner.getTableau().isSatisfiable(true, true, null, null, null, null, nodes, ReasoningTaskDescription.isABoxSatisfiable())) {
			throw new InconsistentOntologyException();
		}
		Map<Node, List<Individual>> byNode = new HashMap<Node, List<Individual>>();
		for (Map.Entry<Individual, Node> each : nodes.entrySet()) {
			Node node = each.getValue().getCanonicalNode(); // individuals that are one were merged into one node
			List<Individual> here = byNode.get(node);
			if (here == null) {
				here = new ArrayList<Individual>();
				byNode.put(node, here);
			}
			here.add(each.getKey());
			together.put(each.getKey(), here);
		}
	}
}
