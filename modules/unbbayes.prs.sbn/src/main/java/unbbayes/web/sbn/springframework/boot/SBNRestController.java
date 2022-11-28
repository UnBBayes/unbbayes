package unbbayes.web.sbn.springframework.boot;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Default controller of {@link unbbayes.web.sbn.springframework.boot.Main}
 * 
 * @author Shou Matsumoto
 */
@RestController
public class SBNRestController {

	private static Logger logger = LoggerFactory.getLogger(SBNRestController.class);

	/**
	 * Default constructor with no arguments
	 */
	public SBNRestController() {
		// Nothing to do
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
				+ "\n\t ./marginals -- print current marginals (CSV)";
	}

	@GetMapping("/load")
	public String load(@RequestParam(name = "path", required = false, defaultValue = "default.net") String path) {
		// TODO stub
		return "DEFAULT_NET";
	}

	@GetMapping("/compile")
	public String compile(@RequestParam(name = "netID", required = true) String netID) {
		// TODO stub
		return "Success." + "\nNetwork ID = " + netID;
	}

	@GetMapping("/propagate")
	public String propagate(@RequestParam(name = "netID", required = true) String netID,
			@RequestParam(name = "evidence", required = false, defaultValue = "") String evidence) {
		// TODO stub
		return "A,false,1" + "\nA,true,0" + "\nB,false,.9" + "\nB,true,.1";
	}

	@GetMapping("/marginals")
	public String marginals(@RequestParam(name = "netID", required = true) String netID) {
		// TODO stub
		return "A,false,.5" + "\nA,true,.5" + "\nB,false,.5" + "\nB,true,.5";
	}

}
