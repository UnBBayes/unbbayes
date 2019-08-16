package unbbayes.io.mebn.prowl2.owlapi.reasoner.wrapper;

import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.semanticweb.owlapi.model.AxiomType;
import org.semanticweb.owlapi.model.OWLAxiom;
import org.semanticweb.owlapi.model.OWLClass;
import org.semanticweb.owlapi.model.OWLClassExpression;
import org.semanticweb.owlapi.model.OWLClassExpressionVisitor;
import org.semanticweb.owlapi.model.OWLDataAllValuesFrom;
import org.semanticweb.owlapi.model.OWLDataExactCardinality;
import org.semanticweb.owlapi.model.OWLDataFactory;
import org.semanticweb.owlapi.model.OWLDataHasValue;
import org.semanticweb.owlapi.model.OWLDataMaxCardinality;
import org.semanticweb.owlapi.model.OWLDataMinCardinality;
import org.semanticweb.owlapi.model.OWLDataProperty;
import org.semanticweb.owlapi.model.OWLDataPropertyExpression;
import org.semanticweb.owlapi.model.OWLDataSomeValuesFrom;
import org.semanticweb.owlapi.model.OWLDatatype;
import org.semanticweb.owlapi.model.OWLLiteral;
import org.semanticweb.owlapi.model.OWLNamedIndividual;
import org.semanticweb.owlapi.model.OWLObjectAllValuesFrom;
import org.semanticweb.owlapi.model.OWLObjectComplementOf;
import org.semanticweb.owlapi.model.OWLObjectExactCardinality;
import org.semanticweb.owlapi.model.OWLObjectHasSelf;
import org.semanticweb.owlapi.model.OWLObjectHasValue;
import org.semanticweb.owlapi.model.OWLObjectIntersectionOf;
import org.semanticweb.owlapi.model.OWLObjectMaxCardinality;
import org.semanticweb.owlapi.model.OWLObjectMinCardinality;
import org.semanticweb.owlapi.model.OWLObjectOneOf;
import org.semanticweb.owlapi.model.OWLObjectPropertyExpression;
import org.semanticweb.owlapi.model.OWLObjectSomeValuesFrom;
import org.semanticweb.owlapi.model.OWLObjectUnionOf;
import org.semanticweb.owlapi.model.OWLOntology;
import org.semanticweb.owlapi.model.OWLOntologyChange;
import org.semanticweb.owlapi.reasoner.BufferingMode;
import org.semanticweb.owlapi.reasoner.FreshEntityPolicy;
import org.semanticweb.owlapi.reasoner.IndividualNodeSetPolicy;
import org.semanticweb.owlapi.reasoner.InferenceDepth;
import org.semanticweb.owlapi.reasoner.InferenceType;
import org.semanticweb.owlapi.reasoner.Node;
import org.semanticweb.owlapi.reasoner.NodeSet;
import org.semanticweb.owlapi.reasoner.OWLReasonerConfiguration;
import org.semanticweb.owlapi.reasoner.impl.OWLNamedIndividualNodeSet;
import org.semanticweb.owlapi.reasoner.structural.StructuralReasoner;
import org.semanticweb.owlapi.util.Version;

/**
 * This class wraps a {@link StructuralReasoner}
 * so that call to {@link StructuralReasoner#getInstances(org.semanticweb.owlapi.model.OWLClassExpression, boolean)}
 * will decompose the {@link OWLClassExpression} and invoke
 * the structural reasoner multiple times for each decomposed factor.
 * This will allow {@link StructuralReasoner} to
 * answer queries more complex that a simple named class.
 * @author src-shou.matsumoto
 */
public class StructuralDecompositionReasoner extends StructuralReasoner {
	
	private final StructuralReasoner wrappedReasoner;


	/**
	 * @param rootOntology
	 * @param configuration
	 * @param bufferingMode
	 */
	public StructuralDecompositionReasoner(StructuralReasoner wrappedReasoner) {
		super(wrappedReasoner.getRootOntology(), wrappedReasoner.getReasonerConfiguration(), wrappedReasoner.getBufferingMode());
		this.wrappedReasoner = wrappedReasoner;
	}
	
	/**
	 * @return
	 * @see java.lang.Object#hashCode()
	 */
	public int hashCode() {
		return wrappedReasoner.hashCode();
	}

	/**
	 * @return
	 * @see org.semanticweb.owlapi.reasoner.impl.OWLReasonerBase#getReasonerConfiguration()
	 */
	public OWLReasonerConfiguration getReasonerConfiguration() {
		return wrappedReasoner.getReasonerConfiguration();
	}

	/**
	 * @return
	 * @see org.semanticweb.owlapi.reasoner.impl.OWLReasonerBase#getBufferingMode()
	 */
	public BufferingMode getBufferingMode() {
		return wrappedReasoner.getBufferingMode();
	}

	/**
	 * @return
	 * @see org.semanticweb.owlapi.reasoner.impl.OWLReasonerBase#getTimeOut()
	 */
	public long getTimeOut() {
		return wrappedReasoner.getTimeOut();
	}

	/**
	 * @return
	 * @see org.semanticweb.owlapi.reasoner.impl.OWLReasonerBase#getRootOntology()
	 */
	public OWLOntology getRootOntology() {
		if (wrappedReasoner == null) {
			// this can happen if getRootOntology is called in the constructor.
			// return the root ontology provided in the constructor
			return super.getRootOntology();
		}
		return wrappedReasoner.getRootOntology();
	}

	/**
	 * @param obj
	 * @return
	 * @see java.lang.Object#equals(java.lang.Object)
	 */
	public boolean equals(Object obj) {
		return wrappedReasoner.equals(obj);
	}

	/**
	 * @return
	 * @see org.semanticweb.owlapi.reasoner.impl.OWLReasonerBase#getPendingChanges()
	 */
	public List<OWLOntologyChange> getPendingChanges() {
		return wrappedReasoner.getPendingChanges();
	}

	/**
	 * @return
	 * @see org.semanticweb.owlapi.reasoner.impl.OWLReasonerBase#getPendingAxiomAdditions()
	 */
	public Set<OWLAxiom> getPendingAxiomAdditions() {
		return wrappedReasoner.getPendingAxiomAdditions();
	}

	/**
	 * @return
	 * @see org.semanticweb.owlapi.reasoner.impl.OWLReasonerBase#getPendingAxiomRemovals()
	 */
	public Set<OWLAxiom> getPendingAxiomRemovals() {
		return wrappedReasoner.getPendingAxiomRemovals();
	}

	/**
	 * 
	 * @see org.semanticweb.owlapi.reasoner.impl.OWLReasonerBase#flush()
	 */
	public void flush() {
		wrappedReasoner.flush();
	}

	/**
	 * @return
	 * @see org.semanticweb.owlapi.reasoner.structural.StructuralReasoner#getReasonerName()
	 */
	public String getReasonerName() {
		return wrappedReasoner.getReasonerName();
	}

	/**
	 * @return
	 * @see org.semanticweb.owlapi.reasoner.structural.StructuralReasoner#getFreshEntityPolicy()
	 */
	public FreshEntityPolicy getFreshEntityPolicy() {
		return wrappedReasoner.getFreshEntityPolicy();
	}

	/**
	 * @return
	 * @see org.semanticweb.owlapi.reasoner.structural.StructuralReasoner#getIndividualNodeSetPolicy()
	 */
	public IndividualNodeSetPolicy getIndividualNodeSetPolicy() {
		return wrappedReasoner.getIndividualNodeSetPolicy();
	}

	/**
	 * @return
	 * @see org.semanticweb.owlapi.reasoner.structural.StructuralReasoner#getReasonerVersion()
	 */
	public Version getReasonerVersion() {
		return wrappedReasoner.getReasonerVersion();
	}

	/**
	 * @return
	 * @see org.semanticweb.owlapi.reasoner.impl.OWLReasonerBase#getReasonerAxioms()
	 */
	public Collection<OWLAxiom> getReasonerAxioms() {
		return wrappedReasoner.getReasonerAxioms();
	}

	/**
	 * 
	 * @see org.semanticweb.owlapi.reasoner.structural.StructuralReasoner#interrupt()
	 */
	public void interrupt() {
		wrappedReasoner.interrupt();
	}

	/**
	 * @param inferenceTypes
	 * @see org.semanticweb.owlapi.reasoner.structural.StructuralReasoner#precomputeInferences(org.semanticweb.owlapi.reasoner.InferenceType[])
	 */
	public void precomputeInferences(InferenceType... inferenceTypes) {
		wrappedReasoner.precomputeInferences(inferenceTypes);
	}

	/**
	 * 
	 * @see org.semanticweb.owlapi.reasoner.impl.OWLReasonerBase#dispose()
	 */
	public void dispose() {
		wrappedReasoner.dispose();
	}

	/**
	 * @param inferenceType
	 * @return
	 * @see org.semanticweb.owlapi.reasoner.structural.StructuralReasoner#isPrecomputed(org.semanticweb.owlapi.reasoner.InferenceType)
	 */
	public boolean isPrecomputed(InferenceType inferenceType) {
		return wrappedReasoner.isPrecomputed(inferenceType);
	}

	/**
	 * @return
	 * @see org.semanticweb.owlapi.reasoner.structural.StructuralReasoner#getPrecomputableInferenceTypes()
	 */
	public Set<InferenceType> getPrecomputableInferenceTypes() {
		return wrappedReasoner.getPrecomputableInferenceTypes();
	}

	/**
	 * @return
	 * @see org.semanticweb.owlapi.reasoner.impl.OWLReasonerBase#getOWLDataFactory()
	 */
	public OWLDataFactory getOWLDataFactory() {
		return wrappedReasoner.getOWLDataFactory();
	}

	/**
	 * @return
	 * @see org.semanticweb.owlapi.reasoner.structural.StructuralReasoner#isConsistent()
	 */
	public boolean isConsistent() {
		return wrappedReasoner.isConsistent();
	}

	/**
	 * @param classExpression
	 * @return
	 * @see org.semanticweb.owlapi.reasoner.structural.StructuralReasoner#isSatisfiable(org.semanticweb.owlapi.model.OWLClassExpression)
	 */
	public boolean isSatisfiable(OWLClassExpression classExpression) {
		return wrappedReasoner.isSatisfiable(classExpression);
	}

	/**
	 * @return
	 * @see org.semanticweb.owlapi.reasoner.structural.StructuralReasoner#getUnsatisfiableClasses()
	 */
	public Node<OWLClass> getUnsatisfiableClasses() {
		return wrappedReasoner.getUnsatisfiableClasses();
	}

	/**
	 * @param axiom
	 * @return
	 * @see org.semanticweb.owlapi.reasoner.structural.StructuralReasoner#isEntailed(org.semanticweb.owlapi.model.OWLAxiom)
	 */
	public boolean isEntailed(OWLAxiom axiom) {
		return wrappedReasoner.isEntailed(axiom);
	}

	/**
	 * @param axioms
	 * @return
	 * @see org.semanticweb.owlapi.reasoner.structural.StructuralReasoner#isEntailed(java.util.Set)
	 */
	public boolean isEntailed(Set<? extends OWLAxiom> axioms) {
		return wrappedReasoner.isEntailed(axioms);
	}

	/**
	 * @param axiomType
	 * @return
	 * @see org.semanticweb.owlapi.reasoner.structural.StructuralReasoner#isEntailmentCheckingSupported(org.semanticweb.owlapi.model.AxiomType)
	 */
	public boolean isEntailmentCheckingSupported(AxiomType<?> axiomType) {
		return wrappedReasoner.isEntailmentCheckingSupported(axiomType);
	}

	/**
	 * @return
	 * @see org.semanticweb.owlapi.reasoner.structural.StructuralReasoner#getTopClassNode()
	 */
	public Node<OWLClass> getTopClassNode() {
		return wrappedReasoner.getTopClassNode();
	}

	/**
	 * @return
	 * @see org.semanticweb.owlapi.reasoner.structural.StructuralReasoner#getBottomClassNode()
	 */
	public Node<OWLClass> getBottomClassNode() {
		return wrappedReasoner.getBottomClassNode();
	}

	/**
	 * @return
	 * @see java.lang.Object#toString()
	 */
	public String toString() {
		return wrappedReasoner.toString();
	}

	/**
	 * @param ce
	 * @param direct
	 * @return
	 * @see org.semanticweb.owlapi.reasoner.structural.StructuralReasoner#getSubClasses(org.semanticweb.owlapi.model.OWLClassExpression, boolean)
	 */
	public NodeSet<OWLClass> getSubClasses(OWLClassExpression ce, boolean direct) {
		return wrappedReasoner.getSubClasses(ce, direct);
	}

	/**
	 * @param ce
	 * @param direct
	 * @return
	 * @see org.semanticweb.owlapi.reasoner.structural.StructuralReasoner#getSuperClasses(org.semanticweb.owlapi.model.OWLClassExpression, boolean)
	 */
	public NodeSet<OWLClass> getSuperClasses(OWLClassExpression ce, boolean direct) {
		return wrappedReasoner.getSuperClasses(ce, direct);
	}

	/**
	 * @param ce
	 * @return
	 * @see org.semanticweb.owlapi.reasoner.structural.StructuralReasoner#getEquivalentClasses(org.semanticweb.owlapi.model.OWLClassExpression)
	 */
	public Node<OWLClass> getEquivalentClasses(OWLClassExpression ce) {
		return wrappedReasoner.getEquivalentClasses(ce);
	}

	/**
	 * @param ce
	 * @return
	 * @see org.semanticweb.owlapi.reasoner.structural.StructuralReasoner#getDisjointClasses(org.semanticweb.owlapi.model.OWLClassExpression)
	 */
	public NodeSet<OWLClass> getDisjointClasses(OWLClassExpression ce) {
		return wrappedReasoner.getDisjointClasses(ce);
	}

	/**
	 * @return
	 * @see org.semanticweb.owlapi.reasoner.structural.StructuralReasoner#getTopObjectPropertyNode()
	 */
	public Node<OWLObjectPropertyExpression> getTopObjectPropertyNode() {
		return wrappedReasoner.getTopObjectPropertyNode();
	}

	/**
	 * @return
	 * @see org.semanticweb.owlapi.reasoner.structural.StructuralReasoner#getBottomObjectPropertyNode()
	 */
	public Node<OWLObjectPropertyExpression> getBottomObjectPropertyNode() {
		return wrappedReasoner.getBottomObjectPropertyNode();
	}

	/**
	 * @param pe
	 * @param direct
	 * @return
	 * @see org.semanticweb.owlapi.reasoner.structural.StructuralReasoner#getSubObjectProperties(org.semanticweb.owlapi.model.OWLObjectPropertyExpression, boolean)
	 */
	public NodeSet<OWLObjectPropertyExpression> getSubObjectProperties(OWLObjectPropertyExpression pe, boolean direct) {
		return wrappedReasoner.getSubObjectProperties(pe, direct);
	}

	/**
	 * @param pe
	 * @param direct
	 * @return
	 * @see org.semanticweb.owlapi.reasoner.structural.StructuralReasoner#getSuperObjectProperties(org.semanticweb.owlapi.model.OWLObjectPropertyExpression, boolean)
	 */
	public NodeSet<OWLObjectPropertyExpression> getSuperObjectProperties(OWLObjectPropertyExpression pe,
			boolean direct) {
		return wrappedReasoner.getSuperObjectProperties(pe, direct);
	}

	/**
	 * @param pe
	 * @return
	 * @see org.semanticweb.owlapi.reasoner.structural.StructuralReasoner#getEquivalentObjectProperties(org.semanticweb.owlapi.model.OWLObjectPropertyExpression)
	 */
	public Node<OWLObjectPropertyExpression> getEquivalentObjectProperties(OWLObjectPropertyExpression pe) {
		return wrappedReasoner.getEquivalentObjectProperties(pe);
	}

	/**
	 * @param pe
	 * @return
	 * @see org.semanticweb.owlapi.reasoner.structural.StructuralReasoner#getDisjointObjectProperties(org.semanticweb.owlapi.model.OWLObjectPropertyExpression)
	 */
	public NodeSet<OWLObjectPropertyExpression> getDisjointObjectProperties(OWLObjectPropertyExpression pe) {
		return wrappedReasoner.getDisjointObjectProperties(pe);
	}

	/**
	 * @param pe
	 * @return
	 * @see org.semanticweb.owlapi.reasoner.structural.StructuralReasoner#getInverseObjectProperties(org.semanticweb.owlapi.model.OWLObjectPropertyExpression)
	 */
	public Node<OWLObjectPropertyExpression> getInverseObjectProperties(OWLObjectPropertyExpression pe) {
		return wrappedReasoner.getInverseObjectProperties(pe);
	}

	/**
	 * @param pe
	 * @param direct
	 * @return
	 * @see org.semanticweb.owlapi.reasoner.structural.StructuralReasoner#getObjectPropertyDomains(org.semanticweb.owlapi.model.OWLObjectPropertyExpression, boolean)
	 */
	public NodeSet<OWLClass> getObjectPropertyDomains(OWLObjectPropertyExpression pe, boolean direct) {
		return wrappedReasoner.getObjectPropertyDomains(pe, direct);
	}

	/**
	 * @param pe
	 * @param direct
	 * @return
	 * @see org.semanticweb.owlapi.reasoner.structural.StructuralReasoner#getObjectPropertyRanges(org.semanticweb.owlapi.model.OWLObjectPropertyExpression, boolean)
	 */
	public NodeSet<OWLClass> getObjectPropertyRanges(OWLObjectPropertyExpression pe, boolean direct) {
		return wrappedReasoner.getObjectPropertyRanges(pe, direct);
	}

	/**
	 * @return
	 * @see org.semanticweb.owlapi.reasoner.structural.StructuralReasoner#getTopDataPropertyNode()
	 */
	public Node<OWLDataProperty> getTopDataPropertyNode() {
		return wrappedReasoner.getTopDataPropertyNode();
	}

	/**
	 * @return
	 * @see org.semanticweb.owlapi.reasoner.structural.StructuralReasoner#getBottomDataPropertyNode()
	 */
	public Node<OWLDataProperty> getBottomDataPropertyNode() {
		return wrappedReasoner.getBottomDataPropertyNode();
	}

	/**
	 * @param pe
	 * @param direct
	 * @return
	 * @see org.semanticweb.owlapi.reasoner.structural.StructuralReasoner#getSubDataProperties(org.semanticweb.owlapi.model.OWLDataProperty, boolean)
	 */
	public NodeSet<OWLDataProperty> getSubDataProperties(OWLDataProperty pe, boolean direct) {
		return wrappedReasoner.getSubDataProperties(pe, direct);
	}

	/**
	 * @return
	 * @see org.semanticweb.owlapi.reasoner.OWLReasoner#pendingChanges()
	 */
	public Stream<OWLOntologyChange> pendingChanges() {
		return wrappedReasoner.pendingChanges();
	}

	/**
	 * @param pe
	 * @param direct
	 * @return
	 * @see org.semanticweb.owlapi.reasoner.structural.StructuralReasoner#getSuperDataProperties(org.semanticweb.owlapi.model.OWLDataProperty, boolean)
	 */
	public NodeSet<OWLDataProperty> getSuperDataProperties(OWLDataProperty pe, boolean direct) {
		return wrappedReasoner.getSuperDataProperties(pe, direct);
	}

	/**
	 * @param pe
	 * @return
	 * @see org.semanticweb.owlapi.reasoner.structural.StructuralReasoner#getEquivalentDataProperties(org.semanticweb.owlapi.model.OWLDataProperty)
	 */
	public Node<OWLDataProperty> getEquivalentDataProperties(OWLDataProperty pe) {
		return wrappedReasoner.getEquivalentDataProperties(pe);
	}

	/**
	 * @param pe
	 * @return
	 * @see org.semanticweb.owlapi.reasoner.structural.StructuralReasoner#getDisjointDataProperties(org.semanticweb.owlapi.model.OWLDataPropertyExpression)
	 */
	public NodeSet<OWLDataProperty> getDisjointDataProperties(OWLDataPropertyExpression pe) {
		return wrappedReasoner.getDisjointDataProperties(pe);
	}

	/**
	 * @return
	 * @see org.semanticweb.owlapi.reasoner.OWLReasoner#pendingAxiomAdditions()
	 */
	public Stream<OWLAxiom> pendingAxiomAdditions() {
		return wrappedReasoner.pendingAxiomAdditions();
	}

	/**
	 * @param pe
	 * @param direct
	 * @return
	 * @see org.semanticweb.owlapi.reasoner.structural.StructuralReasoner#getDataPropertyDomains(org.semanticweb.owlapi.model.OWLDataProperty, boolean)
	 */
	public NodeSet<OWLClass> getDataPropertyDomains(OWLDataProperty pe, boolean direct) {
		return wrappedReasoner.getDataPropertyDomains(pe, direct);
	}

	/**
	 * @param ind
	 * @param direct
	 * @return
	 * @see org.semanticweb.owlapi.reasoner.structural.StructuralReasoner#getTypes(org.semanticweb.owlapi.model.OWLNamedIndividual, boolean)
	 */
	public NodeSet<OWLClass> getTypes(OWLNamedIndividual ind, boolean direct) {
		return wrappedReasoner.getTypes(ind, direct);
	}

	/**
	 * @return
	 * @see org.semanticweb.owlapi.reasoner.OWLReasoner#pendingAxiomRemovals()
	 */
	public Stream<OWLAxiom> pendingAxiomRemovals() {
		return wrappedReasoner.pendingAxiomRemovals();
	}
	


	/**
	 * Obtains individuals of a class expression by decomposing the expression
	 * and using the reasoner for the leaf components only.
	 * @param owlClassExpression : expression to be decomposed
	 * @param direct : if true, only direct instances will be retrieved. 
	 * If false, import closure will be considered.
	 * @return retrieved individuals
	 * @see #getInstances(OWLClassExpression, boolean)
	 */
	public Set<OWLNamedIndividual> getStructuralDecompositionIndividual(OWLClassExpression owlClassExpression, boolean direct) {
		
		// finish recursion if OWL class is found
		if (owlClassExpression.isOWLClass()) {
			// if this is just a simple class, then return from structure
			return this.getWrappedReasoner().getInstances(owlClassExpression.asOWLClass(), false)
					.entities().collect(Collectors.toSet());
		}
		
		// the value to be returned
		Set<OWLNamedIndividual> ret = new HashSet<>();
		
		// create visitor for the class expression
		owlClassExpression.accept(new OWLClassExpressionVisitor() {
			@Override
			public void visit(OWLObjectIntersectionOf ce) {
				// intersection is hard to perform directly with lambda calculus in stream, 
				// so I'm simply using a collection of sets...
				List<Set<OWLNamedIndividual>> listOfSets = ce.operands()
			    	.filter(operand -> operand != null)	// ignore nulls
			    	// call recursive for each operand
					.map(operand -> getStructuralDecompositionIndividual(operand, direct))
					.collect(Collectors.toList());
				if (!listOfSets.isEmpty()) {
					// pick the first set, and then retain all others
					Set<OWLNamedIndividual> intersection = new HashSet<>(listOfSets.get(0));
					for (int i = 1; i < listOfSets.size(); i++) {
						intersection.retainAll(listOfSets.get(i));
					}
					ret.addAll(intersection);
				}
			}
			@Override
			public void visit(OWLObjectUnionOf ce) {
				// similar to intersection, but this is union instead
				ret.addAll(
					ce.operands()
					.filter(operand -> operand != null)	// ignore nulls
					// union of streams is easier, because we can use everything as flatmap
					.flatMap(operand -> getStructuralDecompositionIndividual(operand, direct).stream())
					.collect(Collectors.toSet())
				);
			}
			@Override
			public void visit(OWLObjectSomeValuesFrom ce) {
				// This is an expression like: "property some Filler"
				// extract property
				OWLObjectPropertyExpression property = ce.getProperty();
				// find individuals of Filler and all individuals related with inverse of property
				getStructuralDecompositionIndividual(ce.getFiller(), direct).stream()
					// for each individual of filler:
					.forEach(fillerInd -> 
					getInverseObjectProperties(property).entities()
						// find inverse property assertion and add each associated individual to ret
						.forEach(invProperty -> ret.addAll(getObjectPropertyValues(fillerInd, invProperty).entities().collect(Collectors.toSet()))));
			}
			@Override
			public void visit(OWLObjectAllValuesFrom ce) {
				// This is an expression like: "property all Filler", 
				// which is similar to some, but with additional restriction:
				// must assert that all returned individuals are related only to filler
				Set<OWLNamedIndividual> fillerSet = getStructuralDecompositionIndividual(ce.getFiller(), direct);
				// extract the property
				OWLObjectPropertyExpression property = ce.getProperty();
				// find individuals related to filler with inverse of property
				Set<OWLNamedIndividual> someValuesFrom = new HashSet<>();	// individuals of "property some Filler"
				fillerSet.stream()
					.forEach(fillerInd -> 
					// for each individual of filler:
						getInverseObjectProperties(property).entities()
							// find inverse property assertion and add each associated individual to ret
							.forEach(invProperty -> someValuesFrom.addAll(getObjectPropertyValues(fillerInd, invProperty).entities().collect(Collectors.toSet()))));
				ret.addAll(
					// filter those related to incompatible types
					someValuesFrom.stream().filter(ind -> getObjectPropertyValues(ind, property).entities()
						// if all values (of property) are individuals of filler, then include to ret
						.allMatch(propValue -> fillerSet.contains(propValue))).collect(Collectors.toSet())
				);
			
			}
			@Override
			public void visit(OWLObjectHasValue ce) {
				// this has a format like: property value individual
				// extract the property
				OWLObjectPropertyExpression property = ce.getProperty();
				// extract the individual
				OWLNamedIndividual individual = ce.getFiller().asOWLNamedIndividual();
				// extract those associated with individual with inverse of property
				ret.addAll(
					// get all inverse properties
					getInverseObjectProperties(property).entities()
					// for each inverse property, extract the values related to individual
					.flatMap( invProp -> getObjectPropertyValues(individual, invProp).entities())
					// convert to set and add all to ret
					.collect(Collectors.toSet())
				);
				
			}
			@Override
			public void visit(OWLObjectOneOf ce) {
				// this has a format like: {a,b,c,...}
				ret.addAll(
					ce.individuals()
					.filter(ind -> ind.isNamed())	// retain named individual
					.map(ind -> ind.asOWLNamedIndividual()) // convert to stream of named individual
					.collect(Collectors.toSet())	// convert to set
				);
			}
			@Override
			public void visit(OWLDataHasValue ce) {
				// this has a format like: property value literal
				// extract the property
				OWLDataProperty property = ce.getProperty().asOWLDataProperty();
				// extract the literal
				OWLLiteral filler = ce.getFiller();
				// extract individuals and filter by property assertion
				ret.addAll(
					// get all individuals
					getInstances(getOWLDataFactory().getOWLThing(), direct).entities()
						// filter those not having any data property assertion with filler
						.filter(ind -> getDataPropertyValues(ind, property).stream().anyMatch(literal -> literal.equals(filler)))
						.collect(Collectors.toSet())
				);
				
			}
			@Override
			public void visit(OWLDataSomeValuesFrom ce) {
				// This is an expression like: "property some Filler"
				// extract property and type of filler
				OWLDataProperty property = ce.getProperty().asOWLDataProperty();
				OWLDatatype fillerType = ce.getFiller().asOWLDatatype();
				// extract individuals having property assertion to any literal with specified type
				ret.addAll(
					// get all individuals
					getInstances(getOWLDataFactory().getOWLThing(), direct).entities()
					// filter out those not having any property assertion to literal with such type
					.filter(ind -> 
						getDataPropertyValues(ind, property).stream()
						.anyMatch(literal -> literal.getDatatype().equals(fillerType)))
					.collect(Collectors.toSet())	// convert to set
				);
			}
			@Override
			public void visit(OWLDataAllValuesFrom ce) {
				// This is an expression like: "property all Filler"
				// extract property and type of filler
				OWLDataProperty property = ce.getProperty().asOWLDataProperty();
				OWLDatatype fillerType = ce.getFiller().asOWLDatatype();
				// extract individuals having property assertion to literal with specified type
				ret.addAll(
					// get all individuals
					getInstances(getOWLDataFactory().getOWLThing(), direct).entities()
					// keep only those having property assertion to literal with such type only
					.filter(ind -> 
						getDataPropertyValues(ind, property).stream()
						.allMatch(literal -> literal.getDatatype().equals(fillerType)))
					.collect(Collectors.toSet())	// convert to set
				);
			}
			@Override
			public void visit(OWLObjectComplementOf ce) {
				// get the complement
				Set<OWLNamedIndividual> complements = getStructuralDecompositionIndividual(ce.getOperand(), direct);
				// return all individuals that don't match with complement
				ret.addAll(
					getInstances(getOWLDataFactory().getOWLThing(), direct).entities()
						.filter(inst -> !complements.contains(inst))
						.collect(Collectors.toSet())
					);
			}
			@Override
			public void visit(OWLObjectMinCardinality ce) {
				throw new UnsupportedOperationException("Cardinality is not supported in current version of Structural decomposition reasoner: " + ce);
			}
			@Override
			public void visit(OWLObjectExactCardinality ce) {
				throw new UnsupportedOperationException("Cardinality is not supported in current version of Structural decomposition reasoner: " + ce);
			}
			@Override
			public void visit(OWLObjectMaxCardinality ce) {
				throw new UnsupportedOperationException("Cardinality is not supported in current version of Structural decomposition reasoner: " + ce);
			}
			@Override
			public void visit(OWLObjectHasSelf ce) {
				throw new UnsupportedOperationException("HasSelf is not supported in current version of Structural decomposition reasoner: " + ce);
			}
			@Override
			public void visit(OWLDataMinCardinality ce) {
				throw new UnsupportedOperationException("Cardinality is not supported in current version of Structural decomposition reasoner: " + ce);
			}

			@Override
			public void visit(OWLDataExactCardinality ce) {
				throw new UnsupportedOperationException("Cardinality is not supported in current version of Structural decomposition reasoner: " + ce);
			}

			@Override
			public void visit(OWLDataMaxCardinality ce) {
				throw new UnsupportedOperationException("Cardinality is not supported in current version of Structural decomposition reasoner: " + ce);
			}
		});
		
		return ret;
		
	}



	/**
	 * Returns from structural decomposition
	 * @param ce
	 * @param direct
	 * @return
	 * @see org.semanticweb.owlapi.reasoner.structural.StructuralReasoner#getInstances(org.semanticweb.owlapi.model.OWLClassExpression, boolean)
	 * @see #getStructuralDecompositionIndividual(OWLClassExpression, boolean)
	 */
	public NodeSet<OWLNamedIndividual> getInstances(OWLClassExpression ce, boolean direct) {
		OWLNamedIndividualNodeSet ret = new OWLNamedIndividualNodeSet();
		ret.addDifferentEntities(this.getStructuralDecompositionIndividual(ce, direct));
		return ret;
	}

	/**
	 * @param ind
	 * @param pe
	 * @return
	 * @see org.semanticweb.owlapi.reasoner.structural.StructuralReasoner#getObjectPropertyValues(org.semanticweb.owlapi.model.OWLNamedIndividual, org.semanticweb.owlapi.model.OWLObjectPropertyExpression)
	 */
	public NodeSet<OWLNamedIndividual> getObjectPropertyValues(OWLNamedIndividual ind, OWLObjectPropertyExpression pe) {
		return wrappedReasoner.getObjectPropertyValues(ind, pe);
	}

	/**
	 * @param ind
	 * @param pe
	 * @return
	 * @see org.semanticweb.owlapi.reasoner.structural.StructuralReasoner#getDataPropertyValues(org.semanticweb.owlapi.model.OWLNamedIndividual, org.semanticweb.owlapi.model.OWLDataProperty)
	 */
	public Set<OWLLiteral> getDataPropertyValues(OWLNamedIndividual ind, OWLDataProperty pe) {
		return wrappedReasoner.getDataPropertyValues(ind, pe);
	}

	/**
	 * @param ind
	 * @return
	 * @see org.semanticweb.owlapi.reasoner.structural.StructuralReasoner#getSameIndividuals(org.semanticweb.owlapi.model.OWLNamedIndividual)
	 */
	public Node<OWLNamedIndividual> getSameIndividuals(OWLNamedIndividual ind) {
		return wrappedReasoner.getSameIndividuals(ind);
	}

	/**
	 * @return
	 * @see org.semanticweb.owlapi.reasoner.OWLReasoner#precomputableInferenceTypes()
	 */
	public Stream<InferenceType> precomputableInferenceTypes() {
		return wrappedReasoner.precomputableInferenceTypes();
	}

	/**
	 * @param ind
	 * @return
	 * @see org.semanticweb.owlapi.reasoner.structural.StructuralReasoner#getDifferentIndividuals(org.semanticweb.owlapi.model.OWLNamedIndividual)
	 */
	public NodeSet<OWLNamedIndividual> getDifferentIndividuals(OWLNamedIndividual ind) {
		return wrappedReasoner.getDifferentIndividuals(ind);
	}

	/**
	 * @param showBottomNode
	 * @see org.semanticweb.owlapi.reasoner.structural.StructuralReasoner#dumpClassHierarchy(boolean)
	 */
	public void dumpClassHierarchy(boolean showBottomNode) {
		wrappedReasoner.dumpClassHierarchy(showBottomNode);
	}

	/**
	 * @param showBottomNode
	 * @see org.semanticweb.owlapi.reasoner.structural.StructuralReasoner#dumpObjectPropertyHierarchy(boolean)
	 */
	public void dumpObjectPropertyHierarchy(boolean showBottomNode) {
		wrappedReasoner.dumpObjectPropertyHierarchy(showBottomNode);
	}

	/**
	 * @return
	 * @see org.semanticweb.owlapi.reasoner.OWLReasoner#unsatisfiableClasses()
	 */
	public Stream<OWLClass> unsatisfiableClasses() {
		return wrappedReasoner.unsatisfiableClasses();
	}

	/**
	 * @param showBottomNode
	 * @see org.semanticweb.owlapi.reasoner.structural.StructuralReasoner#dumpDataPropertyHierarchy(boolean)
	 */
	public void dumpDataPropertyHierarchy(boolean showBottomNode) {
		wrappedReasoner.dumpDataPropertyHierarchy(showBottomNode);
	}

	/**
	 * @param axioms
	 * @return
	 * @see org.semanticweb.owlapi.reasoner.OWLReasoner#isEntailed(java.util.stream.Stream)
	 */
	public boolean isEntailed(Stream<? extends OWLAxiom> axioms) {
		return wrappedReasoner.isEntailed(axioms);
	}

	/**
	 * @param axioms
	 * @return
	 * @see org.semanticweb.owlapi.reasoner.OWLReasoner#isEntailed(org.semanticweb.owlapi.model.OWLAxiom[])
	 */
	public boolean isEntailed(OWLAxiom... axioms) {
		return wrappedReasoner.isEntailed(axioms);
	}

	/**
	 * @return
	 * @see org.semanticweb.owlapi.reasoner.OWLReasoner#topClassNode()
	 */
	public Stream<OWLClass> topClassNode() {
		return wrappedReasoner.topClassNode();
	}

	/**
	 * @return
	 * @see org.semanticweb.owlapi.reasoner.OWLReasoner#bottomClassNode()
	 */
	public Stream<OWLClass> bottomClassNode() {
		return wrappedReasoner.bottomClassNode();
	}

	/**
	 * @param ce
	 * @param direct
	 * @return
	 * @see org.semanticweb.owlapi.reasoner.OWLReasoner#subClasses(org.semanticweb.owlapi.model.OWLClassExpression, boolean)
	 */
	public Stream<OWLClass> subClasses(OWLClassExpression ce, boolean direct) {
		return wrappedReasoner.subClasses(ce, direct);
	}

	/**
	 * @param ce
	 * @param depth
	 * @return
	 * @see org.semanticweb.owlapi.reasoner.OWLReasoner#getSubClasses(org.semanticweb.owlapi.model.OWLClassExpression, org.semanticweb.owlapi.reasoner.InferenceDepth)
	 */
	public NodeSet<OWLClass> getSubClasses(OWLClassExpression ce, InferenceDepth depth) {
		return wrappedReasoner.getSubClasses(ce, depth);
	}

	/**
	 * @param ce
	 * @param depth
	 * @return
	 * @see org.semanticweb.owlapi.reasoner.OWLReasoner#subClasses(org.semanticweb.owlapi.model.OWLClassExpression, org.semanticweb.owlapi.reasoner.InferenceDepth)
	 */
	public Stream<OWLClass> subClasses(OWLClassExpression ce, InferenceDepth depth) {
		return wrappedReasoner.subClasses(ce, depth);
	}

	/**
	 * @param ce
	 * @return
	 * @see org.semanticweb.owlapi.reasoner.OWLReasoner#getSubClasses(org.semanticweb.owlapi.model.OWLClassExpression)
	 */
	public NodeSet<OWLClass> getSubClasses(OWLClassExpression ce) {
		return wrappedReasoner.getSubClasses(ce);
	}

	/**
	 * @param ce
	 * @return
	 * @see org.semanticweb.owlapi.reasoner.OWLReasoner#subClasses(org.semanticweb.owlapi.model.OWLClassExpression)
	 */
	public Stream<OWLClass> subClasses(OWLClassExpression ce) {
		return wrappedReasoner.subClasses(ce);
	}

	/**
	 * @param ce
	 * @param direct
	 * @return
	 * @see org.semanticweb.owlapi.reasoner.OWLReasoner#superClasses(org.semanticweb.owlapi.model.OWLClassExpression, boolean)
	 */
	public Stream<OWLClass> superClasses(OWLClassExpression ce, boolean direct) {
		return wrappedReasoner.superClasses(ce, direct);
	}

	/**
	 * @param ce
	 * @param depth
	 * @return
	 * @see org.semanticweb.owlapi.reasoner.OWLReasoner#getSuperClasses(org.semanticweb.owlapi.model.OWLClassExpression, org.semanticweb.owlapi.reasoner.InferenceDepth)
	 */
	public NodeSet<OWLClass> getSuperClasses(OWLClassExpression ce, InferenceDepth depth) {
		return wrappedReasoner.getSuperClasses(ce, depth);
	}

	/**
	 * @param ce
	 * @param depth
	 * @return
	 * @see org.semanticweb.owlapi.reasoner.OWLReasoner#superClasses(org.semanticweb.owlapi.model.OWLClassExpression, org.semanticweb.owlapi.reasoner.InferenceDepth)
	 */
	public Stream<OWLClass> superClasses(OWLClassExpression ce, InferenceDepth depth) {
		return wrappedReasoner.superClasses(ce, depth);
	}

	/**
	 * @param ce
	 * @return
	 * @see org.semanticweb.owlapi.reasoner.OWLReasoner#getSuperClasses(org.semanticweb.owlapi.model.OWLClassExpression)
	 */
	public NodeSet<OWLClass> getSuperClasses(OWLClassExpression ce) {
		return wrappedReasoner.getSuperClasses(ce);
	}

	/**
	 * @param ce
	 * @return
	 * @see org.semanticweb.owlapi.reasoner.OWLReasoner#superClasses(org.semanticweb.owlapi.model.OWLClassExpression)
	 */
	public Stream<OWLClass> superClasses(OWLClassExpression ce) {
		return wrappedReasoner.superClasses(ce);
	}

	/**
	 * @param ce
	 * @return
	 * @see org.semanticweb.owlapi.reasoner.OWLReasoner#equivalentClasses(org.semanticweb.owlapi.model.OWLClassExpression)
	 */
	public Stream<OWLClass> equivalentClasses(OWLClassExpression ce) {
		return wrappedReasoner.equivalentClasses(ce);
	}

	/**
	 * @param ce
	 * @return
	 * @see org.semanticweb.owlapi.reasoner.OWLReasoner#disjointClasses(org.semanticweb.owlapi.model.OWLClassExpression)
	 */
	public Stream<OWLClass> disjointClasses(OWLClassExpression ce) {
		return wrappedReasoner.disjointClasses(ce);
	}

	/**
	 * @return
	 * @see org.semanticweb.owlapi.reasoner.OWLReasoner#topObjectPropertyNode()
	 */
	public Stream<OWLObjectPropertyExpression> topObjectPropertyNode() {
		return wrappedReasoner.topObjectPropertyNode();
	}

	/**
	 * @return
	 * @see org.semanticweb.owlapi.reasoner.OWLReasoner#bottomObjectPropertyNode()
	 */
	public Stream<OWLObjectPropertyExpression> bottomObjectPropertyNode() {
		return wrappedReasoner.bottomObjectPropertyNode();
	}

	/**
	 * @param pe
	 * @param direct
	 * @return
	 * @see org.semanticweb.owlapi.reasoner.OWLReasoner#subObjectProperties(org.semanticweb.owlapi.model.OWLObjectPropertyExpression, boolean)
	 */
	public Stream<OWLObjectPropertyExpression> subObjectProperties(OWLObjectPropertyExpression pe,
			boolean direct) {
		return wrappedReasoner.subObjectProperties(pe, direct);
	}

	/**
	 * @param pe
	 * @param depth
	 * @return
	 * @see org.semanticweb.owlapi.reasoner.OWLReasoner#getSubObjectProperties(org.semanticweb.owlapi.model.OWLObjectPropertyExpression, org.semanticweb.owlapi.reasoner.InferenceDepth)
	 */
	public NodeSet<OWLObjectPropertyExpression> getSubObjectProperties(OWLObjectPropertyExpression pe,
			InferenceDepth depth) {
		return wrappedReasoner.getSubObjectProperties(pe, depth);
	}

	/**
	 * @param pe
	 * @param depth
	 * @return
	 * @see org.semanticweb.owlapi.reasoner.OWLReasoner#subObjectProperties(org.semanticweb.owlapi.model.OWLObjectPropertyExpression, org.semanticweb.owlapi.reasoner.InferenceDepth)
	 */
	public Stream<OWLObjectPropertyExpression> subObjectProperties(OWLObjectPropertyExpression pe,
			InferenceDepth depth) {
		return wrappedReasoner.subObjectProperties(pe, depth);
	}

	/**
	 * @param pe
	 * @return
	 * @see org.semanticweb.owlapi.reasoner.OWLReasoner#getSubObjectProperties(org.semanticweb.owlapi.model.OWLObjectPropertyExpression)
	 */
	public NodeSet<OWLObjectPropertyExpression> getSubObjectProperties(OWLObjectPropertyExpression pe) {
		return wrappedReasoner.getSubObjectProperties(pe);
	}

	/**
	 * @param pe
	 * @return
	 * @see org.semanticweb.owlapi.reasoner.OWLReasoner#subObjectProperties(org.semanticweb.owlapi.model.OWLObjectPropertyExpression)
	 */
	public Stream<OWLObjectPropertyExpression> subObjectProperties(OWLObjectPropertyExpression pe) {
		return wrappedReasoner.subObjectProperties(pe);
	}

	/**
	 * @param pe
	 * @param direct
	 * @return
	 * @see org.semanticweb.owlapi.reasoner.OWLReasoner#superObjectProperties(org.semanticweb.owlapi.model.OWLObjectPropertyExpression, boolean)
	 */
	public Stream<OWLObjectPropertyExpression> superObjectProperties(OWLObjectPropertyExpression pe,
			boolean direct) {
		return wrappedReasoner.superObjectProperties(pe, direct);
	}

	/**
	 * @param pe
	 * @param depth
	 * @return
	 * @see org.semanticweb.owlapi.reasoner.OWLReasoner#getSuperObjectProperties(org.semanticweb.owlapi.model.OWLObjectPropertyExpression, org.semanticweb.owlapi.reasoner.InferenceDepth)
	 */
	public NodeSet<OWLObjectPropertyExpression> getSuperObjectProperties(OWLObjectPropertyExpression pe,
			InferenceDepth depth) {
		return wrappedReasoner.getSuperObjectProperties(pe, depth);
	}

	/**
	 * @param pe
	 * @param depth
	 * @return
	 * @see org.semanticweb.owlapi.reasoner.OWLReasoner#superObjectProperties(org.semanticweb.owlapi.model.OWLObjectPropertyExpression, org.semanticweb.owlapi.reasoner.InferenceDepth)
	 */
	public Stream<OWLObjectPropertyExpression> superObjectProperties(OWLObjectPropertyExpression pe,
			InferenceDepth depth) {
		return wrappedReasoner.superObjectProperties(pe, depth);
	}

	/**
	 * @param pe
	 * @return
	 * @see org.semanticweb.owlapi.reasoner.OWLReasoner#getSuperObjectProperties(org.semanticweb.owlapi.model.OWLObjectPropertyExpression)
	 */
	public NodeSet<OWLObjectPropertyExpression> getSuperObjectProperties(OWLObjectPropertyExpression pe) {
		return wrappedReasoner.getSuperObjectProperties(pe);
	}

	/**
	 * @param pe
	 * @return
	 * @see org.semanticweb.owlapi.reasoner.OWLReasoner#superObjectProperties(org.semanticweb.owlapi.model.OWLObjectPropertyExpression)
	 */
	public Stream<OWLObjectPropertyExpression> superObjectProperties(OWLObjectPropertyExpression pe) {
		return wrappedReasoner.superObjectProperties(pe);
	}

	/**
	 * @param pe
	 * @return
	 * @see org.semanticweb.owlapi.reasoner.OWLReasoner#equivalentObjectProperties(org.semanticweb.owlapi.model.OWLObjectPropertyExpression)
	 */
	public Stream<OWLObjectPropertyExpression> equivalentObjectProperties(OWLObjectPropertyExpression pe) {
		return wrappedReasoner.equivalentObjectProperties(pe);
	}

	/**
	 * @param pe
	 * @return
	 * @see org.semanticweb.owlapi.reasoner.OWLReasoner#disjointObjectProperties(org.semanticweb.owlapi.model.OWLObjectPropertyExpression)
	 */
	public Stream<OWLObjectPropertyExpression> disjointObjectProperties(OWLObjectPropertyExpression pe) {
		return wrappedReasoner.disjointObjectProperties(pe);
	}

	/**
	 * @param pe
	 * @return
	 * @see org.semanticweb.owlapi.reasoner.OWLReasoner#inverseObjectProperties(org.semanticweb.owlapi.model.OWLObjectPropertyExpression)
	 */
	public Stream<OWLObjectPropertyExpression> inverseObjectProperties(OWLObjectPropertyExpression pe) {
		return wrappedReasoner.inverseObjectProperties(pe);
	}

	/**
	 * @param pe
	 * @param direct
	 * @return
	 * @see org.semanticweb.owlapi.reasoner.OWLReasoner#objectPropertyDomains(org.semanticweb.owlapi.model.OWLObjectPropertyExpression, boolean)
	 */
	public Stream<OWLClass> objectPropertyDomains(OWLObjectPropertyExpression pe, boolean direct) {
		return wrappedReasoner.objectPropertyDomains(pe, direct);
	}

	/**
	 * @param pe
	 * @param depth
	 * @return
	 * @see org.semanticweb.owlapi.reasoner.OWLReasoner#getObjectPropertyDomains(org.semanticweb.owlapi.model.OWLObjectPropertyExpression, org.semanticweb.owlapi.reasoner.InferenceDepth)
	 */
	public NodeSet<OWLClass> getObjectPropertyDomains(OWLObjectPropertyExpression pe, InferenceDepth depth) {
		return wrappedReasoner.getObjectPropertyDomains(pe, depth);
	}

	/**
	 * @param pe
	 * @param depth
	 * @return
	 * @see org.semanticweb.owlapi.reasoner.OWLReasoner#objectPropertyDomains(org.semanticweb.owlapi.model.OWLObjectPropertyExpression, org.semanticweb.owlapi.reasoner.InferenceDepth)
	 */
	public Stream<OWLClass> objectPropertyDomains(OWLObjectPropertyExpression pe, InferenceDepth depth) {
		return wrappedReasoner.objectPropertyDomains(pe, depth);
	}

	/**
	 * @param pe
	 * @return
	 * @see org.semanticweb.owlapi.reasoner.OWLReasoner#getObjectPropertyDomains(org.semanticweb.owlapi.model.OWLObjectPropertyExpression)
	 */
	public NodeSet<OWLClass> getObjectPropertyDomains(OWLObjectPropertyExpression pe) {
		return wrappedReasoner.getObjectPropertyDomains(pe);
	}

	/**
	 * @param pe
	 * @return
	 * @see org.semanticweb.owlapi.reasoner.OWLReasoner#objectPropertyDomains(org.semanticweb.owlapi.model.OWLObjectPropertyExpression)
	 */
	public Stream<OWLClass> objectPropertyDomains(OWLObjectPropertyExpression pe) {
		return wrappedReasoner.objectPropertyDomains(pe);
	}

	/**
	 * @param pe
	 * @param direct
	 * @return
	 * @see org.semanticweb.owlapi.reasoner.OWLReasoner#objectPropertyRanges(org.semanticweb.owlapi.model.OWLObjectPropertyExpression, boolean)
	 */
	public Stream<OWLClass> objectPropertyRanges(OWLObjectPropertyExpression pe, boolean direct) {
		return wrappedReasoner.objectPropertyRanges(pe, direct);
	}

	/**
	 * @param pe
	 * @param depth
	 * @return
	 * @see org.semanticweb.owlapi.reasoner.OWLReasoner#getObjectPropertyRanges(org.semanticweb.owlapi.model.OWLObjectPropertyExpression, org.semanticweb.owlapi.reasoner.InferenceDepth)
	 */
	public NodeSet<OWLClass> getObjectPropertyRanges(OWLObjectPropertyExpression pe, InferenceDepth depth) {
		return wrappedReasoner.getObjectPropertyRanges(pe, depth);
	}

	/**
	 * @param pe
	 * @param depth
	 * @return
	 * @see org.semanticweb.owlapi.reasoner.OWLReasoner#objectPropertyRanges(org.semanticweb.owlapi.model.OWLObjectPropertyExpression, org.semanticweb.owlapi.reasoner.InferenceDepth)
	 */
	public Stream<OWLClass> objectPropertyRanges(OWLObjectPropertyExpression pe, InferenceDepth depth) {
		return wrappedReasoner.objectPropertyRanges(pe, depth);
	}

	/**
	 * @param pe
	 * @return
	 * @see org.semanticweb.owlapi.reasoner.OWLReasoner#getObjectPropertyRanges(org.semanticweb.owlapi.model.OWLObjectPropertyExpression)
	 */
	public NodeSet<OWLClass> getObjectPropertyRanges(OWLObjectPropertyExpression pe) {
		return wrappedReasoner.getObjectPropertyRanges(pe);
	}

	/**
	 * @param pe
	 * @return
	 * @see org.semanticweb.owlapi.reasoner.OWLReasoner#objectPropertyRanges(org.semanticweb.owlapi.model.OWLObjectPropertyExpression)
	 */
	public Stream<OWLClass> objectPropertyRanges(OWLObjectPropertyExpression pe) {
		return wrappedReasoner.objectPropertyRanges(pe);
	}

	/**
	 * @return
	 * @see org.semanticweb.owlapi.reasoner.OWLReasoner#topDataPropertyNode()
	 */
	public Stream<OWLDataProperty> topDataPropertyNode() {
		return wrappedReasoner.topDataPropertyNode();
	}

	/**
	 * @return
	 * @see org.semanticweb.owlapi.reasoner.OWLReasoner#bottomDataPropertyNode()
	 */
	public Stream<OWLDataProperty> bottomDataPropertyNode() {
		return wrappedReasoner.bottomDataPropertyNode();
	}

	/**
	 * @param pe
	 * @param direct
	 * @return
	 * @see org.semanticweb.owlapi.reasoner.OWLReasoner#subDataProperties(org.semanticweb.owlapi.model.OWLDataProperty, boolean)
	 */
	public Stream<OWLDataProperty> subDataProperties(OWLDataProperty pe, boolean direct) {
		return wrappedReasoner.subDataProperties(pe, direct);
	}

	/**
	 * @param pe
	 * @param depth
	 * @return
	 * @see org.semanticweb.owlapi.reasoner.OWLReasoner#getSubDataProperties(org.semanticweb.owlapi.model.OWLDataProperty, org.semanticweb.owlapi.reasoner.InferenceDepth)
	 */
	public NodeSet<OWLDataProperty> getSubDataProperties(OWLDataProperty pe, InferenceDepth depth) {
		return wrappedReasoner.getSubDataProperties(pe, depth);
	}

	/**
	 * @param pe
	 * @param depth
	 * @return
	 * @see org.semanticweb.owlapi.reasoner.OWLReasoner#subDataProperties(org.semanticweb.owlapi.model.OWLDataProperty, org.semanticweb.owlapi.reasoner.InferenceDepth)
	 */
	public Stream<OWLDataProperty> subDataProperties(OWLDataProperty pe, InferenceDepth depth) {
		return wrappedReasoner.subDataProperties(pe, depth);
	}

	/**
	 * @param pe
	 * @return
	 * @see org.semanticweb.owlapi.reasoner.OWLReasoner#getSubDataProperties(org.semanticweb.owlapi.model.OWLDataProperty)
	 */
	public NodeSet<OWLDataProperty> getSubDataProperties(OWLDataProperty pe) {
		return wrappedReasoner.getSubDataProperties(pe);
	}

	/**
	 * @param pe
	 * @return
	 * @see org.semanticweb.owlapi.reasoner.OWLReasoner#subDataProperties(org.semanticweb.owlapi.model.OWLDataProperty)
	 */
	public Stream<OWLDataProperty> subDataProperties(OWLDataProperty pe) {
		return wrappedReasoner.subDataProperties(pe);
	}

	/**
	 * @param pe
	 * @param direct
	 * @return
	 * @see org.semanticweb.owlapi.reasoner.OWLReasoner#superDataProperties(org.semanticweb.owlapi.model.OWLDataProperty, boolean)
	 */
	public Stream<OWLDataProperty> superDataProperties(OWLDataProperty pe, boolean direct) {
		return wrappedReasoner.superDataProperties(pe, direct);
	}

	/**
	 * @param pe
	 * @param depth
	 * @return
	 * @see org.semanticweb.owlapi.reasoner.OWLReasoner#getSuperDataProperties(org.semanticweb.owlapi.model.OWLDataProperty, org.semanticweb.owlapi.reasoner.InferenceDepth)
	 */
	public NodeSet<OWLDataProperty> getSuperDataProperties(OWLDataProperty pe, InferenceDepth depth) {
		return wrappedReasoner.getSuperDataProperties(pe, depth);
	}

	/**
	 * @param pe
	 * @param depth
	 * @return
	 * @see org.semanticweb.owlapi.reasoner.OWLReasoner#superDataProperties(org.semanticweb.owlapi.model.OWLDataProperty, org.semanticweb.owlapi.reasoner.InferenceDepth)
	 */
	public Stream<OWLDataProperty> superDataProperties(OWLDataProperty pe, InferenceDepth depth) {
		return wrappedReasoner.superDataProperties(pe, depth);
	}

	/**
	 * @param pe
	 * @return
	 * @see org.semanticweb.owlapi.reasoner.OWLReasoner#getSuperDataProperties(org.semanticweb.owlapi.model.OWLDataProperty)
	 */
	public NodeSet<OWLDataProperty> getSuperDataProperties(OWLDataProperty pe) {
		return wrappedReasoner.getSuperDataProperties(pe);
	}

	/**
	 * @param pe
	 * @return
	 * @see org.semanticweb.owlapi.reasoner.OWLReasoner#superDataProperties(org.semanticweb.owlapi.model.OWLDataProperty)
	 */
	public Stream<OWLDataProperty> superDataProperties(OWLDataProperty pe) {
		return wrappedReasoner.superDataProperties(pe);
	}

	/**
	 * @param pe
	 * @return
	 * @see org.semanticweb.owlapi.reasoner.OWLReasoner#equivalentDataProperties(org.semanticweb.owlapi.model.OWLDataProperty)
	 */
	public Stream<OWLDataProperty> equivalentDataProperties(OWLDataProperty pe) {
		return wrappedReasoner.equivalentDataProperties(pe);
	}

	/**
	 * @param pe
	 * @return
	 * @see org.semanticweb.owlapi.reasoner.OWLReasoner#disjointDataProperties(org.semanticweb.owlapi.model.OWLDataProperty)
	 */
	public Stream<OWLDataProperty> disjointDataProperties(OWLDataProperty pe) {
		return wrappedReasoner.disjointDataProperties(pe);
	}

	/**
	 * @param pe
	 * @param direct
	 * @return
	 * @see org.semanticweb.owlapi.reasoner.OWLReasoner#dataPropertyDomains(org.semanticweb.owlapi.model.OWLDataProperty, boolean)
	 */
	public Stream<OWLClass> dataPropertyDomains(OWLDataProperty pe, boolean direct) {
		return wrappedReasoner.dataPropertyDomains(pe, direct);
	}

	/**
	 * @param pe
	 * @param depth
	 * @return
	 * @see org.semanticweb.owlapi.reasoner.OWLReasoner#getDataPropertyDomains(org.semanticweb.owlapi.model.OWLDataProperty, org.semanticweb.owlapi.reasoner.InferenceDepth)
	 */
	public NodeSet<OWLClass> getDataPropertyDomains(OWLDataProperty pe, InferenceDepth depth) {
		return wrappedReasoner.getDataPropertyDomains(pe, depth);
	}

	/**
	 * @param pe
	 * @param depth
	 * @return
	 * @see org.semanticweb.owlapi.reasoner.OWLReasoner#dataPropertyDomains(org.semanticweb.owlapi.model.OWLDataProperty, org.semanticweb.owlapi.reasoner.InferenceDepth)
	 */
	public Stream<OWLClass> dataPropertyDomains(OWLDataProperty pe, InferenceDepth depth) {
		return wrappedReasoner.dataPropertyDomains(pe, depth);
	}

	/**
	 * @param pe
	 * @return
	 * @see org.semanticweb.owlapi.reasoner.OWLReasoner#getDataPropertyDomains(org.semanticweb.owlapi.model.OWLDataProperty)
	 */
	public NodeSet<OWLClass> getDataPropertyDomains(OWLDataProperty pe) {
		return wrappedReasoner.getDataPropertyDomains(pe);
	}

	/**
	 * @param pe
	 * @return
	 * @see org.semanticweb.owlapi.reasoner.OWLReasoner#dataPropertyDomains(org.semanticweb.owlapi.model.OWLDataProperty)
	 */
	public Stream<OWLClass> dataPropertyDomains(OWLDataProperty pe) {
		return wrappedReasoner.dataPropertyDomains(pe);
	}

	/**
	 * @param ind
	 * @param direct
	 * @return
	 * @see org.semanticweb.owlapi.reasoner.OWLReasoner#types(org.semanticweb.owlapi.model.OWLNamedIndividual, boolean)
	 */
	public Stream<OWLClass> types(OWLNamedIndividual ind, boolean direct) {
		return wrappedReasoner.types(ind, direct);
	}

	/**
	 * @param ind
	 * @param depth
	 * @return
	 * @see org.semanticweb.owlapi.reasoner.OWLReasoner#getTypes(org.semanticweb.owlapi.model.OWLNamedIndividual, org.semanticweb.owlapi.reasoner.InferenceDepth)
	 */
	public NodeSet<OWLClass> getTypes(OWLNamedIndividual ind, InferenceDepth depth) {
		return wrappedReasoner.getTypes(ind, depth);
	}

	/**
	 * @param ind
	 * @param depth
	 * @return
	 * @see org.semanticweb.owlapi.reasoner.OWLReasoner#types(org.semanticweb.owlapi.model.OWLNamedIndividual, org.semanticweb.owlapi.reasoner.InferenceDepth)
	 */
	public Stream<OWLClass> types(OWLNamedIndividual ind, InferenceDepth depth) {
		return wrappedReasoner.types(ind, depth);
	}

	/**
	 * @param ind
	 * @return
	 * @see org.semanticweb.owlapi.reasoner.OWLReasoner#getTypes(org.semanticweb.owlapi.model.OWLNamedIndividual)
	 */
	public NodeSet<OWLClass> getTypes(OWLNamedIndividual ind) {
		return wrappedReasoner.getTypes(ind);
	}

	/**
	 * @param ind
	 * @return
	 * @see org.semanticweb.owlapi.reasoner.OWLReasoner#types(org.semanticweb.owlapi.model.OWLNamedIndividual)
	 */
	public Stream<OWLClass> types(OWLNamedIndividual ind) {
		return wrappedReasoner.types(ind);
	}

	/**
	 * @param ce
	 * @param direct
	 * @return
	 * @see org.semanticweb.owlapi.reasoner.OWLReasoner#instances(org.semanticweb.owlapi.model.OWLClassExpression, boolean)
	 */
	public Stream<OWLNamedIndividual> instances(OWLClassExpression ce, boolean direct) {
		return wrappedReasoner.instances(ce, direct);
	}

	/**
	 * @param ce
	 * @param direct
	 * @return
	 * @see org.semanticweb.owlapi.reasoner.OWLReasoner#representativeInstances(org.semanticweb.owlapi.model.OWLClassExpression, boolean)
	 */
	public Stream<OWLNamedIndividual> representativeInstances(OWLClassExpression ce, boolean direct) {
		return wrappedReasoner.representativeInstances(ce, direct);
	}

	/**
	 * @param ce
	 * @param depth
	 * @return
	 * @see org.semanticweb.owlapi.reasoner.OWLReasoner#getInstances(org.semanticweb.owlapi.model.OWLClassExpression, org.semanticweb.owlapi.reasoner.InferenceDepth)
	 */
	public NodeSet<OWLNamedIndividual> getInstances(OWLClassExpression ce, InferenceDepth depth) {
		return getInstances(ce, depth.isDirectOnly());
	}

	/**
	 * @param ce
	 * @param depth
	 * @return
	 * @see org.semanticweb.owlapi.reasoner.OWLReasoner#instances(org.semanticweb.owlapi.model.OWLClassExpression, org.semanticweb.owlapi.reasoner.InferenceDepth)
	 */
	public Stream<OWLNamedIndividual> instances(OWLClassExpression ce, InferenceDepth depth) {
		return wrappedReasoner.instances(ce, depth);
	}

	/**
	 * @param ce
	 * @param depth
	 * @return
	 * @see org.semanticweb.owlapi.reasoner.OWLReasoner#representativeInstances(org.semanticweb.owlapi.model.OWLClassExpression, org.semanticweb.owlapi.reasoner.InferenceDepth)
	 */
	public Stream<OWLNamedIndividual> representativeInstances(OWLClassExpression ce, InferenceDepth depth) {
		return wrappedReasoner.representativeInstances(ce, depth);
	}

	/**
	 * @param ce
	 * @return
	 * @see org.semanticweb.owlapi.reasoner.OWLReasoner#getInstances(org.semanticweb.owlapi.model.OWLClassExpression)
	 */
	public NodeSet<OWLNamedIndividual> getInstances(OWLClassExpression ce) {
		return getInstances(ce, false);
	}

	/**
	 * @param ce
	 * @return
	 * @see org.semanticweb.owlapi.reasoner.OWLReasoner#instances(org.semanticweb.owlapi.model.OWLClassExpression)
	 */
	public Stream<OWLNamedIndividual> instances(OWLClassExpression ce) {
		return wrappedReasoner.instances(ce);
	}

	/**
	 * @param ce
	 * @return
	 * @see org.semanticweb.owlapi.reasoner.OWLReasoner#representativeInstances(org.semanticweb.owlapi.model.OWLClassExpression)
	 */
	public Stream<OWLNamedIndividual> representativeInstances(OWLClassExpression ce) {
		return wrappedReasoner.representativeInstances(ce);
	}

	/**
	 * @param ind
	 * @param pe
	 * @return
	 * @see org.semanticweb.owlapi.reasoner.OWLReasoner#objectPropertyValues(org.semanticweb.owlapi.model.OWLNamedIndividual, org.semanticweb.owlapi.model.OWLObjectPropertyExpression)
	 */
	public Stream<OWLNamedIndividual> objectPropertyValues(OWLNamedIndividual ind,
			OWLObjectPropertyExpression pe) {
		return wrappedReasoner.objectPropertyValues(ind, pe);
	}

	/**
	 * @param ind
	 * @param pe
	 * @return
	 * @see org.semanticweb.owlapi.reasoner.OWLReasoner#dataPropertyValues(org.semanticweb.owlapi.model.OWLNamedIndividual, org.semanticweb.owlapi.model.OWLDataProperty)
	 */
	public Stream<OWLLiteral> dataPropertyValues(OWLNamedIndividual ind, OWLDataProperty pe) {
		return wrappedReasoner.dataPropertyValues(ind, pe);
	}

	/**
	 * @param ind
	 * @return
	 * @see org.semanticweb.owlapi.reasoner.OWLReasoner#sameIndividuals(org.semanticweb.owlapi.model.OWLNamedIndividual)
	 */
	public Stream<OWLNamedIndividual> sameIndividuals(OWLNamedIndividual ind) {
		return wrappedReasoner.sameIndividuals(ind);
	}

	/**
	 * @param ind
	 * @return
	 * @see org.semanticweb.owlapi.reasoner.OWLReasoner#differentIndividuals(org.semanticweb.owlapi.model.OWLNamedIndividual)
	 */
	public Stream<OWLNamedIndividual> differentIndividuals(OWLNamedIndividual ind) {
		return wrappedReasoner.differentIndividuals(ind);
	}


	/**
	 * @return the wrapped reasoner to delegate calls
	 */
	public StructuralReasoner getWrappedReasoner() {
		return wrappedReasoner;
	}

}
