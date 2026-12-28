package unbbayes.io.mebn.prowl2rl;

import org.semanticweb.owlapi.model.OWLClass;
import org.semanticweb.owlapi.model.OWLIndividual;

import unbbayes.io.mebn.owlapi.DefaultPROWL2IndividualsExtractor;

/**
 * Finds the parts of a model in a PR-OWL 2 RL ontology, which a save removes before it writes them again. The definitions of
 * PR-OWL 2 RL have their own address: with the one of PR-OWL 2 nothing was found, so a second save added the new arguments of a
 * condition to the old ones (#3564).
 */
public class PROWL2RLIndividualsExtractor extends DefaultPROWL2IndividualsExtractor {

	/** Finds the parts of PR-OWL 2 RL models, and those of the other versions of PR-OWL. */
	@SuppressWarnings("deprecation")
	public PROWL2RLIndividualsExtractor() {
		super();
	}

	@Override
	public boolean isIndividualInPROWL2Definition(OWLIndividual individual) {
		return super.isIndividualInPROWL2Definition(individual) || isInPROWL2RL(individual.asOWLNamedIndividual().getIRI().toString());
	}

	@Override
	public boolean isPROWLClass(OWLClass owlClass) {
		return super.isPROWLClass(owlClass) || isInPROWL2RL(owlClass.getIRI().toString());
	}

	private static boolean isInPROWL2RL(String address) {
		return address.startsWith(IPROWL2RLModelUser.PROWL2RL_NAMESPACEURI);
	}
}
