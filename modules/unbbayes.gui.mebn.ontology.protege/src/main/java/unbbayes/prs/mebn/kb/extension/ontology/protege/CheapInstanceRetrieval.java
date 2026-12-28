package unbbayes.prs.mebn.kb.extension.ontology.protege;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import org.semanticweb.owlapi.model.ClassExpressionType;
import org.semanticweb.owlapi.model.OWLClassExpression;
import org.semanticweb.owlapi.model.OWLDataHasValue;
import org.semanticweb.owlapi.model.OWLDataFactory;
import org.semanticweb.owlapi.model.OWLDataProperty;
import org.semanticweb.owlapi.model.OWLIndividual;
import org.semanticweb.owlapi.model.OWLNamedIndividual;
import org.semanticweb.owlapi.model.OWLObjectHasValue;
import org.semanticweb.owlapi.model.OWLObjectIntersectionOf;
import org.semanticweb.owlapi.model.OWLObjectOneOf;
import org.semanticweb.owlapi.model.OWLObjectPropertyExpression;
import org.semanticweb.owlapi.reasoner.OWLReasoner;

/**
 * Answers the class-expression queries of {@link OWL2KnowledgeBase#getOWLIndividuals(String, OWLReasoner, org.semanticweb.owlapi.model.OWLOntology)}
 * that name an individual (<code>inverse P value i</code>, <code>P value i</code>, <code>{i}</code> and conjunctions of those)
 * from the reasoner's cheap lookups, instead of {@link OWLReasoner#getInstances(OWLClassExpression, boolean)} (#2617).
 * <p>
 * Why: for an anonymous class expression HermiT runs one satisfiability test per candidate individual, about 4 ms each on
 * the 255 individuals of the VehicleIdentification example, so every such query took 1.1 s, and a PR-OWL 2 query asks
 * for hundreds. For these expression shapes there is a direct answer: a named individual <code>x</code> is an instance of
 * <code>P value i</code> if and only if the ontology entails <code>P(x, i)</code>. {@link EntailedFacts} reads such facts, and the members
 * of a named class, from one model of the ontology, and tests those that aren't certain. HermiT's own lists of them are as fast, but
 * they can be wrong (#3855, #3856), so they are only used for another reasoner.
 * <p>
 * Every other shape (<code>some</code>, <code>only</code>, negation, ...) is not handled: {@link #instances(OWLClassExpression, OWLReasoner)} returns <code>null</code> and the caller asks the
 * reasoner as before. A conjunction is handled when at least one operand is cheap to list; each remaining operand is
 * then checked for those candidates only, by the reasoner's entailment test, so the answer stays exact. If there are more than two
 * candidates, {@link JointInstanceCheck} tests those that don't fit together.
 */
public final class CheapInstanceRetrieval {

	private CheapInstanceRetrieval() {
		// static helpers only
	}

	/**
	 * Every question for the individuals of an expression goes through here: the lookups of this class come first, then
	 * {@link JointInstanceCheck}, and the reasoner's slow way only if neither has an answer (#3628).
	 * @param expression the class expression to query
	 * @param reasoner the reasoner holding the ontology
	 * @return the named instances of the expression, never <code>null</code>
	 */
	public static Set<OWLNamedIndividual> allInstances(OWLClassExpression expression, OWLReasoner reasoner) {
		Set<OWLNamedIndividual> ret = instances(expression, reasoner);
		if (ret == null) {
			ret = JointInstanceCheck.instances(expression, reasoner);
		}
		return ret != null ? ret : reasoner.getInstances(expression, false).getFlattened();
	}

	/**
	 * @param expression the class expression to query
	 * @param reasoner the reasoner holding the ontology
	 * @return the named instances of the expression (the same set as
	 *         <code>reasoner.getInstances(expression, false).getFlattened()</code>), or <code>null</code> if the
	 *         expression has a shape this class does not answer, in which case the reasoner must be asked.
	 */
	public static Set<OWLNamedIndividual> instances(OWLClassExpression expression, OWLReasoner reasoner) {
		if (expression == null || reasoner == null) {
			return null;
		}
		try {
			return cheapInstances(expression, reasoner);
		} catch (RuntimeException e) {
			// e.g. an unsupported entailment type: let the reasoner answer the whole query
			return null;
		}
	}

	/**
	 * The values of an object property, like {@link OWLReasoner#getObjectPropertyValues}, without those that are only possible and with those
	 * that HermiT misses (#3855).
	 * <p>
	 * A value with several names is still listed as HermiT lists it, often under one of them: for a model each name is an entity of its own,
	 * and one finding for each name would contradict the others.
	 * @return the values, first those that HermiT lists, in its order
	 */
	public static Set<OWLNamedIndividual> values(OWLNamedIndividual individual, OWLObjectPropertyExpression property, OWLReasoner reasoner) {
		Set<OWLNamedIndividual> listed = reasoner.getObjectPropertyValues(individual, property).getFlattened();
		try {
			Set<OWLNamedIndividual> tested = EntailedFacts.having(property.getInverseProperty(), individual, reasoner);
			if (tested == null || tested.equals(listed)) {
				return listed;
			}
			Set<OWLNamedIndividual> ret = new LinkedHashSet<OWLNamedIndividual>(listed);
			ret.retainAll(tested);
			for (OWLNamedIndividual value : tested) {
				if (Collections.disjoint(SameIndividuals.of(value, reasoner), ret)) {
					ret.add(value);
				}
			}
			return ret;
		} catch (RuntimeException e) {
			return listed; // it couldn't be tested
		}
	}

	/** The instances of an expression of a cheap shape; <code>null</code> if the shape is not cheap. */
	private static Set<OWLNamedIndividual> cheapInstances(OWLClassExpression expression, OWLReasoner reasoner) {
		ClassExpressionType type = expression.getClassExpressionType();
		if (type == ClassExpressionType.OBJECT_HAS_VALUE) {
			OWLObjectHasValue hasValue = (OWLObjectHasValue) expression;
			if (hasValue.getValue().isAnonymous()) {
				return null;
			}
			// each one tested, because HermiT's own lists, used below for other reasoners, can hold one that is only possible, or miss one (#3856)
			Set<OWLNamedIndividual> tested = EntailedFacts.having(hasValue.getProperty(), hasValue.getValue().asOWLNamedIndividual(), reasoner);
			if (tested != null) {
				return tested;
			}
			// x is an instance of "P value i" iff P(x, i), that is, iff x is a value of i for the inverse of P;
			// i stands for every individual the ontology entails to be the same as i (no unique name assumption)
			Set<OWLNamedIndividual> ret = new LinkedHashSet<OWLNamedIndividual>();
			for (OWLNamedIndividual same : SameIndividuals.of(hasValue.getValue().asOWLNamedIndividual(), reasoner)) {
				ret.addAll(reasoner.getObjectPropertyValues(same,
						hasValue.getProperty().getInverseProperty().getSimplified()).getFlattened());
			}
			// and so does every individual the ontology entails to be the same as one of those
			for (OWLNamedIndividual found : new ArrayList<OWLNamedIndividual>(ret)) {
				ret.addAll(SameIndividuals.of(found, reasoner));
			}
			return ret;
		}
		if (type == ClassExpressionType.OBJECT_ONE_OF) {
			Set<OWLNamedIndividual> ret = new LinkedHashSet<OWLNamedIndividual>();
			for (OWLIndividual individual : ((OWLObjectOneOf) expression).getIndividuals()) {
				if (individual.isAnonymous()) {
					return null;
				}
				// {i} holds for i and for every individual the ontology entails to be the same as i
				ret.addAll(SameIndividuals.of(individual.asOWLNamedIndividual(), reasoner));
			}
			return ret;
		}
		if (type == ClassExpressionType.OWL_CLASS && !expression.isAnonymous()) {
			// the same for the members of a class (#3855)
			Set<OWLNamedIndividual> tested = EntailedFacts.membersOf(expression.asOWLClass(), reasoner);
			return tested != null ? tested : flatten(reasoner.getInstances(expression, false).getFlattened());
		}
		if (type == ClassExpressionType.OBJECT_INTERSECTION_OF) {
			Set<OWLNamedIndividual> candidates = null;
			List<OWLClassExpression> others = new ArrayList<OWLClassExpression>();
			for (OWLClassExpression operand : ((OWLObjectIntersectionOf) expression).getOperands()) {
				Set<OWLNamedIndividual> operandInstances = isCheap(operand) ? cheapInstances(operand, reasoner) : null;
				if (operandInstances == null) {
					others.add(operand);
				} else if (candidates == null) {
					candidates = new LinkedHashSet<OWLNamedIndividual>(operandInstances);
				} else {
					candidates.retainAll(operandInstances);
				}
			}
			if (candidates == null) {
				return null; // nothing cheap to start from
			}
			for (OWLClassExpression other : others) {
				// one test for all that don't fit, not one for each: the reader of .owl files asks this for every random variable (#3628)
				Set<OWLNamedIndividual> fitting = candidates.size() > 2 ? JointInstanceCheck.among(candidates, other, reasoner) : null;
				if (fitting != null) {
					candidates.retainAll(fitting);
					continue;
				}
				for (java.util.Iterator<OWLNamedIndividual> it = candidates.iterator(); it.hasNext();) {
					if (!isInstance(other, it.next(), reasoner)) {
						it.remove();
					}
				}
			}
			return candidates;
		}
		return null;
	}

	/** True for the shapes {@link #cheapInstances} answers without a reasoning task per individual. */
	private static boolean isCheap(OWLClassExpression operand) {
		ClassExpressionType type = operand.getClassExpressionType();
		return type == ClassExpressionType.OBJECT_HAS_VALUE
				|| type == ClassExpressionType.OBJECT_ONE_OF
				|| (type == ClassExpressionType.OWL_CLASS && !operand.isAnonymous());
	}

	/** Whether the named individual is an instance of the expression, by the cheapest exact test. */
	private static boolean isInstance(OWLClassExpression expression, OWLNamedIndividual individual, OWLReasoner reasoner) {
		ClassExpressionType type = expression.getClassExpressionType();
		if (type == ClassExpressionType.OBJECT_HAS_VALUE) {
			OWLObjectHasValue hasValue = (OWLObjectHasValue) expression;
			if (!hasValue.getValue().isAnonymous()
					&& reasoner.getObjectPropertyValues(individual, hasValue.getProperty()).containsEntity(
							hasValue.getValue().asOWLNamedIndividual())) {
				return true;
			}
		} else if (type == ClassExpressionType.DATA_HAS_VALUE) {
			OWLDataHasValue hasValue = (OWLDataHasValue) expression;
			if (!hasValue.getProperty().isAnonymous()) {
				OWLDataProperty property = hasValue.getProperty().asOWLDataProperty();
				if (DataValues.of(individual, property, reasoner).contains(hasValue.getValue())) {
					return true;
				}
			}
		}
		// not found by the lookups (or another shape): the entailment test decides, so a literal written
		// another way ("false" and "false"^^xsd:boolean) is not missed
		OWLDataFactory factory = reasoner.getRootOntology().getOWLOntologyManager().getOWLDataFactory();
		return reasoner.isEntailed(factory.getOWLClassAssertionAxiom(expression, individual));
	}

	private static Set<OWLNamedIndividual> flatten(Collection<? extends OWLNamedIndividual> individuals) {
		return new LinkedHashSet<OWLNamedIndividual>(new HashSet<OWLNamedIndividual>(individuals));
	}
}
