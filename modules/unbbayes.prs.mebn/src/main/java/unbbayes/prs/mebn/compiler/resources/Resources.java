package unbbayes.prs.mebn.compiler.resources;

import java.util.ListResourceBundle;

/**
 * @author Laecio Lima dos Santos
 * @version 1.0
 * @since 12/04/2006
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
	{	{"NoDefaultDistributionDeclared","A default distribution (else clause) must be declared within table."}, 
		{"InvalidConditionantFound","An invalid conditionant was found within the table declaration."},
		{"InvalidProbabilityRange","The probability distribution is invalid (the sum must be 1)."},
		{"SomeStateUndeclared","All possible states of this node must have an associated probability."},
		{"UnexpectedTokenFound","Unexpected token found."},
		{"TableUndeclared","A table was not declared."},
		{"FatalError","Fatal Error: CPT Pseudocode Compiler was badly implemented."},
		{"SSBNInstanceFailure","SSBN generation failed to properly create nodes."},
		{"NonUserDefinedVariablesFoundBeforeIfClause","Only assignments to user-defined variables (instead of states of nodes) are permitted before a nested if-clause."},
		{"NonDeclaredVarStateAssignment","Variables or states must be used in right-side of assignments only after properly declared/initialized."},
		{"PrematureEndScript","Premature end of script found."},
		{"NonNumericProbAssignment","Number (probability) expected in assignments to states of nodes."},
		{"CyclicCellDependency","Failed to handle CPT's cross cell reference. This might be caused by cyclic dependence between cells in table."},
		{"InvalidArgument","Invalid argument or invalid number of arguments found."},
		{"ExpectedButFound","{0} expected, but found {1} at {2}."},
		{"LineAndColumn","line {0}, column {1}"},
		{"EndOfScript","the end of the script"},
		{"NonNumericOperand","The operand of {0} at {1} is not a number: a quoted string, or a name that is not a state or a variable declared before."},
		{"ExpectedButFoundAt","Line {0}, column {1}: {2} expected, but found {3}."},
		{"MissingElse","Line {0}, column {1}: this \"if\" has no \"else\". Every \"if\" needs a final \"else\", for when no condition holds."},
		{"AName","a name"},
		{"AValue","a number, a name or a function"},
		{"AnyOrAll","'any' or 'all'"},
		{"IfOrBlock","'if' or '['"},
		{"BlockOrIf","'[' or 'if'"},
		{"CommaOrBracket","',' or ']'"},
		{"NameWithoutSpace","a name right after the separator, without a space,"},
		{"MissingElseInCase","Line {0}, column {1}: this \"case\" has no \"else\". Its last arm must be \"else -> …\", for when no condition holds."},
		{"DistributionInFormula","Line {0}, column {1}: ''{2}'' is a distribution here, because it has a list or a named argument. A distribution can''t be a part of a formula or the value of a \"let\"."},
		{"ANameInQuotes","a name (a keyword needs back-quotes to be one)"},
		{"ADistribution","a distribution or a value"},
		{"AComparison","a comparison, such as '=' or '<'"},
		{"ALimit","a number or 'inf'"},
		{"Or","or"},
		{"UnknownParent","Line {0}, column {1}: ''{2}'' is not a parent of ''{3}'' or a variable of its MFrag.{4}"},
		{"UnknownState","Line {0}, column {1}: ''{2}'' is not a value of ''{3}'', a parent or a variable.{4}"},
		{"WrongArguments","Line {0}, column {1}: ''{2}'' does not have the arguments of a parent. The MFrag has: {3}."},
		{"NoArguments","Line {0}, column {1}: ''{2}'' takes no arguments."},
		{"UndeclaredValue","Line {0}, column {1}: ''{2}'' has no value yet. It must be a state or a variable given a value before this place.{3}"},
		{"NotANumber","Line {0}, column {1}: a number is needed here, but {2} is text."},
		{"StateBeforeIf","Line {0}, column {1}: ''{2}'' is a state. Before a nested \"if\", only variables can get a value."},
		{"UnknownFunction","Line {0}, column {1}: there is no function ''{2}''."},
		{"UnusedVariable","Line {0}, column {1}: ''{2}'' is not a state of ''{3}'', so it is a variable, and nothing uses it. The states are: {4}."},
		{"UnknownVariable","Line {0}, column {1}: ''{2}'' is not a variable of the MFrag, so it matches no parent that has arguments. The variables are: {3}."},
		{"DidYouMean"," Did you mean ''{0}''?"},
		{"ValuesAre"," Its values are: {0}."},
		{"NoChain.Empty","the script is empty"},
		{"NoChain.ParentIdOfChain","the parent id {0} is the name of a node of the chain"},
		{"NoChain.SameId","two parents have the id {0}"},
		{"NoChain.NoIf","the script has no if"},
		{"NoChain.StateBeforeIf","the state {0} gets a value before an if"},
		{"NoChain.UnknownForm","unknown form: {0}"},
		{"NoChain.NeitherAnyNorAll","neither any nor all: {0}"},
		{"NoChain.VariableTwice","the variable {0} is written twice in one arm"},
		{"NoChain.DifferentVariables","the arms are over different variables: {0} and {1}"},
		{"NoChain.ManyConditions","more than {0} different conditions"},
		{"NoChain.ValueTwice","{0} gets a value twice"},
		{"NoChain.ManyCounts","a row with more than {0} combinations of counts: {1}"},
		{"NoChain.Negative","a negative probability: {0}"},
		{"NoChain.RowUnderOne","a row whose probabilities add up to less than 1, which the compiler refuses: {0}"},
		{"NoChain.NotANumber","not a number: {0}"},
		{"NoChain.UnknownValue","a value that is not known before it is used: {0}"},
		{"NoChain.UnknownOperator","unknown operator: {0}"},
		{"NoChain.Function","the function {0}"},
		{"NoChain.UnknownExpression","unknown expression: {0}"},
		{"NoChain.SameParent","two parents are called {0}"},
		{"NoChain.NoInstance","the parent {0} belongs to no instance"},
		{"NoChain.OtherVariables","the parent {0} is over {1}, not over {2}"},
		{"NoChain.OnlyCase","two instances differ only in case, and the compiler takes them for one: {0}"},
		{"NoChain.TwoParents","one instance has two parents {0}: {1}"},
		{"NoChain.MissingParent","the instance {0} has no parent {1}"},
		{"NoChain.NotEqual","neither = nor a state: {0}"},
		{"NoChain.NotAParent","not a parent of the node: {0}"},
		{"NoChain.NotAState","not a comparison with a state: {0}"},
		{"NoChain.OtherArguments","a parent with other arguments than the variables of the arm: {0}"},
		{"NoChain.UnknownCondition","unknown condition: {0}"},
		{"NoChain.ManyStates","the parents of one instance have {0} combinations of states"},
		{"NoChain.UnknownState","not a state of {0}: {1}"},
		{"NoChain.TooMuchWork","too much work: {0} different instances and at least {1} states"},
		{"NoChain.ManyCombinations","the arms have more than {0} combinations of values and counts"},
		{"NoChain.TooLarge","the chain itself is too large: more than {0} cells after {1} instances"},
		{"NoChain.NotSmaller","the chain is not smaller than the table: {0} cells against {1}"},
		{"NoChain.ChainCells","the chain itself is too large: {0} cells"},
	};
}
