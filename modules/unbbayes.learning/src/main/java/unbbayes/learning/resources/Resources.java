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
		{"learningErrorTitle","Learning: could not learn"},
		{"learningError","The network could not be learned:\n{0}"},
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
		{"classVariableAlwaysUsed","The class variable is always used"},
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
		// bootstrap averaging in the algorithm window (#1863)
		{"bootstrapCheck","Average over bootstrap resamples"},
		{"bootstrapTooltip","<html>Tabu and HillClimbing only: learn the structure on each resample of the data and keep<br>the arcs found in more than the threshold's share of them. Takes about resamples \u00d7 one run.</html>"},
		{"pcBoundLabel","PC-stable: {0} rows per degree of freedom"},
		{"pcNoBoundLabel","PC-stable: no limit on sparse tests"},
		{"pcNoLimitCheck","No limit (may be slow)"},
		{"pcNoLimitTooltip","<html>PC-stable and PC-stable-DAG only: test every pair however few rows the test has.<br>On wide or sparse data this can take hours; with the limit it takes seconds but may miss arcs on small data.</html>"},
		{"bootstrapResamplesLabel","Resamples:"},
		{"bootstrapThresholdLabel","Arc-strength threshold:"},
		{"bootstrapSeedLabel","Seed:"},
		{"bootstrapProgress","Resample {0} of {1}"},
		{"bootstrapCancel","Cancel run"},
		{"bootstrapResamplesError","Resamples must be a whole number of at least 1, such as 50."},
		{"bootstrapThresholdError","The arc-strength threshold must be a number from 0 up to (but not including) 1, such as 0.5."},
		{"bootstrapSeedError","The seed must be a whole number, such as 1."},
		{"bootstrapCaseLimitError","Bootstrap averaging can''t use these data: their counts add up to {0} cases, and the most is {1}."},
		{"bootstrapCompleteDataError","Bootstrap averaging needs complete data:\n{0}\nTurn it off to learn from data with missing values."},
		{"bootstrapFailed","Bootstrap averaging failed:\n{0}"},
		// the structure step: arcs a DAG of the learned class may point either way (#1906)
		{"reversibleArcTooltip","<html>The data cannot tell which way this arc points: the learned class leaves it undirected.<br>Click it to reverse it. Do not point two such arcs at one node from two unlinked nodes.</html>"},
		{"classLeftWarning","The arcs you reversed give a network outside the learned equivalence class:\nit has a v-structure (two arcs into one node from two unlinked nodes) the class does not have, or lacks one it has.\nThe probabilities are learned anyway, but the data fit this network less well.\nDashed arcs can be reversed without leaving the class as long as no two of them point at one node from two unlinked nodes."},
		// the likelihood parameter learning wizard (#1668)
		{"likelihoodParameterLearningName","Likelihood parameter learning"},
		{"openNetworkToTrain","Open network to train"},
		{"openTrainingData","Open training data"},
		{"classStatesWithoutRecords","No record has these states of the class: {0}.\nThere, every state of a clue has the same probability."},
		{"clueIsNoChildOfClass","The network needs an arc from the class {1} to {0}, or there is no table to learn for {0}. Nothing was changed."},
		{"skippedCellsMessage","{0} cell(s) of the training data were skipped:\n"},
		{"skippedCellsAndMore","... and {0} more."},
		{"guessedStatesTitle","Which state is true?"},
		{"guessedStatesMessage","The numbers in the file are the chance that a clue is true. No state of these clues clearly means true, so the numbers will count for the state shown. If that is the wrong state, choose Cancel and rename the right state to \"true\".\n{0}"},
		{"guessedStatesContinue","Continue"},
		{"guessedStatesCancel","Cancel"},
		{"skippedCell","row {0}, column {1}{2}: \"{3}\": {4}"},
		{"cellIsEmpty","the cell is empty"},
		{"cellIsNoNumber","not a number"},
		{"cellOutOfRange","not a number from 0 to 1"},
		{"skippedCellsTitle","Training data"},
	};

}
