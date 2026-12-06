package unbbayes.web.sbn.springframework.boot;

import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.AbstractMap;
import java.util.Map;
import java.util.Map.Entry;
import java.util.concurrent.ConcurrentHashMap;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.util.UriUtils;

import unbbayes.io.CountCompatibleNetIO;
import unbbayes.io.NetIO;
import unbbayes.prs.Graph;
import unbbayes.prs.Node;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.TreeVariable;
import unbbayes.prs.sbn.IterativeJunctionTreeSBNAlgorithm;
import unbbayes.prs.sbn.RunnableIterativeJunctionTreeSBNAlgorithm;
import unbbayes.util.extension.bn.inference.IInferenceAlgorithm;
import unbbayes.web.sbn.springframework.boot.exception.NoNetIDFoundException;

/**
 * Default controller of {@link unbbayes.web.sbn.springframework.boot.Main}
 * 
 * @author Shou Matsumoto
 */
@RestController
public class SBNRestController {

	private static Logger logger = LoggerFactory.getLogger(SBNRestController.class);

	/** Serializes network compilation, which is not thread-safe. */
	private static final Object COMPILE_LOCK = new Object();

	private Map<String, Entry<IInferenceAlgorithm, Boolean>> algorithmMap;

	private NetIO netIO;

	private RunnableIterativeJunctionTreeSBNAlgorithm algorithmToolkit;

	/**
	 * Default constructor with no arguments
	 */
	public SBNRestController() {
		// Nothing to do
	}

	/**
	 * Exception Handler method added in this controller to handle
	 * {@link IOException} and {@link RuntimeException}
	 * 
	 * @param e : the thrown exception object
	 * @return a default response entity
	 */
	@ExceptionHandler(value = { IOException.class, RuntimeException.class })
	@ResponseStatus(HttpStatus.CONFLICT)
	public @ResponseBody ResponseEntity<Object> handleException(Exception e) {
		return new ResponseEntity<>(e.getMessage(), HttpStatus.BAD_REQUEST);
	}

	/**
	 * @return text to return when the root (localhost:8080) is accessed
	 */
	@GetMapping("/")
	public String index() {
		logger.debug("Root index accessed.");

		// some long or constant strings...
		String netString = "net%0A%7B%0A%20%20%20%20%20name%20%3D%20%22New%20BN%22%3B%0A%20%20%20%20%20UnBBayes_Count_Tables%20%3D%20%22D%2CE%2CF%22%3B%0A%7D%0Anode%20D%0A%7B%0A%20%20%20%20%20label%20%3D%20%22Parent%22%3B%0A%20%20%20%20%20position%20%3D%20%28360%2051%29%3B%0A%20%20%20%20%20states%20%3D%20%28%22false%22%20%22true%22%29%3B%0A%7D%0Anode%20E%0A%7B%0A%20%20%20%20%20label%20%3D%20%22Child1%22%3B%0A%20%20%20%20%20position%20%3D%20%28179%20234%29%3B%0A%20%20%20%20%20states%20%3D%20%28%22false%22%20%22true%22%29%3B%0A%7D%0Anode%20F%0A%7B%0A%20%20%20%20%20label%20%3D%20%22Child2%22%3B%0A%20%20%20%20%20position%20%3D%20%28550%20221%29%3B%0A%20%20%20%20%20states%20%3D%20%28%22false%22%20%22true%22%29%3B%0A%7D%0Apotential%20%28D%29%0A%7B%0A%20data%20%3D%20%28%202.0%208.0%20%29%3B%0A%7D%0Apotential%20%28E%20%7C%20D%29%0A%7B%0A%20data%20%3D%20%28%28%202.0%200.0%20%29%0A%28%202.0%206.0%20%29%29%3B%0A%7D%0Apotential%20%28F%20%7C%20D%29%0A%7B%0A%20data%20%3D%20%28%28%201.0%201.0%20%29%0A%28%206.0%202.0%20%29%29%3B%0A%7D";
		String parameters = "\n\t\t Parameters:";
		String example = "\n\t\t Example:";
		String netID = "\n\t\t\t netID: the identifier returned by '/load'.";

		return "<pre>" + "Welcome to UnBBayes-SBN web interface." + "\n Please, access:"
				// Documentation about the load feature
				// (reads a network in Hutin NET specification)
				+ "\n\t ./load -- loads a network from a string in NET specification and returns a net ID."
				+ parameters
				+ "\n\t\t\t net: URL-encoded network specification in Hugin NET format version 3."
				+ example
				+ "\n\t\t\t http://localhost:8080/load?net="
				+ netString
				// Documentation about the compile feature
				// (optional feature to calculate prior probabilities -- or to reset)
				+ "\n\n\t ./compile -- compiles/resets a loaded network"
				+ parameters
				+ netID
				+ "\n\t\t\t algorithmClass [OPTIONAL]: class name (with namespace) of the inference algorithm to use."
				+ example
				+ "\n\t\t\t http://localhost:8080/compile?netID=MyNet123456&algorithmClass="
				+ IterativeJunctionTreeSBNAlgorithm.class.getName()
				// Documentation about the propagate feature
				// (insert and propagate findings/evidence)
				+ "\n\n\t ./propagate --  inserts evidence (CSV) to a loaded network, propagate belief, and print the marginals (CSV)"
				+ parameters
				+ netID
				+ "\n\t\t\t evidence [OPTIONAL]: URL-encoded CSV that specifies the hard evidence of nodes. "
				+ "\n\t\t\t\t 1st column should contain node's names (string), "
				+ "\n\t\t\t\t the 2nd column should contain the evidence state's names (string)."
				+ example
				+ "\n\t\t\t http://localhost:8080/propagate?netID=MyNet123456&evidence=D%2Ctrue%0AE%2Cfalse"
				// Documentation about the marginals feature
				// (retrieve current marginal probabilities)
				+ "\n\n\t ./marginals -- print current marginals (CSV)" 
				+ parameters
				+ netID
				+ example
				+ "\n\t\t\t http://localhost:8080/marginals?netID=MyNet123456"
				// Documentation about the dispose feature
				// (delete the network and release memory)
				+ "\n\n\t ./dispose -- Dispose a network ID"
				+ parameters
				+ netID
				+ example
				+ "\n\t\t\t http://localhost:8080/dispose?netID=MyNet123456"
				+ "</pre>";
	}

	/**
	 * ./load -- loads a network from a string in NET specification and returns a
	 * net ID.
	 * 
	 * @param net : string in Hugin NET specification version 3.
	 * @return network ID to be used in the other methods.
	 * @throws IOException : when there is an I/O failure.
	 */
	@RequestMapping(value = "/load", method = { RequestMethod.GET, RequestMethod.POST })
	@ResponseBody
	public String load(@RequestParam(name = "net", required = true) String net) throws IOException {

		// use the UnBBayes I/O object to load the network
		NetIO io = getNetIO();
		logger.debug("Retrieved UnBBayes I/O object: {}", io);

		logger.debug("URL-encoded net input:\n{}", net);

		// decode the provided string
		final String decodedNetString = UriUtils.decode(net, StandardCharsets.UTF_8);

		// read from string instead of from file
		logger.debug("Loading NET specification:\n{}", decodedNetString);
		// the I/O object is shared by all requests, so setting the reader and loading
		// must be atomic. Otherwise, concurrent requests could read each other's net.
		Graph graph;
		synchronized (io) {
			io.setReaderBuilder(
					// file will be ignored. A string will be read byte-by-byte instead
					file -> new InputStreamReader(new ByteArrayInputStream(decodedNetString.getBytes())));
			// load the network from this string in NET specification
			graph = io.load(
					// this file will be ignored, but we should pass a non-null file
					new File("./" + getClass().getName() + ".net"));
		}
		if (graph == null) {
			throw new IOException("Failed to load network from NET specification...");
		}

		// generate the network key by using a hash
		String netID = graph + String.valueOf(graph.hashCode());

		// save the network to the mapping
		// use the iterative JT algorithm by default (also as a placeholder)
		IterativeJunctionTreeSBNAlgorithm placeholder = new IterativeJunctionTreeSBNAlgorithm();
		placeholder.setNetwork(graph);
		getAlgorithmMap().put(netID, generateAlgorithmEntry(placeholder, false));

		this.compile(netID, null);

		return netID;
	}

	/**
	 * @param algorithm : key
	 * @param compiled  : value
	 * @return Simply returns {@link AbstractMap.SimpleEntry}
	 */
	public Entry<IInferenceAlgorithm, Boolean> generateAlgorithmEntry(IInferenceAlgorithm algorithm, boolean compiled) {
		return new AbstractMap.SimpleEntry<>(algorithm, compiled);
	}

	/**
	 * ./compile -- compiles/resets a loaded network
	 * 
	 * @param netID:         ID of the network to compile. This ID should be the one
	 *                       returned by {@link #load(String)}.
	 * @param algorithmClass : the inference algorithm class to use. See
	 *                       {@link IInferenceAlgorithm}
	 */
	@RequestMapping(value = "/compile", method = { RequestMethod.GET, RequestMethod.POST })
	public void compile(@RequestParam(name = "netID", required = true) String netID,
			@RequestParam(name = "algorithmClass", required = false) String algorithmClass) {

		// extract the network from the ID
		Entry<IInferenceAlgorithm, Boolean> algorithmEntry = getAlgorithmMap().get(netID);
		if (algorithmEntry == null) {
			throw new NoNetIDFoundException(netID);
		}

		// extract the network to compile
		Graph graph = algorithmEntry.getKey().getNetwork();

		// load a new algorithm, if specified
		if (algorithmClass == null || algorithmClass.trim().isEmpty()) {
			// keep using the default algorithm
			logger.debug("No algorithm was specified. Using default...");
		} else {
			// use reflection to load the specified inference algorithm
			logger.debug("Loading algorithm '{}'", algorithmClass);
			try {
				// do not initialize the class before checking that it is an inference algorithm
				Class<?> clz = Class.forName(algorithmClass, false, getClass().getClassLoader());
				if (!IInferenceAlgorithm.class.isAssignableFrom(clz)) {
					throw new IllegalArgumentException("Class '" + algorithmClass + "' is not an implementation of "
							+ IInferenceAlgorithm.class);
				}
				IInferenceAlgorithm alg = (IInferenceAlgorithm) clz.getDeclaredConstructor().newInstance();
				algorithmEntry = generateAlgorithmEntry(alg, false);
				algorithmEntry.getKey().setNetwork(graph);
			} catch (Exception e) {
				throw new IllegalArgumentException("Could not load algorithm class '" + algorithmClass
						+ "'. Expected a subclass/implementation of " + IInferenceAlgorithm.class, e);
			}
		}

		if (algorithmEntry.getValue().booleanValue()) {
			// it was compiled already. Just reset
			logger.debug("Resetting the network '{}' with the algorithm '{}'", graph, algorithmEntry);
			algorithmEntry.getKey().reset();
		} else {
			// compile the network
			logger.debug("Compiling the network '{}' with the algorithm '{}'", graph, algorithmEntry);
			// compilation is not safe to run concurrently (even for different networks)
			synchronized (COMPILE_LOCK) {
				algorithmEntry.getKey().run();
			}
			// mark it as compiled
			algorithmEntry.setValue(true);
		}

		// store the (possibly new) algorithm, so that /propagate and /marginals use it
		getAlgorithmMap().put(netID, algorithmEntry);

	}

	/**
	 * ./propagate -- inserts evidence (CSV) to a loaded network, propagate belief,
	 * and print the marginals (CSV)
	 * 
	 * @param netID     : ID of the network to insert&propagate evidence. This ID
	 *                  should be the one returned by {@link #load(String)}.
	 * @param evidence: CSV that specifies the hard evidence of nodes. 1st column
	 *                  should contain node's names (string), the 2nd column should
	 *                  contain the evidence state's names (string).
	 * 
	 */
	@RequestMapping(value = "/propagate", method = { RequestMethod.GET, RequestMethod.POST })
	public void propagate(@RequestParam(name = "netID", required = true) String netID,
			@RequestParam(name = "evidence", required = false, defaultValue = "") String evidence) {

		// extract the algorithm from the ID
		Entry<IInferenceAlgorithm, Boolean> algorithmEntry = getAlgorithmMap().get(netID);
		if (algorithmEntry == null) {
			throw new NoNetIDFoundException(netID);
		}
		if (!algorithmEntry.getValue().booleanValue()) {
			// this was not compiled yet
			logger.warn("Invoking 'propagate' before compiling the network '{}'. Compiling now...", netID);
			this.compile(netID, null);
		}

		// extract the network
		Graph graph = algorithmEntry.getKey().getNetwork();

		// fill evidence, if any
		if (evidence != null && !evidence.trim().isEmpty()) {

			logger.debug("Adding evidence to network '{}'", netID);
			logger.debug("Evidence:\n{}", evidence);

			try (Reader reader = new InputStreamReader(new ByteArrayInputStream(evidence.getBytes()))) {
				// reuse existing implementation to populate evidence
				getAlgorithmToolkit().populateEvidence((ProbabilisticNetwork) graph, reader);
			} catch (Exception e) {
				throw new UnsupportedOperationException("Failed to load evidence to network " + netID, e);
			}
		}

		// propagate evidence
		logger.debug("Propagating evidence");
		algorithmEntry.getKey().propagate();

	}

	/**
	 * ./marginals -- retrieve current marginals (CSV).
	 * 
	 * @param netID : ID of the network to retrieve the marginals. This ID should be
	 *              the one returned by {@link #load(String)}.
	 * @return a CSV specifying the marginal opinions/probabilities of each
	 *         node/states. The 1st column will be the node names (string), the 2nd
	 *         column will be the state's names (string), and the 3rd column will be
	 *         the probability/opinion values (real number).
	 */
	@RequestMapping(value = "/marginals", method = { RequestMethod.GET, RequestMethod.POST })
	public String marginals(@RequestParam(name = "netID", required = true) String netID) {

		// extract the algorithm from the ID
		Entry<IInferenceAlgorithm, Boolean> algorithmEntry = getAlgorithmMap().get(netID);
		if (algorithmEntry == null) {
			throw new NoNetIDFoundException(netID);
		}
		if (!algorithmEntry.getValue().booleanValue()) {
			// this was not compiled yet
			throw new IllegalStateException("The network '" + netID + "' was not compiled yet.");
		}

		// generate a csv (string) of marginals
		return marginals(algorithmEntry.getKey().getNetwork());
	}

	/**
	 * @param graph : network to read the marginals
	 * @return a CSV specifying the marginal opinions/probabilities of each
	 *         node/states. The 1st column will be the node names (string), the 2nd
	 *         column will be the state's names (string), and the 3rd column will be
	 *         the probability/opinion values (real number).
	 * @see #marginals(String)
	 * @see #propagate(String, String)
	 */
	public String marginals(Graph graph) {
		if (graph == null) {
			throw new NullPointerException("Cannot retrieve marginals. No network was provided.");
		}

		logger.debug("Writing a csv of marginals of the network {}", graph);

		// the string (CSV) to return
		StringBuilder builder = new StringBuilder();

		// iterate on nodes
		for (Node node : graph.getNodes()) {

			// make sure the list of marginals is present
			if (!(node instanceof TreeVariable) || !((TreeVariable) node).isMarginalList()) {
				logger.warn("Skipping node '{}' because it was not associated with any marginal probability/opinion",
						node);
				continue;
			}

			// iterate on states
			for (int state = 0; state < node.getStatesSize(); state++) {

				// extract the state's name
				String stateName = node.getStateAt(state);

				// extract the marginal
				float marginal = ((TreeVariable) node).getMarginalAt(state);

				// the row should contain: "node name, state name, marginal"
				builder.append(node.getName());
				builder.append(',');
				builder.append(stateName);
				builder.append(',');
				builder.append(marginal);
				builder.append("\n");

			} // end of iteration on states

		} // end of iteration on nodes

		// return the obtained marginals
		String csv = builder.toString();
		if (csv.isEmpty()) {
			throw new IllegalStateException(
					"Unable to retrieve the marginals of network " + graph + ". Please, make sure it is compiled.");
		}

		logger.debug("Retrieved marginals:\n{}", csv);

		return csv;
	}

	/**
	 * ./dispose -- Dispose a network ID. Once the network ID is disposed, it cannot
	 * be used again until re-loaded with {@link #load(String)}.
	 * 
	 * @param netID : the ID of the network to dispose and clear the memory. This ID
	 *              should be the one obtained from {@link #load(String)}. The
	 *              request may be ignored if the ID was invalid.
	 * 
	 * @throws IOException : when there is an I/O failure.
	 */
	@RequestMapping(value = "/dispose", method = { RequestMethod.GET, RequestMethod.POST })
	public void dispose(@RequestParam(name = "netID", required = true) String netID) throws IOException {

		logger.debug("Disposing network ID '{}'", netID);

		try {
			Entry<IInferenceAlgorithm, Boolean> removed = getAlgorithmMap().remove(netID);
			if (removed != null) {
				logger.debug("Disposed net = {}; disposed algorithm = {}", removed.getKey().getNetwork(),
						removed.getKey().getName());
			} else {
				logger.debug("Nothing was disposed. No object associated with net ID {}", netID);
			}
		} catch (Exception e) {
			throw new IOException("Failed to dispose the network with ID = " + netID, e);
		}
	}

	/**
	 * @return a mapping from network ID to the network algorithm object (which also
	 *         has a reference to the network), and whether it was already compiled
	 *         or not.
	 * @see #load(String)
	 */
	public synchronized Map<String, Entry<IInferenceAlgorithm, Boolean>> getAlgorithmMap() {
		if (algorithmMap == null) {
			algorithmMap = new ConcurrentHashMap<>();
		}
		return algorithmMap;
	}

	/**
	 * @param algorithmMap : a mapping from network ID to the network algorithm
	 *                     object (which also has a reference to the network), and
	 *                     whether it was already compiled or not.
	 * @see #load(String)
	 */
	public synchronized void setNetworkMap(Map<String, Entry<IInferenceAlgorithm, Boolean>> algorithmMap) {
		this.algorithmMap = algorithmMap;
	}

	/**
	 * @return the I/O object to be used to load/save a network object.
	 * @see CountCompatibleNetIO
	 */
	public synchronized NetIO getNetIO() {
		if (netIO == null) {
			netIO = new CountCompatibleNetIO();
		}
		return netIO;
	}

	/**
	 * @param netIO : the I/O object to be used to load/save a network object.
	 * @see CountCompatibleNetIO
	 */
	public synchronized void setNetIO(NetIO netIO) {
		this.netIO = netIO;
	}

	/**
	 * @return the toolkit to be used for miscellaneous operations like reading the
	 *         evidence.
	 * @see RunnableIterativeJunctionTreeSBNAlgorithm#populateEvidence(unbbayes.prs.bn.ProbabilisticNetwork,
	 *      java.io.Reader)
	 */
	public synchronized RunnableIterativeJunctionTreeSBNAlgorithm getAlgorithmToolkit() {
		if (algorithmToolkit == null) {
			algorithmToolkit = RunnableIterativeJunctionTreeSBNAlgorithm.getInstance();
		}
		return algorithmToolkit;
	}

	/**
	 * @param algorithmToolkit : the toolkit to be used for miscellaneous operations
	 *                         like reading the evidence.
	 * @see RunnableIterativeJunctionTreeSBNAlgorithm#populateEvidence(unbbayes.prs.bn.ProbabilisticNetwork,
	 *      java.io.Reader)
	 */
	public synchronized void setAlgorithmToolkit(RunnableIterativeJunctionTreeSBNAlgorithm algorithmToolkit) {
		this.algorithmToolkit = algorithmToolkit;
	}

}
