package unbbayes.io.mebn.prowl2.owlapi.reasoner;

import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

import org.semanticweb.owlapi.model.OWLClassExpression;
import org.semanticweb.owlapi.model.OWLClassExpressionVisitor;
import org.semanticweb.owlapi.model.OWLDataAllValuesFrom;
import org.semanticweb.owlapi.model.OWLDataExactCardinality;
import org.semanticweb.owlapi.model.OWLDataHasValue;
import org.semanticweb.owlapi.model.OWLDataMaxCardinality;
import org.semanticweb.owlapi.model.OWLDataMinCardinality;
import org.semanticweb.owlapi.model.OWLDataProperty;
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
import org.semanticweb.owlapi.model.OWLObjectInverseOf;
import org.semanticweb.owlapi.model.OWLObjectMaxCardinality;
import org.semanticweb.owlapi.model.OWLObjectMinCardinality;
import org.semanticweb.owlapi.model.OWLObjectOneOf;
import org.semanticweb.owlapi.model.OWLObjectProperty;
import org.semanticweb.owlapi.model.OWLObjectPropertyExpression;
import org.semanticweb.owlapi.model.OWLObjectSomeValuesFrom;
import org.semanticweb.owlapi.model.OWLObjectUnionOf;
import org.semanticweb.owlapi.model.OWLOntology;
import org.semanticweb.owlapi.model.OWLPropertyExpressionVisitor;
import org.semanticweb.owlapi.reasoner.BufferingMode;
import org.semanticweb.owlapi.reasoner.NodeSet;
import org.semanticweb.owlapi.reasoner.OWLReasonerConfiguration;
import org.semanticweb.owlapi.reasoner.SimpleConfiguration;
import org.semanticweb.owlapi.reasoner.impl.OWLNamedIndividualNodeSet;
import org.semanticweb.owlapi.reasoner.structural.StructuralReasoner;

import unbbayes.util.Debug;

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
	
	/**
	 * @param rootOntology the ontology
	 */
	public StructuralDecompositionReasoner(OWLOntology rootOntology) {
		this(rootOntology, new SimpleConfiguration());
	}
	
	/**
	 * @param rootOntology the ontology
	 * @param configuration the reasoner configuration
	 */
	public StructuralDecompositionReasoner(OWLOntology rootOntology, OWLReasonerConfiguration configuration) {
		this(rootOntology, configuration, BufferingMode.BUFFERING);
	}
	
	 /**
     * @param rootOntology the ontology
     * @param configuration the reasoner configuration
     * @param bufferingMode the buffering mode
	 */
	public StructuralDecompositionReasoner(OWLOntology rootOntology, OWLReasonerConfiguration configuration, BufferingMode bufferingMode) {
		super(rootOntology, configuration, bufferingMode);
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
			return super.getInstances(owlClassExpression.asOWLClass(), false).entities().collect(Collectors.toSet());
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
					.forEach(fillerInd -> getInverseObjectProperties(property).entities().findAny()
							// get individuals associated with inverse property
							.ifPresent(invProperty -> ret.addAll(getObjectPropertyValues(fillerInd, invProperty).entities().collect(Collectors.toSet())))
					);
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
						getInverseObjectProperties(property).entities().findAny().ifPresent(
								// find inverse property assertion and add each associated individual to ret
								invProperty -> someValuesFrom.addAll(getObjectPropertyValues(fillerInd, invProperty).entities().collect(Collectors.toSet()))
							)
						);
				//invProperty -> someValuesFrom.addAll(getObjectPropertyValues(fillerInd, invProperty).entities().collect(Collectors.toSet()))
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
				// get all inverse properties
				getInverseObjectProperties(property).entities().findAny()
					// add inviduals associated with inverse property to ret
					.ifPresent(invProp -> getObjectPropertyValues(individual, invProp).entities().forEach(value -> ret.add(value)));
				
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
	


    @Override
    public NodeSet<OWLNamedIndividual> getObjectPropertyValues(OWLNamedIndividual ind, OWLObjectPropertyExpression pe) {
    	
    	if (pe.isOWLObjectProperty()) {
    		return super.getObjectPropertyValues(ind, pe.asOWLObjectProperty());
    	}
    	
    	OWLNamedIndividualNodeSet ret = new OWLNamedIndividualNodeSet();
    	
    	// this is probably an inverse property
    	pe.accept(new OWLPropertyExpressionVisitor() {
			@Override
			public void visit(OWLObjectInverseOf property) {
				
				// extract the original property (before inversion)
				OWLObjectPropertyExpression originalProp = property.getInverse();
				
				// re-query inverse property to see if there is any explicit named inverse property
				Set<OWLObjectProperty> explicitInverseProps = getInverseObjectProperties(originalProp).entities()
						// filter out those that are not OWLObjectProperty
						.filter(prop -> prop.isOWLObjectProperty())
						// convert to set of OWLObjectProperty
						.map(prop -> prop.asOWLObjectProperty()).collect(Collectors.toSet());
				
				// take all explicit properties, retrieve individuals from them, add them all to ret
				if (!explicitInverseProps.isEmpty()) {
					explicitInverseProps.stream()
						.forEach(prop -> ret.addDifferentEntities(getObjectPropertyValues(ind, prop).entities().collect(Collectors.toSet())));
				} else {
					// there is no explicit named property which is inverse of the original.
					Debug.println(getClass(), "Could not find explicit named inverse property of " + originalProp + ". ");
					// retrieve individuals of thing and test one-by-one if they are connected to original individual
					Set<OWLNamedIndividual> retrievedIndividuals = getInstances(getOWLDataFactory().getOWLThing(), false).entities()
						// filter out those not related to ind
						.filter(originalInd -> getObjectPropertyValues(originalInd, originalProp).entities().anyMatch(relatedInd -> relatedInd.equals(ind)))
						.collect(Collectors.toSet());
					ret.addDifferentEntities(retrievedIndividuals);
				}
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

}
