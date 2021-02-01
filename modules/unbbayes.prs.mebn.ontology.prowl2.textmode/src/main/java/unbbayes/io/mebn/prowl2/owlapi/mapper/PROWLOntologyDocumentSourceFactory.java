package unbbayes.io.mebn.prowl2.owlapi.mapper;

import java.io.File;
import java.io.InputStream;
import java.io.Reader;

import org.semanticweb.owlapi.io.OWLOntologyDocumentSource;


/**
 * Common interface for generating
 * instances of {@link OWLOntologyDocumentSource}
 * from a PR-OWL ontology file.
 * Implementations may extend the method {@link #generateSource(File)}
 * in order to control what type of file to load
 * in methods expecting files like 
 * {@link unbbayes.io.mebn.prowl2.owlapi.OWLAPICompatiblePROWL2IO#loadMebn(File)}.
 * @author cardialfly
 */
public interface PROWLOntologyDocumentSourceFactory {
	
	/**
	 * Generates an instance of {@link OWLOntologyDocumentSource}
	 * from a PR-OWL ontology file.
	 * @param ontologyFile : file containing PR-OWL ontology (.owl extension).
	 * @return respective instance of {@link OWLOntologyDocumentSource}
	 * representing the provided file.
	 */
	public OWLOntologyDocumentSource generateSource(File ontologyFile);

	/**
	 * Generates an instance of {@link OWLOntologyDocumentSource}
	 * from an input stream.
	 * @param stream : stream pointing to an PR-OWL ontology (.owl extension).
	 * @return respective instance of {@link OWLOntologyDocumentSource}
	 * representing the provided stream.
	 */
	public OWLOntologyDocumentSource generateSource(InputStream stream);

	/**
	 * Generates an instance of {@link OWLOntologyDocumentSource}
	 * from a reader.
	 * @param reader : reader pointing to an PR-OWL ontology (.owl extension).
	 * @return respective instance of {@link OWLOntologyDocumentSource}
	 * representing the provided reader.
	 */
	public OWLOntologyDocumentSource generateSource(Reader reader);
	
}
