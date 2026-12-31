package unbbayes.io.mebn.prowl2.owlapi;

import org.semanticweb.HermiT.ReasonerFactory;
//import org.semanticweb.HermiT.ReasonerFactory;
import org.semanticweb.owlapi.model.OWLOntology;
import org.semanticweb.owlapi.reasoner.OWLReasoner;
import org.semanticweb.owlapi.reasoner.OWLReasonerConfiguration;
import org.semanticweb.owlapi.reasoner.OWLReasonerFactory;
import org.semanticweb.owlapi.reasoner.SimpleConfiguration;

import unbbayes.io.mebn.prowl2.owlapi.reasoner.StructuralDecompositionReasonerFactory;
import unbbayes.io.mebn.prowl2.owlapi.reasoner.wrapper.PatternMatchReasonerDelegatorFactory;
import unbbayes.util.Debug;

/**
 * This is the default implementation of {@link IOWLAPIStorageImplementorDecorator}
 * @author Shou Matsumoto
 *
 */
public class OWLAPIStorageImplementorDecorator implements IOWLAPIStorageImplementorDecorator {

	/** 
	 * Reasoner factory to be used for cases not requiring full DL compatibility.
	 * {@link PatternMatchReasonerDelegatorFactory#setPattern(String)} can be used to trigger 
	 * DL reasoning on queries matching this pattern.
	 * For queries not matching this pattern, only explicit information will be retrieved
	 * (faster).
	 * @see #getReasonerFactory() 
	 * @see #DEFAULT_REASONER_FACTORY 
	 * @see #DESCRIPTION_LOGIC_REASONER_FACTORY 
	 */
	public static final OWLReasonerFactory SIMPLE_REASONER_FACTORY = new PatternMatchReasonerDelegatorFactory("",	// empty pattern
			new org.semanticweb.HermiT.ReasonerFactory(),	// delegate to HermiT if pattern (empty) is found
			new StructuralDecompositionReasonerFactory());	// use structural reasoning by default
	
	/** 
	 * Reasoner factory which will generate a description logic reasoner by default.
	 * @see #getReasonerFactory() 
	 * @see #SIMPLE_REASONER_FACTORY 
	 * @see #DEFAULT_REASONER_FACTORY 
	 */
	public static final OWLReasonerFactory DESCRIPTION_LOGIC_REASONER_FACTORY = new ReasonerFactory();
	public static final OWLReasonerFactory STRUCTURAL_REASONER_FACTORY = new StructuralDecompositionReasonerFactory();
	
	/** 
	 * Reasoner factory to be used by default.
	 * @see #getReasonerFactory() 
	 * @see #STRUCTURAL_REASONER_FACTORY 
	 */
	public static final OWLReasonerFactory DEFAULT_REASONER_FACTORY = STRUCTURAL_REASONER_FACTORY;
	
	private OWLReasoner owlReasoner;
	private OWLReasonerConfiguration owlReasonerConfiguration;
	
	private OWLReasonerFactory reasonerFactory = DEFAULT_REASONER_FACTORY;
	
	/**
	 * The default constructor is made protected in order to be visible from subclasses
	 * (this improves extensibility)
	 * @deprecated use {@link #newInstance(OWLOntology)} instead
	 */
	protected OWLAPIStorageImplementorDecorator() {}
	
	/**
	 * Implements a "Implementor" of Bridge design pattern
	 * for storing MEBN ontologies.
	 * @param reasoner : reasoner to wrap
	 * @return a new instance
	 */
	public static OWLAPIStorageImplementorDecorator newInstance(OWLReasoner reasoner) {
		OWLAPIStorageImplementorDecorator ret = new OWLAPIStorageImplementorDecorator();
		ret.setOWLReasoner(reasoner);
		try {
			ret.setOWLReasonerConfiguration(new SimpleConfiguration());	// set default reasoner configuration
		} catch (Exception e) {
			e.printStackTrace();
		}
		return ret;
	}

	/**
	 * This is equivalent to calling
	 * {@link #newInstance(OWLOntology, OWLReasonerFactory)} with null as the
	 * {@link OWLReasonerFactory}.
	 * 
	 * @param ontology : ontology to wrap. A default reasoner will be generated from
	 *                 this ontology
	 * @return a new instance
	 * @see #newInstance(OWLOntology, OWLReasonerFactory)
	 * @see #DEFAULT_REASONER_FACTORY
	 */
	public static OWLAPIStorageImplementorDecorator newInstance(OWLOntology ontology) {
		return OWLAPIStorageImplementorDecorator.newInstance(ontology, null);
	}

	/**
	 * Implements a "Implementor" of Bridge design pattern for storing MEBN
	 * ontologies.
	 * 
	 * @param ontology : ontology to wrap
	 * @param factory  : factory to instantiate a reasoner for the ontology. If
	 *                 null, then {@link #DEFAULT_REASONER_FACTORY} will be lazily
	 *                 set in {@link #getReasonerFactory()}.
	 * @return a new instance
	 * @see #setReasonerFactory(OWLReasonerFactory)
	 * @see SimpleConfiguration
	 */
	public static OWLAPIStorageImplementorDecorator newInstance(OWLOntology ontology, OWLReasonerFactory factory) {
		OWLAPIStorageImplementorDecorator ret = new OWLAPIStorageImplementorDecorator();
		// factory = null is OK: getReasonerFactory will set DEFAULT_REASONER_FACTORY
		ret.setReasonerFactory(factory);
		try {
			// set default reasoner configuration
			ret.setOWLReasonerConfiguration(new SimpleConfiguration());
		} catch (Exception e) {
			e.printStackTrace();
		}
		ret.setOWLReasoner(ret.generateReasoner(ontology, ret.getOWLReasonerConfiguration()));
		return ret;
	}

	/* (non-Javadoc)
	 * @see unbbayes.util.IBridgeImplementor#execute()
	 */
	public void execute() {
		try {
			this.getAdaptee().getOWLOntologyManager().saveOntology(this.getAdaptee());
		} catch (Exception e) {
			// we perform exception translation for interface compatibility (this method should not throw an exception)
			throw new RuntimeException("OWLAPI: OWLModelManager#save() failure in " + this.getAdaptee(), e);
		}
	}

	/* (non-Javadoc)
	 * @see unbbayes.io.mebn.prowl2.IOWLAPIStorageImplementorDecorator#getAdaptee()
	 */
	public OWLOntology getAdaptee() {
		OWLReasoner reasoner = getOWLReasoner();
		if (reasoner == null) {
			return null;
		}
		return reasoner.getRootOntology();
	}

	/* (non-Javadoc)
	 * @see unbbayes.io.mebn.prowl2.IOWLAPIStorageImplementorDecorator#setAdaptee(org.semanticweb.owlapi.model.OWLOntology)
	 */
	public void setAdaptee(OWLOntology adaptee) {
		throw new UnsupportedOperationException("setOWLReasoner should be used.");
//		if (this.adaptee == adaptee) {
//			return;		// do nothing if nothing is changed
//		}
//		this.adaptee = adaptee;
//		this.setOWLReasoner(this.generateReasoner(this.adaptee, this.getOWLReasonerConfiguration()));
	}

	/**
	 * Generates a new OWL reasoner with {@link #getReasonerFactory()}, by default the structural one.
	 * This method is called in {@link #setAdaptee(OWLOntology)} when the adaptee changes.
	 * @param ontology
	 * @param configuration
	 * @return a new reasoner, or null if there is none
	 * 
	 */
	protected OWLReasoner generateReasoner(OWLOntology ontology, OWLReasonerConfiguration configuration) {
		try {
			if (ontology != null) {
				OWLReasonerFactory factory = getReasonerFactory();
				if (configuration != null) {
					return factory.createReasoner(ontology, configuration);
				} else {
					return factory.createReasoner(ontology);
				}
			}
		}catch (Exception e) {
			Debug.println(getClass(), "Failed to generate reasoner for ontology " + ontology + ". Please, check reasoner config.", e);
		}
		return null;
	}

	/*
	 * (non-Javadoc)
	 * @see unbbayes.io.mebn.prowl2.IOWLAPIStorageImplementorDecorator#getOWLReasoner()
	 */
	public OWLReasoner getOWLReasoner() {
		return this.owlReasoner;
	}

	/*
	 * (non-Javadoc)
	 * @see unbbayes.io.mebn.prowl2.IOWLAPIStorageImplementorDecorator#setOWLReasoner(org.semanticweb.owlapi.reasoner.OWLReasoner)
	 */
	public void setOWLReasoner(OWLReasoner owlReasoner) {
		this.owlReasoner = owlReasoner;
	}

	/**
	 * @return the oWLReasonerConfiguration
	 */
	public OWLReasonerConfiguration getOWLReasonerConfiguration() {
		return owlReasonerConfiguration;
	}

	/**
	 * @param oWLReasonerConfiguration the oWLReasonerConfiguration to set
	 */
	public void setOWLReasonerConfiguration(OWLReasonerConfiguration owlReasonerConfiguration) {
		this.owlReasonerConfiguration = owlReasonerConfiguration;
	}

	/**
	 * @return the reasonerFactory : 
	 * factory to be used to instantiate OWL reasoners.
	 * @see #generateReasoner(OWLOntology, OWLReasonerConfiguration)
	 * @see #DEFAULT_REASONER_FACTORY
	 * @see #SIMPLE_REASONER_FACTORY
	 * @see #DESCRIPTION_LOGIC_REASONER_FACTORY
	 */
	public OWLReasonerFactory getReasonerFactory() {
		if (reasonerFactory == null) {
			// Use default if not specified
			reasonerFactory = DEFAULT_REASONER_FACTORY;
		}
		return reasonerFactory;
	}

	/**
	 * @param reasonerFactory 
	 * factory to be used to instantiate OWL reasoners.
	 * @see #generateReasoner(OWLOntology, OWLReasonerConfiguration)
	 * @see #DEFAULT_REASONER_FACTORY
	 * @see #SIMPLE_REASONER_FACTORY
	 * @see #DESCRIPTION_LOGIC_REASONER_FACTORY
	 */
	public void setReasonerFactory(OWLReasonerFactory reasonerFactory) {
		this.reasonerFactory = reasonerFactory;
	}

}
