package unbbayes.io.mebn.prowl2.owlapi.mapper;

import java.io.File;

import org.semanticweb.owlapi.io.FileDocumentSource;
import org.semanticweb.owlapi.io.OWLOntologyDocumentSource;


/**
 * Default implementation of {@link PROWLOntologyDocumentSourceFactory}
 * which will convert a file to {@link FileDocumentSource}.
 * This can be used in {@link AutoVersionIRIMapperFactory}
 * or unbbayes.io.mebn.prowl2.owlapi.OWLAPICompatiblePROWL2IO#loadMebn(File)
 * to load the specified file. 
 * @author shou
 */
public class PROWLFileDocumentSourceFactory implements PROWLOntologyDocumentSourceFactory {

	/**
	 * Default constructor is kept public (instead of using static methods for construction)
	 * in order to allow instantiation by reflection.
	 */
	public PROWLFileDocumentSourceFactory() {}

	/**
	 * @return an instance of {@link FileDocumentSource}
	 * @see  unbbayes.io.mebn.prowl2.owlapi.OWLAPICompatiblePROWL2IO#loadMebn(File)
	 * @see IRIMapperFactory
	 */
	@Override
	public OWLOntologyDocumentSource generateSource(File ontologyFile) {
		return new FileDocumentSource(ontologyFile);
	}

}
