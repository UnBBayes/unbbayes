package unbbayes.prs.mebn.kb.extension.ontology.protege;

import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

import org.semanticweb.HermiT.Reasoner;
import org.semanticweb.HermiT.model.AtomicRole;
import org.semanticweb.HermiT.model.Constant;
import org.semanticweb.HermiT.model.DLOntology;
import org.semanticweb.HermiT.model.Individual;
import org.semanticweb.owlapi.model.IRI;
import org.semanticweb.owlapi.model.OWLDataFactory;
import org.semanticweb.owlapi.model.OWLDataProperty;
import org.semanticweb.owlapi.model.OWLLiteral;
import org.semanticweb.owlapi.model.OWLNamedIndividual;
import org.semanticweb.owlapi.reasoner.OWLReasoner;

/**
 * The values of a data property, like {@link OWLReasoner#getDataPropertyValues}, without ordering all data properties first (#3628).
 * <p>
 * HermiT lists the values that the ontology states for the property or for a property below it. To know which ones are below, it compares
 * all data properties with each other, which took 2 to 5 seconds each time a PR-OWL 2 model was opened. But only the properties with a
 * stated value of this individual matter, and that is one or two. This class asks HermiT about those alone.
 * <p>
 * One difference: if the ontology says that two properties are equivalent, the values of one are also those of the other. HermiT 1.3.1's
 * own method leaves them out.
 */
public final class DataValues {

	/**
	 * Which property is below which one, for each ontology that a reasoner has read. HermiT makes a new {@link DLOntology} when it reads
	 * changes, so an answer never outlives them.
	 */
	private static final Map<DLOntology, Map<String, Boolean>> BELOW = Collections.synchronizedMap(new WeakHashMap<DLOntology, Map<String, Boolean>>());

	private DataValues() {
		// static helpers only
	}

	/** @return the values that the ontology states for the property, for an equivalent one or for one below it */
	public static Set<OWLLiteral> of(OWLNamedIndividual individual, OWLDataProperty property, OWLReasoner reasoner) {
		if (reasoner instanceof Reasoner) {
			try {
				return stated(individual, property, (Reasoner) reasoner);
			} catch (RuntimeException e) {
				// the reasoner answers, or says itself what is wrong
			} catch (LinkageError e) {
				// another version of HermiT, without these methods
			}
		}
		return reasoner.getDataPropertyValues(individual, property);
	}

	private static Set<OWLLiteral> stated(OWLNamedIndividual individual, OWLDataProperty property, Reasoner reasoner) {
		// the ontology can say that one individual has several names; this also reads changes, if the reasoner does that by itself
		Set<OWLNamedIndividual> names = new LinkedHashSet<OWLNamedIndividual>(reasoner.getSameIndividuals(individual).getEntities());
		names.add(individual);
		OWLDataFactory factory = reasoner.getRootOntology().getOWLOntologyManager().getOWLDataFactory();
		Set<OWLLiteral> ret = new LinkedHashSet<OWLLiteral>();
		for (Map.Entry<AtomicRole, Map<Individual, Set<Constant>>> stated : reasoner.getDLOntology().getDataPropertyAssertions().entrySet()) {
			Set<Constant> values = new LinkedHashSet<Constant>();
			for (OWLNamedIndividual name : names) {
				Set<Constant> some = stated.getValue().get(Individual.create(name.getIRI().toString()));
				if (some != null) {
					values.addAll(some);
				}
			}
			if (!values.isEmpty() && isBelow(stated.getKey().getIRI(), property, reasoner, factory)) {
				for (Constant value : values) {
					ret.add(literal(value, factory));
				}
			}
		}
		return ret;
	}

	/** @return whether each value of the first property is one of the second */
	private static boolean isBelow(String iri, OWLDataProperty property, Reasoner reasoner, OWLDataFactory factory) {
		if (iri.equals(property.getIRI().toString())) {
			return true;
		}
		Map<String, Boolean> known = BELOW.get(reasoner.getDLOntology());
		if (known == null) {
			known = Collections.synchronizedMap(new HashMap<String, Boolean>());
			BELOW.put(reasoner.getDLOntology(), known);
		}
		String pair = iri + " " + property.getIRI();
		Boolean ret = known.get(pair);
		if (ret == null) {
			ret = reasoner.isEntailed(factory.getOWLSubDataPropertyOfAxiom(factory.getOWLDataProperty(IRI.create(iri)), property));
			known.put(pair, ret);
		}
		return ret;
	}

	/** HermiT keeps a text and its language together, as in <code>casa@pt</code>. */
	private static OWLLiteral literal(Constant value, OWLDataFactory factory) {
		String text = value.getLexicalForm();
		if (value.getDatatypeURI().equals("http://www.w3.org/1999/02/22-rdf-syntax-ns#PlainLiteral")) {
			int at = text.lastIndexOf('@');
			return factory.getOWLLiteral(text.substring(0, at), text.substring(at + 1));
		}
		return factory.getOWLLiteral(text, factory.getOWLDatatype(IRI.create(value.getDatatypeURI())));
	}
}
