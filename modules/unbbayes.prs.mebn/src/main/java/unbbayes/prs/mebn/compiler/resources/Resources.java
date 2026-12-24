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
		{"NameNeedsQuotes","Line {0}, column {1}: the name ''{2}'' needs back-quotes: {3}. Without them, a name has only the letters a to z, digits and \"_\"."},
		{"UnusedLet","Line {0}, column {1}: nothing uses ''{2}''."},
		{"DuplicateLet","Line {0}, column {1}: ''{2}'' is already defined here."},
		{"DuplicateState","Line {0}, column {1}: ''{2}'' is in this row twice."},
		{"DuplicateVariable","Line {0}, column {1}: the variable ''{2}'' is here twice."},
		{"UnknownStateOf","Line {0}, column {1}: ''{2}'' is not a state of ''{3}''.{4}"},
		{"UnknownValueOf","Line {0}, column {1}: ''{2}'' is not a value of ''{3}''.{4}"},
		{"UndeclaredName","Line {0}, column {1}: ''{2}'' has no value here. Define it before with \"let\".{4}"},
		{"UnknownParentOrFunction","Line {0}, column {1}: ''{2}'' is not a parent of ''{3}'' or a function.{4}"},
		{"ParentsAre"," The parents are: {0}."},
		{"VariablesAre"," The variables are: {0}."},
		{"TypesAre"," The types are: {0}."},
		{"ParentIsWritten"," This parent is written {0}."},
		{"ParentNeedsArguments","Line {0}, column {1}: the parent ''{2}'' needs its arguments: {3}."},
		{"WrongParentArguments","Line {0}, column {1}: ''{2}'' does not have the arguments of this parent. Write {3}."},
		{"WrittenAs","Line {0}, column {1}: ''{2}'' is written {3}."},
		{"WrongListSize","Line {0}, column {1}: this list has {2} numbers, but ''{3}'' has {4} states: {5}."},
		{"UnknownInstance","Line {0}, column {1}: there is no variable ''{2}'' here.{4}"},
		{"EntityAsArgument","Line {0}, column {1}: ''{2}'' is an entity, and the arguments of a parent are variables. To ask about one entity, compare a variable with it in a set: any '{' x where x = {2} : … '}'."},
		{"VariableOutsideSet","Line {0}, column {1}: ''{2}'' can stand for several entities here. Use it in a set that starts with it: any '{' {2} : … '}'."},
		{"VariableOutsideFor","Line {0}, column {1}: ''{2}'' can stand for several entities here. Declare it at the start of this cause: for {2} : …"},
		{"LetAsArgument","Line {0}, column {1}: ''{2}'' is the value that a \"let\" defines, and the arguments of a parent are variables. Give the \"let\" another name."},
		{"UnknownSetVariable","Line {0}, column {1}: ''{2}'' is not a variable of the MFrag. A new variable needs its type: {2} in Type.{4}"},
		{"UnknownType","Line {0}, column {1}: the model has no type ''{2}''.{3}"},
		{"AggregateNeedsValue","Line {0}, column {1}: ''{2}'' needs a value after \":\"."},
		{"ANumberIsNeeded","Line {0}, column {1}: a number is needed here, but ''{2}'' is {3}."},
		{"ANumberType","a number"},
		{"AnEntityType","an entity of the type {0}"},
		{"AStateType","one of the states {0}"},
		{"DifferentTypes","Line {0}, column {1}: ''{2}'' is {3}, but ''{4}'' is {5}, so they can''t be compared."},
		{"OrderNeedsNumbers","Line {0}, column {1}: ''{2}'' compares numbers, and each side here is {3}. Use \"=\" or \"!=\"."},
		{"StateNeedsQuotes","Line {0}, column {1}: {2} is a number here. The state with this name is written {3}."},
		{"NotBoolean","Line {0}, column {1}: ''{2}'' is not true or false. Compare it with one of its values: {2} = {3}."},
		{"NotADistribution","Line {0}, column {1}: this is not a distribution for ''{2}''. Give one of its states, or a row with a number for each. The states are: {3}."},
		{"NotANumericDistribution","Line {0}, column {1}: this is not a distribution of numbers for ''{2}'', such as normal(mean: 0, sd: 1)."},
		{"NoisyOrNeedsBoolean","Line {0}, column {1}: \"noisy_or\" is for a node with the states true and false, and ''{2}'' has others. Use \"noisy_max\"."},
		{"NotDetermined","Line {0}, column {1}: after \"=\", every branch must give one state of ''{2}'', not a distribution."},
		{"NotDeterminedNumber","Line {0}, column {1}: after \"=\", every branch must give a number or a formula for ''{2}'', not a distribution."},
		{"DistributionAsNumber","Line {0}, column {1}: ''{2}'' is a distribution, and a number is needed here."},
		{"EffectIsARow","Line {0}, column {1}: \"noisy_max\" needs a row here, with a number for each state."},
		{"EffectIsAProbability","Line {0}, column {1}: \"noisy_or\" needs one probability here, not a row."},
		{"WrongSum","Line {0}, column {1}: the numbers add up to {2}, not to 1."},
		{"SumTooLarge","Line {0}, column {1}: the numbers that are known already add up to {2}, more than 1."},
		{"SumTooSmall","Line {0}, column {1}: the numbers add up to {2}, not to 1. Add \"rest\" to give what is left to the other states, or write \"normalize\" before the row."},
		{"NothingToNormalize","Line {0}, column {1}: every number of this row is 0, so it can''t be normalized."},
		{"NotAProbability","Line {0}, column {1}: {2} is not a probability. It must be from 0 to 1."},
		{"Negative","Line {0}, column {1}: {2} is negative."},
		{"NotPositive","Line {0}, column {1}: a standard deviation must be above 0, and {2} is not."},
		{"WrongLimits","Line {0}, column {1}: the lower limit, {2}, must be below the upper one, {3}."},
		{"WrongBin","Line {0}, column {1}: the bin {2} must start where the one before it ends, and end after it starts."},
		{"DivisionByZero","Line {0}, column {1}: this divides by 0."},
		{"ShadowedFunction","Line {0}, column {1}: ''{2}'' is a parent here, although a function has the same name."},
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
		{"UnmatchedParent","Line {0}, column {1}: ''{2}'' needs ''{3}'' after \"{4}\". Without it, this comparison is always false."},
		{"UnmatchedParentOneOf","Line {0}, column {1}: ''{2}'' needs one of these variables after \"{4}\": {3}. Without one, this comparison is always false."},
		{"DidYouMean"," Did you mean ''{0}''?"},
		{"ValuesAre"," Its values are: {0}."},
	};
}
