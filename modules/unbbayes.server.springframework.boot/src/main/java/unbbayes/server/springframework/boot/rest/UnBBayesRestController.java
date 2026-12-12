package unbbayes.server.springframework.boot.rest;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.net.URISyntaxException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import unbbayes.io.NetIO;
import unbbayes.prs.Graph;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.server.springframework.boot.rest.annotations.StringRequestParamOrBody;

/**
 * This is a RESTful API with basic methods for editing and reasoning with
 * classic Bayesian networks.
 * 
 * @author Shou Matsumoto
 * 
 * @see unbbayes.server.springframework.boot.UnBBayesRestApplication
 */
@RestController
public class UnBBayesRestController {

	private Logger logger = LoggerFactory.getLogger(UnBBayesRestController.class);

	/**
	 * Default JSON message that indicates a successful operation.
	 */
	private static final String DEFAULT_SUCCESS_MESSAGE_JSON = "{\"success\" : \"true\"}";

	/**
	 * Default JSON message that indicates a failure.
	 */
	private static final String DEFAULT_FAILURE_MESSAGE_JSON = "{\"success\" : \"false\"}";

	/**
	 * The networks created by {@link #initialize(Optional)}, by identifier.
	 */
	private final Map<String, ProbabilisticNetwork> networks = new ConcurrentHashMap<>();

	/**
	 * Source of network identifiers: the creation time, made unique if two networks are created in the same
	 * millisecond.
	 */
	private final AtomicLong lastNetworkID = new AtomicLong();

	/**
	 * @param id : a network identifier returned by {@link #initialize(Optional)}
	 * @return the network with that identifier, or null if there is none (for example, it was disposed)
	 */
	public ProbabilisticNetwork getNetwork(String id) {
		return id == null ? null : networks.get(id.trim());
	}

	/****************************************************************************************************************
	 * Misc API methods
	 ******************************************************************************************************************/

	/**
	 * Default message to show when accessing the root index of the REST API.
	 * 
	 * @return just a default welcome message.
	 */
	@RequestMapping(value = "/", produces = MediaType.TEXT_HTML_VALUE)
	public String index() {

		logger.info("Received a request to root index.");

		try {
			logger.info("Showing the content of 'UnBBayesRestController.html'...");
			return Files.readString(Path.of(getClass().getResource("/UnBBayesRestController.html").toURI()));
		} catch (IOException | URISyntaxException e) {

			logger.warn("Failed to show content of 'UnBBayesRestController.html'. Showing the exception instead...", e);

			ByteArrayOutputStream byteStream = new ByteArrayOutputStream();
			try (PrintStream printStream = new PrintStream(byteStream)) {
				e.printStackTrace(printStream);
			}
			return byteStream.toString();

		}
	}

	/****************************************************************************************************************
	 * API methods for creating and editing a Bayes net
	 ******************************************************************************************************************/

	/**
	 * Creates a new Bayes net instance
	 * 
	 * @param input : optional NET specification.
	 * 
	 * @return The network identifier to be used as reference in other methods.
	 *         Example: "123456"
	 */
	@RequestMapping(value = "/initialize")
	public String initialize(@StringRequestParamOrBody Optional<String> input) {

		logger.info("Creating new network... Parameters = {}", input);

		long now = System.currentTimeMillis();
		String networkID = String.valueOf(lastNetworkID.accumulateAndGet(now, (last, time) -> Math.max(last + 1, time)));

		ProbabilisticNetwork network;
		if (input.isPresent() && !input.get().trim().isEmpty()) {
			try {
				network = loadNet(input.get());
			} catch (Exception e) {
				logger.warn("Could not read the NET specification given to 'initialize'", e);
				return DEFAULT_FAILURE_MESSAGE_JSON;
			}
		} else {
			network = new ProbabilisticNetwork(networkID);
		}
		networks.put(networkID, network);
		logger.debug("Created network {} ({} nodes).", networkID, network.getNodeCount());

		return "{\"id\" : " + networkID + "}";
	}

	/**
	 * Dispose the network to free space.
	 * 
	 * @param id : the network identifier returned by {@link #initialize(Optional)}.
	 *           If null/empty, all loaded networks will be disposed.
	 * 
	 * @return success/error status message. Example: {"success" : "true"}
	 */
	@RequestMapping(value = "/dispose")
	public String dispose(@RequestParam Optional<String> id) {

		logger.info("Disposing network '{}'...", id);

		if (!id.isPresent() || id.get().trim().isEmpty()) {
			networks.clear();
			return DEFAULT_SUCCESS_MESSAGE_JSON;
		}
		if (networks.remove(id.get().trim()) == null) {
			logger.warn("No network with id '{}' to dispose.", id.get());
			return DEFAULT_FAILURE_MESSAGE_JSON;
		}
		return DEFAULT_SUCCESS_MESSAGE_JSON;
	}

	/**
	 * Exports an existing Bayes net instance to a text serialized format that can
	 * be opened with Bayes net GUI applications such as Netica, Hugin, or UnBBayes.
	 * 
	 * @param id : the network identifier returned by {@link #initialize(Optional)}.
	 * 
	 * @return The text-serialized Bayes net in NET specification version 3.
	 */
	@RequestMapping(value = "/export", produces = MediaType.TEXT_PLAIN_VALUE)
	public String export(@RequestParam String id) {

		logger.info("Exporting network id: {}", id);

		return "Not implemented yet...";
	}

	/**
	 * Add a new node to an existing Bayes net.
	 * 
	 * @param netId        : the network identifier returned by
	 *                     {@link #initialize(Optional)}.
	 * @param nodeName:    name/id of the node to add.
	 * @param description: description/comment for the node to add.
	 * @param states:      list of possible states for this node.
	 * 
	 * @return success/error status message. Example: {"success" : "true"}
	 * 
	 * @see #addNodes(String, Optional)
	 * @see #getNodeIDs(String)
	 * @see #getNodesInfo(String)
	 * @see #getNodeInfo(String, String)
	 * @see #removeNode(String, String)
	 */
	@RequestMapping(value = "/addNode")
	public String addNode(@RequestParam String netId, @RequestParam String nodeName, @RequestParam String description,
			@RequestParam List<String> states) {
		logger.error("Node info: netId = '{}', nodeName = '{}', states = '{}'", netId, nodeName, states);
		return DEFAULT_FAILURE_MESSAGE_JSON;
	}

	/**
	 * Add multiple nodes at once.
	 * 
	 * @param netId        : the network identifier returned by
	 *                     {@link #initialize(Optional)}.
	 * @param nodeDTOsJSON : JSON list specifying multiple nodes. The following is a
	 *                     sample:
	 * 
	 *                     <pre>
	 * [
	 * 	{
	 * 		"name" : "MyNode1",
	 * 		"description" : "This is a description of MyNode1",
	 * 		"states" : ["state1", "state2", "state3"]
	 * 	},
	 * 	{
	 * 		"name" : "MyNode2",
	 * 		"description" : "This is a description of MyNode2",
	 * 		"states" : ["false", "true"]
	 * 	}
	 * ]
	 *                     </pre>
	 * 
	 * @return success/error status message. Example: {"success" : "true"}
	 * 
	 * @see #addNode(String, String, String, List)
	 * @see #getNodeIDs(String)
	 * @see #getNodesInfo(String)
	 * @see #getNodeInfo(String, String)
	 * @see #removeNode(String, String)
	 */
	@RequestMapping(value = "/addNodes")
	public String addNodes(@RequestParam String netId, @StringRequestParamOrBody Optional<String> nodeDTOsJSON) {
		logger.error("Node DTO: {}", nodeDTOsJSON);
		return DEFAULT_FAILURE_MESSAGE_JSON;
	}

	/**
	 * Removes a node from an existing network.
	 * 
	 * @param netId    : the network identifier returned by
	 *                 {@link #initialize(Optional)}.
	 * @param nodeName : the name/id of the node to remove.
	 * 
	 * @return success/error status message. Example: {"success" : "true"}
	 * 
	 * @see #addNode(String, String, String, List)
	 * @see #addNodes(String, Optional)
	 */
	@RequestMapping(value = "/removeNode")
	public String removeNode(@RequestParam String netId, @RequestParam String nodeName) {
		logger.error("Remove node {}", nodeName);
		return DEFAULT_FAILURE_MESSAGE_JSON;
	}

	/**
	 * Append new possible states to an existing node.
	 * 
	 * @param netId    : the network identifier returned by
	 *                 {@link #initialize(Optional)}.
	 * @param nodeName : the name/id of the node to append new states.
	 * @param states   : list of new possible states to append (at the end).
	 * 
	 * @return success/error status message. Example: {"success" : "true"}
	 * 
	 * @see #removeLastStates(String, String, int)
	 */
	@RequestMapping(value = "/appendStates")
	public String appendStates(@RequestParam String netId, @RequestParam String nodeName,
			@RequestParam List<String> states) {
		logger.error("Node info: netId = '{}', nodeName = '{}', states = '{}'", netId, nodeName, states);
		return DEFAULT_FAILURE_MESSAGE_JSON;
	}

	/**
	 * Removes the last few states from a given node.
	 * 
	 * @param netId     : the network identifier returned by
	 *                  {@link #initialize(Optional)}.
	 * 
	 * @param nodeName  : the name/id of the node to append new states.
	 * @param numStates : how many states to remove.
	 * 
	 * @return success/error status message. Example: {"success" : "true"}
	 * 
	 * @see #appendStates(String, String, List)
	 */
	@RequestMapping(value = "/removeLastStates")
	public String removeLastStates(@RequestParam String netId, @RequestParam String nodeName,
			@RequestParam int numStates) {
		logger.error("Node info: netId = '{}', nodeName = '{}', numStates = '{}'", netId, nodeName, numStates);
		return DEFAULT_FAILURE_MESSAGE_JSON;
	}

	/**
	 * Returns the basic information (name, description, states) of a given node.
	 * 
	 * @param netId    : the network identifier returned by
	 *                 {@link #initialize(Optional)}.
	 * 
	 * @param nodeName : name/id of the node to read.
	 * 
	 * @return JSON representing the name, description, states. The following is a
	 *         sample:
	 * 
	 *         <pre>
	 * 	{
	 * 		"name" : "MyNode1",
	 * 		"description" : "This is a description of MyNode1",
	 * 		"states" : ["state1", "state2", "state3"]
	 * 	}
	 *         </pre>
	 * 
	 * @see #getNodeIDs(String)
	 * @see #getNodesInfo(String)
	 */
	@RequestMapping(value = "/getNodeInfo")
	public String getNodeInfo(@RequestParam String netId, @RequestParam String nodeName) {
		logger.error("Node info: netId = '{}', nodeName = '{}'", netId, nodeName);
		return DEFAULT_FAILURE_MESSAGE_JSON;
	}

	/**
	 * Returns the basic information (name, description, states) of all nodes in a
	 * network.
	 * 
	 * @param netId : the network identifier returned by
	 *              {@link #initialize(Optional)}.
	 * 
	 * 
	 * @return JSON array representing the tuples (name, description, states) of a
	 *         node. The following is a sample:
	 * 
	 *         <pre>
	 * [
	 * 	{
	 * 		"name" : "MyNode1",
	 * 		"description" : "This is a description of MyNode1",
	 * 		"states" : ["state1", "state2", "state3"]
	 * 	},
	 * 	{
	 * 		"name" : "MyNode2",
	 * 		"description" : "This is a description of MyNode2",
	 * 		"states" : ["false", "true"]
	 * 	}
	 * ]
	 *         </pre>
	 * 
	 * @see #getNodeIDs(String)
	 * @see #getNodeInfo(String, String)
	 */
	@RequestMapping(value = "/getNodesInfo")
	public String getNodesInfo(@RequestParam String netId) {
		logger.error("Node info: netId = '{}'", netId);
		return DEFAULT_FAILURE_MESSAGE_JSON;
	}

	/**
	 * Returns a list of IDs of all nodes in a network.
	 * 
	 * @param netId : the network identifier returned by
	 *              {@link #initialize(Optional)}.
	 * 
	 * 
	 * @return JSON array of the names (a.k.a. IDs) of the nodes. The following is a
	 *         sample:
	 * 
	 *         <pre>
	 * ["MyNode1", "MyNode2", "MyNode3"]
	 *         </pre>
	 * 
	 * @see #getNodeInfo(String, String)
	 */
	@RequestMapping(value = "/getNodeIDs")
	public String getNodeIDs(@RequestParam String netId) {
		logger.error("Network info: netId = '{}'", netId);
		return DEFAULT_FAILURE_MESSAGE_JSON;
	}

	/**
	 * Adds a new arc/edge to connect two nodes in a network.
	 * 
	 * @param netId        : the network identifier returned by
	 *                     {@link #initialize(Optional)}.
	 * @param nodeNameFrom : the name/id of the origin node of the arc/edge.
	 * @param nodeNameTo   : the name/id of the destination node of the arc/edge.
	 * 
	 * @return success/error status message. Example: {"success" : "true"}
	 * 
	 * @see #addEdges(String, String)
	 * @see #removeEdge(String, String, String)
	 * @see #getNodeIDs(String)
	 */
	@RequestMapping(value = "/addEdge")
	public String addEdge(@RequestParam String netId, @RequestParam String nodeNameFrom,
			@RequestParam String nodeNameTo) {
		logger.error("Edge info: netId = '{}', nodeNameFrom = '{}', nodeNameTo = '{}'", netId, nodeNameFrom,
				nodeNameTo);
		return DEFAULT_FAILURE_MESSAGE_JSON;
	}

	/**
	 * Removes an arc/edge in a Bayes net.
	 * 
	 * @param netId        : the network identifier returned by
	 *                     {@link #initialize(Optional)}.
	 * @param nodeNameFrom : the name/id of the origin node of the arc/edge.
	 * @param nodeNameTo   : the name/id of the destination node of the arc/edge.
	 * 
	 * @return success/error status message. Example: {"success" : "true"}
	 * 
	 * @see #addEdge(String, String, String)
	 * @see #addEdges(String, String)
	 * @see #getNodeIDs(String)
	 */
	@RequestMapping(value = "/removeEdge")
	public String removeEdge(@RequestParam String netId, @RequestParam String nodeNameFrom,
			@RequestParam String nodeNameTo) {
		logger.error("Edge info to remove: netId = '{}', nodeNameFrom = '{}', nodeNameTo = '{}'", netId, nodeNameFrom,
				nodeNameTo);
		return DEFAULT_FAILURE_MESSAGE_JSON;
	}

	/**
	 * Insert multiple edges specified in JSON.
	 * 
	 * @param netId : the network identifier returned by
	 *              {@link #initialize(Optional)}.
	 * 
	 * @param edges : JSON array specifying the edges to add. The following is a
	 *              sample:
	 * 
	 *              <pre>
	 * [
	 * 	{
	 * 		"nodeNameFrom" : "parentNode1",
	 * 		"nodeNameTo" : "childNode1"
	 * 	},
	 * 	{
	 * 		"nodeNameFrom" : "parentNode2",
	 * 		"nodeNameTo" : "childNode2"
	 * 	}
	 * ]
	 *              </pre>
	 * 
	 * @return success/error status message. Example: {"success" : "true"}
	 * 
	 * @see #addEdge(String, String, String)
	 * @see #removeEdge(String, String, String)
	 * @see #getNodeIDs(String)
	 * @see #getNodesInfo(String)
	 */
	@RequestMapping(value = "/addEdges")
	public String addEdges(@RequestParam String netId, @StringRequestParamOrBody String edges) {
		logger.error("Node info: netId = '{}', edges = '{}'", netId, edges);
		return DEFAULT_FAILURE_MESSAGE_JSON;
	}

	/**
	 * Obtains all edges in the network.
	 * 
	 * @param netId : the network identifier returned by
	 *              {@link #initialize(Optional)}.
	 * 
	 * @return JSON array specifying all the edges in the network. The following is
	 *         a sample:
	 * 
	 *         <pre>
	 * [
	 * 	{
	 * 		"nodeNameFrom" : "parentNode1",
	 * 		"nodeNameTo" : "childNode1"
	 * 	},
	 * 	{
	 * 		"nodeNameFrom" : "parentNode2",
	 * 		"nodeNameTo" : "childNode2"
	 * 	}
	 * ]
	 *         </pre>
	 * 
	 * @see #getNodesInfo(String)
	 * @see #getNodeIDs(String)
	 * @see #getNodeInfo(String, String)
	 */
	@RequestMapping(value = "/getEdges")
	public String getEdges(@RequestParam String netId) {
		logger.error("Net info: netId = '{}'", netId);
		return DEFAULT_FAILURE_MESSAGE_JSON;
	}

	/**
	 * Returns a JSON text that specifies the Conditional Probability Table of a
	 * node.
	 * 
	 * @param netId    : the Bayes net identifier returned by
	 *                 {@link #initialize(Optional)}
	 * @param nodeName : the name/id of the node in the network to obtain the CPT.
	 * 
	 * @return a JSON text that specifies the CPT. The following is a sample:
	 * 
	 *         <pre>
	 * {
	 * 	"variables" : ["ownerNode", "firstParent", "secondParent", "thirdParent"],
	 * 	"probabilities" : [ 0.1, 0.9, 0.5, 0.5, 0.6, 0.4, 0.2, 0.8, 0.3, 0.7, 0.6, 0.4, 0.9, 0.1, 0.8, 0.2 ]
	 * }
	 *         </pre>
	 *         <p>
	 *         The "probabilities" field is an array that serializes the N-dimension
	 *         matrix (with N = number of nodes in the "variables" field) to 1
	 *         dimension. For example, a 4-dimension matrix notation like
	 *         "X[i][j][k][l]" (i is the index that iterates on the possible states
	 *         of the 1st node in "variables" -- i.e. "ownerNode" -- j iterates on
	 *         the 2nd node -- i.e. "firstParent" -- k iterates on the 3rd --
	 *         "secondParent" -- and l iterates on the last -- "thirdParent") is
	 *         serialized to 1 dimension as follows (also assuming that all nodes
	 *         have 2 states {0, 1} each):
	 *         </p>
	 * 
	 *         <pre>
	 * [ X[0][0][0][0], X[1][0][0][0], X[0][1][0][0], X[1][1][0][0], X[0][0][1][0], X[1][0][1][0], X[0][1][1][0], X[1][1][1][0], X[0][0][0][1], X[1][0][0][1], X[0][1][0][1], X[1][1][0][1], X[0][0][1][1], X[1][0][1][1], X[0][1][1][1], X[1][1][1][1] ]
	 *         </pre>
	 * 
	 * @see #setCPT(String, String, Optional)
	 */
	@RequestMapping(value = "/getCPT")
	public String getCPT(@RequestParam String netId, @RequestParam String nodeName) {
		logger.error("CPT info: netId = '{}', nodeName = '{}'", netId, nodeName);
		return DEFAULT_FAILURE_MESSAGE_JSON;
	}

	/**
	 * Sets the CPT of a given node.
	 * 
	 * @param netId    : the Bayes net identifier returned by
	 *                 {@link #initialize(Optional)}
	 * 
	 * @param nodeName : the name/id of the node in the network to obtain the CPT.
	 * 
	 * @param cptJSON  : a JSON text that specifies the CPT. The following is a
	 *                 sample:
	 * 
	 *                 <pre>
	 * {
	 * 	"variables" : ["ownerNode", "firstParent", "secondParent", "thirdParent"],
	 * 	"probabilities" : [ 0.1, 0.9, 0.5, 0.5, 0.6, 0.4, 0.2, 0.8, 0.3, 0.7, 0.6, 0.4, 0.9, 0.1, 0.8, 0.2 ]
	 * }
	 *                 </pre>
	 *                 <p>
	 *                 The "probabilities" field is an array that serializes the
	 *                 N-dimension matrix (with N = number of nodes in the
	 *                 "variables" field) to 1 dimension. For example, a 4-dimension
	 *                 matrix notation like "X[i][j][k][l]" (i is the index that
	 *                 iterates on the possible states of the 1st node in
	 *                 "variables" -- i.e. "ownerNode" -- j iterates on the 2nd node
	 *                 -- i.e. "firstParent" -- k iterates on the 3rd --
	 *                 "secondParent" -- and l iterates on the last --
	 *                 "thirdParent") is serialized to 1 dimension as follows (also
	 *                 assuming that all nodes have 2 states {0, 1} each):
	 *                 </p>
	 * 
	 *                 <pre>
	 * [ X[0][0][0][0], X[1][0][0][0], X[0][1][0][0], X[1][1][0][0], X[0][0][1][0], X[1][0][1][0], X[0][1][1][0], X[1][1][1][0], X[0][0][0][1], X[1][0][0][1], X[0][1][0][1], X[1][1][0][1], X[0][0][1][1], X[1][0][1][1], X[0][1][1][1], X[1][1][1][1] ]
	 *                 </pre>
	 *                 <p>
	 *                 The "variables" field is optional. If omitted, then the
	 *                 existing list of variables (in existing order) will be
	 *                 used/applied.
	 *                 </p>
	 * 
	 * @return success/error status message. Example: {"success" : "true"}
	 * 
	 * @see #getCPT(String, String)
	 */
	@RequestMapping(value = "/setCPT")
	public String setCPT(@RequestParam String netId, @RequestParam String nodeName,
			@StringRequestParamOrBody Optional<String> cptJSON) {
		logger.error("CPT info: netId = '{}', nodeName = '{}', cpt = {}", netId, nodeName, cptJSON);
		return DEFAULT_FAILURE_MESSAGE_JSON;
	}

	/****************************************************************************************************************
	 * Inference API methods
	 ******************************************************************************************************************/

	/**
	 * Compiles/resets the network, adds evidence, propagates evidence, and returns
	 * posterior marginal probabilities of all nodes.
	 * 
	 * @param netId    : the Bayes net identifier returned by
	 *                 {@link #initialize(Optional)}
	 * 
	 * @param evidence : JSON array representing the evidence. The following is a
	 *                 sample:
	 * 
	 *                 <pre>
	 * [
	 * 	{
	 * 		"name" : "MyNode1",
	 * 		"evidence" : "state2"
	 * 	},
	 * 	{
	 * 		"name" : "MyNode2",
	 * 		"evidence" : "true"
	 * 	},
	 * 	{
	 * 		"name" : "MyNode3",
	 * 		"softEvidence" : [0.7, 0.3]
	 * 	}
	 * ]
	 *                 </pre>
	 * 
	 *                 The first two elements illustrates a hard evidence. The third
	 *                 element illustrates a soft evidence. If both "softEvidence"
	 *                 and "evidence" fields are specified, the "evidence" field
	 *                 will be considered/prioritized.
	 * 
	 * @return a JSON array representing the marginal probabilities of all nodes in
	 *         the network. The following is an example:
	 * 
	 *         <pre>
	 * [
	 * 	{
	 * 		"name" : "node1",
	 * 		"probabilities" : [0.0, 1.0]
	 * 	},
	 * 	{
	 * 		"name" : "node2",
	 * 		"probabilities" : [0.9, 0.1]
	 * 	},
	 * 	{
	 * 		"name" : "node3",
	 * 		"probabilities" : [0.55, 0.45]
	 * 	}
	 * ]
	 *         </pre>
	 * 
	 * @see #initialize(Optional)
	 * @see #dispose(Optional)
	 * @see #export(String)
	 */
	@RequestMapping(value = "/calculatePosteriorProbabilities")
	public String calculatePosteriorProbabilities(@RequestParam String netId,
			@StringRequestParamOrBody Optional<String> evidence) {
		logger.error("Not implemented yet");
		return DEFAULT_FAILURE_MESSAGE_JSON;
	}

	/**
	 * @param netSpecification : a network in NET format
	 * @return the network it describes
	 * @throws IOException if the text cannot be read as a NET file
	 */
	private ProbabilisticNetwork loadNet(String netSpecification) throws IOException {
		Path file = Files.createTempFile("unbbayes-rest-", ".net");
		try {
			Files.writeString(file, netSpecification);
			Graph graph = new NetIO().load(file.toFile());
			if (!(graph instanceof ProbabilisticNetwork)) {
				throw new IOException("Not a Bayes net: " + graph);
			}
			return (ProbabilisticNetwork) graph;
		} finally {
			Files.deleteIfExists(file);
		}
	}

}