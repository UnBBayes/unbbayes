package unbbayes.io.mebn.prowl2.owlapi.reasoner;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.semanticweb.owlapi.model.AxiomType;
import org.semanticweb.owlapi.model.OWLClass;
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
import org.semanticweb.owlapi.model.parameters.Imports;
import org.semanticweb.owlapi.reasoner.BufferingMode;
import org.semanticweb.owlapi.reasoner.NodeSet;
import org.semanticweb.owlapi.reasoner.OWLReasonerConfiguration;
import org.semanticweb.owlapi.reasoner.SimpleConfiguration;
import org.semanticweb.owlapi.reasoner.impl.OWLNamedIndividualNodeSet;
import org.semanticweb.owlapi.reasoner.structural.StructuralReasoner;
import org.semanticweb.owlapi.search.Searcher;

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
	 * @return {@link #getStructuralDecompositionIndividual(OWLClassExpression, boolean, boolean)}
	 * with last argument = false.
	 */
	public Set<OWLNamedIndividual> getStructuralDecompositionIndividual(OWLClassExpression owlClassExpression, boolean direct) {
		return getStructuralDecompositionIndividual(owlClassExpression, direct, false);
	}
	/**
	 * Obtains individuals of a class expression by decomposing the expression
	 * and using the reasoner for the leaf components only.
	 * @param owlClassExpression : expression to be decomposed
	 * @param direct : if true, only direct instances will be retrieved. 
	 * If false, import closure will be considered.
	 * @param negativePropertyAssertion : if true, decompositions retrieving property assertions will
	 * look for negative property assertions instead.
	 * @return retrieved individuals
	 * @see #getInstances(OWLClassExpression, boolean)
	 */
	public Set<OWLNamedIndividual> getStructuralDecompositionIndividual(OWLClassExpression owlClassExpression, boolean direct, boolean negativePropertyAssertion) {
		
		// the value to be returned
		Set<OWLNamedIndividual> ret = new HashSet<>();
		
		// finish recursion if OWL class is found
		if (owlClassExpression.isOWLClass()) {
			// if this is just a simple class, then return from structure
			ret.addAll(super.getInstances(owlClassExpression.asOWLClass(), direct).entities().collect(Collectors.toSet()));
			if (!ret.isEmpty()) {
				return ret;
			}
		}
		
		
		// create visitor for the class expression
		owlClassExpression.accept(new OWLClassExpressionVisitor() {
			@Override
			public void visit(OWLClass ce) {
				// method in superclass could not retrieve instance.
				// try visiting the axioms
				Set<OWLNamedIndividual> individualsFromAxioms = 
					getRootOntology().axioms(AxiomType.CLASS_ASSERTION, Imports.INCLUDED)
					.filter(ax -> ax.getClassExpression().isNamed())
					// only consider matching classes
//					.peek(ax -> System.out.println(ax.toString()))
					.filter(ax -> ax.getClassExpression().asOWLClass().equals(ce))
					// convert to stream of individuals
					.map(ax -> ax.getIndividual())
					// restrict to named individuals
//					.peek(ind -> System.out.println(ind.toString()))
					.filter(ind -> ind.isNamed())
					// convert to collection of named individuals
					.map(ind -> ind.asOWLNamedIndividual())
					.collect(Collectors.toSet());
				ret.addAll(individualsFromAxioms);
				
			}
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
				
				Stream<OWLNamedIndividual> individualsOfFiller = null;
				
				if (ce.getFiller().isOWLThing()) {
					// if this is an expression like "property some Thing", 
					// then it is actually searching for all usage of property...
					// consider only the individuals who actually use this property,
					// instead of owl:Thing (which is a very large scope)
					individualsOfFiller = Searcher.values(getRootOntology().axioms(AxiomType.OBJECT_PROPERTY_ASSERTION, Imports.INCLUDED), property)
						// only consider named individuals 
						.filter(fillerInd -> fillerInd.isOWLNamedIndividual())
						.map(fillerInd -> fillerInd.asOWLNamedIndividual());
						
				} else {
					// just find individuals of Filler
					individualsOfFiller = getStructuralDecompositionIndividual(ce.getFiller(), direct).stream();
					
				}
				// for each individual of filler, get individuals associated with inverse property
				individualsOfFiller.forEach(fillerInd -> getInverseObjectProperties(property).entities().findAny()
						.ifPresent(invProperty -> ret.addAll(getObjectPropertyValues(fillerInd, invProperty, negativePropertyAssertion).entities().collect(Collectors.toSet()))));
				
				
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
								invProperty -> someValuesFrom.addAll(getObjectPropertyValues(fillerInd, invProperty, negativePropertyAssertion).entities().collect(Collectors.toSet()))
							)
						);
				ret.addAll(
					// filter those related to incompatible types
					someValuesFrom.stream().filter(ind -> getObjectPropertyValues(ind, property, negativePropertyAssertion).entities()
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
					.ifPresent(invProp -> getObjectPropertyValues(individual, invProp, negativePropertyAssertion).entities().forEach(value -> ret.add(value)));
				
			}
			@Override
			public void visit(OWLObjectOneOf ce) {
				// this has a format like {a,b,c,...}, so just return the content of this enumeration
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
				if (ce.getOperand() instanceof OWLObjectOneOf) {
					// This is a complement of an enumeration like {a, b, ...}.
					// It cannot be solved normally with negativePropertyAssertion...
					// So, just retrieve all the individuals but the instances in the enumeration...
					// Retrieve the content of the enumeration
					Set<OWLNamedIndividual> contentOfEnum = getStructuralDecompositionIndividual(ce.getOperand(),
							direct, negativePropertyAssertion);
					// Retrieve all the individuals except those in the enumeration
					ret.addAll(getInstances(getTopClassNode().getRepresentativeElement(), direct).entities()
							// filter out individuals in the enumeration
							.filter(inst -> !contentOfEnum.contains(inst)).collect(Collectors.toSet()));
				} else {
					// get the complement
					Set<OWLNamedIndividual> complements = getStructuralDecompositionIndividual(ce.getOperand(), direct,
							!negativePropertyAssertion);
					ret.addAll(complements);
				}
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
	 * Performs specialized search if superclass was unable to retrieve anything.
	 */
    @Override
    public NodeSet<OWLNamedIndividual> getObjectPropertyValues(OWLNamedIndividual ind, OWLObjectPropertyExpression pe) {
    	return this.getObjectPropertyValues(ind, pe, false);
    }
    
    /**
     * Performs structural decomposition of property expression
     * and returns queried individuals
     * @param ind : subject of the property
     * @param pe : property
     * @param negativePropertyAssertion : if true, negative property assertions will be considered.
     * @return : objects of the property
     */
    public NodeSet<OWLNamedIndividual> getObjectPropertyValues(OWLNamedIndividual ind, OWLObjectPropertyExpression pe, boolean negativePropertyAssertion) {
    	// rely on superclass
    	NodeSet<OWLNamedIndividual> retrievedFromSuperclass = super.getObjectPropertyValues(ind, pe);
    	if (retrievedFromSuperclass != null
    			&& !retrievedFromSuperclass.isEmpty()) {
    		// simply return from superclass
    		return retrievedFromSuperclass;
    	}
    	
    	// use specialized code only when superclass was unable to retrieve anything
    	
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
						.forEach(prop -> ret.addDifferentEntities(getObjectPropertyValues(ind, prop, negativePropertyAssertion).entities().collect(Collectors.toSet())));
				} else {
					// there is no explicit named property which is inverse of the original.
					Debug.println(getClass(), "Could not find explicit named inverse property of " + originalProp + " when handling individual " + ind);
					
			    	// if other methods didn't retrieve anything, try looking at the axioms in the ontology
			    	Stream<OWLNamedIndividual> retrieved = getObjectPropertyAxiomValues(originalProp, ind, Imports.INCLUDED, true, negativePropertyAssertion);
			    	
			    	// include retrieved individuals into set to return
			    	ret.addDifferentEntities(retrieved.collect(Collectors.toSet()));
					
				}
			}
			@Override
			public void visit(OWLObjectProperty property) {
				
				Stream<OWLNamedIndividual> retrieved = getObjectPropertyAxiomValues(property, ind, Imports.INCLUDED, false, negativePropertyAssertion);
    	
		    	// include retrieved individuals into set to return
		    	ret.addDifferentEntities(retrieved.collect(Collectors.toSet()));
			}
			
		});
    	
    	return ret;
    }

	/**
	 * Retrieves object property values from object property axioms
	 * 
	 * @param mainProperty              : this property and possibly equivalent
	 *                                  properties will be considered
	 * @param ind                       : assertions related to this individual will
	 *                                  be considered
	 * @param imports                   : {@link Imports#INCLUDED} to consider
	 *                                  imports closure; {@link Imports#EXCLUDED} to
	 *                                  consider only the root ontology
	 * @param isInverse                 : if true, then individual will be
	 *                                  considered as the object of the property
	 *                                  assertion. If false, then individual will be
	 *                                  considered as the subject.
	 * @param negativePropertyAssertion : if true, negative property assertions will
	 *                                  be considered.
	 * @return : stream of owl individuals retrieved from the assertions.
	 * @see #getRootOntology()
	 */
    public Stream<OWLNamedIndividual> getObjectPropertyAxiomValues(OWLObjectPropertyExpression mainProperty, OWLNamedIndividual ind, 
    		Imports imports, boolean isInverse, boolean negativePropertyAssertion) {
    	
    	// retrieve the family (equivalent) of properties to be searched in axiom
    	Set<OWLObjectProperty> propertyFamily = new HashSet<>();
    	if (!isInverse
    			&& mainProperty.isOWLObjectProperty()) {
    		// include main property if applicable
    		propertyFamily.add(mainProperty.asOWLObjectProperty());
    	}
    	propertyFamily.addAll(
    			// if isInverse == true, we'll search for inverse properties
    			(isInverse?getInverseObjectProperties(mainProperty):getEquivalentObjectProperties(mainProperty))
				.entities()
				// filter out anonymous
	    		.filter(prop -> prop.isOWLObjectProperty())
	    		.map(prop -> prop.asOWLObjectProperty())
	    		.distinct()
	    		.collect(Collectors.toSet())
			);
    	
    	// also retrieve named inverse properties as well
    	Set<OWLObjectProperty> inversePropertyFamily = new HashSet<>();
    	if (isInverse
    			&& mainProperty.isOWLObjectProperty()) {
    		// include main property if applicable
    		inversePropertyFamily.add(mainProperty.asOWLObjectProperty());
    	}
    	inversePropertyFamily.addAll(
    			// get properties to consider as inverse of the properties to search
    			(isInverse?getEquivalentObjectProperties(mainProperty):getInverseObjectProperties(mainProperty))
    			.entities()
    			// filter out anonymous
    			.filter(prop -> prop.isOWLObjectProperty())
	    		.map(prop -> prop.asOWLObjectProperty())
	    		.distinct()
    			.collect(Collectors.toSet())
			);
    	
    	// this is the entire set of properties to search
    	Set<OWLObjectProperty> allProperties = new HashSet<>(propertyFamily);
    	allProperties.addAll(inversePropertyFamily);
    	
    	// retrieve all object property assertions in import closure
    	
    	if (negativePropertyAssertion) {
    		// retrieve from negative object property assertion
    		return getRootOntology().axioms(AxiomType.NEGATIVE_OBJECT_PROPERTY_ASSERTION, imports)
    				// ignore nulls
    				.filter(axiom -> axiom != null)
    				// consider only the assertions about those equivalent to main property
    				.filter(axiom -> allProperties.contains(axiom.getProperty()))
    				// if inverse, then consider only those in which the object is the current individual 
    				// if not inverse, then consider those in which the subject is the current individual
    				.filter(axiom -> ind.equals(inversePropertyFamily.contains(axiom.getProperty())?axiom.getObject():axiom.getSubject()))
    				// retrieve values of this inverse property
    				// (again, accordingly to whether we are considering inverse property or not)
    				.map(axiom -> inversePropertyFamily.contains(axiom.getProperty())?axiom.getSubject():axiom.getObject())
    				// only consider distinct named individuals
    				.filter(individual -> individual.isOWLNamedIndividual())
    				.map(individual -> individual.asOWLNamedIndividual()).distinct();
    	} else {
    		// just search within object property assertion
    		return getRootOntology().axioms(AxiomType.OBJECT_PROPERTY_ASSERTION, imports)
    				// ignore nulls
    				.filter(axiom -> axiom != null)
    				// consider only the assertions about those equivalent to main property
    				.filter(axiom -> allProperties.contains(axiom.getProperty()))
    				// if inverse, then consider only those in which the object is the current individual 
    				// if not inverse, then consider those in which the subject is the current individual
    				.filter(axiom -> ind.equals(inversePropertyFamily.contains(axiom.getProperty())?axiom.getObject():axiom.getSubject()))
    				// retrieve values of this inverse property
    				// (again, accordingly to whether we are considering inverse property or not)
    				.map(axiom -> inversePropertyFamily.contains(axiom.getProperty())?axiom.getSubject():axiom.getObject())
    				// only consider distinct named individuals
    				.filter(individual -> individual.isOWLNamedIndividual())
    				.map(individual -> individual.asOWLNamedIndividual()).distinct();
    	}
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
