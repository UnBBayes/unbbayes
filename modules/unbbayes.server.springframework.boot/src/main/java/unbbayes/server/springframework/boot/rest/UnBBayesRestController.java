package unbbayes.server.springframework.boot.rest;

import java.util.Optional;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.bind.annotation.RestController;

import unbbayes.server.springframework.boot.rest.annotations.StringRequestParamOrBody;

/**
 * Default REST controller with basic API methods. This is also reused/autowired
 * by muscat-dynamic-radar, muscat-dynamic-optical, muscat-dynamic-fusion.
 * 
 * @author Shou Matsumoto
 */
@RestController
public class UnBBayesRestController {

	private Logger logger = LoggerFactory.getLogger(UnBBayesRestController.class);

	/**
	 * @return just a default welcome message
	 */
	@RequestMapping(value = "/", produces = MediaType.TEXT_HTML_VALUE)
	@ResponseBody
	public String index() {
		logger.info("Received a request to root index.");
		return """
				<html>
				<head>
					<meta charset="UTF-8">
					<title>UnBBayes REST API</title>
				</head>
				<body>
				<h1>Welcome to the UnBBayes REST API.</h1>
				<p>
				Please, access <a href="./initialize">./initialize</a> to instantiate a new network.
					<blockquote>
						This method will return a network ID in JSON (e.g., '{"id" : "123456"}').<br/>
						A parameter (or an HTTP request body) called "input" can be used to specify the network content in NET format.<br/>
						An empty network will be created if nothing is passed as input.
					</blockquote>
				</p>
				<p>
				You may access <a href="./dispose">./dispose</a> to dispose a network and release space.
					<blockquote>
						A parameter called "id" should be used to specify the network to dispose.<br/>
						This method will return a success/failure flag in JSON (e.g., "{"success" : "true"}").
					</blockquote>
				</p>
				</body>
				</html>
				""";
	}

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

		logger.error("Not implemented yet...");

		String networkID = String.valueOf(System.currentTimeMillis());

//		return networkID;
		return "{\"id\" : " + networkID + "}";
	}

	/**
	 * Dispose the network to free space.
	 * 
	 * @param id : the network identifier returned by {@link #initialize(Optional)}.
	 * @return success/error status message. Example: {"success" : "true"}
	 */
	@RequestMapping(value = "/dispose")
	public String dispose(@RequestParam Optional<String> id) {

		logger.info("Disposing network '{}'...", id);

		logger.error("Not implemented yet...");

		return "{\"success\" : \"" + true + "\"}";
	}

	// TODO implement other BN methods

}