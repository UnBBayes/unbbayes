package unbbayes.io.mebn.prowl2.ssbn.owlapi;

import java.io.IOException;
import java.io.InputStream;
import java.util.concurrent.Callable;

import unbbayes.prs.Graph;

/**
 * General interface for classes that will generate textual representations of
 * ontology individuals. For instance, implementations of this interface can be
 * used to run a process that will automatically generate multiple OWL instances
 * with similar names (otherwise tedious to manually generate).
 * 
 * @author cardialfly
 *
 */
public interface IOntologyIndividualGenerator extends Callable<String> {

	/**
	 * Runs the process and returns a textual representation of individuals in an
	 * ontology.
	 * 
	 * @see Callable#call()
	 */
	String call() throws Exception;

	/**
	 * @return the URI of the ontology to generate.
	 */
	String getOntologyURI();

	/**
	 * @param ontologyURI : the URI of the ontology to generate.
	 */
	void setOntologyURI(String ontologyURI);

	/**
	 * @param input : configuration stream.
	 */
	void setInputSpecification(InputStream input) throws IOException;

	/**
	 * @param net : the network (Bayes net) to be used as a reference (e.g., to
	 *            extract names of nodes or types/names of states, etc.).
	 */
	void setNet(Graph net);

}