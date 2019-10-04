package unbbayes.io.cliques;

import java.io.File;
import java.io.FileNotFoundException;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

import org.json.JSONArray;
import org.json.JSONObject;

import unbbayes.io.BaseIO;
import unbbayes.io.IPrintStreamBuilder;
import unbbayes.io.StringPrintStreamBuilder;
import unbbayes.io.exception.LoadException;
import unbbayes.prs.Edge;
import unbbayes.prs.Graph;
import unbbayes.prs.Node;
import unbbayes.prs.bn.Clique;
import unbbayes.prs.bn.IJunctionTree;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.bn.Separator;
import unbbayes.prs.exception.InvalidParentException;
import unbbayes.util.Debug;

/**
 * Default implementation of an I/O class
 * for saving clique structure in JSON format.
 * @author cardialfly
 */
public class JSONCliqueIO implements BaseIO, IPrintStreamBuilder {
	
	/** Single array containing "net" */
	public static final String[] SUPPORTED_EXTENSIONS = {"json"};
	
	private String[] supportedExtensions = SUPPORTED_EXTENSIONS;

	private String name = "JSON Cliques";

	private IPrintStreamBuilder printStreamBuilder = this;

	private String cliquesTag = "cliques";
	
	private String cliqueTag = "clique";

	private String separatorTag = "separator";

	private String cliquePrefix = "C";

	private String nameTag = "id";

	private String typeTag = "type";

	private String nodesTag = "nodes";
	
	private String statesTag = "states";


	/**
	 * Default constructor is kept public for
	 * compatibility with IO plug-ins.
	 */
	public JSONCliqueIO() {}

	/**
	 * This will try to recreate a Bayes net from specification about cliques.
	 * Probabilities (CPTs) will not be recreated (default will be uniform dist.).
	 * Heuristics are used for reconstructing (reverse-engineering) the
	 * Bayes nets from cliques:
	 * <ol>
	 * <li>All nodes in a separator will be fully connected (order of nodes will be read from position in json array of separators)</li>
	 * <li>All nodes in a single clique (not in separator) will be fully connected (order is also read from position in json array of cliques)</li>
	 * <li>Arcs will be created from nodes in a separator to the above nodes in a single cliques.</li>
	 * </ol>
	 * This heuristics does not guarantee that the resulting Bayes net will be the most factored structure.
	 * The expected JSON file format is:
	 * 
	 * <pre>
	 * {
	 * 	"nodes" : ["D", "E", "F"]
	 * 	"states" : ["5", "2", "3"]
	 *	"cliques" :
	 * 	[
	 * 		{
	 * 			"id" : "C1",
	 * 			"type": "clique",
	 *	 		"nodes": ["D", "E"],
	 * 		}, 
	 *	 	{
	 *	 		"id" : "C2",
	 * 			"type": "clique",
	 * 			"nodes": ["D", "F"],
	 * 		}, 
	 *	 	{
	 * 			"id" : "C1_C2",
	 * 			"type": "separator",
	 * 			"nodes": ["D"],
	 * 		}, 
	 * 	]
	 * }
	 * </pre>
	 * @see #getNodeNames(JSONObject)
	 */
	@Override
	public Graph load(File input) throws LoadException, IOException {
		
		throw new UnsupportedOperationException();

		// load json file
//		JSONObject jsonRoot = new JSONObject(new String(Files.readAllBytes(input.toPath())));
//		
//		// array of all nodes and their states
//		List<String> nodeNames = getNodeNames(jsonRoot);
//		List<Integer> nodeStateSizes = getStates(jsonRoot, nodeNames.size());
//		
//		ProbabilisticNetwork net = new ProbabilisticNetwork(input.getName());
//		
//		// create the nodes we've got
//		Random rand = new Random();
//		for (int nodeIndex = 0; nodeIndex < nodeNames.size(); nodeIndex++) {
//			
//			ProbabilisticNode node = new ProbabilisticNode();
//			node.setName(nodeNames.get(nodeIndex));
//			node.setDescription(node.getName());
//			node.setPosition(rand.nextInt(640), rand.nextInt(480));
//			
//			PotentialTable cpt = (PotentialTable)node.getProbabilityFunction();
//			cpt.addVariable(node);
//			for (int state = 0; state < nodeStateSizes.get(nodeIndex); state++) {
//				node.appendState("" + state);
//			}
//			cpt.fillTable(1f/nodeStateSizes.get(nodeIndex));
//			
//			net.addNode(node);
//		}
//		
//		// build the junction tree (cliques and separators)
//		IJunctionTree jt = net.getJunctionTree();
//		if (jt == null) {
//			try {
//				jt = net.getJunctionTreeBuilder().buildJunctionTree(net);
//			} catch (Exception e) {
//				throw new LoadException(e);
//			}
//			net.setJunctionTree(jt);
//		}
//
//		
//		// structures to trak nodes in cliques/separators and relationships
//		Map<String, Clique> nameToCliqueMap = new HashMap<String, Clique>();
//		
//		// extract the array of cliques/separators
//		JSONArray cliqueOrSepJSONArray = jsonRoot.getJSONArray(getCliquesTag());
//		for (int i = 0; i < cliqueOrSepJSONArray.length(); i++) {
//			
//			JSONObject cliqueOrSep = cliqueOrSepJSONArray.getJSONObject(i);
//			
//			// extract the main attributes
//			String name = cliqueOrSep.getString(getNameTag());
//			String type = cliqueOrSep.getString(getTypeTag());
//			JSONArray nodesJSONArray = cliqueOrSep.getJSONArray(getNodesTag());
//			
//			if (cliqueOrSep.getString(getTypeTag()).equals(getCliqueTag())) {
//				
//				// this is a clique
//				Clique clique = new Clique();
//				for (Object obj : nodesJSONArray) {
//					clique.getNodesList().add((ProbabilisticNode) net.getNode(obj.toString()));
//				}
//				jt.getCliques().add(clique);
//				nameToCliqueMap.put(name, clique);
//		
//			} else if (cliqueOrSep.getString(getTypeTag()).equals(getSeparatorTag())) {
//				// this is a separator
//				// extract name of cliques
//				String[] names = name.split("[_-]");
//				// find clique by name
//				Clique clique1 = nameToCliqueMap.get(names[0]);
//				Clique clique2 = nameToCliqueMap.get(names[1]);
//				Separator sep = new Separator(clique1, clique2);
//				for (Object obj : nodesJSONArray) {
//					sep.getNodesList().add((ProbabilisticNode) net.getNode(obj.toString()));
//				}
//				jt.addSeparator(sep);
//			}
//			
//		}
//		
//		// All nodes in a separator will be fully connected (order of nodes will be read from position in json array of separators)
//		for (Separator sep : jt.getSeparators()) {
//			List<Node> nodes = sep.getNodesList();
//			for (int i = 0; i < nodes.size() - 1; i++) {
//				for (int j = i + 1; j < nodes.size(); j++) {
//					try {
//						net.addEdge(new Edge(nodes.get(i), nodes.get(j)));
//					} catch (InvalidParentException e) {
//						throw new LoadException(e);
//					}
//				}
//			}
//		}
//		
//		// All nodes in a single clique (not in separator) will be fully connected (order is also read from position in json array of cliques)
//		for (Clique clique : jt.getCliques()) {
//			List<Node> nodes = new ArrayList<Node>(clique.getNodesList());
//			nodes.re
//			for (Separator sep : ) {
//				
//			}
//			for (int i = 0; i < nodes.size() - 1; i++) {
//				for (int j = i + 1; j < nodes.size(); j++) {
//					try {
//						net.addEdge(new Edge(nodes.get(i), nodes.get(j)));
//					} catch (InvalidParentException e) {
//						throw new LoadException(e);
//					}
//				}
//			}
//		}
		
		// Arcs will be created from nodes in a separator to the above nodes in a single cliques.
	}

	/**
	 * Extract names of all nodes from json in the format 
	 * expected by this class.
	 * @param jsonRoot : root json object
	 * @return list of all node names, either by using a json array
	 * with key {@link #getNodesTag()}, or by iterating on all cliques.
	 * @throws IOException if JSON format was not in the expected format
	 * @see #load(File)
	 */
	protected List<String> getNodeNames(JSONObject jsonRoot) throws IOException {
		// basic assertion
		if (jsonRoot == null) {
			return Collections.emptyList();
		}
		
		List<String> names = new ArrayList<String>();
		if (jsonRoot.has(getNodesTag())) {
			// extract from "nodes" json array 
			JSONArray nodesArray = jsonRoot.getJSONArray(getNodesTag());
			for (Object obj : nodesArray) {
				if (!names.contains(obj.toString())) {
					names.add(obj.toString());
				}
			}
		} else if (jsonRoot.has(getCliquesTag())) {
			// try to extract name of nodes from cliques
			JSONArray jsonArray = jsonRoot.getJSONArray(getCliquesTag());
			for (int i = 0; i < jsonArray.length(); i++) {
				JSONObject cliqueOrSeparator = jsonArray.getJSONObject(i);
				if (cliqueOrSeparator.has(getNodesTag())) {
					// extract from "nodes" json array 
					JSONArray nodesArray = cliqueOrSeparator.getJSONArray(getNodesTag());
					for (Object obj : nodesArray) {
						if (!names.contains(obj.toString())) {
							names.add(obj.toString());
						}
					}
				}
			}
		} else {
			throw new IOException("Could not find keys " + getNodesTag() + " nor " + getCliquesTag() + " in provided JSON.");
		}
		
		return names;
	}
	
	/**
	 * Extract number of states (this is associated with complexity) of all nodes 
	 * from json in the format expected by this class.
	 * @param jsonRoot : root json object
	 * @param minRequired : returned list will have at least this size.
	 * Trailers will be filled with 1 (one).
	 * @return list of integers.
	 * @throws IOException if JSON format was not in the expected format
	 * @see #load(File)
	 */
	protected List<Integer> getStates(JSONObject jsonRoot, int minRequired) throws IOException {
		// basic assertion
		if (jsonRoot == null) {
			return Collections.emptyList();
		}
		
		List<Integer> ret = new ArrayList<Integer>();
		// extract from "states" json array 
		if (jsonRoot.has(getStatesTag())) {
			JSONArray statesArray = jsonRoot.getJSONArray(getStatesTag());
			for (int i = 0; i < statesArray.length(); i++) {
				ret.add(statesArray.getInt(i));
			}
		}
		
		// fill trailer. Avoid infinite loop by using a for-if-break instead of while
		for (int i = 0; i < Integer.MAX_VALUE; i++) {
			if (ret.size() >= minRequired) {
				break;
			}
			// fill with 1 by default
			ret.add(1);
		}
		
		return ret;
	}

	/**
	 * This will generate a JSON object like the following:
	 * <pre>
	 * {
	 * 	"nodes" : ["D", "E", "F"]
	 * 	"states" : ["5", "2", "3"]
	 *	"cliques" :
	 * 	[
	 * 		{
	 * 			"id" : "C1",
	 * 			"type": "clique",
	 *	 		"nodes": ["D", "E"],
	 * 		}, 
	 *	 	{
	 *	 		"id" : "C2",
	 * 			"type": "clique",
	 * 			"nodes": ["D", "F"],
	 * 		}, 
	 *	 	{
	 * 			"id" : "C1_C2",
	 * 			"type": "separator",
	 * 			"nodes": ["D"],
	 * 		}, 
	 * 	]
	 * }
	 * </pre>
	 */
	@Override
	public void save(File output, Graph net) throws IOException {
		
		if (net == null) {
			throw new NullPointerException("No network was specified...");
		}
		
		// the root of the JSON
		JSONObject jsonRoot = new JSONObject();
		
		// all available nodes: "nodes" : ["D", "E", "F"]
		JSONArray jsonAllNodes = new JSONArray();
		// complexity (number of states) of nodes in above array: "states" : ["5", "2", "3"]
		JSONArray jsonNodeComplexities = new JSONArray();
		for (Node node : net.getNodes()) {
			jsonAllNodes.put(node.getName());
			jsonNodeComplexities.put(node.getStatesSize());
		}
		jsonRoot.put(getNodesTag(), jsonAllNodes);
		jsonRoot.put(getStatesTag(), jsonNodeComplexities);
		
		// initialize/fill the array of cliques/separators: "cliques" : []
		JSONArray jsonCliquesArray = new JSONArray();
		if (net instanceof ProbabilisticNetwork) {
			
			// extract junction tree where we'll extract cliques & separators
			IJunctionTree tree = ((ProbabilisticNetwork) net).getJunctionTree();
			
			if (tree != null) {
				
				// this will keep track of names of cliques
				Map<Clique, String> cliqueToNameMap = new HashMap<Clique, String>();
				
				// iterate on cliques: { "id" : "C1", "type": "clique", "nodes": ["D", "E"] }, ...
				List<Clique> cliques = tree.getCliques();
				for (int cliqueIndex = 0; cliqueIndex < cliques.size(); cliqueIndex++) {
					
					// the current clique
					Clique clique = cliques.get(cliqueIndex);
					JSONObject cliqueJSON = new JSONObject();
					
					// name and type of current json object
					String cliqueName = getCliquePrefix() + cliqueIndex;
					cliqueToNameMap.put(clique, cliqueName);
					cliqueJSON.put(getNameTag(), cliqueName);
					cliqueJSON.put(getTypeTag() , getCliqueTag());
					
					// add the nodes
					JSONArray nodesJSON = new JSONArray();
					for (Node node : clique.getNodesList()) {
						nodesJSON.put(node.getName());
					}
					
					// include the nodes to current clique
					cliqueJSON.put(getNodesTag(), nodesJSON);
					
					// include current clique to root array
					jsonCliquesArray.put(cliqueJSON);
					
				}	// end of iteration on cliques
				
				// iterate on separators: { "id" : "C1_C2", "type": "separator", "nodes": ["D"] }, ...
				for (Separator separator : tree.getSeparators()) {
					
					// the current json object
					JSONObject sepJSON = new JSONObject();
					sepJSON.put(getTypeTag() , getSeparatorTag());
					
					// extract name to use. For example: C1_C2
					String cliqueName1 = cliqueToNameMap.get(separator.getClique1());
					String cliqueName2 = cliqueToNameMap.get(separator.getClique2());
					sepJSON.put(getNameTag(), cliqueName1 + "_" + cliqueName2);
					
					// add the nodes
					JSONArray nodesJSON = new JSONArray();
					for (Node node : separator.getNodesList()) {
						nodesJSON.put(node.getName());
					}
					
					// include the nodes to current clique
					sepJSON.put(getNodesTag(), nodesJSON);
					
					// include current clique to root array
					jsonCliquesArray.put(sepJSON);
					
				}	// end of iteration on separators
				
			}	// else no junction tree found
			
		}
		
		// finally add the cliques/separators array to root object
		jsonRoot.put(getCliquesTag(), jsonCliquesArray);
		
		// choose where to print the output
		PrintStream printStream = System.out;	// print to console by default
		if (output != null) {
			printStream = getPrintStreamBuilder().getPrintStreamFromFile(output);
		}
		
		// print all the json content to stream
		printStream.print(jsonRoot.toString());
		
		// close, if it's not the console
		if (printStream != System.out) {
			printStream.close();
		}
	}

	@Override
	public boolean supports(File file, boolean isLoadOnly) {
		
		// extract file extension
		String fileExtension = null;
		try {
			if (file.isDirectory()) {
				// do not support directory
				return false;
			}
			int index = file.getName().lastIndexOf(".");
			if (!isLoadOnly && index < 0) {
				// force this to support saving files with no extension
				return true;
			}
			if (index > 0) {
				fileExtension = file.getName().substring(index + 1);
			}
		} catch (Exception e) {
			Debug.println(getClass(), "Could not get file extension for " + file, e);
			return false;
		}
		
		// check if extension is one of the supported extensions
		boolean found = false;
		for (String supportedExtension : getSupportedFileExtensions(isLoadOnly)) {
			if (supportedExtension.equalsIgnoreCase(fileExtension)) {
				found = true;
				break;
			}
		}
		// if file extension is not the expected one, then it's not supported
		if (!found) {
			return false;
		}
		
		// extension is supported.
		// returning false on isLoadOnly and true on !isLoadOnly will indicate that it's supported in save-only mode.
		return !isLoadOnly;
//		return true;	// both save & load are supported
	}

	@Override
	public String[] getSupportedFileExtensions(boolean isLoadOnly) {
		return supportedExtensions;
	}

	@Override
	public String getSupportedFilesDescription(boolean isLoadOnly) {
		return "Cliques in JSON format";
	}

	@Override
	public void setName(String name) {
		this.name = name;
	}

	@Override
	public String getName() {
		return this.name;
	}

	@Override
	public PrintStream getPrintStreamFromFile(File file) throws FileNotFoundException {
		return new PrintStream(new FileOutputStream(file));
	}

	/**
	 * This is the setter of {@link #getSupportedFileExtensions(boolean)}
	 */
	public void setSupportedFileExtensions(String[] supportedExtensions) {
		this.supportedExtensions = supportedExtensions;
	}
	

	/**
	 * This is used in {@link #save(File, Graph)}
	 * in order to generate an instance of {@link PrintStream}
	 * to be used in order to write to a {@link File}.
	 * You may use {@link StringPrintStreamBuilder}
	 * in order to write to a {@link String} instead
	 * of a {@link File}.
	 * @return the printStreamBuilder
	 * @see #getPrintStreamFromFile(File)
	 * @see StringPrintStreamBuilder
	 */
	public IPrintStreamBuilder getPrintStreamBuilder() {
		return printStreamBuilder;
	}

	/**
	 * This is used in {@link #save(File, Graph)}
	 * in order to generate an instance of {@link PrintStream}
	 * to be used in order to write to a {@link File}
	 * You may use {@link StringPrintStreamBuilder}
	 * in order to write to a {@link String} instead
	 * of a {@link File}.
	 * @param printStreamBuilder the printStreamBuilder to set
	 * @see #getPrintStreamFromFile(File)
	 * @see StringPrintStreamBuilder
	 */
	public void setPrintStreamBuilder(IPrintStreamBuilder printStreamBuilder) {
		this.printStreamBuilder = printStreamBuilder;
	}

	/**
	 * @return the cliqueTag
	 */
	public String getCliqueTag() {
		return cliqueTag;
	}

	/**
	 * @param cliqueTag the cliqueTag to set
	 */
	public void setCliqueTag(String cliqueTag) {
		this.cliqueTag = cliqueTag;
	}

	/**
	 * @return the separatorTag
	 */
	public String getSeparatorTag() {
		return separatorTag;
	}

	/**
	 * @param separatorTag the separatorTag to set
	 */
	public void setSeparatorTag(String separatorTag) {
		this.separatorTag = separatorTag;
	}

	/**
	 * @return the nameTag
	 */
	public String getNameTag() {
		return nameTag;
	}

	/**
	 * @param nameTag the nameTag to set
	 */
	public void setNameTag(String nameTag) {
		this.nameTag = nameTag;
	}

	/**
	 * @return the cliquePrefix
	 */
	public String getCliquePrefix() {
		return cliquePrefix;
	}

	/**
	 * @param cliquePrefix the cliquePrefix to set
	 */
	public void setCliquePrefix(String cliquePrefix) {
		this.cliquePrefix = cliquePrefix;
	}

	/**
	 * @return the typeTag
	 */
	public String getTypeTag() {
		return typeTag;
	}

	/**
	 * @param typeTag the typeTag to set
	 */
	public void setTypeTag(String typeTag) {
		this.typeTag = typeTag;
	}

	/**
	 * @return the nodesTag
	 */
	public String getNodesTag() {
		return nodesTag;
	}

	/**
	 * @param nodesTag the nodesTag to set
	 */
	public void setNodesTag(String nodesTag) {
		this.nodesTag = nodesTag;
	}

	/**
	 * @return the statesTag
	 */
	public String getStatesTag() {
		return statesTag;
	}

	/**
	 * @param statesTag the complexityTag to set
	 */
	public void setStatesTag(String statesTag) {
		this.statesTag = statesTag;
	}

	/**
	 * @return the cliquesTag
	 */
	public String getCliquesTag() {
		return cliquesTag;
	}

	/**
	 * @param cliquesTag the cliquesTag to set
	 */
	public void setCliquesTag(String cliquesTag) {
		this.cliquesTag = cliquesTag;
	}

}
