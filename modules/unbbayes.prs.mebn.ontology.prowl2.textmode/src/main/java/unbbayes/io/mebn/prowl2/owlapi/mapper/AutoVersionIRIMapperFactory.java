package unbbayes.io.mebn.prowl2.owlapi.mapper;

import java.io.File;

import javax.annotation.Nonnull;

import org.semanticweb.owlapi.io.OWLOntologyDocumentSource;
import org.semanticweb.owlapi.model.IRI;
import org.semanticweb.owlapi.model.OWLOntologyIRIMapper;

/**
 * Implementation of {@link IRIMapperFactory} 
 * which will generate an instance of
 * {@link AutoVersionIRIMapper}.
 * @author shou matsumoto
 */
public class AutoVersionIRIMapperFactory implements IRIMapperFactory {

	/**
	 * Default constructor is kept public
	 * (instead of using static instantiation methods)
	 * in order to allow instantiation by reflection.
	 */
	public AutoVersionIRIMapperFactory() {}

	/**
	 * This will create a mapper which will solve
	 * IRIs by looking at the folder
	 * where the ontology document resides.
	 * @see AutoVersionIRIMapper#AutoVersionIRIMapper(File, boolean)
	 * @param source : its IRI must be pointing to a local file.
	 */
	@Override
	public OWLOntologyIRIMapper createMapper(@Nonnull OWLOntologyDocumentSource source) {
		// assume that source represents a file, thus IRI is pointing to such location
		@Nonnull IRI iri = source.getDocumentIRI();
		if (!iri.getScheme().contains("file")) {
			throw new IllegalArgumentException(getClass().getName()
					+ " only supports document sources that are local files in a folder. Obtained: " + iri);
		}
		
		// extract the file location
		File file = new File(iri.toURI());
		
		// return a mapper which will solve imports in same folder
		return new AutoVersionIRIMapper(file.getParentFile(), false);
	}

}
