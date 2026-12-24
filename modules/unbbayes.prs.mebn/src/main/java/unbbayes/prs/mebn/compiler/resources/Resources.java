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
		{"UnmatchedParent","Line {0}, column {1}: ''{2}'' needs ''{3}'' after \"{4}\". Without it, this comparison is always false."},
		{"UnmatchedParentOneOf","Line {0}, column {1}: ''{2}'' needs one of these variables after \"{4}\": {3}. Without one, this comparison is always false."},
		{"DidYouMean"," Did you mean ''{0}''?"},
		{"ValuesAre"," Its values are: {0}."},
	};
}
