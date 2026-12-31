package unbbayes.io.mebn.resources;

import java.util.ListResourceBundle;

/**
 * <p>Title: UnBBayes</p>
 * <p>Description: Resources file for unbbayes.io.mebn package. Localization = english.</p>
 * @author Laecio Lima dos Santos (laecio@gmail.com)
 * @version 1.0
 * @since 11/10/2006
 */

public class IoMebnResources extends ListResourceBundle {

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
		{"MTheoryNotExist", "This file does not contain a MTheory."}, 
		{"ModelCreationError", "Could not read the PR-OWL file correctly."}, 
		{"DomainMFragNotExistsInMTheory", "This MTheory does not contain such MFrag."}, 
		{"ContextNodeNotExistsInMTheory", "This MTheory does not contain such context node."}, 
		{"GenerativeInputNodeNotExistsInMTheory", "This MTheory does not contain such generative input node."}, 		
		{"BuiltInRVNotExistsInMTheory", "This MTheory does not contain such Built-In RV."}, 		
		{"OVariableNotExistsInMTheory", "This MTheory does not contain such Ordinary Variable."}, 		
		{"NodeNotFound", "The Node was not found."}, 		
		{"ArgumentNotFound", "The Argument was not found."}, 		
		{"isOVariableInError", "Inconsistent isOVariableIn property."}, 			
		{"isArgumentOfError", "Inconsistent isArgumentOf property."}, 					
		{"ArgumentTermInError", "Conflicting Argument Term."}, 			
		{"ContextNodeNotExistsInMFrag", "The MFrag does not contain such ContextNode."}, 
		{"DomainResidentNotExistsInMTheory", "This MTheory does not contain such Domain Resident Node."}, 
		{"DomainResidentNotExistsInDomainMFrag", "This DomainMFrag does not contain such Domain Resident Node."}, 
		{"GenerativeInputNodeNotExistsInDomainMFrag", "This MFrag does not contain such Generative Input Node."}, 
		{"CategoricalStateNotFoundException", "The State was not found."}, 		
		{"FileNotFoundException","Could not access the file."},	
		{"ErrorReadingFile", "There was an error reading the file."}, 
		{"BuiltInDontImplemented", "UnBBayes cannot handle such Built-In node."},	
		{"DeletedNodeInFormula", "The model was not saved, because a formula names something that was deleted. MFrag: {0}. Context node: {1}. Deleted: {2}. Change the formula or delete the context node, and save again. The files saved before are as they were."},
		{"VariableTypeNotWritten", "The model was not saved, because the variable {0} of the MFrag {1} has the type Thing, which this format cannot hold. Give the variable another type and save again. The files saved before are as they were."},
		{"EntityNotWritten", "The model was not saved, because a condition names an entity whose only type is Thing, which this format cannot hold. MFrag: {0}. Context node: {1}. Entity: {2}. Give the entity another type or delete the context node, and save again. The files saved before are as they were."},
		{"ConditionNotWritten", "The model was not saved, because a part of a condition cannot be written to the file. MFrag: {0}. Context node: {1}. Part: {2}. Change the condition or delete the context node, and save again. The files saved before are as they were."},
		{"FileNotWritten", "The model was not saved: {0} could not be written. The system says: {1}. Fix this and save again, or save somewhere else. The old files are as they were."},
		{"FileNotWrittenNoReason", "The model was not saved: {0} could not be written. Free some space or check the drive, and save again, or save somewhere else. The old files are as they were."},
		{"FileNotReplaced", "The model was not saved: {0} is in use by another program or cannot be replaced. Close it there and save again. The old files are as they were."},
		{"OldFilesKept", "The model was not saved, and these old files could not be put back in their place: {0}. They are safe in the folder {1}. Copy them from there."},
		{"InstancesSavedAsOne", "An earlier version of UnBBayes saved these instances as one: {0}. They are separate again.\nCheck their descriptions, and the context nodes that name one of them: the file doesn''t say which one was meant."},
		{"InstancesOfTwoEntitiesSavedAsOne", "An earlier version of UnBBayes saved these instances of different entities as one: {0}. The file doesn''t say which entity each belongs to, so the model has only {1}.\nAdd the missing one again and save the model."},
		{"NoOVariableContextIdentifier", "No Ordinary Variable scope identifier was found in its name"}	
	};
}
