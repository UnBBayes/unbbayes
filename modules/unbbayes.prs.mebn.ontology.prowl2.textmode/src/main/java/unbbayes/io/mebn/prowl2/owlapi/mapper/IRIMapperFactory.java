package unbbayes.io.mebn.prowl2.owlapi.mapper;

import org.semanticweb.owlapi.io.OWLOntologyDocumentSource;
import org.semanticweb.owlapi.model.OWLOntologyIRIMapper;
import org.semanticweb.owlapi.model.OWLOntologyManager;

import unbbayes.io.mebn.prowl2.owlapi.OWLAPICompatiblePROWL2IO;

/**
 * A factory to instantiate {@link OWLOntologyIRIMapper}
 * when ontologies are loaded via {@link OWLOntologyManager}.
 * @author cardialfly
 * @see OWLAPICompatiblePROWL2IO#loadMebn(java.io.File)
 * @see org.semanticweb.owlapi.util.AutoIRIMapper
 */
public interface IRIMapperFactory {

	/**
	 * Creates a mapper based on the information that
	 * can be accessed from a file
	 * @param source : this is typically the ontology document being loaded.
	 * @return : mapping between IRIs referenced by the ontology
	 * to actual document locations.
	 */
	public OWLOntologyIRIMapper createMapper(OWLOntologyDocumentSource source);
	
}
