package unbbayes.learning.resources;

import java.util.ListResourceBundle;

/**
 * <p>Title: UnBBayes</p>
 * <p>Description: Resources file for unbbayes.learning package. Localization = english.</p>
 * @author Shou Matsumoto
 * @version 1.0
 * @since 02/12/2010
 */
public class Resources extends ListResourceBundle {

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
		{"supportedFileDescription","Learning data set (.txt)"},
		{"outputNotSupported","Output operation is not supported by this component."},
		{"dataSetLoadError","Could not read the data set {0}:\n{1}"},
		{"dataSetLoadErrorTitle","Learning: data set error"},
		{"dataSetNoVariables","The first line has no variable names."},
		{"dataSetLineError","Line {0}: {1}"},
		// the Learning windows (#492)
		{"learningWindowTitle","UnBBayes - Learning"},
		{"ok","OK"},
		{"yes","Yes"},
		{"no","No"},
		{"apply","Apply"},
		{"cancel","Cancel"},
		{"continue","Continue"},
		{"add","Add"},
		{"remove","Remove"},
		{"up","Up"},
		{"down","Down"},
		{"errorTitle","Error"},
		{"chooseVariablesLabel","Check the variables to include in the belief network"},
		{"chooseClassVariableLabel","Choose the class variable"},
		{"chooseClassVariableError","Choose the variable to predict."},
		{"compactFileQuestion","Is this a compacted file (one column counts how many times each row occurs)?"},
		{"compactChooseLabel","Select the column that has the frequencies"},
		{"nameLabel","Name"},
		{"maxParentsLabel","Maximum parents:"},
		{"statesLabel","States"},
		{"parentsLabel","Parents"},
		{"childrenLabel","Children"},
		{"relations","Relations"},
		{"variableOrderLabel","Variable order"},
		{"paradigmLabel","Paradigm:"},
		{"algorithmLabel","Algorithm:"},
		{"metricLabel","Metric:"},
		{"parameterLabel","Parameter:"},
		{"progressVariableLabel","Variable: "},
	};

}
