package unbbayes.simulation.montecarlo.sampling;

import java.net.URI;
import java.net.URISyntaxException;

import unbbayes.prs.bn.ProbabilisticNetwork;

/**
 * This is an adaptor/wrapper which can be used
 * to represent a file (technically, a {@link URI})
 * as an instance of the {@link ProbabilisticNetwork} class
 * @author Shou Matsumoto
 *
 */
public class ProbabilisticNetworkInputFileWrapper extends ProbabilisticNetwork implements Comparable<URI> {

	private static final long serialVersionUID = -4886314845937196313L;

	/** Default property name to be used to store URIs (as string) in {@link ProbabilisticNetwork#getProperty(String)} */
	public static final String INPUT_FILE_PROPERTY_NAME = EmpiricalDistributionFunctionSampler.class.getName() + ".INPUT_FILE";
	
	private URI uri = null;

	/**
	 * Initializes {@link #getURI()},
	 * and also {@link #getProperty(String)} with key {@link #INPUT_FILE_PROPERTY_NAME}.
	 * @param uri : uri to set 
	 * @see {@link #setURI(URI)} 
	 */
	public ProbabilisticNetworkInputFileWrapper(String uri) {
		super(uri);
		this.addProperty(INPUT_FILE_PROPERTY_NAME, uri);
		this.uri = URI.create(uri);
	}

	/*
	 * (non-Javadoc)
	 * @see java.lang.Comparable#compareTo(java.lang.Object)
	 */
	public int compareTo(URI o) {
		if (this.uri == null) {
			
		}
		return this.uri.compareTo(o);
	}

	/**
	 * @return the uri of the file this wrapper represents
	 */
	public URI getURI() {
		return uri;
	}

	/**
	 * @param uri : 
	 * the uri of the file this wrapper represents
	 */
	public void setURI(URI uri) {
		this.uri = uri;
	}

}
