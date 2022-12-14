package unbbayes.web.sbn.springframework.boot;

import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.AbstractMap;
import java.util.HashMap;
import java.util.Map;
import java.util.Map.Entry;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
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
		return "<pre>" + "Welcome to UnBBayes-SBN web interface." + "\n Please, access:"
				+ "\n\t ./load -- loads a network from a string in NET specification and returns a net ID"
				+ "\n\t ./compile -- compiles/resets a loaded network"
				+ "\n\t ./propagate --  inserts evidence (CSV) to a loaded network, propagate belief, and print the marginals (CSV)"
				+ "\n\t ./marginals -- print current marginals (CSV)" + "\n\t ./dispose -- Dispose a network ID"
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
	@GetMapping("/load")
	public String load(@RequestParam(name = "net", required = true) String net) throws IOException {

		// use the UnBBayes I/O object to load the network
		NetIO io = getNetIO();
		logger.debug("Retrieved UnBBayes I/O object: {}", io);

		logger.debug("URL-encoded net input:\n{}", net);

		// decode the provided string
		final String decodedNetString = UriUtils.decode(net, StandardCharsets.UTF_8);

		// read from string instead of from file
		logger.debug("Loading NET specification:\n{}", decodedNetString);
		io.setReaderBuilder(
				// file will be ignored. A string will be read byte-by-byte instead
				file -> new InputStreamReader(new ByteArrayInputStream(decodedNetString.getBytes())));
		// load the network from this string in NET specification
		Graph graph = io.load(
				// this file will be ignored, but we should pass a non-null file
				new File("./" + getClass().getName() + ".net"));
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
	@GetMapping("/compile")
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
				Class<?> clz = getClass().getClassLoader().loadClass(algorithmClass);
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
			algorithmEntry.getKey().run();
			// mark it as compiled
			algorithmEntry.setValue(true);
		}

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
	@GetMapping("/propagate")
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
	@GetMapping("/marginals")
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
	@GetMapping("/dispose")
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
			algorithmMap = new HashMap<>();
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
