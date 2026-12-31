package unbbayes.io.mebn.resources;

import java.util.ListResourceBundle;

/**
 * <p>Title: UnBBayes</p>
 * <p>Description: Resources file for unbbayes.io.mebn package. Localization = english.</p>
 * @author Shou Matsumoto (cardialfly@[yahoo|gmail].com)
 * @version 0.1
 * @since 01/05/2007
 * @see unbbayes.io.mebn.UbfIO.java
 */

public class IoUbfResources extends ListResourceBundle {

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
	{		
		{"UBFFileHeader", " UBF file header"},
		{"UBFMTheory", " UBF MTheory declaration"},
		{"UBFMFragsNodes", " UBF MFrags and Nodes declaration"},
		{"UBFMFrags", " MFrag"},
		{"UBFResidentNodes", " Resident nodes"},
		{"UBFInputNodes", " Input nodes"},
		{"UBFContextNodes", " Context nodes"},
		{"UBFOrdinalVars", " Ordinary Variables"},
		{"UBFObjectEntityInstances", " Object Entity Instances"},
		
		{"InvalidSyntax", "Invalid syntax for this version"},
		{"NoProwlFound", "No pr-owl file found"}, 	
		{"InvalidProwlScheme", "File contains invalid pr-owl format"}, 	
		{"InvalidUbfScheme", "File contains invalid or erroneous UBF format. Some elements were ignored"}, 
		{"IncompatibleVersion", "File version is incompatible"},
		{"MTheoryConfigError", "Some MTheory data where not loaded - using default"},
		{"MFragConfigError", "Some MFrag/Node data where not loaded - using default"},
		{"MFragTypeException", "System has tried to store a unexpected MFrag type"},
		{"UbfElementNotInOwl", "The .ubf file places \"{0}\", which is not in its .owl file. Its position and color were left out."},
		{"UbfIncomplete", "{0} is incomplete: it ends too early. The rest of the model comes from {1}.\nWhere nodes are drawn, their colors, and the order of entities such as time steps may be missing.\nIf you have another copy of {0}, open that one. If you save this model over it, what is missing stays lost."},
		{"UbfOrderIncomplete", "These entities of {0} have no place in the order: {1}.\nThe file is damaged, or an earlier version of UnBBayes left them out. They are in the model, after the others.\nPut all of {0} in the right order and save the model. Until then, a question that needs the order can''t be answered."},
		{"UbfNamesMore", "{0} and {1} more"},
		{"UbfStateOfNode", "{0} of {1}"},
		{"UbfMarksNotKept", "This format can''t keep the mark \"Globally exclusive\". The saved file doesn''t have it for: {0}."},
		{"NumberNotRead", "{0} is a number, but the .ubf file doesn''t say correctly which one: {1} Questions can''t be answered until you give it a type or states."},
		{"NumberTypesMissing", "These nodes are numbers, but their types are only in the model''s .ubf file: {0}. Open the .ubf file. Without it, questions can''t be answered."},
		{"NumbersNotSaved", "The model wasn''t saved. This file format can''t hold numbers yet, and these nodes are numbers: {0}. Save the model as UnBBayes File (.ubf), which keeps them."},
		{"SaveSummaryWithoutOwl", "Opens without this plug-in. The ontology's OWL properties and facts are lost."},
		{"SaveOverOwl", "Saving in MEBN's own format replaces this model's PR-OWL 2 ontology. Its OWL properties and facts are lost."},
		{"SaveSummaryOwl", "The ontology holds the model."},
		{"UbfIncompleteTitle", "Incomplete file"},
		{"UnknownPrOWLError", "The model couldn't be saved as .ubf, because part of it can't be written in that format. The files saved before are as they were."}
	};
}
