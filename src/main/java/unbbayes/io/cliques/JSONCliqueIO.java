package unbbayes.io.cliques;

import java.io.File;
import java.io.FileNotFoundException;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.json.JSONArray;
import org.json.JSONObject;

import unbbayes.io.BaseIO;
import unbbayes.io.IPrintStreamBuilder;
import unbbayes.io.StringPrintStreamBuilder;
import unbbayes.io.exception.LoadException;
import unbbayes.prs.Graph;
import unbbayes.prs.Node;
import unbbayes.prs.bn.Clique;
import unbbayes.prs.bn.IJunctionTree;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.Separator;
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

	@Override
	public Graph load(File input) throws LoadException, IOException {
		throw new UnsupportedOperationException("Load operation is not supported.");
	}

	/**
	 * This will generate a JSON object like the following:
	 * <pre>
	 * {
	 * 	"nodes" : ["D", "E", "F"]
	 * 	"states" : ["5", "2", "3"]
	 *  "cliques" :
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
