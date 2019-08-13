package unbbayes.io.mebn.prowl2.owlapi.reasoner.wrapper;

import org.semanticweb.owlapi.model.OWLOntology;
import org.semanticweb.owlapi.reasoner.BufferingMode;
import org.semanticweb.owlapi.reasoner.OWLReasoner;
import org.semanticweb.owlapi.reasoner.OWLReasonerConfiguration;
import org.semanticweb.owlapi.reasoner.structural.StructuralReasoner;
import org.semanticweb.owlapi.reasoner.structural.StructuralReasonerFactory;

/**
 * This is a factory which generates a {@link StructuralDecompositionReasoner},
 * which is a wrapper for {@link StructuralReasoner} which
 * attempts to solve the structure of the {@link org.semanticweb.owlapi.model.OWLClassExpression}
 * @author src-shou.matsumoto
 */
public class StructuralDecompositionReasonerFactory extends StructuralReasonerFactory {

	/**
	 * Default constructor is kept public so
	 * that it can be easily instantiated
	 * by reflection.
	 */
	public StructuralDecompositionReasonerFactory() {}
	
	@Override
	public String getReasonerName() {
		return "Structural decomposition reasoner";
	}

	@Override
	public OWLReasoner createNonBufferingReasoner(OWLOntology ontology, OWLReasonerConfiguration config) {
		StructuralReasoner wrappedObject = (StructuralReasoner) super.createNonBufferingReasoner(ontology, config);
        return new StructuralDecompositionReasoner(ontology, config, BufferingMode.NON_BUFFERING, wrappedObject);
    }

	@Override
	public OWLReasoner createReasoner(OWLOntology ontology, OWLReasonerConfiguration config) {
		StructuralReasoner wrappedObject = (StructuralReasoner) super.createReasoner(ontology, config);
        return new StructuralDecompositionReasoner(ontology, config, BufferingMode.BUFFERING, wrappedObject);
    }

	

}
