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
		{"k2OrderWarningTitle","K2 needs a variable order"},
		{"k2OrderWarning","K2 will use the file's column order, which you haven't changed.\nOn the benchmark, K2 on a random variable order learned a network worse than one with no arcs\non four of five networks. Use the recommended learner (GES with BIC), or set the order\nwith Up and Down first?"},
		{"k2UseRecommended","Use GES with BIC"},
		{"k2KeepK2","Run K2 anyway"},
		{"k2SetOrder","Set the order"},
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
