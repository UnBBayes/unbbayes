package unbbayes.io.mebn.prowl2.owlapi;

import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.semanticweb.owlapi.model.OWLClass;
import org.semanticweb.owlapi.model.OWLIndividual;
import org.semanticweb.owlapi.model.OWLOntology;
import org.semanticweb.owlapi.model.parameters.Imports;
import org.semanticweb.owlapi.reasoner.OWLReasoner;
import org.semanticweb.owlapi.search.EntitySearcher;

import unbbayes.util.Debug;

/**
 * This is the default implementation of {@link IPROWL2IndividualsExtractor}
 * @author Shou Matsumoto
 *
 */
public class PROWL2IndividualsExtractorImpl implements
		IPROWL2IndividualsExtractor {

//	private INonPROWLClassExtractor nonPROWL2ClassExtractor;

	/**
	 * The default constructor is not public in order to allow easy code modification,
	 * but it is not private, so that inheritance is possible.
	 * @deprecated
	 */
	protected PROWL2IndividualsExtractorImpl() {
//		this.setNonPROWL2ClassExtractor(nonPROWL2ClassExtractor);
		// TODO Auto-generated constructor stub
	}
	
	/**
	 * Use this static method as the default constructor.
	 * @return instance of {@link PROWL2IndividualsExtractorImpl}
	 * @see #setNonPROWL2ClassExtractor(INonPROWLClassExtractor)
	 */
	public static IPROWL2IndividualsExtractor newInstance() {
		IPROWL2IndividualsExtractor ret = new PROWL2IndividualsExtractorImpl();
		return ret;
	}

	/** 
	 * This method returns PR-OWL2 individuals and PR-OWL1 individuals too. It performs
	 * string-based namespace comparisons in order to decide whether to include or exclude individuals.
	 * @see unbbayes.io.mebn.prowl2.owlapi.IPROWL2IndividualsExtractor#getPROWL2Individuals(org.semanticweb.owlapi.model.OWLOntology, org.semanticweb.owlapi.reasoner.OWLReasoner)
	 */
	public Collection<OWLIndividual> getPROWL2Individuals(OWLOntology ontology, OWLReasoner reasoner) {
		// this version does not use a reasoner
		
		// Extract root ontology, and perform initial assertion
		// if ontology is non-null, use it as root. If ontology is null, use reasoner.getRootOntology()
		// However, if ontology is null or reasoner is null or reasoner.getRootOntology is null, return empty set
		final OWLOntology rootOntology = (ontology != null)?ontology:((reasoner != null)?reasoner.getRootOntology():null);
		if (rootOntology == null) {
			return Collections.emptySet();
		}
		
		// by now, ontology should be non-null
		
		// OBS. because of open-world assumption, it is hard to DL query individuals that are *not* PR-OWL2 individuals, 
		// so let's just "manually" filter out individuals
		
		// prepare set to return 
		Collection<OWLIndividual> ret = new HashSet<OWLIndividual>();
		
		// get all classes in import closure
		ontology.classesInSignature(Imports.INCLUDED)
			// filter out those with isPROWLClass == false (retain PR-OWL classes)
			.filter(owlClass -> isPROWLClass(owlClass))
			// get individuals of the retained (PR-OWL) classes
			.forEach(prowlClass -> ret.addAll( // for each class, add individuals to ret
				// search for individuals of the class in import closure
				EntitySearcher.getIndividuals(prowlClass, ontology.importsClosure())
					// ignore anonymous individuals
					.filter(ind -> !ind.isAnonymous())
					// ignore those individuals defined in the prowl schema itself
					.filter(this::isIndividualInPROWL2Definition)
					// convert filtered stream to set
					.collect(Collectors.toSet())));

		return ret;
	}

	/**
	 * @param owlIndividual: individual to be checked
	 * @return : true if the individual is part of PR-OWL 2 definition
	 */
	public boolean isIndividualInPROWL2Definition(OWLIndividual owlIndividual) {
		return owlIndividual.asOWLNamedIndividual().getIRI().toString().startsWith(IPROWL2ModelUser.PROWL2_NAMESPACEURI);
	}

	/**
	 * @param owlClass : class to be checked
	 * @return : true if class is part of PR-OWL (1 or 2) definition
	 */
	public boolean isPROWLClass(OWLClass owlClass) {
		return owlClass.getIRI().toString().startsWith(IPROWL2ModelUser.PROWL2_NAMESPACEURI)
				|| owlClass.getIRI().toString().startsWith(IPROWL2ModelUser.OLD_PROWL_NAMESPACEURI);
	}

	/* (non-Javadoc)
	 * @see unbbayes.io.mebn.prowl2.owlapi.IPROWL2IndividualsExtractor#resetPROWL2IndividualsExtractor()
	 */
	public void resetPROWL2IndividualsExtractor() {
		// TODO Auto-generated method stub

	}


}
