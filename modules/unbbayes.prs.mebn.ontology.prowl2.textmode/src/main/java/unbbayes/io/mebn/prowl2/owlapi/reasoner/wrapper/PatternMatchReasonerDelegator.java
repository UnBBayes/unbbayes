package unbbayes.io.mebn.prowl2.owlapi.reasoner.wrapper;

import java.util.List;
import java.util.Set;

import org.semanticweb.owlapi.model.AxiomType;
import org.semanticweb.owlapi.model.OWLAnnotationProperty;
import org.semanticweb.owlapi.model.OWLAxiom;
import org.semanticweb.owlapi.model.OWLClass;
import org.semanticweb.owlapi.model.OWLClassExpression;
import org.semanticweb.owlapi.model.OWLClassExpressionVisitor;
import org.semanticweb.owlapi.model.OWLDataAllValuesFrom;
import org.semanticweb.owlapi.model.OWLDataExactCardinality;
import org.semanticweb.owlapi.model.OWLDataHasValue;
import org.semanticweb.owlapi.model.OWLDataMaxCardinality;
import org.semanticweb.owlapi.model.OWLDataMinCardinality;
import org.semanticweb.owlapi.model.OWLDataProperty;
import org.semanticweb.owlapi.model.OWLDataPropertyExpression;
import org.semanticweb.owlapi.model.OWLDataSomeValuesFrom;
import org.semanticweb.owlapi.model.OWLLiteral;
import org.semanticweb.owlapi.model.OWLNamedIndividual;
import org.semanticweb.owlapi.model.OWLObject;
import org.semanticweb.owlapi.model.OWLObjectAllValuesFrom;
import org.semanticweb.owlapi.model.OWLObjectComplementOf;
import org.semanticweb.owlapi.model.OWLObjectExactCardinality;
import org.semanticweb.owlapi.model.OWLObjectHasSelf;
import org.semanticweb.owlapi.model.OWLObjectHasValue;
import org.semanticweb.owlapi.model.OWLObjectIntersectionOf;
import org.semanticweb.owlapi.model.OWLObjectInverseOf;
import org.semanticweb.owlapi.model.OWLObjectMaxCardinality;
import org.semanticweb.owlapi.model.OWLObjectMinCardinality;
import org.semanticweb.owlapi.model.OWLObjectOneOf;
import org.semanticweb.owlapi.model.OWLObjectProperty;
import org.semanticweb.owlapi.model.OWLObjectPropertyExpression;
import org.semanticweb.owlapi.model.OWLObjectSomeValuesFrom;
import org.semanticweb.owlapi.model.OWLObjectUnionOf;
import org.semanticweb.owlapi.model.OWLOntology;
import org.semanticweb.owlapi.model.OWLOntologyChange;
import org.semanticweb.owlapi.model.OWLPropertyExpression;
import org.semanticweb.owlapi.model.OWLPropertyExpressionVisitor;
import org.semanticweb.owlapi.reasoner.BufferingMode;
import org.semanticweb.owlapi.reasoner.FreshEntityPolicy;
import org.semanticweb.owlapi.reasoner.IndividualNodeSetPolicy;
import org.semanticweb.owlapi.reasoner.InferenceType;
import org.semanticweb.owlapi.reasoner.Node;
import org.semanticweb.owlapi.reasoner.NodeSet;
import org.semanticweb.owlapi.reasoner.OWLReasoner;
import org.semanticweb.owlapi.util.Version;

import unbbayes.util.Debug;

/**
 * This reasoner will delegate
 * to other reasoners if a class expression has
 * names/labels matching with specified pattern.
 * @author Shou Matsumoto
 */
public class PatternMatchReasonerDelegator implements OWLReasoner {
	
	/**
	 * Default name of this reasoner.
	 * @see #getReasonerName()
	 */
	public static final String REASONER_NAME = "Pattern Match Reasoner";
    
	private static final Version VERSION = new Version(1, 0, 0, 0);
	
	private String pattern;
	private OWLReasoner onMatch;
	private OWLReasoner onNoMatch;

	private boolean isToMatchRecursive = false;

	/**
	 * Default constructor method initializing fields.
	 * @param pattern : naming pattern to check for
	 * @param onMatch : reasoner to delegate if pattern matches.
	 * @param onNoMatch : reasoner to delegate if pattern does not match.
	 * This is the default reasoner in general.
	 * @return new instance
	 */
	public static OWLReasoner getInstance(String pattern, OWLReasoner onMatch, OWLReasoner onNoMatch) {
		
		// basic assertions
		if (onMatch == null 
				|| onNoMatch == null) {
			throw new IllegalArgumentException("Null delegators are not supported. Please, specify both reasoners.");
		}
		
		PatternMatchReasonerDelegator ret = new PatternMatchReasonerDelegator();
		ret.setOnMatch(onMatch);
		ret.setOnNoMatch(onNoMatch);
		
		// make sure pattern is non-null
		if (pattern == null) {
			pattern = "";
		}
		ret.setPattern(pattern);
		
		return ret;
	}

	/**
	 * Default reasoner is protected
	 * to allow inheritance, but not public.
	 */
	protected PatternMatchReasonerDelegator() {}

	

	@Override
	public String getReasonerName() {
		return REASONER_NAME;
	}

	@Override
	public Version getReasonerVersion() {
		return VERSION;
	}

	@Override
	public BufferingMode getBufferingMode() {
		return getOnNoMatch().getBufferingMode();
	}

	@Override
	public void flush() {
		getOnMatch().flush();
		getOnNoMatch().flush();
	}

	@Override
	public List<OWLOntologyChange> getPendingChanges() {
		return getOnNoMatch().getPendingChanges();
	}

	@Override
	public Set<OWLAxiom> getPendingAxiomAdditions() {
		return getOnNoMatch().getPendingAxiomAdditions();
	}

	@Override
	public Set<OWLAxiom> getPendingAxiomRemovals() {
		return getOnNoMatch().getPendingAxiomRemovals();
	}

	@Override
	public OWLOntology getRootOntology() {
		return getOnNoMatch().getRootOntology();
	}

	@Override
	public void interrupt() {
		getOnMatch().interrupt();
		getOnNoMatch().interrupt();
	}

	@Override
	public void precomputeInferences(InferenceType... inferenceTypes) {
		getOnMatch().precomputeInferences(inferenceTypes);
		getOnNoMatch().precomputeInferences(inferenceTypes);
	}

	@Override
	public boolean isPrecomputed(InferenceType inferenceType) {
		return getOnNoMatch().isPrecomputed(inferenceType);
	}

	@Override
	public Set<InferenceType> getPrecomputableInferenceTypes() {
		return getOnNoMatch().getPrecomputableInferenceTypes();
	}

	@Override
	public boolean isConsistent() {
		return getOnMatch().isConsistent() && getOnNoMatch().isConsistent();
	}

	@Override
	public boolean isSatisfiable(OWLClassExpression classExpression) {
		
		if (hasMatch(classExpression)) {
			return getOnMatch().isSatisfiable(classExpression);
		} else {
			return getOnNoMatch().isSatisfiable(classExpression);
		}
		
	}

	/**
	 * Visits the class expression and check for
	 * occurrence of {@link #getPattern()}
	 * @param owlObject
	 * @return : true if there was a match of {@link #getPattern()}
	 * in the classExpression. False otherwise.
	 */
	public boolean hasMatch(OWLObject owlObject) {
		
		// basic assertion
		if (owlObject == null) {
			Debug.println(getClass(), "OWL object is null. Skip label/name pattern matching.");
			return false;
		}
		
		// if name/label already matches with pattern, return immediately
		if (owlObject.toString().matches(getPattern())) {
			Debug.println(getClass(), getPattern() + " matched " + owlObject.toString());
			return true;
		}
		
		if (!isToMatchRecursive()) {
			// do not go deeper into the tree structure.
			return false;	// didn't find matching element
		}
		
		// go deeper into the tree structure, if this is an expression
		if (owlObject instanceof OWLClassExpression) {
			OWLClassExpression classExpression = (OWLClassExpression) owlObject;
			Boolean match = hasMatch(classExpression);
			Debug.println(getClass(), getPattern() + (match?" matched ":" didn't match ") + owlObject.toString());
			return match;
		}
		if (owlObject instanceof OWLPropertyExpression) {
			OWLPropertyExpression propertyExpression = (OWLPropertyExpression) owlObject;
			Boolean match = hasMatch(propertyExpression);
			Debug.println(getClass(), getPattern() + (match?" matched ":" didn't match ") + owlObject.toString());
			return match;
		}
		
		Debug.println(getClass(), getPattern() + " didn't match " + owlObject.toString());
		return false;
		
	}
	/**
	 * Visits the class expression and check for
	 * occurrence of {@link #getPattern()}
	 * @param classExpression
	 * @return : true if there was a match of {@link #getPattern()}
	 * in the classExpression. False otherwise.
	 */
	protected Boolean hasMatch(OWLClassExpression classExpression) {
		
		// basic assertion
		if (classExpression == null) {
			return false;
		}
		
		// if name/label already matches with pattern, return immediately
		if (classExpression.toString().matches(getPattern())) {
			return true;
		}
		

		if (!isToMatchRecursive()) {
			// do not go deeper into the tree structure.
			return false;	// didn't find matching element
		}
		
		// using an array so that we can pass it by reference
		final Boolean[] ret = {null};
		
		// recursively access components of class expression
		classExpression.accept(new OWLClassExpressionVisitor() {
			public void visit(OWLClass ce) {
				ret[0] = ce.toString().matches(getPattern());
			}
			public void visit(OWLObjectIntersectionOf ce) {
				ret[0] = ce.operands().anyMatch(op -> hasMatch(op));
			}
			public void visit(OWLObjectUnionOf ce) {
				ret[0] = ce.operands().anyMatch(op -> hasMatch(op));
			}
			public void visit(OWLObjectComplementOf ce) {
				ret[0] = hasMatch(ce.getOperand());
			}
			public void visit(OWLObjectSomeValuesFrom ce) {
				ret[0] = hasMatch(ce.getProperty()) || hasMatch(ce.getFiller());
			}
			public void visit(OWLObjectAllValuesFrom ce) {
				ret[0] = hasMatch(ce.getProperty()) || hasMatch(ce.getFiller());
			}
			public void visit(OWLObjectHasValue ce) {
				ret[0] = hasMatch(ce.getProperty()) || hasMatch(ce.getFiller());
			}
			public void visit(OWLObjectMinCardinality ce) {
				ret[0] = hasMatch(ce.getProperty()) || hasMatch(ce.getFiller());
			}
			public void visit(OWLObjectExactCardinality ce) {
				ret[0] = hasMatch(ce.getProperty()) || hasMatch(ce.getFiller());
			}
			public void visit(OWLObjectMaxCardinality ce) {
				ret[0] = hasMatch(ce.getProperty()) || hasMatch(ce.getFiller());
			}
			public void visit(OWLObjectHasSelf ce) {
				ret[0] = hasMatch(ce.getProperty());
			}
			public void visit(OWLObjectOneOf ce) {
				ret[0] = ce.individuals().anyMatch(ind -> hasMatch(ind));
			}
			public void visit(OWLDataSomeValuesFrom ce) {
				ret[0] = hasMatch(ce.getProperty()) || hasMatch(ce.getFiller());
			}
			public void visit(OWLDataAllValuesFrom ce) {
				ret[0] = hasMatch(ce.getProperty()) || hasMatch(ce.getFiller());
			}
			public void visit(OWLDataHasValue ce) {
				ret[0] = hasMatch(ce.getProperty()) || hasMatch(ce.getFiller());
			}
			public void visit(OWLDataMinCardinality ce) {
				ret[0] = hasMatch(ce.getProperty()) || hasMatch(ce.getFiller());
			}
			public void visit(OWLDataExactCardinality ce) {
				ret[0] = hasMatch(ce.getProperty()) || hasMatch(ce.getFiller());
			}
			public void visit(OWLDataMaxCardinality ce) {
				ret[0] = hasMatch(ce.getProperty()) || hasMatch(ce.getFiller());
			}
		});
		
		return ret[0];
		
	}
	
	/**
	 * Visits the property expression and check for
	 * occurrence of {@link #getPattern()}
	 * @param propertyExpression
	 * @return : true if there was a match of {@link #getPattern()}
	 * in the propertyExpression. False otherwise.
	 */
	protected Boolean hasMatch(OWLPropertyExpression propertyExpression) {
		
		// basic assertion
		if (propertyExpression == null) {
			return false;
		}
		
		// if name/label already matches with pattern, return immediately
		if (propertyExpression.toString().matches(getPattern())) {
			return true;
		}
		
		if (!isToMatchRecursive()) {
			// do not go deeper into the tree structure.
			return false;	// didn't find matching element
		}
		
		// using an array so that we can pass it by reference
		final Boolean[] ret = {null};
		
		// recursively access components of expression
		propertyExpression.accept(new OWLPropertyExpressionVisitor() {
			public void visit(OWLObjectProperty property) {
				ret[0] = property.toString().matches(getPattern());
			}
			public void visit(OWLDataProperty property) {
				ret[0] = property.toString().matches(getPattern());
			}
			public void visit(OWLAnnotationProperty property) {
				ret[0] = property.toString().matches(getPattern());
			}
			public void visit(OWLObjectInverseOf property) {
				ret[0] = hasMatch(property.getInverse());
			}
		});
		
		return ret[0];
		
	}

	@Override
	public Node<OWLClass> getUnsatisfiableClasses() {
		return getOnNoMatch().getUnsatisfiableClasses();
	}

	@Override
	public boolean isEntailed(OWLAxiom axiom) {
		if (hasMatch(axiom)) {
			return getOnMatch().isEntailed(axiom);
		} else {
			return getOnNoMatch().isEntailed(axiom);
		}
	}

	@Override
	public boolean isEntailed(Set<? extends OWLAxiom> axioms) {
		boolean ret = true;
		for (OWLAxiom axiom : axioms) {
			ret = ret && this.isEntailed(axiom);
			if (ret == false) {
				break;
			}
		}
		return ret;
	}

	@Override
	public boolean isEntailmentCheckingSupported(AxiomType<?> axiomType) {
		return getOnNoMatch().isEntailmentCheckingSupported(axiomType);
	}

	@Override
	public Node<OWLClass> getTopClassNode() {
		return getOnNoMatch().getTopClassNode();
	}

	@Override
	public Node<OWLClass> getBottomClassNode() {
		return getOnNoMatch().getBottomClassNode();
	}

	@Override
	public NodeSet<OWLClass> getSubClasses(OWLClassExpression ce, boolean direct) {
		if (hasMatch(ce)) {
			return getOnMatch().getSubClasses(ce, direct);
		} else {
			return getOnNoMatch().getSubClasses(ce, direct);
		}
	}

	@Override
	public NodeSet<OWLClass> getSuperClasses(OWLClassExpression ce, boolean direct) {
		if (hasMatch(ce)) {
			return getOnMatch().getSuperClasses(ce, direct);
		} else {
			return getOnNoMatch().getSuperClasses(ce, direct);
		}
	}

	@Override
	public Node<OWLClass> getEquivalentClasses(OWLClassExpression ce) {
		if (hasMatch(ce)) {
			return getOnMatch().getEquivalentClasses(ce);
		} else {
			return getOnNoMatch().getEquivalentClasses(ce);
		}
	}

	@Override
	public NodeSet<OWLClass> getDisjointClasses(OWLClassExpression ce) {
		if (hasMatch(ce)) {
			return getOnMatch().getDisjointClasses(ce);
		} else {
			return getOnNoMatch().getDisjointClasses(ce);
		}
	}

	@Override
	public Node<OWLObjectPropertyExpression> getTopObjectPropertyNode() {
		return getOnNoMatch().getTopObjectPropertyNode();
	}

	@Override
	public Node<OWLObjectPropertyExpression> getBottomObjectPropertyNode() {
		return getOnNoMatch().getBottomObjectPropertyNode();
	}

	@Override
	public NodeSet<OWLObjectPropertyExpression> getSubObjectProperties(OWLObjectPropertyExpression pe, boolean direct) {
		if (hasMatch(pe)) {
			return getOnMatch().getSubObjectProperties(pe, direct);
		} else {
			return getOnNoMatch().getSubObjectProperties(pe, direct);
		}
	}

	@Override
	public NodeSet<OWLObjectPropertyExpression> getSuperObjectProperties(OWLObjectPropertyExpression pe,
			boolean direct) {
		if (hasMatch(pe)) {
			return getOnMatch().getSuperObjectProperties(pe, direct);
		} else {
			return getOnNoMatch().getSuperObjectProperties(pe, direct);
		}
	}

	@Override
	public Node<OWLObjectPropertyExpression> getEquivalentObjectProperties(OWLObjectPropertyExpression pe) {
		if (hasMatch(pe)) {
			return getOnMatch().getEquivalentObjectProperties(pe);
		} else {
			return getOnNoMatch().getEquivalentObjectProperties(pe);
		}
	}

	@Override
	public NodeSet<OWLObjectPropertyExpression> getDisjointObjectProperties(OWLObjectPropertyExpression pe) {
		if (hasMatch(pe)) {
			return getOnMatch().getDisjointObjectProperties(pe);
		} else {
			return getOnNoMatch().getDisjointObjectProperties(pe);
		}
	}

	@Override
	public Node<OWLObjectPropertyExpression> getInverseObjectProperties(OWLObjectPropertyExpression pe) {
		if (hasMatch(pe)) {
			return getOnMatch().getInverseObjectProperties(pe);
		} else {
			return getOnNoMatch().getInverseObjectProperties(pe);
		}
	}

	@Override
	public NodeSet<OWLClass> getObjectPropertyDomains(OWLObjectPropertyExpression pe, boolean direct) {
		if (hasMatch(pe)) {
			return getOnMatch().getObjectPropertyDomains(pe, direct);
		} else {
			return getOnNoMatch().getObjectPropertyDomains(pe, direct);
		}
	}

	@Override
	public NodeSet<OWLClass> getObjectPropertyRanges(OWLObjectPropertyExpression pe, boolean direct) {
		if (hasMatch(pe)) {
			return getOnMatch().getObjectPropertyRanges(pe, direct);
		} else {
			return getOnNoMatch().getObjectPropertyRanges(pe, direct);
		}
	}

	@Override
	public Node<OWLDataProperty> getTopDataPropertyNode() {
		return getOnNoMatch().getTopDataPropertyNode();
	}

	@Override
	public Node<OWLDataProperty> getBottomDataPropertyNode() {
		return getOnNoMatch().getBottomDataPropertyNode();
	}

	@Override
	public NodeSet<OWLDataProperty> getSubDataProperties(OWLDataProperty pe, boolean direct) {
		if (hasMatch(pe)) {
			return getOnMatch().getSubDataProperties(pe, direct);
		} else {
			return getOnNoMatch().getSubDataProperties(pe, direct);
		}
	}

	@Override
	public NodeSet<OWLDataProperty> getSuperDataProperties(OWLDataProperty pe, boolean direct) {
		if (hasMatch(pe)) {
			return getOnMatch().getSuperDataProperties(pe, direct);
		} else {
			return getOnNoMatch().getSuperDataProperties(pe, direct);
		}
	}

	@Override
	public Node<OWLDataProperty> getEquivalentDataProperties(OWLDataProperty pe) {
		if (hasMatch(pe)) {
			return getOnMatch().getEquivalentDataProperties(pe);
		} else {
			return getOnNoMatch().getEquivalentDataProperties(pe);
		}
	}

	@Override
	public NodeSet<OWLDataProperty> getDisjointDataProperties(OWLDataPropertyExpression pe) {
		if (hasMatch(pe)) {
			return getOnMatch().getDisjointDataProperties(pe);
		} else {
			return getOnNoMatch().getDisjointDataProperties(pe);
		}
	}

	@Override
	public NodeSet<OWLClass> getDataPropertyDomains(OWLDataProperty pe, boolean direct) {
		if (hasMatch(pe)) {
			return getOnMatch().getDataPropertyDomains(pe, direct);
		} else {
			return getOnNoMatch().getDataPropertyDomains(pe, direct);
		}
	}

	@Override
	public NodeSet<OWLClass> getTypes(OWLNamedIndividual ind, boolean direct) {
		if (hasMatch(ind)) {
			return getOnMatch().getTypes(ind, direct);
		} else {
			return getOnNoMatch().getTypes(ind, direct);
		}
	}

	@Override
	public NodeSet<OWLNamedIndividual> getInstances(OWLClassExpression ce, boolean direct) {
		if (hasMatch(ce)) {
			Debug.println(getClass(), "Retrieving instances of " + ce + " from " + getOnMatch());
			return getOnMatch().getInstances(ce, direct);
		} else {
			Debug.println(getClass(), "Retrieving instances of " + ce + " from " + getOnNoMatch());
			return getOnNoMatch().getInstances(ce, direct);
		}
	}

	@Override
	public NodeSet<OWLNamedIndividual> getObjectPropertyValues(OWLNamedIndividual ind, OWLObjectPropertyExpression pe) {
		if (hasMatch(ind)) {
			return getOnMatch().getObjectPropertyValues(ind, pe);
		} else {
			return getOnNoMatch().getObjectPropertyValues(ind, pe);
		}
	}

	@Override
	public Set<OWLLiteral> getDataPropertyValues(OWLNamedIndividual ind, OWLDataProperty pe) {
		if (hasMatch(ind)) {
			return getOnMatch().getDataPropertyValues(ind, pe);
		} else {
			return getOnNoMatch().getDataPropertyValues(ind, pe);
		}
	}

	@Override
	public Node<OWLNamedIndividual> getSameIndividuals(OWLNamedIndividual ind) {
		if (hasMatch(ind)) {
			return getOnMatch().getSameIndividuals(ind);
		} else {
			return getOnNoMatch().getSameIndividuals(ind);
		}
	}

	@Override
	public NodeSet<OWLNamedIndividual> getDifferentIndividuals(OWLNamedIndividual ind) {
		if (hasMatch(ind)) {
			return getOnMatch().getDifferentIndividuals(ind);
		} else {
			return getOnNoMatch().getDifferentIndividuals(ind);
		}
	}

	@Override
	public long getTimeOut() {
		return getOnNoMatch().getTimeOut();
	}

	@Override
	public FreshEntityPolicy getFreshEntityPolicy() {
		return getOnNoMatch().getFreshEntityPolicy();
	}

	@Override
	public IndividualNodeSetPolicy getIndividualNodeSetPolicy() {
		return getOnNoMatch().getIndividualNodeSetPolicy();
	}

	@Override
	public void dispose() {
		getOnMatch().dispose();
		getOnNoMatch().dispose();
	}

	/**
	 * @return pattern to be searched in {@link OWLClassExpression}
	 * or {@link OWLObjectPropertyExpression}.
	 * If matches, then {@link #getOnMatch()} will be used
	 * for reasoning. If it doesn't match, then
	 * {@link #getOnNoMatch()} will be used instead.
	 * @see #getInstances(OWLClassExpression)
	 * @see #getInstances(OWLClassExpression, boolean)
	 * @see #getInstances(OWLClassExpression, org.semanticweb.owlapi.reasoner.InferenceDepth)
	 */
	public String getPattern() {
		return pattern;
	}

	/**
	 * @param pattern : pattern to be searched in {@link OWLClassExpression}
	 * or {@link OWLObjectPropertyExpression}.
	 * If matches, then {@link #getOnMatch()} will be used
	 * for reasoning. If it doesn't match, then
	 * {@link #getOnNoMatch()} will be used instead.
	 * @see #getInstances(OWLClassExpression)
	 * @see #getInstances(OWLClassExpression, boolean)
	 * @see #getInstances(OWLClassExpression, org.semanticweb.owlapi.reasoner.InferenceDepth)
	 */
	public void setPattern(String pattern) {
		this.pattern = pattern;
	}

	/**
	 * @return the onMatch :
	 * reasoner to be used if {@link OWLClassExpression}
	 * or {@link OWLObjectPropertyExpression}
	 * matches with {@link #getPattern()}.
	 * @see #getInstances(OWLClassExpression)
	 * @see #getInstances(OWLClassExpression, boolean)
	 * @see #getInstances(OWLClassExpression, org.semanticweb.owlapi.reasoner.InferenceDepth)
	 */
	public OWLReasoner getOnMatch() {
		return onMatch;
	}

	/**
	 * @param onMatch : 
	 * reasoner to be used if {@link OWLClassExpression}
	 * or {@link OWLObjectPropertyExpression}
	 * matches with {@link #getPattern()}.
	 * @see #getInstances(OWLClassExpression)
	 * @see #getInstances(OWLClassExpression, boolean)
	 * @see #getInstances(OWLClassExpression, org.semanticweb.owlapi.reasoner.InferenceDepth)
	 */
	public void setOnMatch(OWLReasoner onMatch) {
		this.onMatch = onMatch;
	}

	/**
	 * @return 
	 * default reasoner to be used if {@link OWLClassExpression}
	 * or {@link OWLObjectPropertyExpression}
	 * doesn't match with {@link #getPattern()}.
	 * @see #getInstances(OWLClassExpression)
	 * @see #getInstances(OWLClassExpression, boolean)
	 * @see #getInstances(OWLClassExpression, org.semanticweb.owlapi.reasoner.InferenceDepth)
	 */
	public OWLReasoner getOnNoMatch() {
		return onNoMatch;
	}

	/**
	 * @param onNoMatch : 
	 * default reasoner to be used if {@link OWLClassExpression}
	 * or {@link OWLObjectPropertyExpression}
	 * doesn't match with {@link #getPattern()}.
	 * @see #getInstances(OWLClassExpression)
	 * @see #getInstances(OWLClassExpression, boolean)
	 * @see #getInstances(OWLClassExpression, org.semanticweb.owlapi.reasoner.InferenceDepth)
	 */
	public void setOnNoMatch(OWLReasoner onNoMatch) {
		this.onNoMatch = onNoMatch;
	}

	/**
	 * @return if true, {@link #hasMatch(OWLObject)} will
	 * access nested components
	 * @see #hasMatch(OWLClassExpression)
	 * @see #hasMatch(OWLPropertyExpression)
	 */
	public boolean isToMatchRecursive() {
		return isToMatchRecursive;
	}

	/**
	 * @param isToMatchRecursive :
	 * if true, {@link #hasMatch(OWLObject)} will
	 * access nested components
	 * @see #hasMatch(OWLClassExpression)
	 * @see #hasMatch(OWLPropertyExpression)
	 */
	public void setToMatchRecursive(boolean isToMatchRecursive) {
		this.isToMatchRecursive = isToMatchRecursive;
	}

}
