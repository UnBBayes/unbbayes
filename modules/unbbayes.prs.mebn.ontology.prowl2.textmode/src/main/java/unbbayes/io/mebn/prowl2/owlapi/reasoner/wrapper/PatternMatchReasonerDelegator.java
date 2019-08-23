package unbbayes.io.mebn.prowl2.owlapi.reasoner.wrapper;

import java.util.List;
import java.util.Set;

import org.semanticweb.owlapi.model.AxiomType;
import org.semanticweb.owlapi.model.OWLAxiom;
import org.semanticweb.owlapi.model.OWLClass;
import org.semanticweb.owlapi.model.OWLClassExpression;
import org.semanticweb.owlapi.model.OWLDataProperty;
import org.semanticweb.owlapi.model.OWLDataPropertyExpression;
import org.semanticweb.owlapi.model.OWLLiteral;
import org.semanticweb.owlapi.model.OWLNamedIndividual;
import org.semanticweb.owlapi.model.OWLObject;
import org.semanticweb.owlapi.model.OWLObjectPropertyExpression;
import org.semanticweb.owlapi.model.OWLOntology;
import org.semanticweb.owlapi.model.OWLOntologyChange;
import org.semanticweb.owlapi.reasoner.BufferingMode;
import org.semanticweb.owlapi.reasoner.FreshEntityPolicy;
import org.semanticweb.owlapi.reasoner.IndividualNodeSetPolicy;
import org.semanticweb.owlapi.reasoner.InferenceType;
import org.semanticweb.owlapi.reasoner.Node;
import org.semanticweb.owlapi.reasoner.NodeSet;
import org.semanticweb.owlapi.reasoner.OWLReasoner;
import org.semanticweb.owlapi.util.Version;

/**
 * This reasoner will delegate
 * to other reasoners if a class expression has
 * names/labels matching with specified pattern.
 * @author Shou Matsumoto
 */
public class PatternMatchReasonerDelegator implements OWLReasoner {
	
    private static final Version VERSION = new Version(1, 0, 0, 0);
	
	private String pattern;
	private OWLReasoner onMatch;
	private OWLReasoner onNoMatch;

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
		return "Pattern Match Reasoner";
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
		
		if (owlObject == null) {
			return false;
		}
		
		return owlObject.toString().matches(pattern);
		
//		final boolean[] ret = {false};
//		
//		classExpression.accept(new OWLClassExpressionVisitor() {
//			public void visit(OWLClass ce) {
//				ce.get
//			}
//
//			@Override
//			public void visit(OWLObjectIntersectionOf ce) {
//				// TODO Auto-generated method stub
//				OWLClassExpressionVisitor.super.visit(ce);
//			}
//
//			@Override
//			public void visit(OWLObjectUnionOf ce) {
//				// TODO Auto-generated method stub
//				OWLClassExpressionVisitor.super.visit(ce);
//			}
//
//			@Override
//			public void visit(OWLObjectComplementOf ce) {
//				// TODO Auto-generated method stub
//				OWLClassExpressionVisitor.super.visit(ce);
//			}
//
//			@Override
//			public void visit(OWLObjectSomeValuesFrom ce) {
//				// TODO Auto-generated method stub
//				OWLClassExpressionVisitor.super.visit(ce);
//			}
//
//			@Override
//			public void visit(OWLObjectAllValuesFrom ce) {
//				// TODO Auto-generated method stub
//				OWLClassExpressionVisitor.super.visit(ce);
//			}
//
//			@Override
//			public void visit(OWLObjectHasValue ce) {
//				// TODO Auto-generated method stub
//				OWLClassExpressionVisitor.super.visit(ce);
//			}
//
//			@Override
//			public void visit(OWLObjectMinCardinality ce) {
//				// TODO Auto-generated method stub
//				OWLClassExpressionVisitor.super.visit(ce);
//			}
//
//			@Override
//			public void visit(OWLObjectExactCardinality ce) {
//				// TODO Auto-generated method stub
//				OWLClassExpressionVisitor.super.visit(ce);
//			}
//
//			@Override
//			public void visit(OWLObjectMaxCardinality ce) {
//				// TODO Auto-generated method stub
//				OWLClassExpressionVisitor.super.visit(ce);
//			}
//
//			@Override
//			public void visit(OWLObjectHasSelf ce) {
//				// TODO Auto-generated method stub
//				OWLClassExpressionVisitor.super.visit(ce);
//			}
//
//			@Override
//			public void visit(OWLObjectOneOf ce) {
//				// TODO Auto-generated method stub
//				OWLClassExpressionVisitor.super.visit(ce);
//			}
//
//			@Override
//			public void visit(OWLDataSomeValuesFrom ce) {
//				// TODO Auto-generated method stub
//				OWLClassExpressionVisitor.super.visit(ce);
//			}
//
//			@Override
//			public void visit(OWLDataAllValuesFrom ce) {
//				// TODO Auto-generated method stub
//				OWLClassExpressionVisitor.super.visit(ce);
//			}
//
//			@Override
//			public void visit(OWLDataHasValue ce) {
//				// TODO Auto-generated method stub
//				OWLClassExpressionVisitor.super.visit(ce);
//			}
//
//			@Override
//			public void visit(OWLDataMinCardinality ce) {
//				// TODO Auto-generated method stub
//				OWLClassExpressionVisitor.super.visit(ce);
//			}
//
//			@Override
//			public void visit(OWLDataExactCardinality ce) {
//				// TODO Auto-generated method stub
//				OWLClassExpressionVisitor.super.visit(ce);
//			}
//
//			@Override
//			public void visit(OWLDataMaxCardinality ce) {
//				// TODO Auto-generated method stub
//				OWLClassExpressionVisitor.super.visit(ce);
//			}
//			
//		});
//		
//		return ret[0];
		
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
		// TODO Auto-generated method stub
		return null;
	}

	@Override
	public Node<OWLClass> getEquivalentClasses(OWLClassExpression ce) {
		// TODO Auto-generated method stub
		return null;
	}

	@Override
	public NodeSet<OWLClass> getDisjointClasses(OWLClassExpression ce) {
		// TODO Auto-generated method stub
		return null;
	}

	@Override
	public Node<OWLObjectPropertyExpression> getTopObjectPropertyNode() {
		// TODO Auto-generated method stub
		return null;
	}

	@Override
	public Node<OWLObjectPropertyExpression> getBottomObjectPropertyNode() {
		// TODO Auto-generated method stub
		return null;
	}

	@Override
	public NodeSet<OWLObjectPropertyExpression> getSubObjectProperties(OWLObjectPropertyExpression pe, boolean direct) {
		// TODO Auto-generated method stub
		return null;
	}

	@Override
	public NodeSet<OWLObjectPropertyExpression> getSuperObjectProperties(OWLObjectPropertyExpression pe,
			boolean direct) {
		// TODO Auto-generated method stub
		return null;
	}

	@Override
	public Node<OWLObjectPropertyExpression> getEquivalentObjectProperties(OWLObjectPropertyExpression pe) {
		// TODO Auto-generated method stub
		return null;
	}

	@Override
	public NodeSet<OWLObjectPropertyExpression> getDisjointObjectProperties(OWLObjectPropertyExpression pe) {
		// TODO Auto-generated method stub
		return null;
	}

	@Override
	public Node<OWLObjectPropertyExpression> getInverseObjectProperties(OWLObjectPropertyExpression pe) {
		// TODO Auto-generated method stub
		return null;
	}

	@Override
	public NodeSet<OWLClass> getObjectPropertyDomains(OWLObjectPropertyExpression pe, boolean direct) {
		// TODO Auto-generated method stub
		return null;
	}

	@Override
	public NodeSet<OWLClass> getObjectPropertyRanges(OWLObjectPropertyExpression pe, boolean direct) {
		// TODO Auto-generated method stub
		return null;
	}

	@Override
	public Node<OWLDataProperty> getTopDataPropertyNode() {
		// TODO Auto-generated method stub
		return null;
	}

	@Override
	public Node<OWLDataProperty> getBottomDataPropertyNode() {
		// TODO Auto-generated method stub
		return null;
	}

	@Override
	public NodeSet<OWLDataProperty> getSubDataProperties(OWLDataProperty pe, boolean direct) {
		// TODO Auto-generated method stub
		return null;
	}

	@Override
	public NodeSet<OWLDataProperty> getSuperDataProperties(OWLDataProperty pe, boolean direct) {
		// TODO Auto-generated method stub
		return null;
	}

	@Override
	public Node<OWLDataProperty> getEquivalentDataProperties(OWLDataProperty pe) {
		// TODO Auto-generated method stub
		return null;
	}

	@Override
	public NodeSet<OWLDataProperty> getDisjointDataProperties(OWLDataPropertyExpression pe) {
		// TODO Auto-generated method stub
		return null;
	}

	@Override
	public NodeSet<OWLClass> getDataPropertyDomains(OWLDataProperty pe, boolean direct) {
		// TODO Auto-generated method stub
		return null;
	}

	@Override
	public NodeSet<OWLClass> getTypes(OWLNamedIndividual ind, boolean direct) {
		// TODO Auto-generated method stub
		return null;
	}

	@Override
	public NodeSet<OWLNamedIndividual> getInstances(OWLClassExpression ce, boolean direct) {
		// TODO Auto-generated method stub
		return null;
	}

	@Override
	public NodeSet<OWLNamedIndividual> getObjectPropertyValues(OWLNamedIndividual ind, OWLObjectPropertyExpression pe) {
		// TODO Auto-generated method stub
		return null;
	}

	@Override
	public Set<OWLLiteral> getDataPropertyValues(OWLNamedIndividual ind, OWLDataProperty pe) {
		// TODO Auto-generated method stub
		return null;
	}

	@Override
	public Node<OWLNamedIndividual> getSameIndividuals(OWLNamedIndividual ind) {
		// TODO Auto-generated method stub
		return null;
	}

	@Override
	public NodeSet<OWLNamedIndividual> getDifferentIndividuals(OWLNamedIndividual ind) {
		// TODO Auto-generated method stub
		return null;
	}

	@Override
	public long getTimeOut() {
		// TODO Auto-generated method stub
		return 0;
	}

	@Override
	public FreshEntityPolicy getFreshEntityPolicy() {
		// TODO Auto-generated method stub
		return null;
	}

	@Override
	public IndividualNodeSetPolicy getIndividualNodeSetPolicy() {
		// TODO Auto-generated method stub
		return null;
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

}
