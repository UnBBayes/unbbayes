package unbbayes.io.mebn.prowl2.owlapi.reasoner.wrapper;

import org.semanticweb.owlapi.model.OWLOntology;
import org.semanticweb.owlapi.reasoner.OWLReasoner;
import org.semanticweb.owlapi.reasoner.OWLReasonerConfiguration;
import org.semanticweb.owlapi.reasoner.OWLReasonerFactory;
import org.semanticweb.owlapi.reasoner.SimpleConfiguration;

import unbbayes.io.mebn.prowl2.owlapi.reasoner.StructuralDecompositionReasonerFactory;

/**
 * This is the default factory for {@link PatternMatchReasonerDelegator},
 * which is a reasoner that will delegate to different
 * reasoners accordingly to whether the queried element
 * matches with a string pattern or not.
 * @author Shou Matsumoto
 */
public class PatternMatchReasonerDelegatorFactory implements OWLReasonerFactory {

	private String pattern = "";
	private OWLReasonerFactory onMatchReasonerFactory = null;
	private OWLReasonerFactory defaultReasonerFactory = null;

	/**
	 * Default constructor is kept public to allow
	 * instantiation with reflection.
	 */
	public PatternMatchReasonerDelegatorFactory() {}
	
	/**
	 * Default constructor initializing fields
	 * @param pattern : the string pattern to be used to initialize
	 * the {@link PatternMatchReasonerDelegator}
	 * @param onMatchReasonerFactory : reasoning will be performed by reasoner 
	 * created by this factory when pattern matches.
	 * @param defaultReasonerFactory : reasoning will be performed by reasoner 
	 * created by this default factory when pattern does not match.
	 */
	public PatternMatchReasonerDelegatorFactory(String pattern) {
		// setting factory to null shall lazy load default factories
		this(pattern, null, null);
	}
	/**
	 * Default constructor initializing fields
	 * @param pattern : the string pattern to be used to initialize
	 * the {@link PatternMatchReasonerDelegator}
	 * @param onMatchReasonerFactory : reasoning will be performed by reasoner 
	 * created by this factory when pattern matches.
	 * @param defaultReasonerFactory : reasoning will be performed by reasoner 
	 * created by this default factory when pattern does not match.
	 */
	public PatternMatchReasonerDelegatorFactory(String pattern, 
			OWLReasonerFactory onMatchReasonerFactory, 
			OWLReasonerFactory defaultReasonerFactory) {
		this.onMatchReasonerFactory = onMatchReasonerFactory;
		this.defaultReasonerFactory = defaultReasonerFactory;
		this.pattern = pattern;
	}
	
	/**
	 * Returns the default name
	 * @see PatternMatchReasonerDelegator#REASONER_NAME
	 */
	@Override
	public String getReasonerName() {
		return PatternMatchReasonerDelegator.REASONER_NAME;
	}

	@Override
	public OWLReasoner createNonBufferingReasoner(OWLOntology ontology) {
		return this.createNonBufferingReasoner(ontology, new SimpleConfiguration());
	}

	@Override
	public OWLReasoner createReasoner(OWLOntology ontology) {
		return this.createReasoner(ontology, new SimpleConfiguration());
	}

	@Override
	public OWLReasoner createNonBufferingReasoner(OWLOntology ontology, OWLReasonerConfiguration config) {
		OWLReasonerFactory onMatch = getOnMatchReasonerFactory();
		OWLReasonerFactory noMatch = getDefaultReasonerFactory();
		return PatternMatchReasonerDelegator.getInstance(
				getPattern(), 
				onMatch.createNonBufferingReasoner(ontology, config), 
				noMatch.createNonBufferingReasoner(ontology, config));
	}

	@Override
	public OWLReasoner createReasoner(OWLOntology ontology, OWLReasonerConfiguration config) {
		OWLReasonerFactory onMatch = getOnMatchReasonerFactory();
		OWLReasonerFactory noMatch = getDefaultReasonerFactory();
		return PatternMatchReasonerDelegator.getInstance(
				getPattern(), 
				onMatch.createReasoner(ontology, config), 
				noMatch.createReasoner(ontology, config));
	}

	/**
	 * @return the pattern :
	 * the string pattern to be used to initialize
	 * the {@link PatternMatchReasonerDelegator}
	 */
	public String getPattern() {
		if (pattern == null) {
			pattern = "";
		}
		return pattern;
	}

	/**
	 * @param pattern :
	 * the string pattern to be used to initialize
	 * the {@link PatternMatchReasonerDelegator}
	 */
	public void setPattern(String pattern) {
		this.pattern = pattern;
	}

	/**
	 * @return 
	 * reasoning will be performed by reasoner created by 
	 * this default reasoner when pattern does not match.
	 * @see StructuralDecompositionReasonerFactory
	 */
	public OWLReasonerFactory getDefaultReasonerFactory() {
		if (defaultReasonerFactory == null) {
			defaultReasonerFactory = new StructuralDecompositionReasonerFactory();
		}
		return defaultReasonerFactory;
	}

	/**
	 * @param factory :
	 * reasoning will be performed by reasoner created by 
	 * this default reasoner when pattern does not match
	 * @see StructuralDecompositionReasonerFactory
	 */
	public void setDefaultReasonerFactory(OWLReasonerFactory factory) {
		this.defaultReasonerFactory = factory;
	}

	/**
	 * @return 
	 * reasoning will be performed by 
	 * reasoner created by this factory when pattern matches
	 * @see org.semanticweb.HermiT.ReasonerFactory
	 */
	public OWLReasonerFactory getOnMatchReasonerFactory() {
		if (onMatchReasonerFactory == null) {
			onMatchReasonerFactory = new org.semanticweb.HermiT.ReasonerFactory();
		}
		return onMatchReasonerFactory;
	}

	/**
	 * @param onMatchReasonerFactory :
	 * reasoning will be performed by 
	 * reasoner created by this factory when pattern matches
	 * @see org.semanticweb.HermiT.ReasonerFactory
	 */
	public void setOnMatchReasonerFactory(OWLReasonerFactory onMatchReasonerFactory) {
		this.onMatchReasonerFactory = onMatchReasonerFactory;
	}

}
