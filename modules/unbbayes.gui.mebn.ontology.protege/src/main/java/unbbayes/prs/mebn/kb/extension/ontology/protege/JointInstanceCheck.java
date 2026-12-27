package unbbayes.prs.mebn.kb.extension.ontology.protege;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import org.semanticweb.HermiT.Reasoner;
import org.semanticweb.HermiT.tableau.ReasoningTaskDescription;
import org.semanticweb.HermiT.tableau.Tableau;
import org.semanticweb.owlapi.model.OWLAxiom;
import org.semanticweb.owlapi.model.OWLClassExpression;
import org.semanticweb.owlapi.model.OWLDataFactory;
import org.semanticweb.owlapi.model.OWLDataHasValue;
import org.semanticweb.owlapi.model.OWLNamedIndividual;
import org.semanticweb.owlapi.model.OWLObjectHasValue;
import org.semanticweb.owlapi.model.OWLObjectIntersectionOf;
import org.semanticweb.owlapi.model.OWLObjectPropertyExpression;
import org.semanticweb.owlapi.model.OWLObjectSomeValuesFrom;
import org.semanticweb.owlapi.reasoner.OWLReasoner;

/**
 * Finds the instances of <code>P some Thing</code>, <code>inverse P some ( Q value i and R value j )</code>, <code>D value true</code>
 * and expressions like them with a few tests of the reasoner, instead of one for each individual (#3628).
 * <p>
 * Why: for these shapes {@link OWLReasoner#getInstances(OWLClassExpression, boolean)} of HermiT asks for every individual by itself
 * whether it must be an instance. On the 255 individuals of the VehicleIdentification example one question took 1.5 to 5 seconds, and a
 * PR-OWL 2 query asks dozens.
 * <p>
 * How, for an expression E:
 * <ol>
 * <li>The values of the properties give a set K of individuals that are probably instances of E.</li>
 * <li>The reasoner tests each of K. If one doesn't have to be an instance, this class has no answer. HermiT can list such a value if the
 * ontology leaves open which individual another one is the same as.</li>
 * <li>One test asks whether the ontology can be true while no other individual is an instance of E. If it can, no other individual has to
 * be an instance of E, so K is the whole answer. If it can't, some of them may have to be, for example because a class says that each of
 * its members has a value of P, and this class has no answer.</li>
 * </ol>
 * Without an answer the caller asks the reasoner as before. So an answer is always what the reasoner's own tests say.
 */
final class JointInstanceCheck {

	private JointInstanceCheck() {
		// static helpers only
	}

	/**
	 * @return the named instances of the expression, the same set as
	 *         <code>reasoner.getInstances(expression, false).getFlattened()</code>, or <code>null</code> if the reasoner must be asked:
	 *         for another shape, another reasoner than HermiT, or if the one test doesn't settle it
	 */
	static Set<OWLNamedIndividual> instances(OWLClassExpression expression, OWLReasoner reasoner) {
		return among(null, expression, reasoner);
	}

	/**
	 * Which of the candidates are instances, for a question that also names a class with few members: then nobody else matters, and step 3
	 * is about the other candidates only.
	 * @param candidates the individuals to ask about; null for all
	 * @return the candidates that are instances of the expression, or <code>null</code> if they must be tested one by one
	 */
	static Set<OWLNamedIndividual> among(Set<OWLNamedIndividual> candidates, OWLClassExpression expression, OWLReasoner reasoner) {
		try {
			if (expression == null || !(reasoner instanceof Reasoner) || !reasoner.isConsistent()) {
				return null;
			}
			// not the ontology's list: the knowledge base writes findings into the ontology that the reasoner hasn't read yet
			Set<OWLNamedIndividual> individuals = new LinkedHashSet<OWLNamedIndividual>(
					reasoner.getInstances(factory(reasoner).getOWLThing(), false).getFlattened());
			Set<OWLNamedIndividual> known = known(expression, individuals, reasoner);
			if (known == null) {
				return null;
			}
			if (candidates != null) {
				individuals = candidates;
				known = new LinkedHashSet<OWLNamedIndividual>(known); // it can be the set of all individuals itself
				known.retainAll(candidates);
			}
			return areInstances(known, expression, reasoner) && canBeAll(known, expression, individuals, (Reasoner) reasoner) ? known : null;
		} catch (RuntimeException e) {
			return null; // for example a statement that HermiT can't add: it answers the question in its own way
		} catch (LinkageError e) {
			return null; // another version of HermiT, without these methods
		}
	}

	/**
	 * Like {@link #instances}, but it always has an answer: if the few tests don't settle it, each individual gets its own. That is slow with
	 * hundreds of individuals, so it is for rare questions (#3856).
	 * @param expression not a named class: HermiT answers for that from a list that can be wrong ({@link EntailedFacts})
	 */
	static Set<OWLNamedIndividual> tested(OWLClassExpression expression, OWLReasoner reasoner) {
		Set<OWLNamedIndividual> ret = instances(expression, reasoner);
		if (ret == null) {
			ret = new LinkedHashSet<OWLNamedIndividual>();
			for (OWLNamedIndividual individual : reasoner.getInstances(factory(reasoner).getOWLThing(), false).getFlattened()) {
				if (areInstances(Collections.singleton(individual), expression, reasoner)) {
					ret.add(individual);
				}
			}
		}
		return ret;
	}

	private static OWLDataFactory factory(OWLReasoner reasoner) {
		return reasoner.getRootOntology().getOWLOntologyManager().getOWLDataFactory();
	}

	/** @return the individuals that are instances by the values of their properties; null for a shape that isn't handled */
	private static Set<OWLNamedIndividual> known(OWLClassExpression expression, Set<OWLNamedIndividual> individuals, OWLReasoner reasoner) {
		if (expression.isOWLThing()) {
			return individuals;
		}
		if (expression instanceof OWLObjectSomeValuesFrom) {
			OWLObjectSomeValuesFrom some = (OWLObjectSomeValuesFrom) expression;
			Set<OWLNamedIndividual> values = known(some.getFiller(), individuals, reasoner);
			return values == null ? null : having(some.getProperty(), values, reasoner);
		}
		if (expression instanceof OWLObjectHasValue) {
			OWLObjectHasValue has = (OWLObjectHasValue) expression;
			return has.getValue().isAnonymous() ? null
					: having(has.getProperty(), Collections.singleton(has.getValue().asOWLNamedIndividual()), reasoner);
		}
		if (expression instanceof OWLDataHasValue && !((OWLDataHasValue) expression).getProperty().isAnonymous()) {
			OWLDataHasValue has = (OWLDataHasValue) expression;
			Set<OWLNamedIndividual> ret = new LinkedHashSet<OWLNamedIndividual>();
			for (OWLNamedIndividual individual : individuals) {
				if (DataValues.of(individual, has.getProperty().asOWLDataProperty(), reasoner).contains(has.getValue())) {
					ret.add(individual);
				}
			}
			return ret;
		}
		if (expression instanceof OWLObjectIntersectionOf) {
			Set<OWLNamedIndividual> all = new LinkedHashSet<OWLNamedIndividual>(individuals);
			for (OWLClassExpression operand : ((OWLObjectIntersectionOf) expression).getOperands()) {
				Set<OWLNamedIndividual> some = known(operand, individuals, reasoner);
				if (some == null) {
					return null;
				}
				all.retainAll(some);
			}
			return all;
		}
		return null;
	}

	/** @return the individuals with one of these values of the property */
	private static Set<OWLNamedIndividual> having(OWLObjectPropertyExpression property, Set<OWLNamedIndividual> values, OWLReasoner reasoner) {
		OWLObjectPropertyExpression inverse = property.getInverseProperty().getSimplified();
		Set<OWLNamedIndividual> ret = new LinkedHashSet<OWLNamedIndividual>();
		for (OWLNamedIndividual value : values) {
			ret.addAll(reasoner.getObjectPropertyValues(value, inverse).getFlattened());
		}
		return ret;
	}

	/** @return whether each of these individuals has to be an instance */
	private static boolean areInstances(Set<OWLNamedIndividual> some, OWLClassExpression expression, OWLReasoner reasoner) {
		for (OWLNamedIndividual individual : some) {
			if (!reasoner.isEntailed(factory(reasoner).getOWLClassAssertionAxiom(expression, individual))) {
				return false;
			}
		}
		return true;
	}

	/** @return whether the ontology can be true while no individual but the known ones is an instance */
	private static boolean canBeAll(Set<OWLNamedIndividual> known, OWLClassExpression expression, Set<OWLNamedIndividual> individuals,
			Reasoner reasoner) {
		OWLDataFactory factory = factory(reasoner);
		OWLClassExpression not = factory.getOWLObjectComplementOf(expression);
		List<OWLAxiom> others = new ArrayList<OWLAxiom>();
		for (OWLNamedIndividual individual : individuals) {
			if (!known.contains(individual)) {
				others.add(factory.getOWLClassAssertionAxiom(not, individual));
			}
		}
		if (others.isEmpty()) {
			return true;
		}
		Tableau tableau = reasoner.getTableau(others.toArray(new OWLAxiom[0]));
		try {
			return tableau.isSatisfiable(true, true, null, null, null, null, null, ReasoningTaskDescription.isABoxSatisfiable());
		} finally {
			tableau.clearAdditionalDLOntology(); // it may be the reasoner's own, which goes on without these statements
		}
	}
}
