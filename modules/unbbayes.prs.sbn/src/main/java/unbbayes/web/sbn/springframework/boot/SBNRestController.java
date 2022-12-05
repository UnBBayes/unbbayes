package unbbayes.web.sbn.springframework.boot;

import java.io.File;
import java.io.IOException;
import java.net.URI;
import java.util.HashMap;
import java.util.Map;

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

import unbbayes.io.BaseIO;
import unbbayes.io.CountCompatibleNetIO;
import unbbayes.prs.Graph;
import unbbayes.prs.bn.ProbabilisticNetwork;

/**
 * Default controller of {@link unbbayes.web.sbn.springframework.boot.Main}
 * 
 * @author Shou Matsumoto
 */
@RestController
public class SBNRestController {

	private static Logger logger = LoggerFactory.getLogger(SBNRestController.class);

	private Map<String, Graph> networkMap;

	private BaseIO netIO;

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
		return new ResponseEntity<Object>(e.getMessage(), HttpStatus.BAD_REQUEST);
	}

	/**
	 * @return text to return when the root (localhost:8080) is accessed
	 */
	@GetMapping("/")
	public String index() {
		logger.debug("Root index accessed.");
		return "Welcome to UnBBayes-SBN web interface." + "\n Please, access:"
				+ "\n\t ./load -- loads a network from a path and returns a net ID"
				+ "\n\t ./compile -- compiles/resets a loaded network"
				+ "\n\t ./propagate --  inserts evidence (CSV) to a loaded network, propagate belief, and print the marginals (CSV)"
				+ "\n\t ./marginals -- print current marginals (CSV)" + "\n\t ./dispose -- Dispose a network ID";
	}

	/**
	 * ./load -- loads a network from a path and returns a net ID
	 * 
	 * @param path : path of the network file to load
	 * @return network ID to be used in the other methods.
	 * @throws IOException : when there is an I/O failure.
	 */
	@GetMapping("/load")
	public String load(@RequestParam(name = "path", required = false, defaultValue = "default.net") String path)
			throws IOException {

		// use the UnBBayes I/O object to load the network
		BaseIO io = getNetIO();
		logger.debug("Retrieved UnBBayes I/O object: {}", io);

		Graph net = null;
		// try as URI
		logger.debug("Loading path '{}' as URI...", path);
		try {
			net = io.load(new File(URI.create(path)));
		} catch (Exception e) {
			logger.debug("Could not load the network from URI '{}'. Retrying with other alternatives...", path, e);
		}
		if (net == null) {
			// try from classloader
			logger.debug("Retrying '{}' from classloader...", path);
			try {
				net = io.load(new File(getClass().getResource(path).toURI()));
			} catch (Exception e) {
				logger.debug("Failed to load network from classloader path '{}'. Retrying another alternative", path,
						e);
			}
		}
		if (net == null) {
			// try as root path
			logger.debug("Retrying '{}' from root...", path);
			try {
				net = io.load(new File(path));
			} catch (Exception e) {
				logger.debug("Failed to load network from root path '{}'.", path, e);
			}
		}

//		if (net == null) {
//			throw new IOException("Failed to load network from path: " + path);
//		}

		// save the network to the mapping
		// TODO

		getNetworkMap().put("STUB_NET", new ProbabilisticNetwork("STUB_NET"));

		return "STUB_NET";
	}

	/**
	 * ./compile -- compiles/resets a loaded network
	 * 
	 * @param netID: ID of the network to compile. This ID should be the one
	 *               returned by {@link #load(String)}.
	 */
	@GetMapping("/compile")
	public void compile(@RequestParam(name = "netID", required = true) String netID) {
		if (!getNetworkMap().containsKey(netID)) {
			throw new IllegalArgumentException(netID);
		}
		// TODO stub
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
	 * @return a CSV of marginal opinions/probabilities in the same format of
	 *         {@link #marginals(String)}.
	 */
	@GetMapping("/propagate")
	public String propagate(@RequestParam(name = "netID", required = true) String netID,
			@RequestParam(name = "evidence", required = false, defaultValue = "") String evidence) {

		if (!getNetworkMap().containsKey(netID)) {
			throw new IllegalArgumentException(netID);
		}

		// TODO stub
		return marginals(netID);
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
		if (!getNetworkMap().containsKey(netID)) {
			throw new IllegalArgumentException(netID);
		}
		// TODO stub
		return "A,false,.5" + "\nA,true,.5" + "\nB,false,.5" + "\nB,true,.5";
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
			Graph removedGraph = getNetworkMap().remove(netID);
			logger.debug("Disposed network: {}", removedGraph);
		} catch (Exception e) {
			throw new IOException("Failed to dispose the network with ID = " + netID, e);
		}
	}

	/**
	 * @return a mapping from network ID to the network object.
	 * @see #load(String)
	 */
	public synchronized Map<String, Graph> getNetworkMap() {
		if (networkMap == null) {
			networkMap = new HashMap<>();
		}
		return networkMap;
	}

	/**
	 * @param networkMap : a mapping from network ID to the network object.
	 * @see #load(String)
	 */
	public synchronized void setNetworkMap(Map<String, Graph> networkMap) {
		this.networkMap = networkMap;
	}

	/**
	 * @return the I/O object to be used to load/save a network object.
	 * @see CountCompatibleNetIO
	 */
	public synchronized BaseIO getNetIO() {
		if (netIO == null) {
			netIO = new CountCompatibleNetIO();
		}
		return netIO;
	}

	/**
	 * @param netIO : the I/O object to be used to load/save a network object.
	 * @see CountCompatibleNetIO
	 */
	public synchronized void setNetIO(BaseIO netIO) {
		this.netIO = netIO;
	}

}
