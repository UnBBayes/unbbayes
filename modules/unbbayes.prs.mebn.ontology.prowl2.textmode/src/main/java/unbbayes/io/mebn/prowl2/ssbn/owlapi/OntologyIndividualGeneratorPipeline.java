package unbbayes.io.mebn.prowl2.ssbn.owlapi;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import unbbayes.prs.Graph;
import unbbayes.util.Debug;

/**
 * 
 * Runs instances of {@link IOntologyIndividualGenerator} in a pipeline. The
 * output of the previous one will be inserted to
 * {@link IOntologyIndividualGenerator#setInputSpecification(InputStream)}
 * 
 * @author cardialfly
 *
 */
public class OntologyIndividualGeneratorPipeline implements IOntologyIndividualGenerator {

	private List<IOntologyIndividualGenerator> pipeline;

	/**
	 * Default constructor is protected for encapsulation. Use
	 * {@link #getInstance(List)} for public access.
	 */
	protected OntologyIndividualGeneratorPipeline() {
		// Auto-generated constructor stub
	}

	/**
	 * Default instantiation method.
	 * 
	 * @param pipe : the pipeline to run.
	 * @return a new instance of {@link OntologyIndividualGeneratorPipeline}
	 */
	public static OntologyIndividualGeneratorPipeline getInstance(IOntologyIndividualGenerator ...pipe) {
		OntologyIndividualGeneratorPipeline ret = new OntologyIndividualGeneratorPipeline();
		ret.setPipeline(Arrays.asList(pipe));
		return ret;
	}

	@Override
	public String call() throws Exception {

		String lastOutput = null;
		for (IOntologyIndividualGenerator generator : getPipeline()) {

			// pass the previous output to next element
			if (lastOutput != null) {
				generator.setInputSpecification(new ByteArrayInputStream(lastOutput.getBytes()));
			}

			// run current and store the new output
			lastOutput = generator.call();
		}

		return lastOutput;
	}

	/**
	 * @return the URI of the 1st element in the {@link #getPipeline()}
	 */
	@Override
	public String getOntologyURI() {
		if (getPipeline() != null) {
			// return the URI of the first element in the pipe
			return getPipeline().stream().map(IOntologyIndividualGenerator::getOntologyURI).findFirst().orElse("");
		}
		return null;
	}

	/**
	 * Modify the IRI of all elements in the pipe.
	 */
	@Override
	public void setOntologyURI(String ontologyURI) {
		getPipeline().stream().forEach(generator -> {
			try {
				generator.setOntologyURI(ontologyURI);
			} catch (Exception e) {
				Debug.println(getClass(),
						"Failed to set ontology URI to '" + ontologyURI + "'. Generator was: " + generator);
			}
		});

	}

	/**
	 * Update the input specification of the 1st element in the pipeline.
	 */
	@Override
	public void setInputSpecification(InputStream input) throws IOException {
		getPipeline().stream().findFirst().ifPresent(generator -> {
			try {
				generator.setInputSpecification(input);
			} catch (IOException e) {
				Debug.println(getClass(), "Failed to set input specification of " + generator, e);
				throw new UncheckedIOException("Failed to set input specification of " + generator, e);
			}
		});
	}

	/**
	 * @return the pipeline to run.
	 */
	protected synchronized List<IOntologyIndividualGenerator> getPipeline() {
		if (pipeline == null) {
			pipeline = new ArrayList<>();
		}
		return pipeline;
	}

	/**
	 * @param pipeline : the pipeline to run
	 */
	protected synchronized void setPipeline(List<IOntologyIndividualGenerator> pipeline) {
		this.pipeline = pipeline;
	}

	@Override
	public void setNet(Graph net) {
		getPipeline().stream().forEach(generator -> generator.setNet(net));
	}

}
