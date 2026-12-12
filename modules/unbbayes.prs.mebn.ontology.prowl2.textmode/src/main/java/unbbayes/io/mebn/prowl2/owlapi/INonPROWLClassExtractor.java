package unbbayes.io.mebn.prowl2.owlapi;

import java.util.Collection;
import java.util.stream.Stream;

import org.semanticweb.owlapi.model.IRI;
import org.semanticweb.owlapi.model.OWLClassExpression;
import org.semanticweb.owlapi.model.OWLOntology;

/**
 * Classes implementing this interface can extract non-PR-OWL classes from an ontology.
 * @author Shou Matsumoto
 *
 */
public interface INonPROWLClassExtractor {

	/**
	 * This method is a helper that returns non-PR-OWL classes from an ontology.
	 * This is useful to obtain classes that do not belong to probabilistic ontology.
	 * @param ontology
	 * @return
	 */
	public Stream<? extends OWLClassExpression> getNonPROWLClasses(OWLOntology ontology);
	

	/**
	 * This method does the opposite of {@link #getNonPROWLClasses(OWLOntology)}.
	 * This method may be helpful, because the open-world assumption of OWL prohibits
	 * us to obtain PR-OWL classes by querying classes that are not {@link #getNonPROWLClasses(OWLOntology)}.
	 * @param ontology
	 * @return
	 */
	public Stream<? extends OWLClassExpression> getPROWLClasses(OWLOntology ontology);
	
	/**
	 * This method will reset objects of this interface (e.g. clear caches).
	 */
	public void resetNonPROWLClassExtractor();
	
	/**
	 * @return the prowlOntologyNamespaceURIs : OWL classes with URIs starting with these URIs will be considered as part of PR-OWL scheme in {@link #getPROWLClasses(OWLOntology)}.
	 * @see #getPROWLClasses(OWLOntology)
	 */
	public Collection<IRI> getPROWLOntologyNamespaceIRIs();

	/**
	 * @param prowlOntologyNamespaceURIs : OWL classes with URIs starting with these URIs will be considered as part of PR-OWL scheme in {@link #getPROWLClasses(OWLOntology)}
	 */
	public void setPROWLOntologyNamespaceIRIs(Collection<IRI> prowlOntologyNamespaceURIs);
	
	
}
