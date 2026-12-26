package unbbayes.io.resources;

import java.util.ListResourceBundle;

/**
 * <p>Title: UnBBayes</p>
 * <p>Description: Resources file for unbbayes.io package. Localization = english.</p>
 * @author Rommel Novaes Carvalho, Michael Onishi
 * @version 1.0
 * @since 02/05/2002
 */
public class IoResources extends ListResourceBundle {

    /**
	 *  Override getContents and provide an array, where each item in the array is a pair
	 *	of objects. The first element of each pair is a String key,
	 *	and the second is the value associated with that key.
	 *
	 * @return The resources' contents
	 */
	public Object[][] getContents() {
		return contents;
	}

	/**
	 * The resources
	 */
	static final Object[][] contents =
	{	{"logHeader","This description is made in the net's compilation process.\n" +
                     "It has the information of how a subjacent junction tree was\n" +
                     "created based on the junction tree technique with the minimum\n" +
                     "weight heuristic.\n\n"},
		{"cliqueHeader","******************* Cliques ******************\n"},
		{"cliqueName","Clique "},
		{"cliqueLabel"," Clique: "},
		{"potentialTableName","\nPotential Table\n"},
		{"utilityTableName","\nUtility Table\n"},
		{"separatorHeader","**************** Separators *****************\n"},
		{"separatorName","Separator "},
		{"betweenName","between "},
		{"andName"," and "},
		{"nodeName","Node(s): "},		
		{"potentialAssociatedHeader","************ Potentials associatedes to cliques **************\n"},
		{"errorNet","This file do not conform with the NET specification."},
		{"errorDne","This file do not conform with the DNE specification."},
		{"LoadException"," Missing 'net'"},
		{"netUnexpectedEof"," Unexpected end of file."},
		{"unknownNode",": unknown node "},
		{"LoadException2",": Unknown statement: "},
		{"LoadException3",": Missing '{'"},
		{"dneNoNetwork"," Missing the 'bnet' declaration: this is not a DNE network file."},
		{"dneNoTemplate","node {0} uses the template {1}, which is not defined before it."},
		{"dneNoStates","node {0} has no states. A node needs state names, or numbers in ''levels''. If it is a number without ranges in Netica, give it ranges there and save the file again."},
		{"dneNotANumber","the table of node {0} has the value {1}, which is not a number."},
		{"dneTableSize","the table of node {0} has {1} values, but its states and parents need {2}."},
		{"dneNoSuchState","the table of node {0} has the value {1}, which is none of its states."},
		{"LoadException4",": Decision variable cannot have a table"},
		{"LoadException5",": Missing 'data'"},
		{"FileNotFoundException","It was not possible to load the file!"},
		{"IsNotDirectoryException", "The specified path must be a directory"}, 
		
		{"OpenFileError", "Error at open of a file"}, 
		{"CreationFileError", "Error at creation of a file"}, 
		{"WriteReaderFileError", "Error at write or read a file"},
		{"UnsupportedError", "This format is not supported."},
		{"learnedFromFileNotSaved", "{0} was saved, but not the note that its numbers come from a file: {1} already exists and can''t be read. Move that file somewhere else and save again."},
		

	};
}