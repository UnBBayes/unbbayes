package unbbayes.prs.mebn.compiler;

import java.text.MessageFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.Map.Entry;
import java.util.Objects;
import java.util.Optional;
import java.util.ResourceBundle;
import java.util.TreeMap;
import java.util.function.BooleanSupplier;
import java.util.regex.Pattern;

import unbbayes.io.mebn.SaverPrOwlIO;
import unbbayes.prs.INode;
import unbbayes.prs.Node;
import unbbayes.prs.bn.IProbabilityFunction;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.bn.ProbabilisticTableProxy;
import unbbayes.prs.bn.cpt.ITableFunction;
import unbbayes.prs.bn.cpt.impl.NormalizeTableFunction;
import unbbayes.prs.mebn.BuiltInRV;
import unbbayes.prs.mebn.ContextNode;
import unbbayes.prs.mebn.IResidentNode;
import unbbayes.prs.mebn.InputNode;
import unbbayes.prs.mebn.MFrag;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.MultiEntityNode;
import unbbayes.prs.mebn.OrdinaryVariable;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.ResidentNodePointer;
import unbbayes.prs.mebn.compiler.exception.InconsistentTableSemanticsException;
import unbbayes.prs.mebn.compiler.exception.InstanceException;
import unbbayes.prs.mebn.compiler.exception.InvalidConditionantException;
import unbbayes.prs.mebn.compiler.exception.InvalidProbabilityRangeException;
import unbbayes.prs.mebn.compiler.exception.NoDefaultDistributionDeclaredException;
import unbbayes.prs.mebn.compiler.exception.SomeStateUndeclaredException;
import unbbayes.prs.mebn.compiler.exception.TableFunctionMalformedException;
import unbbayes.prs.mebn.compiler.extension.IUserDefinedFunction;
import unbbayes.prs.mebn.compiler.extension.IUserDefinedFunctionBuilder;
import unbbayes.prs.mebn.compiler.extension.jpf.UserDefinedFunctionPluginManager;
import unbbayes.prs.mebn.context.EnumSubType;
import unbbayes.prs.mebn.context.NodeFormulaTree;
import unbbayes.prs.mebn.entity.BooleanStatesEntityContainer;
import unbbayes.prs.mebn.entity.Entity;
import unbbayes.prs.mebn.entity.ObjectEntity;
import unbbayes.prs.mebn.entity.ObjectEntityInstance;
import unbbayes.prs.mebn.entity.StateLink;
import unbbayes.prs.mebn.exception.MEBNException;
import unbbayes.prs.mebn.ssbn.OVInstance;
import unbbayes.prs.mebn.ssbn.SSBNNode;
import unbbayes.prs.mebn.ssbn.exception.QueryCancelledException;
import unbbayes.util.ApplicationPropertyHolder;
import unbbayes.util.Debug;


/**
 * 
 <pre>
 BNF MEBN Table:
 ===============================================================
 distribution ::= statement | if_statement
 if_statement  ::= 
 "if" allop varsetname "have" "(" b_expression ")" statement 
 	"else" else_statement 
 allop ::= "any" | "all"
 varsetname ::= ident[["."|","]ident]*
 b_expression ::= b_term [ "|" b_term ]*
 b_term ::= not_factor [ "&" not_factor ]*
 not_factor ::= [ "~" ] b_factor
TODO b_factor ::= "(" b_expression ")" 
 		| ident ["(" arguments ")"]  "=" ident ["(" arguments ")"] 
TODO 		| external_boolean_function([arbitrary_arguments])
 arguments ::= ident[["."|","]ident]*
 else_statement ::= statement | if_statement
 statement ::= "[" assignment_or_if "]" 
TODO assignment_or_if ::= assignment_or_func [ "," if_statement] | if_statement
TODO assignment_or_func = assignment | func
TODO func ::= external_function([arbitrary_arguments]) [ "," assignment_or_func ]*
TODO assignment ::= ident "=" expression [ "," assignment_or_func ]*
 expression ::= term [ addop term ]*
 term ::= signed_factor [ mulop signed_factor ]*
 signed_factor ::= [ addop ] factor
 factor ::= number | string | function | "(" expression ")"
 function ::= possibleVal 
 	| "CARDINALITY" "(" [varsetname] ")"
 	| "MIN" "(" expression ( ";"|"," expression )+ ")"
  	| "MAX" "(" expression ( ";"|"," expression )+ ")"
  	| "UNIFORM" "(" ")"
 	| external_function([expression [";"|"," expression]])
 possibleVal ::= ident
 addop ::= "+" | "-"
 mulop ::= "*" | "/"
 ident ::= letter [ letter | digit ]*
 </pre> 
 
 string is a text between quotes
 
 <br/>
 <br/>
 TODO Built-in external functions:
<pre> 
void SET_PROBABILITY(String regex, float prob, boolean isNegativeRegex);
		Sets the probability of all states identified by regex to prob. If isNegativeRegex is true, then states not matching the regex will be considered.

float GET_SUM()
		Returns the sum of the probability of current column in CPT.

float NORMALIZE()
		Normalize the current column in CPT.

String GET_MATCHING_OV(String varSetName)
		Returns a String containing a list of OVs that matched with the if-clause condition. The list is separated by “|” (so that it can also be used as a regex).

String GET_MATCHING_STATE(String nodeName)
	Returns a String containing a list of states that matched with the if-clause condition. The list is separated by “|” (so that it can also be used as a regex). The argument is a name of parent node, with arguments.
</pre> 

<br/>
<br/>
 TODO Built-in external boolean functions:
<pre> 
CARDINALITY_COMPARISON(String b_expression, String comparisonSymbol, int arg2);
		Compares the number of parents that passed the condition in b_expression with the arg2. The comparisonSymbol can be <, >, =, <=, >=, !=.
</pre> 

<pre> 
 ================================================================
</pre> 
 
 Changes (Month/Date/Year): 
 @version 03/16/2017:
 			Description: Keywords, shorthand words, and support for external functions included.
 @version 02/16/2016:
 			Description: ordinary variables (OVs) can be used in if-clause (in order to be able to compare states of nodes with values of OVs, or values of 2 OVs), 
 			and names of nodes in if-clauses can now have arguments between parenthesis, so that a node with two input node parents pointing
 			to same resident node (but with different OVs in their arguments) can be distinguished.
 @version 08/02/2008:
 			Description: Added nested "if" feature.
 			Now an if-clause would look like this ("else" is still mandatory):
 			<pre>
 				if any x have (parentx = valuex1) [
 					myprob1 = 0.5 , 
 					myprob2 = 0.5
 				] else if all y have (parenty = valuey2) [
 					if any z have (parentz = valuez3) [
 						myprob1 = 0.2,
 						myprob2 = 0.8
 					] else [
 						myprob1 = 0.8,
 						myprob2 = 0.2
 					]
 				] else if any w have (parentw = veluew4) [
 					if any v have (parentv = valuev5 || parentv = valuev6) [
 						if any v have (parentv = valuev5 || parentv = valuev6) [
 							if any v have (parentv = valuev5 || parentv = valuev6) [
 								myprob1 = 0.8,
 								myprob2 = 0.2
 							] else [
 								myprob1 = 0.7,
 								myprob2 = 0.3
 							]
 						] else [
 							myprob1 = 0.6,
 							myprob2 = 0.4
 						]
 					] else [
 						myprob1 = 0.5,
 						myprob2 = 0.5
 					]
 				] else [
 					if all asdf have (parentasdf = valueasdf) [
 						myprob1 = 0.1 , 
 						myprob2 = 0.9
 					] else [
 						myprob1 = 0.9 , 
 						myprob2 = 0.1
 					]
 				]
 			</pre>
 
 	@version 07/09/2008:
 			Description: BNF fails to describe a complex boolean expression
 	<br/>
 	<br/>
 	
 	@version 06/15/2008:
 			Description: a boolean expression was returning a boolean neutral value (false in "Any" 
 			and true in "All") when no valid expression (involving parents) was evaluated. It
 			is now returning false when no expression was valid
 	<br/>
 	<br/>
 
 	@version 03/03/2008:
 			Description: compiler was trying to parse a table even when node was
 			known to be a finding (a finding doesn't need a cpt). This condition now 
 			is tested before parsing a ssbn node.
 	<br/>
 	<br/>
 
 	@version 12/28/2007:
 			Description: fixed the BNF definition of factor, and
 			added the " char before and after ;.
 	<br/>
 	<br/>
 
 	@version 11/27/2007:
 			Description: term ::= signed_factor [ mulop factor ]* changed to
 				term ::= signed_factor [ mulop signed_factor ]*,
 				and CPT generation is in alpha state now.
 	<br/>
 	<br/>
 
 	@version 11/25/2007:
 			Description: added non-terminal variable "possibleVal" to the grammar (and its implementation).
 	<br/>
 	<br/>
 	
 	@version 10/07/2007:
 			Description: "varsetname" has been added to the grammar (and implemented inside the class)
 				in order to allow us to declare parent set by strong OV.
 	<br/>
 	<br/>
 	
 
 	@version 06/24/2007:
 			Description: The top level BNF Grammar class was changed from 
 				if_statement to table, in order to make possible a probability
 				table without an if clause.
 	<br/>
 	<br/>
 
 	@version 06/10/2007: 
 			Description: Added cardinality(), min() and max() functions
 			syntax analyzer.
 	<br/>
 	<br/>

 	@version 05/29/2007: 
 			Description: the else clause is now required, in order to
 				force user to declare a default distribution and
 				grant declaration of every possible combination of states
 				(if we don't add this restriction, a semantic analysis
 				would be required in order to verify if every combination
 				of states were provided and the last else
 				must be related to the first if every time - since
 				we don't have a block sentence yet, it is not possible).
 	<br/>
 	<br/>
 				
 	@version 06/03/2014: 
 			Description: CARDINALITY() was included. That is, if CARDINALITY
 			is called with no argument, then it will return the number of all parents.
 	<br/>
 	<br/>
 			
 	@version 09/30/2015:
 			Description: restrictions in varsetname were loosen. 
 			Previously, if I declare x.y.z, then only the nodes containing all x,y,
 			and z ordinary variables in their arguments were considered.
 			Now, all nodes containing at least x, y, or z ordinary variables
 			in their arguments are being considered.
 			Additionally, we can separate varsetname with commas (',').
 	<br/>
 	<br/>
 			
 	@version 10/08/2015:
 			Description: Included support for unnormalized values (i.e. declaration of values that doesn't need to sum up to 1).
 			{@link #setToNormalize(boolean)} can be used to disable/enable this feature.
 	<br/>
 	<br/>
 	
 	@version 02/13/2016:
 			Description: Included arguments in b_factor
 	<br/>
 	<br/>
    
	@Author Shou Matsumoto (cardialfly@[gmail,yahoo].com)
	@Author Rommel Carvalho (rommel.carvalho@gmail.com)		
 */
public class Compiler implements ICompiler {
	// TODO migrate to simpler parsers, like stream/string tokenizer or Antlr
	// TODO report a problem and next compilation reports next problem (i.e. multiple compilation error report).
	
	/** This is a default instance of {@link #getTableNormalizer()} */
	public static final ITableFunction DEFAULT_NORMALIZE_TABLE_FUNCTION = new NormalizeTableFunction();

	/**
	 * Label that indicates that an identifier was expected.
	 * 
	 * @see #expected(String)
	 */
	private static final String IDENTIFIER_LABEL = "Identifier";

	private Comparator<List<INode>> cacheParentsComparator = (list1, list2) -> {
		if (list1.size() > list2.size()) {
			return 1;
		} else if (list1.size() < list2.size()) {
			return -1;
		} else {
			for (int i = 0; i < list1.size(); i++) {
				int compared = list1.get(i).getName().compareTo(list2.get(i).getName());
				if (compared != 0) {
					return compared;
				}
			}
		}
		return 0;
	};

	private Map<String, Map<List<INode>, IProbabilityFunction>> nameToParentProbValuesCache = new HashMap<>();

	/**
     * SingletonHolder is loaded on the first execution of Singleton.getInstance() 
     * or the first access to SingletonHolder.INSTANCE, not before.
     * This is used for creating singleton instances of compiler
     */
    private static class SingletonHolder { 
    	private static final Compiler INSTANCE = new Compiler();
    }
 
    /** If this class' constructor should return a singleton or not */
	private static Boolean singleton = false;
	
	// resource files
	private static ResourceBundle resource = unbbayes.util.ResourceController.newInstance().getBundle(
			unbbayes.prs.mebn.compiler.resources.Resources.class.getName(),
			Locale.getDefault(),
			Compiler.class.getClassLoader()
		);

	
	/* A previously read character (lookahead) */
	private char look;

	/* Current text cursor position (where inside "text" we're scanning now) */
	private int index = 0;

	private char[] text = null;
	/** The script as written, before each whitespace run became one space: error messages give positions in it (#2012). */
	private String scriptAsWritten = null;
	/** For each character of {@link #text}, its offset in {@link #scriptAsWritten} (#2012). */
	private int[] offsetInScript = null;

	/* keywords. */
	private String[] kwlist = { "IF", "ELSE", "ALL", "ANY", "HAVE" };

	/*
	 * Special codes for keywords.
	 * Obviously, it should represent kwlist.
	 */
	private char[] kwcode = { 'i', 'l', 'a', 'y', 'h' };

	/* coded token */
	private char token;

	/*
	 * uncoded token's value
	 */
	private String value = "";
	private String noCaseChangeValue = "";
	
	
	// Informations used by this class to check pre-SSBN consistency
	private ResidentNode node = null;
	

	// Variables used for ProbabilisticTable generation
	private PotentialTable cpt = null;
	private SSBNNode ssbnnode = null;
	
	/**
	 * <pre>
	 * This temporally represents a parsed CPT, to make potential table generation easier, like:
	 * 
	 * (TempTableHeaderCell)      (TempTableHeaderCell)      (TempTableHeaderCell)
	 *          |                          |                            |
	 * (TempTableProbabilityCell) (TempTableProbabilityCell) (TempTableProbabilityCell)
	 *          |                          |                            |
	 * (TempTableProbabilityCell) (TempTableProbabilityCell) (TempTableProbabilityCell)
	 *          |                          |                            |
	 * (TempTableProbabilityCell) (TempTableProbabilityCell) (TempTableProbabilityCell)
	 *          |                          |                            |
	 * (TempTableProbabilityCell) (TempTableProbabilityCell) (TempTableProbabilityCell)
	 * </pre>
	 * 
	 * Where TempTableHeaderCell contains the parent and its expected value in the
	 * table. TempTableProbabilityCell represents a possible value of THIS node and
	 * its occurrence probability.
	 */
	private TempTable tempTable = null;
	private TempTableHeaderCell currentHeader = null;
	
	// stores the length of the original text before deleting extra spaces
	private int originalTextLength = 0;	
	
	// if true, varSetName must use exact match for strong OVs. If false, then all parents containing at least one of the OVs will be considered
	private boolean isExactMatchStrongOV = false;

	private boolean isToNormalize = true;

	private ITableFunction tableNormalizer = DEFAULT_NORMALIZE_TABLE_FUNCTION;

	private UserDefinedFunctionPluginManager userFunctionPluginManager = UserDefinedFunctionPluginManager.getInstance(false);
	
	/**
	 * Because at least one constructor must be visible to subclasses in order to allow
	 * inheritance, we use protected instead of private.
	 */
	protected Compiler() {
		tempTable = new TempTable();
		originalTextLength = 0;
		this.cpt = null;
	}
	
	/**
	 * Creates an instance of Compiler. The resident node is necessary
	 * in order to perform semantic consisntency check.
	 * Depending on the application.properties file read by {@link ApplicationPropertyHolder}, 
	 * this method may return a singleton instance.
	 * @param node: a resident node containing the table to parse
	 * @param ssbnnode : a node actually generating cpt table at ssbn generation time. It is optional
	 * @return a instance of the compiler.
	 * @see {@link ApplicationPropertyHolder}
	 */
	public static Compiler getInstance(ResidentNode node, SSBNNode ssbnnode) {
		Compiler comp = null;
		try {
			// TODO stop using UnBBayes' global application.properties and start using plugin-specific config
    		if (Boolean.parseBoolean(ApplicationPropertyHolder.getProperty().get(
    				Compiler.class.getCanonicalName()+".singleton").toString())) {
        		comp = SingletonHolder.INSTANCE;
        	} else {
        		comp = new Compiler();
        	}
		} catch (Exception e) {
			comp = new Compiler();
		}
		comp.setNode(node);
		comp.ssbnnode = ssbnnode;
		if (comp.ssbnnode != null
				&& comp.ssbnnode.getProbNode() != null) {
			comp.cpt = comp.ssbnnode.getProbNode().getProbabilityFunction();
		}
		return comp;
	}
	
	/**
	 * Creates an instance of Compiler. The resident node is necessary
	 * in order to perform semantic consisntency check.
	 * @param node: a resident node containing the table to parse
	 * @return a instance of the compiler.
	 * @see {@link Compiler#getInstance(ResidentNode, SSBNNode)}
	 */
	public static Compiler getInstance(ResidentNode node) {
	// since we are not using other specific pseudocode Compilers, and we do not use Builders/Factories,
	// it is not necessary to have a constructor method...
		return Compiler.getInstance(node, null);
	}
	
	/**
	 * This method just calls {@link #init(text, true)}.
	 * @see #init(String, boolean)
	 */
	public void init(String text) {
		this.init(text, true);
	}
	
	/**
	 * Compiler's initialization.
	 * @param isToResetCache : if this parameter is true, 
	 * this method also resets cache used in {@link #generateLPD(SSBNNode)}.
	 * @see unbbayes.prs.mebn.compiler.AbstractCompiler#init(java.lang.String)
	 * @see #getNameToParentProbValuesCache()
	 * @see #clearCache()
	 */
	public void init(String text, boolean isToResetCache) {
		Debug.println(getClass(), "Parsing LPD script of " + getNode() + ": \n" + text);
		if (isToResetCache) {
			this.clearCache();
		}
		this.originalTextLength = 0;
		if (text == null || text.length() == 0) {
			this.originalTextLength = 0;
			this.text = null;
			this.scriptAsWritten = null;
			this.offsetInScript = null;
			return;
		}
		index = 0;
		originalTextLength = text.length();
		this.scriptAsWritten = text;
		this.text = collapseWhitespace(text);
		nextChar();
			
		getUserFunctionPluginManager().initialize();
		
		tempTable = new TempTable();
	}
	
	/**
	 * use this method to initialize this parser on SSBN generation step.
	 * All information will be extracted from the ssbnnode.
	 * @param ssbnnode
	 */
	public void init(SSBNNode ssbnnode) {
		this.setSSBNNode(ssbnnode);
		//this.node = ssbnnode.getResident();	//setSSBNNode already does it.
		
		// append new clauses to the LPD script
		// accordingly to uncertain context node parents.
		this.augmentLPDScriptForContextParent();
		
		// ssbnnode.getTableFunction is either the original resident's LPD script
		// or a custom LPD generated 
		ssbnnode = getSSBNNode();
		String pseudocode = ssbnnode.getTableFunction();
		
		if (ssbnnode.getProbNode() != null) {
			this.setPotentialTable(ssbnnode.getProbNode().getProbabilityFunction());			
		}
		// do not clear cache
		this.init(pseudocode, false);
	}

	/**
	 * @see unbbayes.prs.mebn.compiler.AbstractCompiler#parse()
	 */
	@Override
	public void parse() throws MEBNException {
		if (this.text == null) {
			return;
		}
		this.skipWhite();
		this.distribution();
	}
	
	/**
	 * this is identical to init(table)->parse()
	 * @param table
	 * @throws MEBNException
	 */
	public void parse(String table) throws MEBNException {
		this.init(table);
		this.parse();
	}
	

	/**
	 * @param script
	 * 
	 * @return Extracts the block of this script which declares the default
	 *         distribution. It may be null/empty if the script does not explicitly
	 *         declare any default distribution. It will be a block delimited by the
	 *         block delimiters inclusively (i.e., the returned string will start
	 *         with '[' and end with ']')
	 */
	public String getDefaultScriptBlock(String script) {
		
		try {
			this.parse(script);
		} catch (MEBNException e) {
			throw new IllegalArgumentException("Failed to parse script...", e);
		}
		
		TempTable parsedTable = getTempTable();
		if (parsedTable == null) {
			return null;
		}
		
		TempTableHeaderCell defaultClause = parsedTable.getDefaultClause();
		if (defaultClause == null) {
			return null;
		}
		
		// TempTableHeaderCell#toString() supposedly returns the script
		// from beginning of the block to end.
		return defaultClause.toString();
	}
	
	/**
	 * A parent that is a node of the chain which limits the quantity of parents: a node of the same resident node as the child, whose
	 * resident node has {@link ResidentNode#isToLimitQuantityOfParentsInstances()}. A parent of another resident node that merely has the
	 * option set (a node read by a child that is not its own chain, #1759) is an ordinary parent.
	 */
	private boolean isChainNode(SSBNNode parent) {
		return parent.getResident().isToLimitQuantityOfParentsInstances() && parent.getResident() == getSSBNNode().getResident();
	}

	/** How many columns of a table are filled before the stop signal is asked again. */
	private static final int COLUMNS_BETWEEN_CHECKS = 1024;

	/** Says whether to stop filling a table; null for never. */
	private BooleanSupplier cancelled;

	/**
	 * This method actually regenerates a CPT.
	 * This method will not parse. Use parse() before this.
	 * Please, note that this method will generate linear (equal) distribution
	 * if no pseudocode is declared (all values will have same probability).
	 * @return GENERATED potential table
	 */
	protected PotentialTable getCPT() throws InconsistentTableSemanticsException,
											InstanceException{
		
//		System.gc(); // try to clean garbage before starting an expensive method
		
		// initial tests
		if (this.ssbnnode == null) {
			return null;
		}
		if (this.tempTable == null) {
			return null;
		}
		
		if (this.ssbnnode.getProbNode() == null) {
			return null;
		}
		if (this.text == null || this.tempTable.isEmptyNestedClauses() ) {
			// Special condition: if pseudocode was not declared, use linear (equal) distribution instead
			this.generateLinearDistroCPT(this.ssbnnode.getProbNode());
			return this.ssbnnode.getProbNode().getProbabilityFunction();
		}

		// initialization
		
		// sets all parents current mfrag as the same of this ssbn node, in order to use same OV names
		// use a map to store previous states, in order to rollback at the end of CPT generation
		Map<SSBNNode, MFrag> parentToPreviousMFragMap = new HashMap<>();
		for (SSBNNode parent : this.getSSBNNode().getParents()) {
			if (parent.getCurrentlySelectedMFragByTurnArguments() != null) {
				parentToPreviousMFragMap.put(parent, parent.getCurrentlySelectedMFragByTurnArguments());
			} else {
				//defaults to resident node's mfrag
				parentToPreviousMFragMap.put(parent, parent.getResident().getMFrag());
			}
			try {
				parent.turnArgumentsForMFrag(this.getSSBNNode().getResident().getMFrag());
			} catch (Exception e) {
				Debug.println(this.getClass(), "Failed to set arguments for MFrag. Parent = " + parent, e);
			}
		}
		
		// eliminates redundancies on table's boolean expression
		try {
			this.tempTable.cleanUpKnownValues(this.getSSBNNode());
		} catch (NullPointerException e) {
			// The SSBNNode was null...
			throw new InstanceException(getNode().toString(),e);
		}
		
		// extracting base values
		this.cpt = this.ssbnnode.getProbNode().getProbabilityFunction();
		
		ArrayList<SSBNNode> parents = null;
		try {
			parents = new ArrayList<>(this.ssbnnode.getParents());
		} catch (NullPointerException e) {
			parents = new ArrayList<>();
		} catch (Exception e) {
			throw new InconsistentTableSemanticsException(getNode().toString(),e);
		}
		
		
		ArrayList<Entity> possibleValues = new ArrayList<>(this.ssbnnode.getActualValues());
		if (!this.ssbnnode.isFinding() && ( this.ssbnnode.getProbNode().getStatesSize() != possibleValues.size()  )) {
			// the ssbnnode and the table is not synchronized!!
			throw new InconsistentTableSemanticsException(this.ssbnnode.toString());
		}
		
		
		Map<String, List<EntityAndArguments>> residentNameToCurrentValueMap = null; // parameter of boolean expression evaluation method
		
		// this iterators helps us combine parents' possible values
		// e.g. (True,Alpha), (True,Beta), (False,Alpha), (False,Beta).
		List<Iterator<Entity>> valueCombinationIterators = new ArrayList<>();
		// variable which stores nodes not belonging to chain generated when getResident().isToLimitQuantityOfParentsInstances() == true
		// TODO guarantee that nodes in the chain contains the same states of the other (non-chain) node.
		for (SSBNNode parentSSBNNode : parents) {
			valueCombinationIterators.add(parentSSBNNode.getActualValues().iterator());
		}
		
		// saves the current values of the iterators
		List<Entity> currentIteratorValue = new ArrayList<>();
		for (Iterator<Entity> it : valueCombinationIterators) {
			 currentIteratorValue.add(it.next());
		}
		
		
		// start running at the probabilistic table and filling its cells
		
		
		// Keep track of how many cells in the table are yet to be handled. Repeat until this is zero. 
		// If cells are independent each other, this should become zero in just 1 do-while iteration 
		int numUnhandledCells = this.cpt.tableSize();	
		do {
			// keep track of how many cells we still need to handle at this iteration.
			// If cells are independent, numUnhandledCells will become 0 after single do-while iteration.
			// If the value in a cell depend on a value of another cell, we might need to swipe the table multiple times to guarantee that all dependent cells are filled.
			// Keeping track of how many cells we still need to handle will help in deciding whether to stop swiping the table or not.
			int numUnhandledCellsBeforeIteration = numUnhandledCells;	
			
			// What a row puts in the map besides the parents' current states does not depend on the row: for each parent, the
			// key it is filed under and its arguments (and its other namings, #2086); for each ordinary variable of the MFrag,
			// the list of its possible values. They are built once here and the same objects go into every row's map
			// (#2770). The values are those the row loop built before, in the same order; the lists are unmodifiable, and
			// nothing changes them. Because the objects stay the same, the if-clauses' memo of OV/entity verdicts
			// (SameOVMemo, #2670) holds across the rows of the table instead of being rebuilt for each row.
			String[] keyOfParent = new String[parents.size()];
			List<List<OVInstance>> argumentsOfParent = new ArrayList<>(parents.size());
			List<List<List<OVInstance>>> otherNamingsOfParent = new ArrayList<>(parents.size());
			for (int j = 0; j < parents.size(); j++) {
				SSBNNode parentSSBNNode = parents.get(j);
				String key = parentSSBNNode.getResident().getName();
				SSBNNode argumentsFrom = parentSSBNNode;
				if (isChainNode(parentSSBNNode)) {
					// nodes in the chain which limits the max quantity of parents has special meaning:
					// such parents must be considered as instances of another parent, although it points to another resident node
					// in order to simulate such behavior, we adjust the content of map
					if (j != 0) {
						// if this is not the first parent, use the first parent as the "another" parent
						key = parents.get(0).getResident().getName();
						argumentsFrom = parents.get(0);
					} else if ( (parents.size() - 1) != j ) {
						// use the last element instead, because the special parent is the first parent
						key = parents.get((parents.size() - 1)).getResident().getName();
						argumentsFrom = parents.get((parents.size() - 1));
					} else {
						// there is only 1 parent, and the parent is a node in the chain which limits the max quantity of parents.
						// this is an error, because such chain must contain at least 2 nodes: the dynamically generated node, and one of the original parent.
						throw new IllegalStateException("Node " + getSSBNNode() + " has only 1 parent (" + parents.get(j) + "), but the parent has isToLimitQuantityOfParentsInstances() == true.");
					}
				}
				keyOfParent[j] = removeMFragScopePrefix(key);
				// a node of the chain is an instance of the other parent, so it takes that parent's arguments: its own are those of the child,
				// and "any o have (...)" would filter it out as an instance of another ordinary variable (#1759)
				List<OVInstance> arguments = Collections.unmodifiableList(new ArrayList<>(argumentsFrom.getArguments()));
				argumentsOfParent.add(arguments);
				List<List<OVInstance>> otherNamings = new ArrayList<>();
				List<List<OVInstance>> namings = parentSSBNNode.getAllArgumentsForMFrag(this.getSSBNNode().getResident().getMFrag());
				if (argumentsFrom == parentSSBNNode && namings.size() > 1) {
					// One SSBN parent can stand for several input nodes of this MFrag, e.g. Z(oP) and
					// Z(oP2) when oP and oP2 are bound to the same entity (issue #2086). Its arguments
					// name only one of those OVs, so "if any oP2 have (Z = ...)" would not find it and
					// the compiler took a row that mixes two values of one node. Offer the same value
					// under each other naming too; each "any" clause keeps the naming of its own OVs.
					for (List<OVInstance> alternative : namings) {
						if (!alternative.equals(arguments)) {
							otherNamings.add(Collections.unmodifiableList(new ArrayList<>(alternative)));
						}
					}
				}
				otherNamingsOfParent.add(otherNamings);
			}
			// ordinary variables in this mfrag (these are like identity nodes -- function that returns the value of its argument)
			Map<String, List<EntityAndArguments>> valuesOfOV = new LinkedHashMap<>();
			for (OrdinaryVariable ov : this.getNode().getMFrag().getOrdinaryVariableList()) {
				if (ov == null || ov.getValueType() == null || ov.getName() == null) {
					Debug.println(getClass(), ov + " is a null ordinary variable, or it is an ordinary variable with no type. It will be ignored.");
					continue;	// ignore this ov
				}
				if (valuesOfOV.containsKey(ov.getName())) {
					continue;	// the first OV of a name gives its values, as when the map was filled row by row
				}
				// extract the object entity associated with this ov
				ObjectEntity objectEntity = getMEBN().getObjectEntityContainer().getObjectEntityByType(ov.getValueType());
				if (objectEntity == null) {
					Debug.println(getClass(), ov.getValueType().getName() + " is not a known object entity. " + ov + " will be ignored.");
					continue;	// ignore this ov, because it is not associated with an object entity
				}
				// fill map with possible values of this ov (i.e. possible instances of this object entity)
				ArrayList<EntityAndArguments> valueToAssign = new ArrayList<>();
				for (ObjectEntityInstance objectEntityInstance : objectEntity.getInstanceList()) {
					// again, OVs in LPDs are like identity nodes (i.e. something like Id(OV1) = OV1)
					valueToAssign.add(new EntityAndArguments(objectEntityInstance, Collections.singletonList(OVInstance.getInstance(ov, objectEntityInstance))));
				}
				valuesOfOV.put(ov.getName(), Collections.unmodifiableList(valueToAssign));
			}
			
			for( int i = 0; i < this.cpt.tableSize(); i += this.ssbnnode.getProbNode().getStatesSize()) {
				if (cancelled != null && (i / this.ssbnnode.getProbNode().getStatesSize()) % COLUMNS_BETWEEN_CHECKS == 0
						&& cancelled.getAsBoolean()) {
					rollbackMFrags(parentToPreviousMFragMap);
					throw new QueryCancelledException(); // so generateLPD doesn't cache the half-filled table
				}
				//	clears and initializes map
				residentNameToCurrentValueMap = new HashMap<>();
				// fill map with SSBN nodes (i.e. parent nodes)
				for (SSBNNode parentSSBNNode : parents) {
					if (isChainNode(parentSSBNNode)) {
						// do not add nodes in the chain which limits the max quantity of parents.
						// this is because such parents must be considered as instances of the other parent
						continue;
					}
//					if (!residentNameToCurrentValueMap.containsKey(removeMFragScopePrefix(parentSSBNNode.getResident().getName()))) {
//						residentNameToCurrentValueMap.put(removeMFragScopePrefix(parentSSBNNode.getResident().getName()), new ArrayList<>());
//					}
					residentNameToCurrentValueMap.putIfAbsent(removeMFragScopePrefix(parentSSBNNode.getResident().getName()), new ArrayList<>());
				}
				
				// fill map at this loop. Note that parents.size, currentIteratorValue.size, and
				// valueCombinationiterators are the same
				for (int j = 0; j < parents.size(); j++) {
					List<EntityAndArguments> values = residentNameToCurrentValueMap.get(keyOfParent[j]);
					values.add(new EntityAndArguments(currentIteratorValue.get(j), argumentsOfParent.get(j)));
					for (List<OVInstance> alternative : otherNamingsOfParent.get(j)) {
						values.add(new EntityAndArguments(currentIteratorValue.get(j), alternative));
					}
				}
				
				// fill map with ordinary variables in this mfrag, unless a parent is filed under the same name
				for (Map.Entry<String, List<EntityAndArguments>> ovValues : valuesOfOV.entrySet()) {
					if (!residentNameToCurrentValueMap.containsKey(ovValues.getKey())) {
						residentNameToCurrentValueMap.put(ovValues.getKey(), ovValues.getValue());
					}
				}
				
				// updates iterators
				for (int j = 0; j < valueCombinationIterators.size(); j++) {
					if (valueCombinationIterators.get(j).hasNext()) {
						// if has next, then update current value and exits loop
						currentIteratorValue.set(j, valueCombinationIterators.get(j).next());
						break;
					} else {
						// else, reset the iterator (and current value) until exit loop
						valueCombinationIterators.set(j, parents.get(j).getActualValues().iterator());
						if (valueCombinationIterators.get(j).hasNext()) {
							currentIteratorValue.set(j, valueCombinationIterators.get(j).next());
						}
					}
				}
				
				
				// prepare to extract which column to verify
				TempTableHeaderCell header = null;
				
				// if default distro, then use the default header...
				// also, if no parents are declared, use default distro...
				boolean thereAreNoParents = false;
				if (this.getSSBNNode().getParents() == null
						|| this.getSSBNNode().getParents().isEmpty()) {
					// if table also does not use the embedded node feature (i.e. parents that are not explicit in MFrag, but used in LPD), then there are no parents.
					// E.g. we can use OVs in the if-clause. In this case, the LPD behaves like when we have identity nodes (node that returns its argument) as parents.
					thereAreNoParents = !this.tempTable.hasEmbeddedNodeDeclaration();
				}
				if (thereAreNoParents || this.getSSBNNode().isUsingDefaultCPT()) {
					// we assume the default distro is the last block on pseudocode
					header = this.tempTable.getDefaultClause();
					// let's just check if this header is really declaring a default distro... Just in case...
					if (!header.isDefault()) {
						throw new InconsistentTableSemanticsException(getSSBNNode().toString());
					}
				} else {
					//	if not default, look for the column to verify
					// the first expression to return true is the one we want
					header = this.tempTable.getFirstTrueClause(residentNameToCurrentValueMap);
					// note that default (else) expression should allways return true!
					
				}
				
				
				// populate column
				for (int j = 0; j < possibleValues.size() ; j++) {
					float probValue = 0f;
					
					// extract the value to set
					for (TempTableProbabilityCell cell : header.getCellList()) {
						// we assume the Probabilistic table is in the same order of the list "possibleValues", 
						// so we look for the entity of possibleValues at a cell
						if (cell.getPossibleValue().getName().equalsIgnoreCase(possibleValues.get(j).getName())) {
							probValue = cell.getProbabilityValue();
							break;
						}
					}
					// consistency check, allow only positive values
					if (isToNormalize()
							&& (probValue < 0
//								|| (value > 1)
									)) {
						throw new InvalidProbabilityRangeException(getNode().toString() + " = " + probValue);
					}
					this.cpt.setValue(i+j, probValue );
					
					// NaN indicates that this cell cannot be calculated now.
					if (!Float.isNaN(probValue)) {
						numUnhandledCells--;	// tell that we just handled this cell
					}
				}
				
			}	// while i < this.cpt.tableSize()
			
			/* 
			 * If this iteration did not handle any cell, this means we are stuck (no matter how many times we sweep the table, no updates will happen). 
			 * This may happen if there is a cyclic dependence between values of cell.
			 * For example, when cell X depends on value of cell Y which depends on value of cell X.
			 */
			if (numUnhandledCellsBeforeIteration == numUnhandledCells) {
				throw new IllegalStateException("CyclicCellDependency");
			}
			// keep iterating
		} while (numUnhandledCells > 0);
		
		// do not dispose temporary table now
		// because calling getCPT twice must not break the algorithm.
		
		try {
			if (isToNormalize()) {
				getTableNormalizer().applyFunction(this.cpt);
			}
		} catch (Exception e) {
			e.printStackTrace();
		}
		
		rollbackMFrags(parentToPreviousMFragMap);
		
		// Note: caching was migrated to generateLPD
		
		return this.cpt;
	}

	/** Puts back the parents' MFrags that {@link #getCPT()} changed. */
	private void rollbackMFrags(Map<SSBNNode, MFrag> parentToPreviousMFragMap) {
		for (Entry<SSBNNode, MFrag> entry : parentToPreviousMFragMap.entrySet()) {
			try {
				entry.getKey().turnArgumentsForMFrag(entry.getValue());
			} catch (Exception e) {
				Debug.println(this.getClass(), "Failed to rollback arguments of MFrag. Parent/MFrag = " + entry, e);
			}
		}
	}

	/**
	 * Lets the caller stop {@link #generateLPD(SSBNNode)} while it fills a table (#2960); it then throws a
	 * {@link QueryCancelledException} and caches nothing. A resident node keeps its compiler, so whoever sets a signal
	 * must take it away when the table is done, or it would stop a later query too.
	 *
	 * @param cancelled says whether to stop, asked every {@value #COLUMNS_BETWEEN_CHECKS} columns; null for never
	 */
	public void setCancelled(BooleanSupplier cancelled) {
		this.cancelled = cancelled;
	}
	
	public void clear() {
		this.tempTable = null;
		this.cpt = null;
		this.currentHeader = null;
		this.kwcode = null;
		this.kwlist = null;
		this.noCaseChangeValue = null;
		this.node = null;
		this.ssbnnode = null;
		this.text = null;
		this.value = null;
		this.clearCache();
	}
	
	/**
	 * @see unbbayes.prs.mebn.compiler.ICompiler#generateCPT()
	 */
	protected IProbabilityFunction generateCPT() throws MEBNException {
		return this.generateLPD(this.getSSBNNode());
	}

	
	/**
	 * 
	 * @see unbbayes.prs.mebn.compiler.ICompiler#generateCPT(unbbayes.prs.mebn.ssbn.SSBNNode)
	 * @deprecated use {@link #generateLPD(SSBNNode)} instead.
	 */
	@Deprecated
	public PotentialTable generateCPT(SSBNNode ssbnnode) throws MEBNException {
		IProbabilityFunction pf = this.generateLPD(ssbnnode);
		if (pf instanceof PotentialTable) {
			return (PotentialTable)pf;
		}
		return null;
	}
	
	/**
	 * this is identical to init(ssbnnode) -> parse() -> getCPT.
	 * It will use cache if CPT was cached previously.
	 *  @return the generated LPD
	 *  @see #getCachedLPD(SSBNNode)
	 *  @see #putCPTToCache(SSBNNode, PotentialTable)
	 */
	public IProbabilityFunction generateLPD(SSBNNode ssbnnode) throws MEBNException {
		if (ssbnnode == null || ssbnnode.getProbNode() == null) {
			return null;
		}
		
		// check content of cache
		IProbabilityFunction cachedLPD = this.getCachedLPD(ssbnnode);
		if (cachedLPD != null) {
			if (cachedLPD instanceof PotentialTable) {
				PotentialTable cachedCPT = (PotentialTable) cachedLPD;
				// copy only the content (values), because the variables (parent and current
				// nodes) are not actually the same instances compared to the previous time this
				// method was called
				PotentialTable table = ssbnnode.getProbNode().getProbabilityFunction();
				boolean isUpdated = false;
				if ((cachedCPT instanceof ProbabilisticTableProxy)
						&& !((ProbabilisticTableProxy) cachedCPT).isInitialized()) {
					// for proxy objects, accessing by indexes may be faster
					// due to smaller memory usage...
					for (int cell = 0; cell < table.tableSize(); cell++) {
						table.setValue(cell, cachedCPT.getValue(cell));
					}
					isUpdated = true;
				}
				if (!isUpdated) {
					table.setValues(cachedCPT.getValues());
				}
				return table;
			} else {
				Debug.println(getClass(), "Compiler is not returning a PotentialTable. Cache may not be usable, thus we are not using cache.");
			}
		}
		// actually compile pseudo code and obtain cpt
		this.init(ssbnnode);
		this.parse();
		PotentialTable table = getCPT();
		
		this.putCPTToCache(ssbnnode, table);
		
		return table;
	}
	
	/**
	 * Inserts an entry into cache of cpts by node.
	 * @param ssbnnode : this is going to be the key of the cache. 
	 * More technically, the name of this node and all its parents {@link SSBNNode#getParents()} are going to be
	 * used as the key.
	 * @param cpt : content (probability distribution) of this CPT is going to be the cached value
	 * @see #getNameToParentProbValuesCache() 
	 * @see #generateLPD(SSBNNode) 
	 * @see #init(String)
	 */
	@SuppressWarnings({ "unchecked", "rawtypes" })
	protected void putCPTToCache(SSBNNode ssbnnode, IProbabilityFunction cpt) {
		// initial assertion
		if (ssbnnode == null || ssbnnode.getProbNode() == null || cpt == null) {
			return;
		}
		
		// prepare to fill cache
		if (this.getNameToParentProbValuesCache() == null) {
			this.setNameToParentProbValuesCache(new HashMap<>());
		}
		
		Map<List<INode>, IProbabilityFunction> cache = this.getNameToParentProbValuesCache().get(ssbnnode.getProbNode().getName());
		if (cache == null) {
			cache = new TreeMap<>(this.getCacheParentsComparator());
			this.getNameToParentProbValuesCache().put(ssbnnode.getProbNode().getName(), cache);
		}
		// fill cache
		cache.put((List)ssbnnode.getParents(), cpt);
	}

	/**
	 * Obtains a CPT from cache.
	 * @param ssbnnode : this is the key of the cache.
	 * More technically, the name of this node and all its parents {@link SSBNNode#getParents()} are going to be
	 * used as the key.
	 * @return : cached cpt or null if the key was not found.
	 * @see #getNameToParentProbValuesCache() 
	 * @see #generateLPD(SSBNNode)  
	 * @see #init(String)
	 */
	protected IProbabilityFunction getCachedLPD(SSBNNode ssbnnode) {
		try {
			Map<List<INode>, IProbabilityFunction> cache = this.getNameToParentProbValuesCache().get(ssbnnode.getProbNode().getName());
			if (cache != null) {
				// cached value
				IProbabilityFunction cachedLPD = cache.get(ssbnnode.getParents());
				if (cachedLPD != null) {
					return cachedLPD;
				}
			}
		} catch (Exception e) {
			// do nothing
			Debug.println(getClass(), e.getMessage(), e);
		}
		return null;
	}


	/**
	 * This method just fills the node's probabilistic tables w/ equal values.
	 * For instance, if a node has 4 possible values, then the table will contain
	 * only cells w/ 25% value (1/4).
	 * @param probNode
	 */
	public IProbabilityFunction generateLinearDistroCPT(ProbabilisticNode probNode) {
		PotentialTable table = probNode.getProbabilityFunction();
		if (table != null) {
			// use a fast shortcut if this is a ProbabilisticTableProxy
			if (table instanceof ProbabilisticTableProxy) {
				// ensure the proxy is not pointing to any real table
				((ProbabilisticTableProxy) table).setProxySubject(null);
				// set proxy to uniform distribution
				((ProbabilisticTableProxy) table).setUniformMode(true);
				return table;
			}
			float probValue = 1.0F / probNode.getStatesSize();
			if (!isToNormalize()) {
				// if we don't need to normalize, then fill everything with same value
				probValue = 1f;
			}
			for (int i = 0; i < table.tableSize(); i++) {
				table.setValue(i, probValue);
			}
		}
		return table;
	}
	
	
	/**
	 * distribution := statement | if_statement
	 */
	protected void distribution() throws NoDefaultDistributionDeclaredException,
			InvalidConditionantException,
			SomeStateUndeclaredException,
			InvalidProbabilityRangeException,
			TableFunctionMalformedException {
		
		if (this.look == '[') {
			// Prepare temporary table's header to declare a default (no-if-clause) statement
			this.currentHeader = new TempTableHeaderCell(null, true, true, this.ssbnnode);
			this.tempTable.addNestedClause(this.currentHeader);			
			
			// every exceptions would be thrown up...
			statement(this.currentHeader);
			
		} else {
			// We don't have to prepare temporary table's header to declare a if-clause statement
			// because the if statement parser would do so.
			
			// Please note table() repasses every exception reported by ifStatement()
			
			// evaluate if-statement setting the tempTable as the upper statement container
			this.ifStatement(this.tempTable);
		}
		
		// after the final else clause, no declaration should be present
		this.skipWhite();
		if (this.look != ' ') {
			expected("end of declaration");
		}
	}
	
	/**
	 * @deprecated use {@link #distribution()} instead.
	 */
	@Deprecated
	protected void table() throws NoDefaultDistributionDeclaredException,
	  							InvalidConditionantException,
	  							SomeStateUndeclaredException,
	  							InvalidProbabilityRangeException,
	  							TableFunctionMalformedException{
		this.distribution();
	}

	/**
	 * if_statement ::= "if" allop ident "have" "(" b_expression ")" statement [
	 * "else" else_statement ]
	 * @param upperIf: if this if clause is an inner if, the upper if-clause should be referenced
	 * by this parameter. If this is a temporary table, this if-clause is the upper-most if-clause within CPT pseudocode.
	 * If it is null, it will assume tempTable is the upper container
	 */
	protected void ifStatement(INestedIfElseClauseContainer upperIf)
			throws NoDefaultDistributionDeclaredException, InvalidConditionantException, SomeStateUndeclaredException,
			InvalidProbabilityRangeException, TableFunctionMalformedException {
		
		if (upperIf != null) {
			upperIf.setScriptBeginIndex(this.index - 1);
		}
		
		// SCAN FOR IF. Note that any blank spaces were already skipped
		scan();
		matchString("IF");
		
		// SCAN FOR ALL/ANY
		scan();
		switch (token) {
		case 'a':
			// sets the table header w/ this parameters (empty list,false,false): 
			// empty list (no verified parents), is not ANY and is not default
			this.currentHeader = new TempTableHeaderCell(new ArrayList<>(), false, false, this.ssbnnode);
			break;
		case 'y':
			//	sets the table header w/ this parameters (empty list,true,false): 
			// empty list (no verified parents), is ANY and is not default
			this.currentHeader = new TempTableHeaderCell(new ArrayList<>(), true, false, this.ssbnnode);
			break;
		default:
			expected("ALL or ANY");
		}

		// stores this.currentHeader in order to become an upper clause of any further nested if/else clause
		INestedIfElseClauseContainer currentIfContainer = this.currentHeader;

		
		// adds the header to the container (table or upper if/else-clause) before it is changed to another header.
		if (upperIf == null) {
			// No upper container identified. Let's assume to be the upper-most container (the temporary table)
			upperIf = this.tempTable;			
		} 		
		upperIf.addNestedClause(this.currentHeader);
		
		// SCAN FOR varsetname
		String varSetName = this.varsetname();
		this.currentHeader.setVarsetname(varSetName);

		// SCAN FOR HAVE
		scan();
		matchString("HAVE");

		// ( EXPECTED
		match('(');
		// if we catch sintax error here, it may be conditionant error
		
		// Now, parsing a boolean expression - tree format (we'll store it inside this variable)
		ICompilerBooleanValue expressionTree = null;
		
		try {
			expressionTree = bExpression();
		} catch (TableFunctionMalformedException e) {
			throw new InvalidConditionantException(getNode().toString() , e);
		}

		// ) EXPECTED
		match(')');
		
		// since we extracted the expression tree, store it inside the current header in temporary table
		if (expressionTree != null) {
			this.currentHeader.setBooleanExpressionTree(expressionTree);
		} else {
			throw new InvalidConditionantException(this.node.toString());
		}
		
		
		// if we catch a sintax error here, it may be a value error
		// if there is a nested if, this if should be the upper clause (set currentHeader as upper clause).
		statement(currentIfContainer);
		
		// LOOK FOR ELSE
		// Consistency check C09: the grammar "may" state else as optional,
		// but semantically every table must have a default distribution, which is
		// declared within an else clause.
		
		// We dont have to create a new temp table header, because else_statement would do so.
		
		//	This test is necessary to verify if  there is an else clause
		if (this.index < this.text.length) {
			try {
				scan();
			} catch (TableFunctionMalformedException e) {
				// a sintax error here represents a statement other than an else statement
				throw new NoDefaultDistributionDeclaredException(e);
			}
		} else {
			// No statement was found at all (that means no else statement).
			throw new NoDefaultDistributionDeclaredException(String.valueOf(getNode()));
		}
		
		if (token == 'l') {
			// The else statement should be a child statement of the upper container,
			// that means, it is on the same level of currently evaluated IF clause
			elseStatement(upperIf);
		} else {
			// The statement found was not an else statement
			throw new NoDefaultDistributionDeclaredException(getNode().toString());
		}
		
		upperIf.setScriptEndIndex(this.index);
		
		// we may have another if/else clause after this...
		
	}
	
	/**
	 *   It skippes white spaces after evaluation.
	 *   varsetname ::= ident[["."|","]ident]*
	 *   @return a string containing "varsetname" (e.g. "st.sr.z")
	 */
	protected String varsetname() throws TableFunctionMalformedException {

		// we don't have to set header's varsetname here because ifStatement (upper
		// caller) would do so.

		// a string containing "varsetname" (e.g. "st.sr.z")
		StringBuilder ret = new StringBuilder();

		// scan for the ident
		do {
			scan();

			if (token == 'x') {
				ret.append(this.noCaseChangeValue);
			} else {
				expected(IDENTIFIER_LABEL);
			}

			// search for ["." ident]* loop
			if (this.look == '.' || this.look == ',') {
				this.nextChar();
				if (this.ssbnnode != null) {
					// adds a separator (a dot ".")
					ret.append(this.ssbnnode.getStrongOVSeparator());
				} else {
					ret.append(".");
				}
			} else {
				break;
			}
		} while (index < text.length); // actually, this check is unreachable

		skipWhite();

		return ret.toString();
	}

	/**
	 * b_expression ::= b_term [ "|" b_term ]*
	 * 
	 */
	protected ICompilerBooleanValue bExpression() throws InvalidConditionantException,
									  TableFunctionMalformedException{
		
		ICompilerBooleanValue val1 = bTerm();
		
		// LOOK FOR OR (OPTIONAL)
		if (look == '|') {
			match('|');
			ICompilerBooleanValue val2 = bTerm();
			if (look == '|') {
				match('|');
				return new CompilerOrValue(val1, new CompilerOrValue(val2,bExpression()));
			} else {
				return new CompilerOrValue(val1, val2);
			}
		} else {
			return val1;
		}
	}

	/**
	 * b_term ::= not_factor [ "&" not_factor ]*
	 * 
	 */
	protected ICompilerBooleanValue bTerm() throws InvalidConditionantException,
							    TableFunctionMalformedException{
		
		ICompilerBooleanValue val1 = notFactor();

		// LOOK FOR AND (OPTIONAL)
		if (look == '&') {
			match('&');
			ICompilerBooleanValue val2 = notFactor();
			if (look == '&') {
				match('&');
				return new CompilerAndValue(val1, new CompilerAndValue(val2,bTerm()));
			} else {
				return new CompilerAndValue(val1, val2);
			}
		} else {
			return val1;
		}
	}

	/**
	 * not_factor ::= [ "~" ] b_factor
	 * 
	 */
	protected ICompilerBooleanValue notFactor() throws InvalidConditionantException,
									TableFunctionMalformedException{
		
		// tests if '~' was found previously.
		boolean isNot = false;	
		
		// SCAN FOR NOT (OPTIONAL)
		if (look == '~') {
			isNot = true;
			match('~');
		}

		ICompilerBooleanValue factor = bFactor();
		if (factor == null) {
			throw new TableFunctionMalformedException(getNode().toString());
		}
		
		if (isNot) {
			return new CompilerNotValue(factor);
		} else {
			return factor;
		}
	}

	/**
	 * b_factor ::= ident ["(" arguments ")"]  "=" ident ["(" arguments ")"] | "(" b_expression ")"
	 * <br/>
	 * <br/>
	 * For example: Node = state
	 * <br/>
	 * Another example: OV = entityInstance
	 * <br/>
	 * Another example: b_cardinality(Node;state;1)
	 * 
	 */
	protected ICompilerBooleanValue bFactor() throws InvalidConditionantException,
								  TableFunctionMalformedException{
		
		String conditionantName1 = null;
		
		// first, check if it is an expression with parenhtesis - "(" b_expression ")" case.
		if (look == '(') {
			match('(');
			ICompilerBooleanValue ret = bExpression();
			match(')');
			return ret;
		} 
		
		// this is not a "(" b_expression ")" case; so, check as ident "=" ident.
		
		// SCAN FOR CONDITIONANTS
		scan();
		
		MultiEntityBayesianNetwork mebn = getMEBN();
		if (token == 'x') {
			conditionantName1 = this.noCaseChangeValue;
			// consistency check C09: verify whether is condition variable of the node
			if (this.node != null && !this.isValidConditionant(mebn, this.node, conditionantName1)) {
				throw new InvalidConditionantException(this.node.toString());
			}
		} else {
			try{
				expected(IDENTIFIER_LABEL);
			} catch (TableFunctionMalformedException e) {
				throw new InvalidConditionantException(getNode().toString() , e);
			}
		}

		// Check if node has arguments specified.

		// arguments of 1st condition variable (i.e. left-side of "=")
		List<OrdinaryVariable> arguments1 = null;	
		if (look == '(') {
			match('(');
			arguments1 = this.arguments(conditionantName1);
			match(')');
		}
		
		// LOOK FOR = OPERATOR
		match('=');
		
		// SCAN FOR CONDITIONANTS' POSSIBLE STATES
		scan();
		
		// now, handle the right side of "=". It may be a variable (node or ordinary variable), or a single value
		
		String conditionantName2 = this.noCaseChangeValue;
		// if true, then conditionantName2 represents a single value. If false, then it represents another node
		boolean isConditionantName2SingleValue = true;	
		// this will be the arguments of 2nd condition value (i.e. right-side of "="), if such thing exists
		List<OrdinaryVariable> arguments2 = null;	
		if (token == 'x') {
			// TODO the name of the possible value may contain characters like dots, but this method cannot handle such characters

			// consistency check C09: verify whether condition has valid values
			if (this.node != null
					&& !this.isValidConditionantValue(mebn, this.node, conditionantName1, conditionantName2)) {
				// if it is not a single value, then let's check if it is a variable (node or
				// ordinary variable)
				if (this.isValidConditionant(mebn, this.node, conditionantName2)) {
					// the 2nd condition value (right side of "=") is a name of another node
					isConditionantName2SingleValue = false;

					// check if node has arguments specified
					if (look == '(') {
						match('(');
						arguments2 = this.arguments(conditionantName2);
						match(')');
					}

				} else {
					throw new InvalidConditionantException(this.node.toString());
				}
			}
		} else {
			try{
				expected(IDENTIFIER_LABEL);
			} catch (TableFunctionMalformedException e) {
				throw new InvalidConditionantException(getNode().toString(),e);
			}
		}
		
		// if code reached here, the condition check is ok
		
		// this is an object representing either the left-side of "=", or a value attribution if the right side is a vale 
		TempTableHeader header1 = null;	 // (e.g. Node=state, or OV=value)

		//	prepare to add current temp table's header's parent node (condition list)
		ResidentNode resident1 = mebn.getDomainResidentNode(conditionantName1);
		if (resident1 != null) {
			
			Entity condvalue = null;
			if (isConditionantName2SingleValue) {
				// search for an entity with a name this.noCaseChangeValue
				for (Entity possibleValue : resident1.getPossibleValueListIncludingEntityInstances()) {
					if (possibleValue.getName().equalsIgnoreCase(conditionantName2)) {
						condvalue = possibleValue;
						break;
					}
				}
				// If not found, its an error!		
				if (condvalue == null) {
					try{
						expected(IDENTIFIER_LABEL);
					} catch (TableFunctionMalformedException e) {
						throw new InvalidConditionantException(getNode().toString(),e);
					}
				}
				// TODO optimize above code, because its highly redundant (condvalue should be found anyway on that portion of code)
			}
			// Set temp table's header condition. 
			// condvalue will be null if this is not a declaration like Node=state
			header1 = new TempTableHeaderParent(resident1, condvalue, arguments1, null);
		} else {
			if (this.node == null) {
				throw new IllegalStateException("This compiler " + this + " is not associated with any node.");
			}
			// we did not find a parent node with the specified name. It may be an ordinary variable
			OrdinaryVariable ov = this.node.getMFrag().getOrdinaryVariableByName(conditionantName1);
			// If we did not find either one (node or OV), its an error!		
			if (ov == null) {
				try {
					expected(IDENTIFIER_LABEL);
				} catch (TableFunctionMalformedException e) {
					throw new InvalidConditionantException(getNode().toString(), e);
				}
			}
			if (ov == null || ov.getValueType() == null) {
				throw new InvalidConditionantException("OV '" + ov + "' has no associated value.");
			}
			
			// extract the type of this OV
			ObjectEntity objectEntity = mebn.getObjectEntityContainer().getObjectEntityByType(ov.getValueType());
			
			// extract the actual instance of this type
			Entity entityInstance = null;
			if (isConditionantName2SingleValue) {
				entityInstance = objectEntity.getInstanceByName(conditionantName2);
			}
			
			// value will be null if this is not a declaration like OV=value
			header1 = new TempTableHeaderOV(ov, entityInstance);
		}
		
		// Similarly, create an instance of the right-side of "=" if its not a simple value
		TempTableHeader header2 = null;		// e.g. node=node, or ov=node, or node=ov, or ov=ov
		
		if (!isConditionantName2SingleValue) {
			//	prepare to add current temp table's header's parent node (condition list)
			ResidentNode resident2 = mebn.getDomainResidentNode(conditionantName2);
			if (resident2 != null) {
				// Set temp table's header condition. Its never a single value, so the second argument is null
				header2 = new TempTableHeaderParent(resident2, null, arguments2, null);
			} else {
				// we did not find a parent node with the specified name. It may be an ordinary variable
				OrdinaryVariable ov = this.node.getMFrag().getOrdinaryVariableByName(conditionantName2);
				// If we did not find either one (node or OV), its an error!		
				if (ov == null) {
					try{
						expected(IDENTIFIER_LABEL);
					} catch (TableFunctionMalformedException e) {
						throw new InvalidConditionantException(getNode().toString(),e);
					}
				}
				if (ov == null || ov.getValueType() == null) {
					throw new InvalidConditionantException("OV '" + ov + "' has no associated value.");
				}
				// again, the right-hand side of "=" is never in a format like OV=value, so use null as the value of this OV
				header2 = new TempTableHeaderOV(ov, null);
			}
		}
		
		
		// store headers as conditions declared inside a boolean expression.
		// This record is used later in order to fill the headers with current parent's values (i.e. states of parents in the header of current column in CPT)
		this.currentHeader.addParent(header1);	
		if (header2 != null) {
			// only add the right-side of "=" if it was created.
			// the right side is created only if the right-side is a variable (not a single value)
			this.currentHeader.addParent(header2);	
		}
		
		if (isConditionantName2SingleValue) {
			return header1;
		} else {
			return new TempTableHeaderVariableEqualsVariable(header1,header2);
		}
	}
	
	/**
	 * @param nodesToConsider : only these nodes will be considered
	 * @param parentOV : nodes with OV as the argument at a given index will be retrieved. 
	 * If null, then this method will return an empty list.
	 * @param parentOVIndex : argument (OV) at this index will be checked. 
	 * If negative, then any index will be considered.
	 * @return non-null collection of all nodes having parentOV at the position parentOVIndex.
	 */
	protected Collection<MultiEntityNode> getNodesByOV(Collection<MultiEntityNode> nodesToConsider, OrdinaryVariable parentOV, int parentOVIndex) {
		
		// initial assertion
		if (nodesToConsider == null
				|| parentOV == null) {
			return Collections.emptyList();
		}
		
		Collection<MultiEntityNode> ret = new ArrayList<>();
		
		for (MultiEntityNode multiEntityNode : nodesToConsider) {
			try {
				if (parentOVIndex < 0) {
					// if parentOVIndex is negative, then we shall consider all indexes
					if (multiEntityNode.getOrdinaryVariablesInArgument().contains(parentOV)) {
						ret.add(multiEntityNode);
					}
				} else if (multiEntityNode.getOrdinaryVariablesInArgument().get(parentOVIndex).equals(parentOV)) { 
					// only consider this index
					ret.add(multiEntityNode);
				}
			} catch (RuntimeException e) {
				// ignore errors at this method, because they are irrelevant for the purpose of this method
				Debug.println(getClass(), "Ignoring an irrelevant exception in getNodesByOV", e);
			}
		}
		
		return ret;
	}
	
	/**
	 * arguments ::= ident[["."|","]ident]*
	 * @param parentName : name of the node (usually a parent of {@link #getNode()}) specified in {@link #bFactor()}.
	 * Consistency of this name will not be checked here, because such check is a responsibility 
	 * of {@link #isValidConditionant(MultiEntityBayesianNetwork, ResidentNode, String)}
	 * @return : ordinary variables representing the arguments
	 * @throws TableFunctionMalformedException  this is thrown by {@link #expected(String)}
	 * @throws InvalidConditionantException   if ident is invalid (because it's not an OV or the OV is never used by any parent).
	 */
	protected List<OrdinaryVariable> arguments(String parentName) throws TableFunctionMalformedException, InvalidConditionantException {
		
		// this is the value to return
		List<OrdinaryVariable> ret = new ArrayList<>();
		
		// extract all parents that will be checked for arguments
		Collection<MultiEntityNode> parentsToConsider = new ArrayList<>();
		// we need to look for resident nodes and input nodes separately, due to restriction of implementation
		// TODO create common methods in MultiEntityNode
		for (ResidentNode parent : this.getNode().getResidentNodeFatherList()) {
			if (parent == null || parent.getName() == null) {
				continue;
			}
			if (this.residentNameEquals(parent.getName(), parentName)) {
				parentsToConsider.add(parent);
			}
		}
		// similarly, look for input nodes
		for (InputNode parent : this.getNode().getParentInputNodesList()) {
			if (parent == null || parent.getResidentNodePointer() == null) {
				continue;
			}
			// extract the resident node being pointed by the input node
			ResidentNodePointer residentNodePointer = parent.getResidentNodePointer();
			if (residentNodePointer.getResidentNode() == null || residentNodePointer.getResidentNode().getName() == null) {
				continue;
			}
			if (this.residentNameEquals(residentNodePointer.getResidentNode().getName(), parentName)) {
				parentsToConsider.add(parent);
			}
		}
		
		// scan for the ident
		// in the next for-clause, the test for condition "index < text.length" (to end loop) is never executed, because of breaks and continues
		// argIndex represents the index of parent node's argument.
		// If parent node is Parent(x,y,z), then argIndex == 0 points to x, argIndex == 2 points to y, and argIndex == 2 points to z  
		int argIndex = 0;	// this will be pointing to last argument after exitting the for-loop
		for (; index < text.length; argIndex++) { 
			
			scan();	
			
			if (token == 'x') {
				// found an identifier. Check if it is a valid OV
				OrdinaryVariable ov = this.getNode().getMFrag().getOrdinaryVariableByName(this.noCaseChangeValue);
				if (ov == null) {
					// build message to display. It's something like 
					// "Parent( _ , _ , "x" , ... ) is an invalid condition"
					StringBuilder message = new StringBuilder(parentName);
					message.append("( ");
					for (int i = 0; i < argIndex; i++) {
						message.append("_ , ");
					}
					message.append("\"");
					message.append(this.noCaseChangeValue);
					message.append("\" , ... )");
					throw new InvalidConditionantException(message.toString());
				}
				
				// check if there are parents with such OV at current argument index.
				// also update parentsToConsider, because in next iteration we don't need to consider parents with no such OV at current index
				parentsToConsider = this.getNodesByOV(parentsToConsider, ov, argIndex);
				if (parentsToConsider.isEmpty()) {
					// build message to display. It's something like
					// "Parent( _ , _ , "x" , ... ) is an invalid conditionant"
					StringBuilder message = new StringBuilder(parentName);
					message.append("( ");
					for (int i = 0; i < argIndex; i++) {
						message.append("_ , ");
					}
					message.append("\"");
					message.append(this.noCaseChangeValue);
					message.append("\" , ... )");
					throw new InvalidConditionantException(message.toString());
				}
				
				ret.add(ov);
			} else {
				expected(IDENTIFIER_LABEL);
			}	
			
			// search for ["." ident]* loop
			if (this.look == '.' || this.look == ',') {
				this.nextChar();
			} else {
				break;
			}
		}
		
		// make sure all the arguments were considered
		for (MultiEntityNode multiEntityNode : parentsToConsider) {
			// argIndex will be pointing to last argument
			if (argIndex < multiEntityNode.getOrdinaryVariablesInArgument().size() - 1) {
				// The declaration in LPD had less arguments
				// than the actual number of arguments in the node...
				// We shall build message to display. It's something like
				// "Parent( _ , _ , ... is an invalid condition"
				StringBuilder message = new StringBuilder(parentName);
				message.append("( ");
				for (int i = 0; i < argIndex; i++) {
					message.append("_ , ");
				}
				message.append(" ... ");
				throw new InvalidConditionantException(message.toString());
			}
		}
		
		skipWhite();
		return ret;
	}

	/**
	 * Compares two resident nodes (or built-in RVs) by their names. It uses
	 * {@link #residentNameEquals(String, String)} to ignore case and MFrag scope
	 * prefix.
	 * 
	 * @param nodeOrBuiltInRV1 : expected to be a {@link INode} or {@link BuiltInRV}
	 * @param nodeOrBuiltInRV2
	 * 
	 * @return true if the nodes are equivalent by name (ignoring case and scope
	 *         prefix). False otherwise.
	 * 
	 * @see SaverPrOwlIO.SCOPE_SEPARATOR
	 */
	private boolean residentOrBuiltInRVEquals(Object nodeOrBuiltInRV1, Object nodeOrBuiltInRV2) {
		// Compare their names, but ignore case and scope prefix.
		return this.residentNameEquals(this.extractNodeOrBuiltInRVName(nodeOrBuiltInRV1),
				this.extractNodeOrBuiltInRVName(nodeOrBuiltInRV2));
	}

	/**
	 * @param nodeOrBuiltInRV : expected to be an instance of {@link BuiltInRV} or
	 *                        {@link INode}
	 * 
	 * @return ((BuiltInRV) nodeOrBuiltInRV).getName() or
	 *         ((INode)nodeOrBuiltInRV).getName() or nodeOrBuiltInRV.toString().
	 *         Empty string if nodeOrBuiltInRV was null.
	 */
	private String extractNodeOrBuiltInRVName(Object nodeOrBuiltInRV) {

		// consider null equivalent to empty string
		if (nodeOrBuiltInRV == null) {
			return "";
		}

		// return nodeOrBuiltInRV.toString() by default
		String ret = nodeOrBuiltInRV.toString();

		// just check its type
		if (nodeOrBuiltInRV instanceof BuiltInRV) {
			ret = ((BuiltInRV) nodeOrBuiltInRV).getName();
		} else if (nodeOrBuiltInRV instanceof INode) {
			ret = ((INode) nodeOrBuiltInRV).getName();
		}

		return ret;
	}

	/**
	 * Make sure names of resident nodes are equal, ignoring case and MFrag
	 * prefix/scope.
	 * 
	 * @param name1
	 * @param name2
	 * 
	 * @return true if the names are compatible (ignoring case and prefix/scope).
	 * 
	 * @see #removeMFragScopePrefix(String)
	 * @see SaverPrOwlIO.SCOPE_SEPARATOR
	 */
	protected boolean residentNameEquals(String name1, String name2) {
		// remove scope prefixes
		return this.removeMFragScopePrefix(name1).equalsIgnoreCase(this.removeMFragScopePrefix(name2));
	}

	/** {@link SaverPrOwlIO#SCOPE_SEPARATOR} as a literal pattern, compiled once. */
	private static final Pattern SCOPE_SEPARATOR_PATTERN = Pattern.compile(Pattern.quote(SaverPrOwlIO.SCOPE_SEPARATOR));

	/**
	 * Remove MFrag name prefix from a name of a resident node.
	 * 
	 * @param name : name to remove prefix.
	 * 
	 * @return the name with the MFrag scope prefix removed. Empty if name was null.
	 *         It will return the unchanged name if
	 *         {@link SaverPrOwlIO#SCOPE_SEPARATOR} is not present.
	 * 
	 * @see SaverPrOwlIO.SCOPE_SEPARATOR
	 */
	protected String removeMFragScopePrefix(String name) {
		if (name == null) {
			return "";
		}
		name = name.trim();
		if (name.indexOf(SaverPrOwlIO.SCOPE_SEPARATOR) < 0) {
			// no prefix (the usual case): the same answer as the split below, without compiling a pattern on every call.
			// This method runs for every header cell of every table, and the split was 22% of the time of a query (#2617).
			return name;
		}
		
		String[] split = SCOPE_SEPARATOR_PATTERN.split(name);

		// get the last non-empty string after the scope separator...
		for (int i = split.length - 1; i >= 0; i--) {
			String current = split[i].trim();
			if (!current.isEmpty()) {
				return current;
			}
		}
		return name;
	}

	/**
	 * @deprecated use {@link #elseStatement(INestedIfElseClauseContainer)} instead.
	 */
	@Deprecated
	protected void else_statement(INestedIfElseClauseContainer upperIf)
			throws NoDefaultDistributionDeclaredException, InvalidConditionantException, SomeStateUndeclaredException,
			InvalidProbabilityRangeException, TableFunctionMalformedException {
		this.elseStatement(upperIf);
	}

	/**
	 * else_statement ::= statement | if_statement
	 * 
	 * @param upperIf: if this if clause is an inner if, the upper if-clause should
	 *                 be referenced by this parameter. If this is a temporary
	 *                 table, this if-clause is the upper-most if-clause within CPT
	 *                 pseudocode. If it is null, it will assume tempTable is the
	 *                 upper container
	 */
	protected void elseStatement(INestedIfElseClauseContainer upperIf)
			throws NoDefaultDistributionDeclaredException, InvalidConditionantException, SomeStateUndeclaredException,
			InvalidProbabilityRangeException, TableFunctionMalformedException {

		if (look == '[') {
			// header ::= there are no known parents yet, is ANY and is default.
			this.currentHeader = new TempTableHeaderCell(null, true, true, this.ssbnnode);

			// register it to the upper container
			// (might be another clause or the temporary table)
			if (upperIf == null) {
				// No upper container identified. Let's assume to be the upper-most container
				// (the temporary table)
				this.tempTable.addNestedClause(this.currentHeader);
			} else {
				upperIf.addNestedClause(this.currentHeader);
			}

			// if there are nested if/else clauses, their upper container should be the
			// currently evaluated else clause (currentHeader)
			this.statement(this.currentHeader);
		} else {
			// we dont have to create new header here because ifStatement would do so.
			// the if statement without "[" is on the same level of currently evaluated else
			// clause, so, pass upperIf as upper container
			ifStatement(upperIf);
		}

	}

	/**
	 * statement ::= "[" assignment_or_if "]"
	 * 
	 * @param upperIf: the upper if-clause or the tempTable (upper-most container).
	 *                 Since assignment_or_if might start a nested if/else-clause,
	 *                 this parameter helps us keep track where the new
	 *                 if/else-clause is contained.
	 */
	protected void statement(INestedIfElseClauseContainer upperIf)
			throws NoDefaultDistributionDeclaredException, InvalidConditionantException, SomeStateUndeclaredException,
			InvalidProbabilityRangeException, TableFunctionMalformedException {
		if (look == '[') {

			upperIf.setScriptBeginIndex(this.index - 1);

			match('[');

			assignmentOrIf(upperIf);

			match(']');

			if (this.index < text.length) {
				upperIf.setScriptEndIndex(this.index
						// if there is an else clause next,
						// do not count the index of the "else" keyword
						-1);
			} else {
				upperIf.setScriptEndIndex(this.index);
			}

		} else {
			this.expected("[");
		}
	}

	/**
	 * assignment_or_if ::= assignment [ "," if_statement] | if_statement
	 * 
	 * @param upperIf: the upper if-clause or the tempTable (upper-most container).
	 *                 Since assignment_or_if might start a nested if/else-clause,
	 *                 this parameter helps us keep track where the new
	 *                 if/else-clause is contained.
	 *
	 * @throws InvalidProbabilityRangeException
	 * @throws TableFunctionMalformedException
	 * @throws SomeStateUndeclaredException
	 * @throws NoDefaultDistributionDeclaredException : if-clause may throw this
	 * @throws InvalidConditionantException           : if-clause may throw this
	 */
	protected void assignmentOrIf(INestedIfElseClauseContainer upperIf)
			throws InvalidProbabilityRangeException, TableFunctionMalformedException, SomeStateUndeclaredException,
			NoDefaultDistributionDeclaredException, InvalidConditionantException {

		try {
			if (this.tokenLookAhead() == this.kwcode[this.lookup("IF")]) {
				// this is an if-clause
				this.ifStatement(upperIf);
				// an if-clause doesnt have do return something...
			} else {
				// since it is an assignment, we should check probability consistency as well
				
				// Consistency check C09
				// Structures that allow us to Verify if all states has probability declared
				List<Entity> declaredStates = new ArrayList<>();
				List<Entity> possibleStates = null;			
				if (this.node != null) {
					possibleStates = this.node.getPossibleValueListIncludingEntityInstances();
				}
				
				this.assignment(declaredStates, possibleStates);
				

				if (this.look == this.kwcode[this.lookup("IF")]) {
					
					// this is an if-clause after user-defined variable declaration
					this.ifStatement(upperIf);
					
				} else {
					// After the assignment, if there are undeclared states, distribute the remaining probability uniformly.
					// obtain undeclared states = possibleStates - declaredStates
					Collection<Entity> undeclaredStates = new HashSet<>(possibleStates);
					undeclaredStates.removeAll(declaredStates);
					if (!undeclaredStates.isEmpty()) {
						// get the current (without the undeclared states) sum of probabilities
						float sumOfDeclaredProb = currentHeader.getProbCellSum();
						
						// distribute the remaining probability (1-sumOfDeclaredProb) uniformly across the non-declared states
						float probOfUndeclaredState = (1f-sumOfDeclaredProb)/undeclaredStates.size();
						if (!isToNormalize() || (sumOfDeclaredProb >= 1)) {
							// if we don't need to normalize, then simply set all undeclared states to zero
							probOfUndeclaredState = 0f;
						}
						for (Entity entity : undeclaredStates) {
							if (entity != null) {
								// distribute the remaining probability (1-retValue) uniformly across the non-declared states, but substitute NaN with 0
								if (this.getSSBNNode() != null) {
									// use a special type of cell which will recalculate the probability each time getProbabiity is called, by uniformly distributing 1-(probability of declared states)
									this.currentHeader.addCell(new TempTableProbabilityCell(entity, new UniformComplementProbabilityValue(this.currentHeader, entity)));
								} else {
									this.currentHeader.addCell(new TempTableProbabilityCell(entity, new SimpleProbabilityValue(Float.isNaN(probOfUndeclaredState)?0f:probOfUndeclaredState )));
								}
							}
						}
					}
					// Note: we're already filling all undeclared states automatically
					
					// Consistency check C09
					// Verify if sum of all declared states' probability is 1

					// runtime probability bound check (on SSBN generation time)
					if (isToNormalize()
							// check if normalization of probabilities smaller than 1 worked
							&& this.currentHeader.getProbCellSum() < 0.99995
							&& !Float.isNaN(this.currentHeader.getProbCellSum())) {
						throw new InvalidProbabilityRangeException(getNode().toString());
					}
				}
			}
		} catch (ArrayIndexOutOfBoundsException e) {
			/*
			 * Catching ArrayIndexOutOfBoundsException means that the keyword "IF" was not
			 * found in the list of static keywords. It's probably an implementation error.
			 */
			throw new UnsupportedOperationException(resource.getString("FatalError"), e);
		}
		
		// any other exception should be thrown to caller
		
	}
	
	/**
	 * assignment ::= ident "=" expression [ "," assignment ]*
	 * 
	 * declaredStates, possibleStates are used to verify if every single possible state for
	 * RV has its probability declared.
	 * @param declaredStates: states actually declared within this clause. It is used afterwards in order to check
	 * if all states have probability declared.
	 * @param possibleStates: list of all possible states a node (hosting the pseudocode) may have.
	 * It is compared to declaredStates in order to ensure declardStates is a sublist of possibleStates.
	 * returns the sum of all declared states' probability after this assignment recursion phase
	 * 
	 */
	protected IExpressionValue assignment(List<Entity> declaredStates, List<Entity> possibleStates) 
					throws InvalidProbabilityRangeException, 
						   TableFunctionMalformedException,
						   SomeStateUndeclaredException{
		
		// prepare a representation of a cell inside the temporary table
		TempTableProbabilityCell currentCell = new TempTableProbabilityCell(null, null);
		
		// SCAN FOR IDENTIFIER
		scan();
		String userDefinedVariableName = null;	// this will become non-null if there is an unknown state declared (unknown states will become user-defined variables)
		if (token == 'x') {
			if (this.node != null) {
				// Consistency check C09
				// Remember declared states, so we can check later if all states was declared
				Entity possibleValue = null;
				int possibleValueIndex = this.node.getPossibleValueIndex(this.noCaseChangeValue);
				if (possibleValueIndex < 0) {
					// unknown states will be considered as a new variable that user has declared
					userDefinedVariableName = this.noCaseChangeValue;
				} else {
					try {
						possibleValue = possibleStates.get(possibleValueIndex);
					} catch (Exception e) {
						throw new TableFunctionMalformedException(this.node.toString(), e);
					}
					if (possibleValue == null) {
						throw new TableFunctionMalformedException(getNode().toString());
					}
					declaredStates.add(possibleValue);
					currentCell.setPossibleValue(possibleValue);
				}
			}
			
		} else {
			expected(IDENTIFIER_LABEL);
		}

		// LOOK FOR = OPERATOR
		match('=');

		// consistency check C09
		// ret verifies the sum of all declared states' probability (must be 1)
		// boolean hasUnknownValue shows if some ret was negative or NaN.
		IExpressionValue ret = expression();	
		if (ret == null) {
			throw new TableFunctionMalformedException(getResource().getString("NonDeclaredVarStateAssignment"));
		}
		float retValue = 0;	// initialize with a value which will not impact consistency check (the one that checks if sum is 1)
		if (userDefinedVariableName == null) {
			// this is a state of current node, so store the probability in order to calculate consistency later
			if (!ret.isNumeric()) {
				// state of nodes must be probabilities (numbers)
				throw new TableFunctionMalformedException(getResource().getString("NonNumericProbAssignment"));
			}
			try {
				retValue = Float.parseFloat(ret.getValue());
			} catch (NumberFormatException e) {
				retValue = Float.NaN;
			}
		} else {
			// this is a user-defined value
			// store it in the scope of current if-clause
			this.currentHeader.addUserDefinedVariable(userDefinedVariableName, ret);
		}
		boolean hasUnknownValue = Float.isNaN(retValue);
		
		// add cell to header
		currentCell.setProbability(ret);
		if (currentCell.getPossibleValue() != null && currentCell.getPossibleValue() != null) {
			this.currentHeader.addCell(currentCell);
		}

		// consistency check C09
		// a single state shall never have negative prob 
		if ( isToNormalize()
				&& (retValue < 0.0
//						|| (1.0 < retValue)
						)) {
			throw new InvalidProbabilityRangeException(getNode().toString());
		}
		
		// LOOK FOR , (OPTIONAL)
		if (look == ',') {
			match(',');
			if (look != this.kwcode[this.lookup("IF")]) {
				IExpressionValue temp = assignment(declaredStates, possibleStates);
				float tempValue = Float.NaN;
				try {
					tempValue = Float.parseFloat(temp.getValue());
				} catch (NumberFormatException e) {
					tempValue = Float.NaN;
				}
				hasUnknownValue = hasUnknownValue || (Float.isNaN(tempValue));
				if (hasUnknownValue) {
					retValue = Float.NaN;
				} else {
					retValue += tempValue;
				}
			} else {
				// this is an if-clause after assignment.
				// we should finish assignment (assignments in same block of if-clauses must be always before the if clause)
				// if assignment and if-clause happens in same block, assingments must be only for user-defined variables
				if (!currentHeader.getCellList().isEmpty()) {
					// user-defined variables are not added to cellList. Assignments to states of variables are added to cell list.
					// if this is not empty, then there were assignments to states of variables, so this is invalid.
					throw new SomeStateUndeclaredException(getResource().getString("NonUserDefinedVariablesFoundBeforeIfClause"));
				}
				// let the upper clause actually handle the if=clause
			}
		}
		
		if (isToNormalize() && (retValue < 0)) {
			throw new InvalidProbabilityRangeException(getNode().toString());
		}
		return new SimpleProbabilityValue(retValue);
	}

	/**
	 * expression ::= term [ addop term ]*
	 * Any number of + and - (#2012), left to right: {@code a - b - c} is {@code (a - b) - c}.
	 * returns the probability declared with this grammar category.
	 * 	NAN if undefined or unknown.
	 */
	protected IExpressionValue expression()
			throws TableFunctionMalformedException, InvalidProbabilityRangeException, SomeStateUndeclaredException {

		// temp table already created by upper caller
		int leftAt = mark();
		IExpressionValue left = term();
		// LOOK FOR +/- (OPTIONAL, ANY NUMBER OF THEM)
		while (look == '+' || look == '-') {
			char operator = look;
			match(operator);
			int rightAt = mark();
			left = operation(operator, left, leftAt, term(), rightAt);
		}
		return left;
	}

	/**
	 * term ::= signed_factor [ mulop signed_factor ]*
	 * Any number of * and / (#2012), left to right: {@code a / b / c} is {@code (a / b) / c}, and they bind tighter than +
	 * and - because {@link #expression()} reads its operands with this method.
	 * returns the probability declared with this grammar category. NAN if undefined or unknown.
	 */
	protected IExpressionValue term()
			throws TableFunctionMalformedException, InvalidProbabilityRangeException, SomeStateUndeclaredException {

		int leftAt = mark();
		IExpressionValue left = signedFactor();
		// LOOK FOR * OR / (OPTIONAL, ANY NUMBER OF THEM)
		while (look == '*' || look == '/') {
			char operator = look;
			match(operator);
			int rightAt = mark();
			left = operation(operator, left, leftAt, signedFactor(), rightAt);
		}
		return left;
	}

	/**
	 * Builds one binary operation of an expression (#2012).
	 *
	 * <p>An operand that is a fixed number is folded to that number, as before. Before #2012 an operation whose operand had no
	 * numeric value yet was dropped without a word (the left operand was returned alone); now the operation is always kept, and
	 * is evaluated when the table is filled. An operand that can never be a number (a quoted string, or a name that is neither
	 * a state nor a user-defined variable declared before) is an error that gives its line and column.</p>
	 *
	 * @param operator one of + - * /
	 * @param left     the left operand
	 * @param leftAt   where the left operand starts ({@link #mark()}), for the error message
	 * @param right    the right operand
	 * @param rightAt  where the right operand starts ({@link #mark()}), for the error message
	 * @return the operation
	 * @throws TableFunctionMalformedException if an operand can never be a number
	 */
	protected IExpressionValue operation(char operator, IExpressionValue left, int leftAt, IExpressionValue right, int rightAt)
			throws TableFunctionMalformedException, InvalidProbabilityRangeException {
		requireNumber(operator, left, leftAt);
		requireNumber(operator, right, rightAt);
		left = folded(left);
		right = folded(right);
		switch (operator) {
		case '+':
			return new AddOperationProbabilityValue(left, right);
		case '-':
			return new SubtractOperationProbabilityValue(left, right);
		case '*':
			return new MultiplyOperationProbabilityValue(left, right);
		default:
			return new DivideOperationProbabilityValue(left, right);
		}
	}

	/** @return a fixed operand as its number (the old "cut the subtree if it is a known value"), else the operand itself */
	private IExpressionValue folded(IExpressionValue operand) throws InvalidProbabilityRangeException {
		if (!operand.isFixedValue()) {
			return operand;
		}
		try {
			return new SimpleProbabilityValue(Float.parseFloat(operand.getValue()));
		} catch (NumberFormatException e) {
			return operand;
		}
	}

	/**
	 * Fails when an operand of an arithmetic operator can never be a number (#2012): a name that is not declared before (the
	 * parser gives null for it) or a quoted string.
	 *
	 * @param operator the operator, for the message
	 * @param operand  the operand
	 * @param at       where the operand starts ({@link #mark()}), for the message
	 */
	private void requireNumber(char operator, IExpressionValue operand, int at) throws TableFunctionMalformedException {
		if (operand == null || operand instanceof SimpleStringValue) {
			throw new TableFunctionMalformedException(getNode() + " : " + MessageFormat.format(getResource().getString("NonNumericOperand"),
					"'" + operator + "'", positionOf(at)));
		}
	}

	/**
	 * signed_factor ::= [ addop ] factor
	 * returns the probability declared with this grammar category.
	 * 	NAN if undefined or unknown.
	 */
	protected IExpressionValue signedFactor() throws TableFunctionMalformedException,
													InvalidProbabilityRangeException,
													SomeStateUndeclaredException{

		boolean isMinus = false;
		int at = -1;
		
		// CHECK TO SEE IF THERE IS A -/+ UNARY SIGN
		if (isAddOp(look)) {
			
			if (this.isMinus(look)) {
				isMinus = true;
			}
			
			nextChar();
			skipWhite();
			at = mark();
		}
		if (isMinus) {
			IExpressionValue operand = factor();
			requireNumber('-', operand, at);	// -"x" or -undeclaredName: an error, not a null inside the operation (#2012)
			return new NegativeOperationProbabilityValue(operand);
		} else {
			return factor();
		}
	}

	/**
	 * factor ::= number | string | function | ( expression )
	 * returns the probability declared with this grammar category.
	 * 	NAN if undefined or unknown.
	 */
	protected IExpressionValue factor() throws TableFunctionMalformedException,
											  InvalidProbabilityRangeException,
											  SomeStateUndeclaredException{
		IExpressionValue ret = null;
		if (look == '(') {
			match('(');
			ret = expression();
			match(')');
		} else if (look == '"') {
			ret = this.getStr();
		} else if (isAlpha(look)) {
			ret = function();
		} else {
			ret =  getNum();
		}
		return ret;
	}

	/**
	 * String is anything between quotes
	 * @return instance of a {@link SimpleStringValue}
	 */
	protected IExpressionValue getStr()throws TableFunctionMalformedException {
		value = "";
		if (look != '"') {
			expected("String");
		}
		nextChar();
		while ((look != '"')) {
			if (index >= text.length) {
				break;
			}
			value += look;
			nextChar();
		}
		if (look != '"') {
			throw new TableFunctionMalformedException(getResource().getString("PrematureEndScript"));
		}
		
		noCaseChangeValue = value;	// this is "value" without case change
		value = value.toUpperCase();
		
		token = 'x';
		
		nextChar();
		skipWhite();

		// Debug.println("GetNum returned " + Float.parseFloat(value));
		return new SimpleStringValue(noCaseChangeValue);
	}
	
	/**
	 * ident ::= letter [ letter | digit ]*
	 * 
	 */
	protected void getName()throws TableFunctionMalformedException {
		//// Debug.println("RESETING VALUE FROM " + value);
		value = "";
		//// Debug.println("LOOKAHEAD IS " + look);
		if (!isAlpha(look))
			expected("Name");
		while (isAlphaNumeric(look)) {
			value += look;
			nextChar();
		}
		
		noCaseChangeValue = value;	// this is "value" without case change
		value = value.toUpperCase();

		token = 'x';
		//skipWhite();

		//// Debug.print(value + " ");
		
		
		
	}
	
	/**
	 * possibleVal ::= ident
	 * returns the probability declared with this grammar category.
	 * 	NAN if undefined or unknown.
	 */
	protected IExpressionValue possibleVal()throws TableFunctionMalformedException,
												  SomeStateUndeclaredException {

		this.getName();
		
		// Use a list to store already known states or identifiers to evaluate already known values... 
//		IExpressionValue ret = new SimpleProbabilityValue(Float.NaN);
		if (this.currentHeader != null) {
			// check if this is not a user-defined variable first;
			IExpressionValue userDefinedVariableValue = this.currentHeader.getUserDefinedVariable(noCaseChangeValue);
			if (userDefinedVariableValue != null) {
				return userDefinedVariableValue;
			}
			// check if this is not another state of current node
			for (TempTableProbabilityCell cell : this.currentHeader.getCellList()) {
				 if (cell.getPossibleValue().getName().equalsIgnoreCase(value) ) {
					 // Debug.println("\n => Variable value found: " + cell.getPossibleValue().getName());
					 return cell.getProbability();
					 
				 }
			}
		} else {
			// if null, it means it was called before an assignment
			throw new SomeStateUndeclaredException(getNode().toString());
		}
		


		// Debug.println("An undeclared possible value or a \"varsetname\" was used : " + value);
//		return ret;
		return null;
	}

	/**
	 * number ::= [digit]+
	 * returns the probability declared with this grammar category.
	 * 	NAN if undefined or unknown.
	 */
	protected IExpressionValue getNum() throws TableFunctionMalformedException {
		value = "";

		if (!((isNumeric(look)) || ((look == '.') && (value.indexOf('.') == -1))))
			expected("Number");

		while ((isNumeric(look))
				|| ((look == '.') && (value.indexOf('.') == -1))) {
			value += look;
			nextChar();
		}

		token = '#';
		skipWhite();

		// Debug.println("GetNum returned " + Float.parseFloat(value));
		return new SimpleProbabilityValue(Float.parseFloat(value));
	}
	
	/**
	 * Scan the text and skippes white space
	 * @throws TableFunctionMalformedException
	 */
	protected void scan() throws TableFunctionMalformedException {
			
		int kw;
		
		getName();
		skipWhite();
		kw = lookup(value);
		if (kw == -1)
			token = 'x';
		else
			token = kwcode[kw];
		// Debug.println("\n!!!Value = "  + value);
	}
	
	/**
	 * Scan the text but doesnt skip white spaces
	 * @throws TableFunctionMalformedException
	 */
	protected void scanNoSkip() throws TableFunctionMalformedException {
			
		int kw;
		
		getName();
		
		kw = lookup(value);
		if (kw == -1)
			token = 'x';
		else
			token = kwcode[kw];
		// Debug.println("\n!!!Value = "  + value);
	}
	
	/**
	 * Performs a scan and revert attributes (value, token, look, index, noCaseChangeValue)
	 * @return: token of the scanned element
	 */
	protected char tokenLookAhead () throws TableFunctionMalformedException {
		int originalIndex = this.index;
		char originalLook = this.look;
		String originalValue = new String(this.value);
		String originalNoCaseChangeValue = new String(this.noCaseChangeValue);
		char originalToken = this.token;
		char returnedToken = ' ';
		
		this.scan();
		
		returnedToken = this.token;	// this value will be the return value
		
		// revert global attributes
		this.index = originalIndex;
		this.look = originalLook;
		this.value = originalValue;
		this.noCaseChangeValue = originalNoCaseChangeValue;
		this.token = originalToken;
		
		return returnedToken;
		
	}

	/**
	 * Searches the kwlist for a String. Returns its index when found.
	 * @param s: a keyword to look for
	 * @return kwlist's index where the keyword resides. -1 if not found.
	 */
	protected int lookup(String s) {
		int i;

		for (i = 0; i < kwlist.length; i++) {
			if (kwlist[i].equalsIgnoreCase(s))
				return i;
		}

		return -1;
	}

	/**
	 *  reads the next input character (updates lookup character)
	 */
	protected void nextChar() {
		
//		if (index < text.length) {
//			look = text[index++];
//		} else {
//			look = ' ';
//		}
		look = (index < text.length)?(text[index++]):(' ');
	}

	protected void skipWhite() {
		while ((index < text.length) && (look == ' '))
			nextChar();
	}

	/**
	 * Turns each run of whitespace into one space, as {@code script.replaceAll("\\s+", " ")} does, and records where each
	 * character of the result was in the script as written ({@link #offsetInScript}), so that an error can name its line and
	 * column (#2012).
	 *
	 * @param script the script as written
	 * @return the script with each whitespace run turned into one space
	 */
	private char[] collapseWhitespace(String script) {
		StringBuilder out = new StringBuilder(script.length());
		int[] offsets = new int[script.length()];
		boolean inRun = false;
		for (int i = 0; i < script.length(); i++) {
			char c = script.charAt(i);
			// the characters of the regular expression \s
			boolean white = c == ' ' || c == '\t' || c == '\n' || c == '\u000B' || c == '\f' || c == '\r';
			if (white && inRun) {
				continue;
			}
			offsets[out.length()] = i;
			out.append(white ? ' ' : c);
			inRun = white;
		}
		this.offsetInScript = Arrays.copyOf(offsets, out.length());
		char[] collapsed = new char[out.length()];
		out.getChars(0, out.length(), collapsed, 0);
		return collapsed;
	}

	/** @return whether the whole script has been read: the lookahead is past its last character */
	private boolean atEndOfScript() {
		return text == null || text.length == 0 || (index >= text.length && look != text[text.length - 1]);
	}

	/**
	 * @return where the parser is, for an error message (#2012): "line L, column C" (both from 1) of the lookahead
	 *         character in the script as written, or "the end of the script"
	 */
	protected String currentPosition() {
		return positionOf(mark());
	}

	/**
	 * @return a cheap mark of where the parser is (the lookahead's index, or -1 at the end of the script), turned into a line
	 *         and column by {@link #positionOf(int)} only if an error needs it: counting lines on every operand would make
	 *         parsing quadratic in the script's length, and the SSBN parses each script once per node (#2012)
	 */
	private int mark() {
		return atEndOfScript() ? -1 : index;
	}

	/**
	 * @param mark a mark from {@link #mark()}
	 * @return "line L, column C" (both from 1) of the marked character in the script as written, or "the end of the script"
	 */
	private String positionOf(int mark) {
		if (mark < 0 || offsetInScript == null || scriptAsWritten == null || offsetInScript.length == 0) {
			return getResource().getString("EndOfScript");
		}
		int offset = offsetInScript[Math.max(0, Math.min(mark - 1, offsetInScript.length - 1))];
		int line = 1;
		int lineStart = 0;
		for (int i = 0; i < offset; i++) {
			if (scriptAsWritten.charAt(i) == '\n') {
				line++;
				lineStart = i + 1;
			}
		}
		return MessageFormat.format(getResource().getString("LineAndColumn"), String.valueOf(line),
				String.valueOf(offset - lineStart + 1));
	}

	/** @return the lookahead character in quotes, or "the end of the script", for an error message (#2012) */
	private String describeLookahead() {
		return atEndOfScript() ? getResource().getString("EndOfScript") : "'" + look + "'";
	}

	/**
	 * Fails because the script does not have the input the grammar needs here. The message names what was expected, the token
	 * found instead and its line and column (#2012), such as {@code ']' expected, but found '+' at line 1, column 22}.
	 *
	 * @param error the input that was expected
	 */
	protected void expected(String error) throws TableFunctionMalformedException {
		throw new TableFunctionMalformedException(getNode() + " : " + MessageFormat.format(getResource().getString("ExpectedButFound"),
				"'" + error + "'", describeLookahead(), currentPosition()));
	}

	/* Verifies if an input is an expected one */
	protected void match(char c) throws TableFunctionMalformedException {
		
		//Debug.println("Matching " + c + " ");
		if (look != c)
			expected("" + c);
		nextChar();
		skipWhite();
	}

	protected void matchString(String s) throws TableFunctionMalformedException {
		if (!value.equalsIgnoreCase(s))
			expected(s);
	}

	protected boolean isAlpha(final char c) {
//		if ((c >= 'a') && (c <= 'z'))
//			return true; // lowercase
//		if ((c >= 'A') && (c <= 'Z'))
//			return true; // uppercase
//		if (c == '_') {
//			return true; // underscore
//		}
		
		return ((c >= 'a') && (c <= 'z'))
					|| ((c >= 'A') && (c <= 'Z'))
					|| (c == '_');
	}

	protected boolean isAlphaNumeric(final char c) {
		if (isAlpha(c)) {
			return true; // uppercase
		} else	if (isNumeric(c)) {
			return true; // numeric
		}
		return false;
	}

	protected boolean isNumeric(final char c) {
		return (((c >= '0') && (c <= '9')));
	}

	/** identifies the + or - symbols */
	protected boolean isAddOp(char c) {
		return (c == '+' || c == '-');
	}
	
	/** identifies the "negative" simbol*/
	protected boolean isMinus(char c) {
		return c == '-';
	}

	
	/**
	 * @return Returns the node.
	 */
	public ResidentNode getNode() {
		if (this.ssbnnode != null) {
			this.node = this.ssbnnode.getResident();
		}
		return node;
	}

	/**
	 * Setting this to null or not setting at all makes
	 * Compiler not to check structural consistency (like node states or conditionants
	 * are real)
	 * @param node The node to set.
	 */
	public void setNode(ResidentNode node) {
		this.node = node;
//		if (this.node != null && this.node.getMFrag() != null) {
//			this.mebn = this.node.getMFrag().getMultiEntityBayesianNetwork();
//		}
	}
	
	/**
	 * Consistency check C09
	 * Conditionants must be parents referenced by this.node,
	 * or ordinary variables in the same MFrag
	 * @param node : this will be used in order to extract parents or MFrags from (in order to check if OV or node is within same MFrag).
	 * @param mebn : this will be used to extract nodes by name.
	 * @param conditionantName : name of node or ordinary variable to check consistency.
	 * @return if node or ordinary variable with name == conditionantName is a valid conditionant.
	 */
	protected boolean isValidConditionant(MultiEntityBayesianNetwork mebn, ResidentNode node, String conditionantName) {

		// fortunately, mebn.getNode(conditionantName) is case-sensitive already
		// (and LPD needs to be case-sensitive)
		Node conditionant = mebn.getNode(conditionantName);

		if (conditionant != null) {

			// Check if it's parent of current node
			if (node.getParents().contains(conditionant)) {
				return true;
			} else { // parent may be an input node
				ArrayList<Node> parents = node.getParents();
				for (int i = 0; i < parents.size(); i++) {
					if ((parents.get(i) instanceof InputNode)
							// ((InputNode) (parents.get(i))).getInputInstanceOf().equals(conditionant)
							&& this.residentOrBuiltInRVEquals(((InputNode) (parents.get(i))).getInputInstanceOf(), conditionant)) {
						return true;
					}
				}
			}

			// Check if it's a context node. Not necessary, because contexts are parents of
			// all residents
			// TODO verify if it isn't a redundant check, since context node might not be
			// parents of all resident nodes
			boolean hasContextParent = node.getMFrag().getContextNodeList().stream()
					.map(ContextNode::getFormulaTree).filter(Objects::nonNull)
					.filter(formula -> EnumSubType.NODE.equals(formula.getSubTypeNode()))
					.map(NodeFormulaTree::getNodeVariable).filter(ResidentNodePointer.class::isInstance)
					.map(ResidentNodePointer.class::cast)
					.anyMatch(pointer -> residentNameEquals(pointer.getResidentNode().getName(), conditionant.getName()));
			if (hasContextParent) {
				return true;
			}

			// OVs can be nodes
//			return false;	// this is a node, but not a parent
		}

		// conditionant may be an ordinary variable
		// fortunately, node.getMFrag().getOrdinaryVariableByName(conditionantName) is
		// case-sensitive already (and LPD needs to be case-sensitive)

		// return true if we found an OV.
		// Return false if we did not.
		return node.getMFrag().getOrdinaryVariableByName(conditionantName) != null;

	}
	
	/**
	 * Consistency check C09
	 * Conditionants must have a consistent possible value
	 * @return whether conditionantValue is a valid state for a conditionant with name conditionantName
	 */
	protected boolean isValidConditionantValue(MultiEntityBayesianNetwork mebn, ResidentNode node, String conditionantName, String conditionantValue) {
		Node conditionant = mebn.getNode(conditionantName);
		if (conditionant != null) {
			//// Debug.println("Conditionant node found: " + conditionant.getName());
			if ( conditionant instanceof IResidentNode) {
				// Debug.println("IS MULTIENTITYNODE");
				StateLink possibleValue = ((IResidentNode)conditionant).getPossibleValueByName(conditionantValue);
				if (possibleValue == null) {
					return false;
				}
				// we need to check name again, because ResidentNode#getPossibleValueByName is case-insensitive, and Compiler needs to be case sensitive.
				return  possibleValue.getState().getName().equals(conditionantValue);
			}
			// it was a node, but not a resident node...
			// OVs can be nodes
//			return false;
		}
		// Debug.println("Conditionant is not a resident node");
		
		// the name of the conditionant may be an OV
		OrdinaryVariable ov = node.getMFrag().getOrdinaryVariableByName(conditionantName);
		// fortunately, getOrdinaryVariableByName is case sensitive already
		if (ov == null || ov.getValueType() == null) {
			return false;
		}
		
		// extract the object entity related to this OV's type
		ObjectEntity objectEntity = mebn.getObjectEntityContainer().getObjectEntityByType(ov.getValueType());
		if (objectEntity == null) {
			return false;
		}
		
		// return true if there is an instance (for that OV) with the specified value. False otherwise
		ObjectEntityInstance ovInstance = objectEntity.getInstanceByName(conditionantValue);
		if (ovInstance == null) {
			return false;
		}
		// we need to check again, because objectEntity.getInstanceByName(conditionantValue) is case insensitive, but we need case sensitive
		return  ovInstance.getInstanceName().equals(conditionantValue);
		
	}
	
	
	/**
	 *  function ::= ident 
	 *   	| "CARDINALITY" "(" ident ")"
	 *   	| "CARDINALITY" "(" ")"
	 *    	| "MIN" "(" expression ( ";"|"," expression )+ ")"
	 *     	| "MAX" "(" expression ( ";"|"," expression )+ ")"
	 *     	| "UNIFORM" "(" ")"
	 *     	| external_function([expression [";"|"," expression]])
	 * @return numeric value expected for the function
	 * @throws TableFunctionMalformedException
	 */
	protected IExpressionValue function()throws TableFunctionMalformedException,
											   InvalidProbabilityRangeException,
											   SomeStateUndeclaredException{
		IExpressionValue ret = this.possibleVal();
		skipWhite();
		if (this.look == '(') {
			if (this.value.equalsIgnoreCase("CARDINALITY")) {
				return cardinality();
			} else if (this.value.equalsIgnoreCase("MIN") ) {
				return min();
			} else if (this.value.equalsIgnoreCase("MAX") ) {
				return max();
			} else if (this.value.equalsIgnoreCase("UNIFORM") ) {
				return uniform();
			} else {
				for (IUserDefinedFunctionBuilder functionBuilder : getUserFunctionPluginManager().getFunctionBuilders()) {
					if (this.value.equalsIgnoreCase(functionBuilder.getFunctionName())) {
						return external_function(functionBuilder);
					}
				}
				// if reached this point, we did not find function with specified name
				// Debug.println("UNKNOWN FUNCTION FOUND: " + this.value);
				throw new TableFunctionMalformedException(((getSSBNNode()!=null)?getSSBNNode():getNode()) + " : " + Compiler.getResource().getString("UnexpectedTokenFound")
						+ ": " + value);
			}
		}
		
		// Debug.println("Function returning " + ret);
		return ret;
	}
	
	
	/**
	 * external_function([expression [";"|"," expression]])
	 * @param functionBuilder : builder responsible for building an object representing this external function.
	 * @return a wrapper for functionBuilder which virtually convertes {@link IUserDefinedFunction} (built by {@link IUserDefinedFunctionBuilder})
	 * to a {@link IExpressionValue}.
	 * @throws TableFunctionMalformedException
	 * @throws SomeStateUndeclaredException 
	 * @throws InvalidProbabilityRangeException 
	 */
	protected IExpressionValue external_function(IUserDefinedFunctionBuilder functionBuilder) throws TableFunctionMalformedException, InvalidProbabilityRangeException, SomeStateUndeclaredException {
		
		// prepare arguments to pass to external function
		List<IExpressionValue> args = new ArrayList<Compiler.IExpressionValue>();
		
		match('(');
		if (look != ')') {	// check if argument was provided
			// add 1st argument
			args.add(this.expression());
			while (look == ';' || look == ',') {
				// add next arguments if they were provided (";" or "," separates arguments)
				nextChar();
				skipWhite();
				args.add(this.expression());
			}
		}
		match(')');
		
		if (!args.isEmpty()) {
			functionBuilder.setArguments(args);
		}
		
		return new ExternalFunctionProbabilityValue(functionBuilder);
		
	}
	
	/**
	 * Computes cardinality funcion's arguments and values
	 * @return
	 * @throws TableFunctionMalformedException
	 */
	protected IExpressionValue cardinality()throws TableFunctionMalformedException {
		IExpressionValue ret = null;
		match('(');
		
		skipWhite();
		String var = null;
		if (look != ')') {	// check if argument was provided
			var = this.varsetname();
			skipWhite();
		}
		
		// Debug.println("CARDINALITY'S ARGUMENT IS " + var);
		// TODO test if ret has returned NaN (guarantees "value" is a varsetname)?
		ret = new CardinalityProbabilityValue(this.currentHeader, var);
		match(')');
		return ret;
		
	}
	
	/**
	 * Computes min funcion's arguments and values
	 * @return
	 * @throws TableFunctionMalformedException
	 */
	protected IExpressionValue min()throws TableFunctionMalformedException,
										  InvalidProbabilityRangeException,
										  SomeStateUndeclaredException{
		return comparison(false);
	}
	
	/**
	 * Computes MAX funcion's arguments and values
	 * @return
	 * @throws TableFunctionMalformedException
	 */
	protected IExpressionValue max()throws TableFunctionMalformedException,
										  InvalidProbabilityRangeException,
										  SomeStateUndeclaredException{
		return comparison(true);
	}
	
	/**
	 * MIN or MAX of two or more arguments separated by ";" or "," (#2012; before, exactly two): the arguments are compared
	 * left to right, so {@code MIN(a; b; c)} is {@code MIN(MIN(a; b); c)}.
	 *
	 * @param isMax true for MAX, false for MIN
	 * @return the comparison
	 */
	private IExpressionValue comparison(boolean isMax) throws TableFunctionMalformedException, InvalidProbabilityRangeException,
			SomeStateUndeclaredException {
		match('(');
		IExpressionValue ret = this.expression();
		if (look != ';' && look != ',') {
			expected(";");
		}
		while (look == ';' || look == ',') {
			nextChar();
			skipWhite();
			ret = new ComparisionProbabilityValue(ret, this.expression(), isMax);
		}
		match(')');
		return ret;
	}

	/**
	 * Computes UNIFORM function
	 * @return
	 * @throws TableFunctionMalformedException
	 */
	protected IExpressionValue uniform()throws TableFunctionMalformedException,
	InvalidProbabilityRangeException,
	SomeStateUndeclaredException{
		
		// expect "()"
		match('(');
		match(')');
		
		// uniform value is 1/<number of states>
		float uniformValue = Float.NaN;
		try {
			if (getSSBNNode() != null) {
				uniformValue = 1f / getSSBNNode().getActualValues().size();
			}
			if (getNode() != null) {
				uniformValue = 1f / getNode().getPossibleValueListIncludingEntityInstances().size();
			}
		} catch (Exception e) {
			uniformValue = 1f;
		}
		
		return new SimpleProbabilityValue(uniformValue);
		
	}

	/**
	 * Use this method to determine where the error has occurred
	 * @return Returns the last read index.
	 */
	public int getIndex() {
		try {
			return (int)(index * ((float)this.originalTextLength / (float)this.text.length));
		} catch (Exception e) {
			// maybe there were a division by zero
			return index;
		}
	}

	/**
	 * @return the PotentialTable
	 */
	protected IProbabilityFunction getPotentialTable() {
		return cpt;
	}

	/**
	 * @param cpt the PotentialTable to set
	 */
	public void setPotentialTable(PotentialTable cpt) {
		this.cpt = cpt;
	}
	



	/**
	 * @return the ssbnnode
	 */
	public SSBNNode getSSBNNode() {
		return ssbnnode;
	}

	/**
	 * @param ssbnnode the ssbnnode to set
	 */
	public void setSSBNNode(SSBNNode ssbnnode) {
		this.ssbnnode = ssbnnode;
		if (this.ssbnnode != null) {
			this.setNode(this.ssbnnode.getResident());
		}
	}
	
	
	 
	
	// Some inner classes that might be useful for temporaly table creation (organize the table parsed from pseudocode)
	
	public interface IEmbeddedNodeUser {
		/**
		 * @return true if at least one (nested) if-clause is using an embedded node feature.
		 */
		public boolean hasEmbeddedNodeDeclaration();
	}
	
	/**
	 * Container of a if-else-clause
	 */
	public interface INestedIfElseClauseContainer extends IEmbeddedNodeUser {
		/**
		 * registers an if-clause (or else-clause) as an inner clause of this clause
		 * @param nestedClause
		 * @throws NullPointerException: if nestedClause is null
		 */
		public void addNestedClause(TempTableHeaderCell nestedClause);

		/**
		 * Looks for the first if/else clause (performing deep scan - searches every nested if/else clause
		 * as well) which the bExpression returns true.
		 * 
		 * @param valuesOnCPTColumn: a map which the key is a name of a parent node and
		 * the value is its current possible values to be evaluated.
		 * For example, if we want to evalueate an expression when for a node "Node(!ST0)" we
		 * have parents Parent1(!ST0,!Z0), Parent1(!ST0,!Z1), Parent2(!ST0,!T0), and Parent2(!ST0,!T0)
		 * with values True, False, Alpha, Beta  respectively, the map should be:
		 * 		entry0, (key:"Parent1", values: {True, False});
		 * 		entry1, (key:"Parent2", values: {Alpha, Beta});
		 * 
		 * @return: the first if/else clause which returned true.
		 */
		public TempTableHeaderCell getFirstTrueClause(Map<String, List<EntityAndArguments>> valuesOnCPTColumn) ;
		
		
		/**
		 * Tests if this container has no nested clauses.
		 * @return true if this if/else clause container has 0 nested elements
		 */
		public boolean isEmptyNestedClauses ();
		
		/**
		 * @return the clauses
		 */
		public List<TempTableHeaderCell> getNestedClauses();
		
		/**
		 * 
		 * @return the clause this object is contained within
		 */
		public INestedIfElseClauseContainer getUpperClause();
		
		
		/**
		 * sets the clause this object is contained within
		 * @param upper
		 */
		public void setUpperClause(INestedIfElseClauseContainer upper);
		
		
		/**
		 * Initializes the "isKnownValue" attributes of TempTableHeader objects
		 * by recursively calling this method for all nested causes.
		 * @param ssbnnode
		 * @see TempTableHeader
		 * @throws NullPointerException if ssbnnode is null
		 */
		public void cleanUpKnownValues(SSBNNode ssbnnode);
		

		/**
		 * Hierarchically searches for user-defined variables in scope.
		 * @param key : name of variable to look for
		 * @return : value of the variable
		 * @see #addUserDefinedVariable(String, IExpressionValue)
		 * @see #clearUserDefinedVariables()
		 */
		public IExpressionValue getUserDefinedVariable(String key);
		
		/**
		 *  Adds a new user-defined variable retrievable from {@link #getUserDefinedVariable(String)}
		 * @see #clearUserDefinedVariables()
		 */
		public void addUserDefinedVariable(String key, IExpressionValue value);
		
		/**
		 * Deletes all user variables that were included by {@link #addUserDefinedVariable(String, IExpressionValue)}.
		 * @see #getUserDefinedVariable(String)
		 */
		public void clearUserDefinedVariables();
		
		/**
		 * @return {@link #getUserDefinedVariable(String)} for this clause and all {@link #getNestedClauses()} recursively
		 * @param keepFirst : if true, then variables found first will be kept if
		 * variables with same name are found. If false, then variables found later will be used
		 * in case of duplicate names.
		 */
		public Map<String, IExpressionValue> getUserDefinedVariablesRecursively(boolean keepFirst);
		
		/**
		 * @return instance of resident node whose LPD script is being applied.
		 * (this can be used if we are compiling a script before generating SSBN)
		 * @see #getSSBNNode()
		 */
		public IResidentNode getResidentNode();
		
		/**
		 * @return : instance of SSBN node whose LPD script is being applied during SSBN generation.
		 * May return null if compiler is called before SSBN generation. If so, {@link #getResidentNode()}
		 * must be used.
		 */
		public SSBNNode getSSBNNode();

		/**
		 * @return index of {@link Compiler#text} where this statement begins.
		 * 
		 * @see Compiler#index
		 */
		public int getScriptBeginIndex();

		/**
		 * @param index of {@link Compiler#text} where this statement begins.
		 * 
		 * @see Compiler#index
		 */
		public void setScriptBeginIndex(int index);

		/**
		 * @return index of {@link Compiler#text} where this statement ends.
		 * 
		 * @see Compiler#index
		 */
		public int getScriptEndIndex();

		/**
		 * @param index of {@link Compiler#text} where this statement ends.
		 * 
		 * @see Compiler#index
		 */
		public void setScriptEndIndex(int index);
		
		public String toString();

	}
	
	/**
	 * This class represents the root of the if-else clause (i.e. this is outside all if clauses in the script).
	 * In other words, this represents the entire script itself.
	 * 
	 * <pre>
	 * This temporally represents a parsed CPT, to make potential table generation easier, like:
	 * 
	 * (TempTableHeaderCell)      (TempTableHeaderCell)      (TempTableHeaderCell)
	 *          |                          |                            |
	 * (TempTableProbabilityCell) (TempTableProbabilityCell) (TempTableProbabilityCell)
	 *          |                          |                            |
	 * (TempTableProbabilityCell) (TempTableProbabilityCell) (TempTableProbabilityCell)
	 *          |                          |                            |
	 * (TempTableProbabilityCell) (TempTableProbabilityCell) (TempTableProbabilityCell)
	 *          |                          |                            |
	 * (TempTableProbabilityCell) (TempTableProbabilityCell) (TempTableProbabilityCell)
	 * </pre>
	 * 
	 * Where TempTableHeaderCell contains the parent and its expected value in the
	 * table. TempTableProbabilityCell represents a possible value of THIS node and
	 * its occurrence probability.
	 * 
	 * @author Shou Matsumoto
	 */
	public class TempTable implements INestedIfElseClauseContainer{
		
		private List<TempTableHeaderCell> clauses = null;
		private Map<String, IExpressionValue> userDefinedVariables;
		
		private int scriptBeginIndex = -1;
		private int scriptEndIndex = -1;
		
		/**
		 * Represents the temporary CPT table (a list of if-else clauses)
		 */
		public TempTable() {
			super();
			this.clauses = new ArrayList<TempTableHeaderCell>();
		}

		/**
		 * @return true if at least one if-clause is using an embedded node feature.
		 * @see TempTableHeaderCell#hasEmbeddedNodeDeclaration()
		 */
		public boolean hasEmbeddedNodeDeclaration() {
			for (TempTableHeaderCell clause : getNestedClauses()) {
				if (clause.hasEmbeddedNodeDeclaration()) {
					// if we found at least one if-clause using an embedded node feature, then return true immediately
					return true;
				}
			}
			
			// at this point, no if-clause had embedded node.
			return false;
		}

		/* (non-Javadoc)
		 * @see unbbayes.prs.mebn.compiler.Compiler.INestedIfElseClauseContainer#addNestedClause(unbbayes.prs.mebn.compiler.Compiler.TempTableHeaderCell)
		 */
		public void addNestedClause(TempTableHeaderCell nestedClause) {
			this.clauses.add(nestedClause);
			nestedClause.setUpperClause(this);
		}
		
		
		
		/**
		 * @return the clauses
		 */
		public List<TempTableHeaderCell> getNestedClauses() {
			return clauses;
		}

		/**
		 * Tests if this table is empty
		 * @return true if this table has 0 elements
		 */
		public boolean isEmptyNestedClauses () {
			// clauses are asserted not to be null (because we do not have a setter for clauses)
			return (this.clauses.size() == 0);
		}
		
		/**
		 * Runs recursively until we get the default distribution of the nested if/else clause's tree
		 * @return: the default clause
		 */
		public TempTableHeaderCell getDefaultClause() {
			// clauses are asserted not to be null (because we do not have a setter for clauses)
			
			// assert clauses are not empty
			if (this.isEmptyNestedClauses()){
				return null;
			}				
			
			return this.getNestedClauses().get(this.getNestedClauses().size() - 1).getDefaultClause();
		}

		/* (non-Javadoc)
		 * @see unbbayes.prs.mebn.compiler.Compiler.INestedIfElseClauseContainer#getFirstTrueClause(java.util.Map)
		 */
		public TempTableHeaderCell getFirstTrueClause(
				Map<String, List<EntityAndArguments>> valuesOnCPTColumn) {
			
			// initial assertion
			if (this.isEmptyNestedClauses()) {
				// actually, this is an error, since at least a default distribution should be present
				return null;
			}
			
			for (TempTableHeaderCell clause : this.getNestedClauses()) {
				if (clause.evaluateBooleanExpressionTree(valuesOnCPTColumn)) {
					return clause.getFirstTrueClause(valuesOnCPTColumn);
				}
			}
			
			// no clause was found... This is an error, since at least the default distro should return true...
			return null;
		}

		/* (non-Javadoc)
		 * @see unbbayes.prs.mebn.compiler.Compiler.INestedIfElseClauseContainer#getUpperClause()
		 */
		public INestedIfElseClauseContainer getUpperClause() {
			// No  upper clause should exist to temporary table (the temporary table should be the upper-most)
			return null;
		}

		/* (non-Javadoc)
		 * @see unbbayes.prs.mebn.compiler.Compiler.INestedIfElseClauseContainer#setUpperClause(unbbayes.prs.mebn.compiler.Compiler.TempTableHeaderCell)
		 */
		public void setUpperClause(INestedIfElseClauseContainer upper) {
			// No  upper clause should exist to temporary table (the temporary table should be the upper-most)
			// do nothing
		}

		/* (non-Javadoc)
		 * @see unbbayes.prs.mebn.compiler.Compiler.INestedIfElseClauseContainer#cleanUpKnownValues(unbbayes.prs.mebn.ssbn.SSBNNode)
		 */
		public void cleanUpKnownValues(SSBNNode ssbnnode) {
			// no try-catch for NullPointerException should be necessary, since allways this.getNestedClauses != null
			for (TempTableHeaderCell clause : this.getNestedClauses()) {
				clause.cleanUpKnownValues(ssbnnode);
			}
		}
		
		/**
		 * @return the userDefinedVariables : mapping from user-defined variable names to its values.
		 */
		protected Map<String, IExpressionValue> getUserDefinedVariables() {
			if (userDefinedVariables == null) {
				userDefinedVariables = new HashMap<String, IExpressionValue>();
			}
			return userDefinedVariables;
		}
		/**
		 * @param userDefinedVariables : mapping from user-defined variable names to its values.
		 */
		protected void setUserDefinedVariables(Map<String, IExpressionValue> userDefinedVariables) {
			this.userDefinedVariables = userDefinedVariables;
		}
		

		/*
		 * (non-Javadoc)
		 * @see unbbayes.prs.mebn.compiler.Compiler.INestedIfElseClauseContainer#getUserDefinedVariable(java.lang.String)
		 */
		public IExpressionValue getUserDefinedVariable(String key) {
			// this is the top level, so return immediately
			return getUserDefinedVariables().get(key);
		}
		
		/**
		 *  Delegates to {@link #getUserDefinedVariables()} and {@link Map#put(Object, Object)}
		 */
		public void addUserDefinedVariable(String key, IExpressionValue value){
			getUserDefinedVariables().put(key, value);
		}
		
		/**
		 * Simply delegates to {@link #getUserDefinedVariables()} and {@link Map#clear()}
		 */
		public void clearUserDefinedVariables() {
			getUserDefinedVariables().clear();
		}

		public IResidentNode getResidentNode() { return Compiler.this.getNode(); }
		public SSBNNode getSSBNNode() { return Compiler.this.getSSBNNode(); }

		/*
		 * (non-Javadoc)
		 * @see unbbayes.prs.mebn.compiler.Compiler.INestedIfElseClauseContainer#getUserDefinedVariablesRecursively(boolean)
		 */
		public Map<String, IExpressionValue> getUserDefinedVariablesRecursively(boolean keepFirst) {
			Map<String, IExpressionValue> ret = new HashMap<String, Compiler.IExpressionValue>(getUserDefinedVariables());
			for (TempTableHeaderCell nested : getNestedClauses()) {
				Map<String, IExpressionValue> recursive = nested.getUserDefinedVariablesRecursively(keepFirst);
				if (keepFirst) {
					// do not overwrite existing entries
					for (Entry<String, IExpressionValue> entry : recursive.entrySet()) {
						if (!ret.containsKey(entry.getKey())) {
							ret.put(entry.getKey(), entry.getValue());
						}
					}
				} else {
					// overwrite all existing ones
					ret.putAll(recursive);
				}
			}
			return ret;
		}

		@Override
		public int getScriptBeginIndex() {
			return scriptBeginIndex;
		}

		@Override
		public void setScriptBeginIndex(int index) {
			scriptBeginIndex = index;
		}

		@Override
		public int getScriptEndIndex() {
			return scriptEndIndex;
		}

		@Override
		public void setScriptEndIndex(int index) {
			scriptEndIndex = index;
		}

		@Override
		public String toString() {
			try {
				// return the script from begin index to end index
				int beginIndex = getScriptBeginIndex();
				int endIndex = getScriptEndIndex();
				char[] script = getText();
				if (beginIndex >= 0 && endIndex >= beginIndex) {
					// do not exceed the length of the script
					if (endIndex > script.length) {
						endIndex = script.length;
					}
					return String.valueOf(script, beginIndex, endIndex - beginIndex);
				}
			} catch (Exception e) {
				Debug.println(getClass(),
						"Failed to extract script from index " + getScriptBeginIndex() + " to " + getScriptEndIndex(), e);
			}
			return super.toString();
		}
		
	}
	
	/**
	 * This class represents either an if-clause or an else-clause.
	 * If this is an else-clause, then {@link TempTableHeaderCell#isDefault()}
	 * is true (because it is the default block under current scope of if-then-else clause).
	 * @author Shou Matsumoto
	 */
	public class TempTableHeaderCell implements INestedIfElseClauseContainer {
		private ICompilerBooleanValue booleanExpressionTree = null; // core of the if statement
		private List<TempTableHeader> parents = null;	// this is also the leaf of boolean expression tree

		private String varsetname = "";
		
		private boolean isAny = true;
		private boolean isDefault = false;
		
		private List<TempTableProbabilityCell> cellList = null;
		
		private int validParentSetCount = 0;
		
		float leastCellValue = Float.NaN;
		
		SSBNNode currentSSBNNode = null;
		
		private List<TempTableHeaderCell> nestedIfs = null;
		
		private INestedIfElseClauseContainer upperContainer = null;
		
		private Map<String, IExpressionValue> userDefinedVariables;
		
		private int scriptBeginIndex = -1;
		private int scriptEndIndex = -1;
		
		/**
		 * Represents an entry for temporary table header (parents and their expected single values
		 * at that table entry/collumn).
		 * It can directly represent an if-clause (varsetname, any|all, bExpression, values, and nested ifs)
		 * Since an if-clause may be nested, it has a list of nested if-clauses
		 * @param parents: entries of an if-clause (list of (parent = value) pairs)
		 * @param isAny
		 * @param isDefault
		 */
		public TempTableHeaderCell (List<TempTableHeader> parents , boolean isAny, boolean isDefault, SSBNNode currentSSBNNode) {
			this.parents = parents;
			this.isAny = isAny;
			this.isDefault = isDefault;
			this.cellList = new ArrayList<TempTableProbabilityCell>();
			this.validParentSetCount = 0;
			this.currentSSBNNode = currentSSBNNode;
			this.nestedIfs = new ArrayList<TempTableHeaderCell>();
		}
		/**
		 * It Gets entries of boolean expression (a pair of Node and its expected value declared
		 * within a boolean expression inside a if clause)
		 * @return List of expected parents within if-clause
		 */		
		public List<TempTableHeader> getParents() {
			return parents;
		}


		/**
		 * counts how many parents set were returning true at that sentence (column) of boolean
		 * expression.
		 * @return the validParentSetCount
		 */
		public int getValidParentSetCount() {
			return validParentSetCount;
		}
		/**
		 * @param validParentSetCount the validParentSetCount to set
		 */
		public void setValidParentSetCount(int validParentSetCount) {
			this.validParentSetCount = validParentSetCount;
		}
		
		public void increaseValidParentSetCount() {
			this.validParentSetCount++;
		}
		
		public void setParents(List<TempTableHeader> parents) {
			this.parents = parents;
		}
		
		public void addParent(TempTableHeader parent) {
			this.parents.add(parent);
		}
		
		/**
		 * @return true if this header is declared as "any", false if "all".
		 */
		public boolean isAny() {
			return isAny;
		}
		/**
		 * @param isAny : true if this header is declared as "any", false if "all".
		 */
		public void setAny(boolean isAny) {
			this.isAny = isAny;
		}
		/**
		 * @return true if this header is declaring a default distro, false otherwise
		 */
		public boolean isDefault() {
			return isDefault;
		}
		/**
		 * @param isDefault : if this header is declaring a default distro, false otherwise
		 */
		public void setDefault(boolean isDefault) {
			this.isDefault = isDefault;
		}
		
		/**
		 * Checks if the argument is a correct parent set names (if parents of this node are
		 * declared within varsetname). E.g: if varsetname == "st.z", tests if parents has those
		 * OVs as their arguments.
		 * @param varsetname
		 * @return
		 */
		public boolean isParentSetName(String varsetname) {
			// remove undesired characters
			varsetname = varsetname.replaceAll("\\s","");
			// make sure ',' can also be used as separators
			varsetname = varsetname.replace(',', this.currentSSBNNode.getStrongOVSeparator().charAt(0));
			
			Collection<SSBNNode> parentSet = null;
			if (isExactMatchStrongOV()) {
				parentSet = this.currentSSBNNode.getParentSetByStrongOVWithWeakOVCheck(varsetname.split("\\" + this.currentSSBNNode.getStrongOVSeparator()));
			} else {
				// we just need to find at least one parent matching this ov
				parentSet = new ArrayList<SSBNNode>();
				for (String ovName : varsetname.split("\\" + this.currentSSBNNode.getStrongOVSeparator())) {
					parentSet = this.currentSSBNNode.getParentSetByStrongOV(false, ovName);
					if (!parentSet.isEmpty()) {
						return true;
					}
				}
			}
			return parentSet.size() > 0;
		}
		/**
		 * @return the varsetname
		 */
		public String getVarsetname() {
			return varsetname;
		}
		/**
		 * @param varsetname the varsetname to set
		 */
		public void setVarsetname(String varsetname) {
			this.varsetname = varsetname;
		}
		/**
		 * @return the cellList: possible values and its probability
		 */
		public List<TempTableProbabilityCell> getCellList() {
			return cellList;
		}
		/**
		 * @param cellList the cellList to set
		 */
		protected void setCellList(List<TempTableProbabilityCell> cellList) {
			this.cellList = cellList;
		}
		
		
		/**
		 * @return the nestedIfs
		 */
		public List<TempTableHeaderCell> getNestedClauses() {
			return nestedIfs;
		}
		/**
		 * @param nestedIfs the nestedIfs to set
		 */
		public void setNestedIfs(List<TempTableHeaderCell> nestedIfs) {
			this.nestedIfs = nestedIfs;
		}
		public void addCell(Entity possibleValue , IExpressionValue probability) {
			this.addCell(new TempTableProbabilityCell(possibleValue, probability));
		}
		
		public void addCell(TempTableProbabilityCell cell) {
			if (cell == null) {
				return;
			}
			float value = Float.NaN;
			try {
				value = cell.getProbabilityValue();
			} catch (InvalidProbabilityRangeException e) {
				// do nothing at now - it will be detected soon
			}
			// update the smallest declared probability value
			if (value > 0.0f) {
				if (Float.isNaN(this.leastCellValue) || (value < this.leastCellValue)) {
					this.leastCellValue = value;
				}
			}
			
			this.cellList.add(cell);
		}
		
		/**
		 * check if sum of all probability assignment is 1
		 * @return
		 */
		public boolean isSumEquals1() throws InvalidProbabilityRangeException {
//			if (!isToNormalize()) {
//				return true;	// just return a default value if we don't need normalization
//			}
			float value = this.getProbCellSum();
			// (this.leastCellValue/2) is the error margin
			if ( (value >= 1f - (this.leastCellValue/2f)) && (value <= 1f + (this.leastCellValue/2f)) ) {
				return true;
			} else {
				return false;
			}
		}
		
		/**
		 * check if sum of all probability assignment is 1
		 * @return the sum of all cell's probability
		 */
		public float getProbCellSum() throws InvalidProbabilityRangeException {
			float sum = Float.NaN;
			if (this.cellList == null) {
				return sum;
			}
			if (this.cellList.size() <= 0) {
				return sum;
			}
			sum = 0.0f;
			for (TempTableProbabilityCell cell : this.cellList) {
				sum = (float)sum + (float)cell.getProbabilityValue();
			}
			return sum;
		}
		/**
		 * @return the booleanExpressionTree
		 */
		public ICompilerBooleanValue getBooleanExpressionTree() {
			return booleanExpressionTree;
		}
		/**
		 * @param booleanExpressionTree the booleanExpressionTree to set
		 */
		public void setBooleanExpressionTree(ICompilerBooleanValue booleanExpressionTree) {
			this.booleanExpressionTree = booleanExpressionTree;
		}


		
		/**
		 * This method evaluates a boolean expression (ICompilerBooleanValue - in tree format).
		 * The leaf-values are evaluated using the param. 
		 * Note that this method can used to evaluate a collum of ProbabilisticTable
		 * (consider evaluating each given collumn of CPT is like evaluating every parents as findings
		 * at a given moment).
		 * A "default" header will allways return true
		 * @param valuesOnCPTColumn: a map which the key is a name of a parent node and
		 * the value is its current possible values to be evaluated.
		 * For example, if we want to evalueate an expression when for a node "Node(!ST0)" we
		 * have parents Parent1(!ST0,!Z0), Parent1(!ST0,!Z1), Parent2(!ST0,!T0), and Parent2(!ST0,!T0)
		 * with values True, False, Alpha, Beta  respectively, the map should be:
		 * 		entry0, (key:"Parent1", values: {True, False});
		 * 		entry1, (key:"Parent2", values: {Alpha, Beta});
		 * @return: if the map is as follows:
		 * 		entry0, (key:"Parent1", values: {True, False});
		 * 		entry1, (key:"Parent2", values: {Alpha, Beta});
		 * Then, the result would be:
		 * - if this object was once declared as "ANY" (isAny() == true):
		 * 			returns: evaluation(True,Alpha) || evaluation(True,Beta) || evaluation(False,Alpha) || evaluation(False,Beta)
		 * - if declared as "ALL" (isAny() == false):
		 * 			returns: evaluation(True,Alpha) && evaluation(True,Beta) && evaluation(False,Alpha) && evaluation(False,Beta)
		 */
		public boolean evaluateBooleanExpressionTree(Map<String, List<EntityAndArguments>> valuesOnCPTColumn) {
			
			// initial test
			if (this.isDefault()) {
				return true;
			}
			

			// reset cardinality counter
			this.setValidParentSetCount(0);
			
			List<TempTableHeader> parentsList = this.getParents();
			
			//	return is initialized with a boolean neutral value (on OR/ANY, its "false"; on AND/ALL, its "true")
			boolean ret = !this.isAny();	// this method will return this value
			
			// start evaluation. We should run through leafs again... TODO: optimize?
			
			// "pointer" 
			TempTableHeader pointer = null;
			
			// prepare leafs
			
			// run inside parent list (they are the declared condicionants within boolean expression),
			// which also are the leafs of that expression!
			for (TempTableHeader leaf : parentsList) {
				if (!leaf.isKnownValue()) {
					// if leaf is not set to be a constant value, then we should set it to 
					// evaluate a combination of entities
					leaf.setEvaluationList(valuesOnCPTColumn.get(removeMFragScopePrefix(leaf.getParent().getName())));
				}
			}
			
			//	evaluate (True,Alpha), (False,Alpha), (True,Beta), (False,Beta)...
			boolean hasMoreCombination = true;
			// expressionWasEvaluated checks if boolean header was once evaluated. If not, all condicionants were invalid (in that case, return false)
			boolean expressionWasEvaluated = false;
			// verdicts of isSameOVsameEntity on single states and pairs of states, valid until this evaluation ends (issue 2670)
			SameOVMemo sameOVMemo = obtainSameOVMemo();
			while (hasMoreCombination) {
				// TODO the test below might be dangerous in multithread application...?
				if (isSameOVsameEntity(sameOVMemo)) { // only evaluates same entities for same OVs
					if (this.isAny()) {	// if ANY, then OR 
						boolean evaluation = this.getBooleanExpressionTree().evaluate();
						ret = ret || evaluation;
						if (evaluation) {
							this.increaseValidParentSetCount();
							// we cant return immediately because we should count "cardinality"
						}
					} else {	// if ALL, then AND
						ret = ret && this.getBooleanExpressionTree().evaluate();
						if (ret == false) {
							return false;
						}
						this.increaseValidParentSetCount();
					}
					expressionWasEvaluated = true; // there was a valid header, so, the return value is valid
//				} else {
//					Debug.println(getClass(), "isSameOVsameEntity returned false for node " + getNode());
				}
				
				// update leaf's evaluation variables
				pointer = parentsList.get(0);
				if (pointer.hasNextEvaluation()) {
					pointer.getNextEvaluation();	// now the leaf will evalueate the next element of EvaluationList
				} else {
					int lastPos = 0;
					// if reached the end of this list, reset it and step foward the next list, and so on
					while ( !pointer.hasNextEvaluation() && (lastPos < parentsList.size())) {
						pointer.resetEvaluationList();
						if (lastPos == parentsList.size() - 1) {
							// if we just changed all the values through first to last, then no more changes are available
							hasMoreCombination = false;
							break;
						}
						lastPos++;	
						pointer = parentsList.get(lastPos);
						
					}
					if (hasMoreCombination) {
						if (parentsList.get(lastPos).hasNextEvaluation()) {
							parentsList.get(lastPos).getNextEvaluation(); //step to next evaluation
						}
					}
				}
			}	
			
			if (expressionWasEvaluated) {
				// since the expression was actually evaluated, ret would be the result of evaluation.
				return ret;
			}
			
			// if the boolean expression was never evaluated, ret is storing a default boolean neutral value.
			// We do not want that (since a neutral in "Any" is false and in "All" is true). If no expression was
			// actually evaluated, it means that the whole expression was invalid (it happens in meantimes like
			// when the "strong OV set" is not matching any parents) and a invalid expression should return false!
//			Debug.println("!!!No valid expression was evaluated by the compiler!!!");
//			Debug.println("   It happens when the parents expected by the pseudocode was never linked by the SSBN Algorithm");
//			Debug.println("   or all connected parents was not expected by the pseudocode (invalidated by the boolean expression)");
			return false;
		}
		
		/**
		 * The OV names declared in this if-clause's varsetname, as a set. Splitting the varsetname (a regular
		 * expression) and building the list were done on every call of {@link #isSameOVsameEntity()}, which the
		 * compiler calls once per combination of parent states (issue 2670); the set depends only on the varsetname and
		 * the separator, so it is built once and rebuilt only if either of them changes.
		 */
		private Set<String> varSetNamesCache = null;
		private String varSetNamesCacheKey = null;
		private Set<String> getVarSetNamesInCurrentIfClause() {
			String separator = getSSBNNode().getStrongOVSeparator();
			String key = separator + getVarsetname();
			if (varSetNamesCache == null || !key.equals(varSetNamesCacheKey)) {
				Set<String> names = new HashSet<String>();
				for (String ovName : getVarsetname().split("\\" + separator)) {
					names.add(ovName);
				}
				varSetNamesCache = names;
				varSetNamesCacheKey = key;
			}
			return varSetNamesCache;
		}

		/**
		 * tests if when an argument of a leaf is the same OV, then it should have
		 * the same value at a given moment.
		 * Tests also between this ssbnnode and the leaves.
		 * It returns exactly what {@link #isSameOVsameEntityReference()} returns, without repeating work (issue 2670):
		 * the set of OV names of the if-clause is not rebuilt on every call, and with a {@link SameOVMemo} the verdict on
		 * one state of a leaf, and on one pair of states of two leaves, is computed once and read afterwards.
		 * @param memo the verdicts already computed for the current column of the table (see {@link #newSameOVMemo()}),
		 * or null to compute everything.
		 * @return
		 */
		public boolean isSameOVsameEntity(SameOVMemo memo) {
			List<TempTableHeader> leaves = this.getParents(); // leaves of boolean expression evaluation tree
			Set<String> varSetNamesInCurrentIfClause = (memo != null)?memo.varSetNames:getVarSetNamesInCurrentIfClause();
			Collection<OVInstance> childArgs = (memo != null)?memo.childArgs:this.currentSSBNNode.getArguments();
			
			for (int pos = 0; pos < leaves.size(); pos++) {
				TempTableHeader leaf = leaves.get(pos);
				if (leaf.isKnownValue()) {
					continue;
				}
				List<OVInstance> args = leaf.getCurrentEntityAndArguments().arguments;
				if (args.isEmpty()) {
					// ignore nodes with no arguments
					continue;
				}
				
				// the verdict on this state of this leaf alone
				if (memo == null) {
					if (!isLeafStateAccepted(args, varSetNamesInCurrentIfClause, childArgs)) {
						return false;
					}
				} else {
					byte[] verdicts = memo.leafVerdicts(pos, leaf);
					byte verdict = verdicts[leaf.currentEvaluationIndex];
					if (verdict == SameOVMemo.UNKNOWN) {
						verdict = isLeafStateAccepted(args, varSetNamesInCurrentIfClause, childArgs)?SameOVMemo.ACCEPTED:SameOVMemo.REJECTED;
						verdicts[leaf.currentEvaluationIndex] = verdict;
					}
					if (verdict == SameOVMemo.REJECTED) {
						return false;
					}
				}
				
				// the verdict on this state of this leaf and the current state of each of the leaves after it
				int firstPos = (memo != null)?memo.firstPosition[pos]:leaves.indexOf(leaf);
				for (int i = firstPos + 1; i < leaves.size(); i++) {
					// try all other leaves
					TempTableHeader other = leaves.get(i);
					if (other.isKnownValue()) {
						// a leaf with a known value is always evaluating false, so its OVInstances are not compared
						continue;
					}
					List<OVInstance> otherArgs = other.getCurrentEntityAndArguments().arguments;
					if (memo == null) {
						if (!areStatesConsistent(args, otherArgs)) {
							return false;
						}
					} else {
						byte[] verdicts = memo.pairVerdicts(pos, leaf, i, other);
						if (verdicts == null) {
							// too many pairs of states to keep a verdict for each: compute it, as without a memo
							if (!areStatesConsistent(args, otherArgs)) {
								return false;
							}
							continue;
						}
						int index = leaf.currentEvaluationIndex * other.evaluationList.size() + other.currentEvaluationIndex;
						byte verdict = verdicts[index];
						if (verdict == SameOVMemo.UNKNOWN) {
							verdict = areStatesConsistent(args, otherArgs)?SameOVMemo.ACCEPTED:SameOVMemo.REJECTED;
							verdicts[index] = verdict;
						}
						if (verdict == SameOVMemo.REJECTED) {
							return false;
						}
					}
				}
			}
			return true;
		}
		
		/** Same as <code>isSameOVsameEntity(null)</code>: everything is computed on the call. */
		public boolean isSameOVsameEntity() {
			return isSameOVsameEntity(null);
		}
		
		/**
		 * @return a memo for {@link #isSameOVsameEntity(SameOVMemo)} to be used while the states of the leaves are
		 * walked in one evaluation of this if-clause ({@link #evaluateBooleanExpressionTree(Map)}); it must not outlive that
		 * evaluation, because it assumes that the leaves' lists of states, the varsetname and the SSBN node's
		 * arguments do not change.
		 */
		SameOVMemo newSameOVMemo() {
			return new SameOVMemo(this.getParents(), getVarSetNamesInCurrentIfClause(), this.currentSSBNNode.getArguments());
		}
		
		/** The memo of the previous evaluation of this if-clause, reused while it is still valid (#2770). */
		private SameOVMemo lastSameOVMemo = null;
		
		/**
		 * The memo for one evaluation of this if-clause ({@link #evaluateBooleanExpressionTree(Map)}): the previous
		 * evaluation's memo when the leaves, the set of varsetname OV names and the SSBN node's arguments are the same
		 * objects as then and the compiler's {@link Compiler#isExactMatchStrongOV()} is the same, else a new one. Before it is returned, {@link SameOVMemo#keepOnlyVerdictsOf(List)} drops every
		 * verdict on a leaf whose states now carry other argument lists. The compiler fills each row of a table with
		 * the same argument lists (see getCPT), so the verdicts of the first row serve the whole table; before #2770 a
		 * new memo was made for every row and every verdict was computed again.
		 */
		SameOVMemo obtainSameOVMemo() {
			List<TempTableHeader> leaves = this.getParents();
			Set<String> varSetNames = getVarSetNamesInCurrentIfClause();
			Collection<OVInstance> childArgs = this.currentSSBNNode.getArguments();
			SameOVMemo memo = lastSameOVMemo;
			if (memo == null || memo.leaves != leaves || memo.firstPosition.length != leaves.size()
					|| memo.varSetNames != varSetNames || memo.childArgs != childArgs
					|| memo.exactMatchStrongOV != isExactMatchStrongOV()) {
				memo = newSameOVMemo();
				lastSameOVMemo = memo;
			}
			memo.keepOnlyVerdictsOf(leaves);
			return memo;
		}
		
		/**
		 * The part of {@link #isSameOVsameEntity()} that depends only on one state of one leaf.
		 * @param args the arguments of the leaf's current state (not empty)
		 * @return false if that state alone rules the combination out
		 */
		private boolean isLeafStateAccepted(List<OVInstance> args, Set<String> varSetNamesInCurrentIfClause, Collection<OVInstance> childArgs) {
			// at least 1 OV in arguments shall be declared in the varset field of this if-clause, or else current combination of values of parents must be ignored
			boolean isAtLeast1OVDeclaredInVarsetname = false;
			
			// first, test if leaf has same arguments as its ssbnnode (if ssbnnode has same arguments as parents)
			for (OVInstance argParent : args) {
				String parentOVName = argParent.getOv().getName();
				if (varSetNamesInCurrentIfClause.contains(parentOVName)) {
					isAtLeast1OVDeclaredInVarsetname = true;	// we found at least 1 OV, so turn the flag on
				} else if (!argParent.getOv().getValueType().hasOrder() // we don't need to consider weak ovs
							&& isExactMatchStrongOV()) {
					// we can immediately return if compiler requires exact match of strong ovs
					return false;
				}
				
				// if it has same OV as ssbnnode, then should be the same entity
				for (OVInstance argChild : childArgs) {
					if (argChild.getOv().getName().equalsIgnoreCase(parentOVName)) {
						if (!argChild.getEntity().getInstanceName().equalsIgnoreCase(argParent.getEntity().getInstanceName())) {
							return false;
						}
					}
				}
			}
			
			// current value of parents not declared in the varsetname field of current if-clause should not be considered.
			return isAtLeast1OVDeclaredInVarsetname;
		}
		
		/**
		 * The part of {@link #isSameOVsameEntity()} that depends only on the states of two leaves.
		 * @return false if the same OV has different entities in the two states
		 */
		private boolean areStatesConsistent(List<OVInstance> args, List<OVInstance> otherArgs) {
			for (OVInstance argleaf : args) {
				String leafOVName = argleaf.getOv().getName();
				for (OVInstance argothers : otherArgs) {
					if (leafOVName.equalsIgnoreCase(argothers.getOv().getName())) {
						if (!argleaf.getEntity().getInstanceName().equalsIgnoreCase(argothers.getEntity().getInstanceName()) ) {
							// if they are the same OV but different instances of Entities... then false
							return false;
						}
					}
				}
			}
			return true;
		}
		
		/**
		 * The verdicts of {@link TempTableHeaderCell#isSameOVsameEntity(SameOVMemo)} already computed while the leaves of one
		 * if-clause walk their states: one per state of a leaf, and one per pair of states of two leaves. A verdict
		 * depends only on those states, the varsetname and the SSBN node's arguments, so it is the same every time the walk
		 * comes back to them (it did so once per combination of the other leaves' states).
		 * 
		 * <p>Since #2770 one memo serves the following evaluations of the same if-clause too (the rows of one table), as long as
		 * the leaves' states carry the very same argument lists: {@link #keepOnlyVerdictsOf(List)} checks that at the start of
		 * each evaluation, by identity, and forgets the verdicts of a leaf whose lists changed. The memo is kept by the
		 * if-clause, which belongs to one parse of one node's LPD, so there is still no cache across nodes, queries or
		 * findings.</p>
		 */
		final class SameOVMemo {
			static final byte UNKNOWN = 0, ACCEPTED = 1, REJECTED = 2;
			/** Most verdicts kept for one pair of leaves (4 MiB): above it the memo would cost more memory than the old code needed. */
			static final long MAX_PAIRS_PER_TABLE = 1L << 22;
			final List<TempTableHeader> leaves;
			/** {@link Compiler#isExactMatchStrongOV()} when the memo was made: a leaf's verdict depends on it. */
			final boolean exactMatchStrongOV = isExactMatchStrongOV();
			final Set<String> varSetNames;
			final Collection<OVInstance> childArgs;
			/** For each leaf, the argument lists of its states when its verdicts were computed, position by position. */
			private final Object[][] argumentsSeen;
			/** For each position, the position of the first leaf equal to it (what <code>indexOf</code> returned). */
			final int[] firstPosition;
			private final byte[][] leafVerdicts;
			private final byte[][][] pairVerdicts;
			
			SameOVMemo(List<TempTableHeader> leaves, Set<String> varSetNames, Collection<OVInstance> childArgs) {
				this.leaves = leaves;
				this.varSetNames = varSetNames;
				this.childArgs = childArgs;
				int n = leaves.size();
				this.argumentsSeen = new Object[n][];
				this.firstPosition = new int[n];
				for (int i = 0; i < n; i++) {
					this.firstPosition[i] = leaves.indexOf(leaves.get(i));
				}
				this.leafVerdicts = new byte[n][];
				this.pairVerdicts = new byte[n][n][];
			}
			/**
			 * Drops the verdicts on every leaf whose states do not carry the same argument lists (the same objects, in the
			 * same positions) as when its verdicts were computed, and the verdicts on its pairs. A verdict depends on
			 * nothing else of a state (see {@link TempTableHeaderCell#isLeafStateAccepted} and
			 * {@link TempTableHeaderCell#areStatesConsistent}), so the ones kept are those a new memo would compute.
			 * @param leaves the leaves of the if-clause, with the states of the coming evaluation set
			 */
			void keepOnlyVerdictsOf(List<TempTableHeader> leaves) {
				for (int pos = 0; pos < leaves.size(); pos++) {
					List<EntityAndArguments> states = leaves.get(pos).evaluationList;
					Object[] seen = this.argumentsSeen[pos];
					boolean same = (states == null) ? (seen == null) : (seen != null && seen.length == states.size());
					for (int k = 0; same && states != null && k < seen.length; k++) {
						same = (seen[k] == states.get(k).arguments);
					}
					if (same) {
						continue;
					}
					this.leafVerdicts[pos] = null;
					for (int other = 0; other < leaves.size(); other++) {
						this.pairVerdicts[pos][other] = null;
						this.pairVerdicts[other][pos] = null;
					}
					if (states == null) {
						this.argumentsSeen[pos] = null;
					} else {
						seen = new Object[states.size()];
						for (int k = 0; k < seen.length; k++) {
							seen[k] = states.get(k).arguments;
						}
						this.argumentsSeen[pos] = seen;
					}
				}
			}
			byte[] leafVerdicts(int pos, TempTableHeader leaf) {
				if (this.leafVerdicts[pos] == null) {
					this.leafVerdicts[pos] = new byte[leaf.evaluationList.size()];
				}
				return this.leafVerdicts[pos];
			}
			byte[] pairVerdicts(int pos, TempTableHeader leaf, int otherPos, TempTableHeader other) {
				if (this.pairVerdicts[pos][otherPos] == null) {
					long pairs = (long)leaf.evaluationList.size() * (long)other.evaluationList.size();
					if (pairs > MAX_PAIRS_PER_TABLE) {
						return null; // the caller computes this pair's verdict on every call, as without a memo
					}
					this.pairVerdicts[pos][otherPos] = new byte[(int)pairs];
				}
				return this.pairVerdicts[pos][otherPos];
			}
		}
		
		/**
		 * tests if when an argument of a leaf is the same OV, then it should have
		 * the same value at a given moment.
		 * Tests also between this ssbnnode and the leaves
		 * @return
		 */
		boolean isSameOVsameEntityReference() {
			List<TempTableHeader> leaves = this.getParents(); // leaves of boolean expression evaluation tree
			
			// prepare a set with names of OVs declared in current if-clause, 
			// We'll use it later in order to check whether the OVs in leaf.getCurrentEntityAndArguments() matches with the ones declared in current if-clause
			// TODO migrate this set to somewhere else so that we don't have to instantiate the same set several times
			Collection<String> varSetNamesInCurrentIfClause = new ArrayList<String>();	// Note: we may use HashSet if we expect many OVs declared in a single if-clause	
			// Note: at this point, getVarsetname() is a string representing the ovs declared in this if-clause, and the ovs are separated by getSSBNNode().getStrongOVSeparator()
			for (String ovName : getVarsetname().split("\\" + getSSBNNode().getStrongOVSeparator())) {
				varSetNamesInCurrentIfClause.add(ovName);
			}
			
			for (TempTableHeader leaf : leaves) {
				if (leaf.isKnownValue()) {
					continue;
				}
				List<OVInstance> args = leaf.getCurrentEntityAndArguments().arguments;
				if (args.isEmpty()) {
					// ignore nodes with no arguments
					continue;
				}
				
				// at least 1 OV in arguments shall be declared in the varset field of this if-clause, or else current combination of values of parents must be ignored
				boolean isAtLeast1OVDeclaredInVarsetname = false;
				
				// first, test if leaf has same arguments as its ssbnnode (if ssbnnode has same arguments as parents)
				for (OVInstance argParent : args) {
					// check condition to activate the flag (i.e. to change content of isAllOVsDeclaredInVarsetname)
					// check if the ov of this argument was declared in the varsetname field of current if-clause
					if (varSetNamesInCurrentIfClause.contains(argParent.getOv().getName())) {
						isAtLeast1OVDeclaredInVarsetname = true;	// we found at least 1 OV, so turn the flag on
					} else if (!argParent.getOv().getValueType().hasOrder() // we don't need to consider weak ovs
								&& isExactMatchStrongOV()) {
						// we can immediately return if compiler requires exact match of strong ovs
						return false;
					}
					
					// if it has same OV as ssbnnode, then should be the same entity
					for (OVInstance argChild : this.currentSSBNNode.getArguments()) {
						if (argChild.getOv().getName().equalsIgnoreCase(argParent.getOv().getName())) {
							if (!argChild.getEntity().getInstanceName().equalsIgnoreCase(argParent.getEntity().getInstanceName())) {
								return false;
							}
						}
					}
				}
				
				if (!isAtLeast1OVDeclaredInVarsetname) {
					// current value of parents was not declared in the varsetname field of current if-clause, so we should not consider it.
					return false;
				}
				
				for (int i = leaves.indexOf(leaf) + 1; i < leaves.size(); i++) {
					// try all other leaves
					for (OVInstance argleaf : args) {
						if (leaves.get(i).isKnownValue()) {
							// if current leaf has a known value (i.e. it is allways evaluating false), then
							// it is not necessary to test OVInstance's name-value consistency
							// (we don't have to check if OVs with same name has same value, since
							// at evaluation time their values are not going to be used at all)
							continue;
						}
						for (OVInstance argothers : leaves.get(i).getCurrentEntityAndArguments().arguments) {
							if(argleaf.getOv().getName().equalsIgnoreCase(argothers.getOv().getName())) {
								if (!argleaf.getEntity().getInstanceName().equalsIgnoreCase(argothers.getEntity().getInstanceName()) ) {
									// if they are the same OV but different instances of Entities... then false
									return false;
								}
							}
						}
					}
				}
			}
			return true;
		}
		
		/**
		 * When a boolean expression refeers a node which doesn't have an argument declared inside
		 * varsetname (is not part of a "similar" set of parent called inside the pseudocode),
		 * it is useless to evaluate it (because it would be allways false at our implementation). 
		 * This method detects them and sets them to false before starting definitive CPT generation.
		 * @param baseSSBNNode: a SSBNNode which contains this CPT. This method doesn't check
		 * if this SSBNNode is really the expected one. This argument is used by this method
		 * in order to obtain the "similar" parent set at a given moment.
		 */
		public void cleanUpByVarSetName(SSBNNode baseSSBNNode) {
			
			// no cleanup is necessary when this is a default distro - no boolean evaluation is present
			if (this.isDefault()) {
				return;
			}
			
			// extracts parents' similar sets by strong OV names
			Collection<SSBNNode> parents = null;
			if (isExactMatchStrongOV()) {
				parents = baseSSBNNode.getParentSetByStrongOVWithWeakOVCheck(
						this.getVarsetname().split("\\" + baseSSBNNode.getStrongOVSeparator()));
			} else { // consider all parents that has at least one of the specified OVs in its argument
				parents = new HashSet<SSBNNode>();
				// search parents for each specified OV
				for (String ovName : this.getVarsetname().split("\\" + baseSSBNNode.getStrongOVSeparator())) {
					parents.addAll(baseSSBNNode.getParentSetByStrongOV(
							false,						// not an exact match
							ovName
						)
					);
				}
			}
			
			boolean found = false;
			
			// extract condicionants declared within the expression
			for (TempTableHeader headParent : this.getParents()) {
				found = false;
				// look for headParent inside parents (set of similar parents)
				for (SSBNNode node : parents) {
					// if (node.getResident().equals(headParent.getParent())) ...
					if (residentNameEquals(node.getResident().getName(), headParent.getParent().getName())) {
						// if node names are the same, then we found it
						found = true;
						break;
					}
				}
				if (!found) {
					// if we did not find a condicionant (inside expression) inside the parent set
					headParent.setKnownValue(true);
				}
			}
		}
		/* (non-Javadoc)
		 * @see unbbayes.prs.mebn.compiler.Compiler.INestedIfElseClauseContainer#addNestedClause(unbbayes.prs.mebn.compiler.Compiler.TempTableHeaderCell)
		 */
		public void addNestedClause(TempTableHeaderCell nestedClause) {
			this.getNestedClauses().add(nestedClause);
			nestedClause.setUpperClause(this);
		}
		
		/**
		 * Searches recursively for the most default clause of nested ifs.
		 * If this object has no nested children, it tests if
		 * the object itself is a default object (checks isDefault attribute).
		 * It assumes the default child is always the last element of each
		 * nested if-clause (i.e. the last else-clause)
		 * @return: the else clause of all else clauses. Null if no default
		 * clause is found...
		 */
		public TempTableHeaderCell getDefaultClause() {
			if (this.isEmptyNestedClauses()) {
				if (this.isDefault()) {
					return this;
				} else {
					// if this code is reached, this object should have been returned, but its not a default clause...
					return null;
				}
			} else {
				// search for a default clause recursively by looking only the last nested if-clause
				// OBS. the last nested if-clause should be the default else-clause 
				return this.getNestedClauses().get(this.getNestedClauses().size() - 1).getDefaultClause();
			}
			
		}
		
		/* (non-Javadoc)
		 * @see unbbayes.prs.mebn.compiler.Compiler.INestedIfElseClauseContainer#getFirstTrueClause(java.util.Map)
		 */
		public TempTableHeaderCell getFirstTrueClause(
				Map<String, List<EntityAndArguments>> valuesOnCPTColumn) {
			
			if (this.isEmptyNestedClauses()) {
				// if there is no nested if/else clauses, then this object itself is the first true clause.
				return this;
			}
			
			for (TempTableHeaderCell nested : this.getNestedClauses()) {
				if (nested.evaluateBooleanExpressionTree(valuesOnCPTColumn)) {
					// found something returning true
					// look deep inside recursively.
					return nested.getFirstTrueClause(valuesOnCPTColumn);
				}
			}
			
			// since else-clause is mandatory, the code below should never be reached
			
			return null;
		}
		/* (non-Javadoc)
		 * @see unbbayes.prs.mebn.compiler.Compiler.INestedIfElseClauseContainer#isEmptyNestedClauses()
		 */
		public boolean isEmptyNestedClauses() {
			if (this.getNestedClauses() == null) {
				return true;
			}
			return this.getNestedClauses().size() == 0;
		}
		/* (non-Javadoc)
		 * @see unbbayes.prs.mebn.compiler.Compiler.INestedIfElseClauseContainer#getUpperClause()
		 */
		public INestedIfElseClauseContainer getUpperClause() {
			return this.upperContainer;
		}
		/* (non-Javadoc)
		 * @see unbbayes.prs.mebn.compiler.Compiler.INestedIfElseClauseContainer#setUpperClause(unbbayes.prs.mebn.compiler.Compiler.TempTableHeaderCell)
		 */
		public void setUpperClause(INestedIfElseClauseContainer upper) {
			this.upperContainer = upper;
		}
		/* (non-Javadoc)
		 * @see unbbayes.prs.mebn.compiler.Compiler.INestedIfElseClauseContainer#cleanUpKnownValues(unbbayes.prs.mebn.ssbn.SSBNNode)
		 */
		public void cleanUpKnownValues(SSBNNode ssbnnode) {
			// clean up myself
			this.cleanUpByVarSetName(ssbnnode);
			
			// clean up my nested children recursively
			try {
				for (TempTableHeaderCell clause : this.getNestedClauses()) {
					clause.cleanUpKnownValues(ssbnnode);
				}
			} catch (NullPointerException e) {
				// there were no nested clauses. It is not an error. Do nothing
			}
		}
		
		/**
		 * @see unbbayes.prs.mebn.compiler.Compiler.INestedIfElseClauseContainer#hasEmbeddedNodeDeclaration()
		 * @see TempTableHeader#hasEmbeddedNodeDeclaration()
		 */
		public boolean hasEmbeddedNodeDeclaration() {
			if (parents != null) {
				for (TempTableHeader header : parents) {
					if (header.hasEmbeddedNodeDeclaration()) {
						// if at least one is an embedded node, then return true immediately
						return true;
					}
				}
			}
			// if did not find embedded node yet, check for nested ifs
			if (nestedIfs != null) {
				for (TempTableHeaderCell nestedClause : nestedIfs) {
					if (nestedClause.hasEmbeddedNodeDeclaration()) {
						// again, immediately return true if found at least one
						return true;
					}
				}
			}
			
			// at this point, we did not find any embedded node declaration in the if-clause
			return false;
		}
		/**
		 * @return the userDefinedVariables : mapping from user-defined variable names to its values.
		 */
		protected Map<String, IExpressionValue> getUserDefinedVariables() {
			if (userDefinedVariables == null) {
				userDefinedVariables = new HashMap<String, IExpressionValue>();
			}
			return userDefinedVariables;
		}
		/**
		 * @param userDefinedVariables : mapping from user-defined variable names to its values.
		 */
		protected void setUserDefinedVariables(Map<String, IExpressionValue> userDefinedVariables) {
			this.userDefinedVariables = userDefinedVariables;
		}
		
		/**
		 * Delegates to {@link #getUserDefinedVariables()}.
		 * If not present, delegates to upper if-clause (if there are nested if-clauses).
		 * @param key : name of variable to look for
		 * @return : value of the variable
		 */
		public IExpressionValue getUserDefinedVariable(String key) {
			IExpressionValue value = getUserDefinedVariables().get(key);
			if (value != null) {
				// found
				return value;
			}
			// look recursively
			INestedIfElseClauseContainer upper = getUpperClause();
			if (upper != null) {
				return upper.getUserDefinedVariable(key);
			}
			// nothing found
			return null;
		}
		
		/**
		 *  Delegates to {@link #getUserDefinedVariables()} and {@link Map#put(Object, Object)}
		 */
		public void addUserDefinedVariable(String key, IExpressionValue value){
			getUserDefinedVariables().put(key, value);
		}
		
		/**
		 * Simply delegates to {@link #getUserDefinedVariables()} and {@link Map#clear()}
		 */
		public void clearUserDefinedVariables() {
			getUserDefinedVariables().clear();
		}
		
		
		
		/* (non-Javadoc)
		 * @see java.lang.Object#equals(java.lang.Object)
		 */
		/*
		//@Override
		public boolean equals(Object arg0) {
			if (arg0 instanceof TempTableHeaderCell) {
				TempTableHeaderCell arg = (TempTableHeaderCell)arg0;
				if (arg.getParents().containsAll(this.getParents()) 
						|| this.getParents().containsAll(arg.getParents()) ) {
					return true;
				}
			}
			return false;
		}
		*/
		
		public IResidentNode getResidentNode() { return Compiler.this.getNode(); }
		public SSBNNode getSSBNNode() { return Compiler.this.getSSBNNode(); }
		
		/*
		 * (non-Javadoc)
		 * @see unbbayes.prs.mebn.compiler.Compiler.INestedIfElseClauseContainer#getUserDefinedVariablesRecursively(boolean)
		 */
		public Map<String, IExpressionValue> getUserDefinedVariablesRecursively(boolean keepFirst) {
			Map<String, IExpressionValue> ret = new HashMap<String, Compiler.IExpressionValue>(getUserDefinedVariables());
			for (TempTableHeaderCell nested : getNestedClauses()) {
				Map<String, IExpressionValue> recursive = nested.getUserDefinedVariablesRecursively(keepFirst);
				if (keepFirst) {
					// do not overwrite existing entries
					for (Entry<String, IExpressionValue> entry : recursive.entrySet()) {
						if (!ret.containsKey(entry.getKey())) {
							ret.put(entry.getKey(), entry.getValue());
						}
					}
				} else {
					// overwrite all existing ones
					ret.putAll(recursive);
				}
			}
			return ret;
		}
		@Override
		public int getScriptBeginIndex() {
			return scriptBeginIndex;
		}
		@Override
		public void setScriptBeginIndex(int index) {
			scriptBeginIndex = index;
		}
		@Override
		public int getScriptEndIndex() {
			return scriptEndIndex;
		}
		@Override
		public void setScriptEndIndex(int index) {
			scriptEndIndex = index;
		}
		
		@Override
		public String toString() {
			try {
				// return the script from begin index to end index
				int beginIndex = getScriptBeginIndex();
				int endIndex = getScriptEndIndex();
				char[] script = getText();
				if (beginIndex >= 0 && endIndex >= beginIndex) {
					// do not exceed the length of the script
					if (endIndex > script.length) {
						endIndex = script.length;
					}
					return String.valueOf(script, beginIndex, endIndex - beginIndex);
				}
			} catch (Exception e) {
				Debug.println(getClass(),
						"Failed to extract script from index " + getScriptBeginIndex() + " to " + getScriptEndIndex(),
						e);
			}
			return super.toString();
		}
	}
	
	public interface ICompilerBooleanValue {
		/**
		 * Obtains recursively a boolean value
		 * @return true or false
		 */
		public boolean evaluate();
	}
	
	public class CompilerNotValue implements ICompilerBooleanValue{
		private ICompilerBooleanValue value = null;
		/**
		 * implements "not" operation on ISSBNBooleanValue
		 * @param value: value to be operated
		 */
		public CompilerNotValue(ICompilerBooleanValue value) {
			this.value = value;
		}
		
		/**
		 * @return the value
		 */
		public ICompilerBooleanValue getValue() {
			return value;
		}

		/**
		 * @param value the value to set
		 */
		public void setValue(ICompilerBooleanValue value) {
			this.value = value;
		}

		/* (non-Javadoc)
		 * @see unbbayes.prs.mebn.compiler.Compiler.ISSBNBooleanValue#evaluate()
		 */
		public boolean evaluate() {
			return !this.value.evaluate();
		}
		
	}
	
	public class CompilerOrValue implements ICompilerBooleanValue{
		private ICompilerBooleanValue value1 = null;
		private ICompilerBooleanValue value2 = null;
		/**
		 * implements an "OR" boolean operation on ICompilerBooleanValue
		 * @param value1: value to be operated
		 * @param value2: value to be operated
		 */
		public CompilerOrValue(ICompilerBooleanValue value1, ICompilerBooleanValue value2) {
			this.value1 = value1;
			this.value2 = value2;
		}
		/**
		 * @return the value1
		 */
		public ICompilerBooleanValue getValue1() {
			return value1;
		}
		/**
		 * @param value1 the value1 to set
		 */
		public void setValue1(ICompilerBooleanValue value1) {
			this.value1 = value1;
		}
		/**
		 * @return the value2
		 */
		public ICompilerBooleanValue getValue2() {
			return value2;
		}
		/**
		 * @param value2 the value2 to set
		 */
		public void setValue2(ICompilerBooleanValue value2) {
			this.value2 = value2;
		}
		/* (non-Javadoc)
		 * @see unbbayes.prs.mebn.compiler.Compiler.ICompilerBooleanValue#evaluate()
		 */
		public boolean evaluate() {
			return this.value1.evaluate() || this.value2.evaluate();
		}
		
	}
	
	public class CompilerAndValue implements ICompilerBooleanValue{
		private ICompilerBooleanValue value1 = null;
		private ICompilerBooleanValue value2 = null;
		/**
		 * implements an "OR" boolean operation on ICompilerBooleanValue
		 * @param value1: value to be operated
		 * @param value2: value to be operated
		 */
		public CompilerAndValue(ICompilerBooleanValue value1, ICompilerBooleanValue value2) {
			this.value1 = value1;
			this.value2 = value2;
		}
		/**
		 * @return the value1
		 */
		public ICompilerBooleanValue getValue1() {
			return value1;
		}
		/**
		 * @param value1 the value1 to set
		 */
		public void setValue1(ICompilerBooleanValue value1) {
			this.value1 = value1;
		}
		/**
		 * @return the value2
		 */
		public ICompilerBooleanValue getValue2() {
			return value2;
		}
		/**
		 * @param value2 the value2 to set
		 */
		public void setValue2(ICompilerBooleanValue value2) {
			this.value2 = value2;
		}
		/* (non-Javadoc)
		 * @see unbbayes.prs.mebn.compiler.Compiler.ICompilerBooleanValue#evaluate()
		 */
		public boolean evaluate() {
			return this.value1.evaluate() && this.value2.evaluate();
		}
		
	}
	
	/**
	 * This class represents an entry in the LPD script in the format of "ident = ident" inside an if-clause.
	 * @author Shou Matsumoto
	 * @see TempTableHeader
	 * @see TempTableHeaderOV
	 */
	public abstract class TempTableHeader implements ICompilerBooleanValue, IEmbeddedNodeUser{
		private Node parent = null;
		private Entity value = null;
		
		private List<EntityAndArguments> evaluationList = null;
		
		//private Entity currentEvaluation = null;
		
		private int currentEvaluationIndex = -1;
		
		private boolean isKnownValue = false;	// if this leaf is "absurd", then its value is known = false.
		
		/**
		 * 
		 * @return which parent this leaf represents
		 */
		public Node getParent() {
			return parent;
		}
		
		public void setParent(Node parent) {
			this.parent = parent;
		}
		/** This can be null if this header represents a declaration which doesn't associate a variable to a single value */
		public Entity getValue() {
			return value;
		}
		/** This can be null if this header represents a declaration which doesn't associate a variable to a single value */
		public void setValue(Entity value) {
			this.value = value;
		}
		/* (non-Javadoc)
		 * @see java.lang.Object#equals(java.lang.Object)
		 */
		@Override
		public boolean equals(Object arg0) {
			if (this == arg0) {
				return true;
			}
			if (arg0 instanceof TempTableHeader) {
				TempTableHeader arg = (TempTableHeader)arg0;
				// if (this.parent.getName().equalsIgnoreCase(arg.getParent().getName())) ...
				if (residentNameEquals(this.parent.getName(), arg.getParent().getName())) {
					if (this.value == null) {
						return arg.getValue() == null;
					} else {
						return this.value.getName().equalsIgnoreCase(arg.getValue().getName());
					}
				} else {
					return false;
				}
			} else {
				return false;
			}
			//return false;
		}
		
		
		/**
		 * evaluates this leaf boolean value and returns it.
		 * @return : evaluated value. If isKnownValue is set to true, 
		 * this will return false everytime
		 * 
		 */
		public boolean evaluate() {
			if (this.isKnownValue()) {
				return false;
			}
			// handle the case when this.getValue() is null
			if (this.getValue() == null) {
				// if the value is null, then we just need to see if expected evaluation is also null
				return this.getCurrentEvaluation() == null;
			}
			// if entities have the same name, they are equals.
			if (this.getCurrentEvaluation().getName().equalsIgnoreCase(this.getValue().getName())) {
				return true;
			}
			return false;
		}
		
		
		
		/**
		 * Obtains a list of values to be tested on boolean value evaluation
		 * @return the evaluationList
		 */
		public List<EntityAndArguments> getEvaluationList() {
			return evaluationList;
		}
		/**
		 * note: if param is null, it will set the value of this object as known value = "false"
		 * (assume this boolean evaluation as allways false) immediately.
		 * @param evaluationList the evaluationList to set
		 */
		public void setEvaluationList(List<EntityAndArguments> evaluationList) {
			this.evaluationList = evaluationList;
			if (this.evaluationList != null) {
				if (this.evaluationList.size() > 0) {
					this.currentEvaluationIndex = 0;
				}
			} else {
				// isKnownValue = true indicates that expression as value "false" no matter when, where or how it is evaluated
				this.isKnownValue  = true; // we assume if set to null, then false immediately
			}
			
		}
		
		
		/**
		 * @return the currentEvaluation (currently evaluated entity value on boolean
		 * expression - comparing a parent with its value)
		 * @see #getCurrentEntityAndArguments()
		 */
		public Entity getCurrentEvaluation() {
//			EntityAndArguments entityAndArguments = this.getCurrentEntityAndArguments();
//			if (entityAndArguments == null) {
//				return null;
//			}
//			return entityAndArguments.entity;
			if (this.evaluationList == null || this.evaluationList.isEmpty()) {
				return null;
			}
			return this.evaluationList.get(this.currentEvaluationIndex).entity;
		}
		
		/**
		 * Obtains a compact representation of the current value of
		 * a node and its arguments.
		 * @return
		 */
		public EntityAndArguments getCurrentEntityAndArguments() {
			if (this.evaluationList == null) {
				return null;
			}
			return this.evaluationList.get(this.currentEvaluationIndex);
		}
		
		/**
		 * @param currentEvaluation the currentEvaluation 
		 * (currently evaluated entity value on boolean
		 * expression - comparing a parent with its value) to set
		 */
		public void setCurrentEvaluation(EntityAndArguments currentEvaluation) {
			this.currentEvaluationIndex = this.evaluationList.indexOf(currentEvaluation);
		}
		
		/**
		 * 
		 * @return true if currently evaluated entity list has next element
		 */
		public boolean hasNextEvaluation() {
			// the below chech is truly dangerous, since if this.evaluationList == null at this moment,
			// it means that something was wrong long way before... It might hide important bugs...
			// but in order to mantain execution security, we are making those checks.
			if (this.evaluationList == null) {
//				Debug.println("!!!==========================================!!!");
//				Debug.println("There was an attempt to evaluate a expression with no possible states.");
//				Debug.println("It may happen sometimes at SSBN generation when pseudocode expects parents");
//				Debug.println("   but no valid parents were linked to its node.");
//				Debug.println("!!!==========================================!!!");
				return false; 
			}
			
			return (this.currentEvaluationIndex + 1 ) < this.evaluationList.size();
		}
		
		/**
		 * add 1 to the index of evaluationList and returns its value
		 * @return
		 */
		public Entity getNextEvaluation() {
			this.currentEvaluationIndex++;
			return this.getCurrentEvaluation();
		}
		
		/**
		 * resets evaluationlist's index to its initial value = 0
		 * or -1 if list is empty
		 *
		 */
		public void resetEvaluationList() {
			if (this.evaluationList == null) {
				this.currentEvaluationIndex = -1;
				return;
			}
			if (this.evaluationList.size() <= 0) {
				this.currentEvaluationIndex = -1;
				return;
			}
			this.currentEvaluationIndex = 0;
		}

		/**
		 * If this is set to true, this object's evaluate() method will always
		 * return a same value.
		 * @return the isKnownValue
		 */
		public boolean isKnownValue() {
			return isKnownValue;
		}

		/**
		 * If this is set to true, this object's evaluate() method will always
		 * return a same value.
		 * @param isKnownValue the isKnownValue to set
		 */
		public void setKnownValue(boolean isKnownValue) {
			this.isKnownValue = isKnownValue;
			if (this.isKnownValue()) {
				// if this leaf should return a constant, then evaluationList is useless...
				this.setEvaluationList(null);
				//this.setEvaluationList(new ArrayList<EntityAndArguments>());
			}
		}
	}
	
	/**
	 * This class represents a content of an if-clause in the format like 
	 * "Variable=Variable". For example: Node=Node or Node=OV or OV=Node or OV=OV.
	 * @author Shou Matsumoto
	 */
	public class TempTableHeaderVariableEqualsVariable implements ICompilerBooleanValue {
		
		private TempTableHeader header1;
		private TempTableHeader header2;

		/** 
		 * This object represents a content of an if-clause in the format like 
		 * "Variable=Variable". For example: Node=Node or Node=OV or OV=Node or OV=OV. 
		 * @param header1 : this is the left-side of "="
		 * @param header2 : this is the right-side of "="
		 */
		public TempTableHeaderVariableEqualsVariable(TempTableHeader header1, TempTableHeader header2) {
			this.header1 = header1;
			this.header2 = header2;
		}

		/** This is the right-side of "=" */
		public TempTableHeader getHeader2() { return header2; }
		/** This is the right-side of "=" */
		public void setHeader2(TempTableHeader header2) { this.header2 = header2; }
		/** This is the left-side of "=" */
		public TempTableHeader getHeader1() { return header1; }
		/** This is the left-side of "=" */
		public void setHeader1(TempTableHeader header1) { this.header1 = header1; }

		/*
		 * (non-Javadoc)
		 * @see unbbayes.prs.mebn.compiler.Compiler.TempTableHeader#evaluate()
		 */
		public boolean evaluate() {
			try {
				if (this.header1 == null || this.header1.getCurrentEvaluation() == null) {
					Debug.println(getClass(), "header1 == null. Evaluation will return false.");
					return false;
				}
				if (this.header2 == null || this.header2.getCurrentEvaluation() == null) {
					Debug.println(getClass(), "header2 == null. Evaluation will return false.");
					return false;
				}
				return this.header1.getCurrentEvaluation().getName().equalsIgnoreCase(this.header2.getCurrentEvaluation().getName());
			} catch (Exception e) {
				Debug.println(getClass(), "header1 = " + this.header1.getCurrentEvaluation() + ", header2 = " + this.header2.getCurrentEvaluation(), e);
			}
			return false;
		}
		
		public boolean equals(Object arg0) {
			if (this == arg0) {
				return true;
			}
			if (arg0 instanceof TempTableHeaderVariableEqualsVariable) {
				TempTableHeaderVariableEqualsVariable arg = (TempTableHeaderVariableEqualsVariable) arg0;
				if (
				// this.header1.getParent().getName().equalsIgnoreCase(arg.getHeader1().getParent().getName())
				residentNameEquals(this.header1.getParent().getName(), arg.getHeader1().getParent().getName())) {
					return
					// this.header2.getParent().getName().equalsIgnoreCase(arg.getHeader2().getParent().getName())
					residentNameEquals(this.header2.getParent().getName(), arg.getHeader2().getParent().getName());
				} else {
					return false;
				}
			} else {
				return false;
			}
			// return false;
		}
		
//		public boolean hasEmbeddedNodeDeclaration() { return getHeader1().hasEmbeddedNodeDeclaration() || getHeader2().hasEmbeddedNodeDeclaration(); }
//		public Node getParent() { return this.header1.getParent();}
//		public void setParent(Node parent) { throw new UnsupportedOperationException(); }
//		public Entity getValue() { return this.header1.getValue(); }
//		public void setValue(Entity value) { throw new UnsupportedOperationException();  }
//		public List<EntityAndArguments> getEvaluationList() { return null; }
//		public void setEvaluationList(List<EntityAndArguments> evaluationList) { throw new UnsupportedOperationException();  }
//		public Entity getCurrentEvaluation() {return null;}
//		public EntityAndArguments getCurrentEntityAndArguments() {return null;}
//		public void setCurrentEvaluation(Entity currentEvaluation) { throw new UnsupportedOperationException();  }
//		public boolean hasNextEvaluation() { return this.header1.hasNextEvaluation() || this.header2.hasNextEvaluation(); }
//		public Entity getNextEvaluation() {return null;}
//		
//		public void resetEvaluationList() {
//			this.header1.resetEvaluationList();
//			this.header2.resetEvaluationList();
//		}
//
//		public boolean isKnownValue() { return this.header1.isKnownValue && this.header2.isKnownValue; }
//		public void setKnownValue(boolean isKnownValue) {
//			this.header1.setKnownValue(isKnownValue);
//			this.header2.setKnownValue(isKnownValue);
//		}
	}
	
	/**
	 * This class represents a content of an if-clause in the format of "OV=value"
	 * @author Shou Matsumoto
	 *
	 */
	public class TempTableHeaderOV extends TempTableHeader {

		public TempTableHeaderOV(OrdinaryVariable ov , Entity value) {
			this.setParent(ov);
			this.setValue(value);
		}
		public OrdinaryVariable getOV() {
			return (OrdinaryVariable)this.getParent();
		}
		public void setOV(OrdinaryVariable ov) {
			this.setParent(ov);
		}
		/* (non-Javadoc)
		 * @see unbbayes.prs.mebn.compiler.Compiler.TempTableHeader#isKnownValue()
		 */
		public boolean isKnownValue() {
			return false;	// by default, indicate that this is never a known value until we resolve the values correctly.
		}
		/* (non-Javadoc)
		 * @see unbbayes.prs.mebn.compiler.Compiler.TempTableHeader#setKnownValue(boolean)
		 */
		public void setKnownValue(boolean isKnownValue) {
			// do nothing
		}
		
		/**
		 * This will return true, because OVs are like embedded identity node.
		 * @see unbbayes.prs.mebn.compiler.Compiler.IEmbeddedNodeUser#hasEmbeddedNodeDeclaration()
		 */
		public boolean hasEmbeddedNodeDeclaration() {
			return true;
		}
	}
	
	/**
	 * This class represents a content of an if-clause in the format of "Node=state"
	 * @author Shou Matsumoto
	 *
	 */
	public class TempTableHeaderParent extends TempTableHeader {
		
		private List<OrdinaryVariable> expectedArgumentOVs = null;

		/**
		 * Constructor initializing fields.
		 * <br/> <br/>
		 * This object represents a parent and its expected single value
		 * at that table entry/column
		 * @param parent : see {@link #setParent(Node)}
		 * @param value : see {@link #setValue(Entity)}
		 * @param expectedArgumentOVs : see {@link #setExpectedArgumentOVs(List)}
		 * @param evaluationList : see {@link #setEvaluationList(List)}
		 * 
		 */
		public TempTableHeaderParent (ResidentNode parent , Entity value, 
				List<OrdinaryVariable> expectedArgumentOVs,
				List<EntityAndArguments>evaluationList) {
			this.setParent(parent);
			this.setValue(value);
			this.setExpectedArgumentOVs(expectedArgumentOVs);
			this.setEvaluationList(evaluationList);
		}
		
		/**
		 * Constructor with fewer fields are kept here for backward compatibility.
		 */
		public TempTableHeaderParent (ResidentNode parent , Entity value, List<EntityAndArguments>evaluationList) {
			this(parent, value, null, null);
		}
		
		/**
		 * Constructor with fewer fields are kept here for backward compatibility.
		 */
		public TempTableHeaderParent (ResidentNode parent , Entity value) {
			this(parent, value, null);
		}
		
		/**
		 * 
		 * @return which parent this leaf represents
		 */
		public MultiEntityNode getParent() {
			return (MultiEntityNode)super.getParent();
		}

		/**
		 * Returns false by default, because all nodes declared here should be explicit (not embedded) in the MFrag.
		 * @see unbbayes.prs.mebn.compiler.Compiler.IEmbeddedNodeUser#hasEmbeddedNodeDeclaration()
		 */
		public boolean hasEmbeddedNodeDeclaration() {
			return false;
		}
		
		/* (non-Javadoc)
		 * @see unbbayes.prs.mebn.compiler.Compiler.TempTableHeader#setEvaluationList(java.util.List)
		 */
		public void setEvaluationList(List<EntityAndArguments> evaluationList) {
			// make sure the evaluation list is compatible with the arguments of this node
			super.setEvaluationList(this.removeIncompatibleOVs(evaluationList));
		}
		
		/**
		 * This method will filter out values whose ordinary variables don't match
		 * {@link #getExpectedArgumentOVs()}. If null, then this will be ignored. This is particularly important when the resident node
		 * has 2 input nodes as its parents, but these input nodes are related to the same resident node 
		 * (so the LPD compiler can distinguish them only from its arguments -- namely the OVs).
		 * @param evaluationList : the list to have elements filtered out
		 * @return non-null list generated after filtering out incompatible entries.
		 * @see #setEvaluationList(List)
		 * @see #setExpectedArgumentOVs(List)
		 */
		public List<EntityAndArguments> removeIncompatibleOVs(List<EntityAndArguments> evaluationList) {
			
			// initial assertions
			if (evaluationList == null) {
				return Collections.emptyList();
			}
			
			// this is the filter to be applied
			// TODO check if we need to use hash tables for optimization (but we need to be careful about the difference between hash comparison and Object#equals(Object)) in lists
			List<OrdinaryVariable> expectedArgumentOVs = getExpectedArgumentOVs();
			
			if (evaluationList.isEmpty() 	// if there is nothing to filter from
					|| expectedArgumentOVs == null || expectedArgumentOVs.isEmpty()) {	// or if the filter is absent
				// then return the same list instance
				return evaluationList;
			}
			
			// this is the value to be returned
			List<EntityAndArguments> ret = new ArrayList<Compiler.EntityAndArguments>();
			
			// only include the entries in evaluationList which are compatible with the OVs in filter
			for (EntityAndArguments evaluation : evaluationList) {
				if (evaluation == null) {
					continue;	// ignore null values
				}
				
				// this will keep track if evaluation contains any argument incompatible with filter.
				boolean hasInvalidArgument = false;
				
				// iterate on arguments of current value in evaluation list, and check if there is any invalid argument/OV
				for (OVInstance argument : evaluation.arguments) {
					if (!expectedArgumentOVs.contains(argument.getOv())) {
						// if there is at least one invalid argument, then we can immediately stop searching
						hasInvalidArgument = true;
						break;
					}
				}
				
				if (!hasInvalidArgument) {
					ret.add(evaluation);
				}
			}
			
			return ret;
		}

		/**
		 * @return the expectedArgumentOVs : this list will be used by {@link #removeIncompatibleOVs()} 
		 * in order to filter out from {@link #getEvaluationList()} those values whose ordinary variables don't match
		 * this list. If null, then this will be ignored. This is particularly important when the resident node
		 * has 2 input nodes as its parents, but these input nodes are related to the same resident node 
		 * (so the LPD compiler can distinguish them only from its arguments -- namely the OVs).
		 */
		public List<OrdinaryVariable> getExpectedArgumentOVs() {
			return expectedArgumentOVs;
		}

		/**
		 * @param expectedArgumentOVs the expectedArgumentOVs to set : this list will be used by {@link #removeIncompatibleOVs()} 
		 * in order to filter out from {@link #getEvaluationList()} those values whose ordinary variables don't match
		 * this list. If null, then this will be ignored. This is particularly important when the resident node
		 * has 2 input nodes as its parents, but these input nodes are related to the same resident node 
		 * (so the LPD compiler can distinguish them only from its arguments -- namely the OVs).
		 */
		public void setExpectedArgumentOVs(List<OrdinaryVariable> expectedArgumentOVs) {
			this.expectedArgumentOVs = expectedArgumentOVs;
		}

		
		
	}
	
	/**
	 * This class represents some assignment of 
	 * a possible state ({@link TempTableProbabilityCell#getPossibleValue()})
	 * to a probability ({@link TempTableProbabilityCell#getProbability()})
	 * @author Shou Matsumoto
	 */
	public class TempTableProbabilityCell {
		private Entity possibleValue = null;
		private IExpressionValue probability = null;
		
		/**
		 * Represents a simple entry at a temporaly table representation (the
		 * value and its probability pair)
		 * @param possibleValue
		 * @param probability
		 */
		public TempTableProbabilityCell (Entity possibleValue , IExpressionValue probability) {
			this.possibleValue = possibleValue;
			this.probability = probability;
		}
		public Entity getPossibleValue() {
			return possibleValue;
		}
		public void setPossibleValue(Entity possibleValue) {
			this.possibleValue = possibleValue;
		}

		/**
		 * This is a syntax sugar for 
		 * {@link #getProbability()} and {@link IExpressionValue#getNumber()}.
		 * */
		public float getProbabilityValue() throws InvalidProbabilityRangeException {
			return probability.getNumber();
		}
		public IExpressionValue getProbability() {
			return probability;
		}
		public void setProbability(IExpressionValue probability) {
			this.probability = probability;
		}		
	}
	
	/**
	 * Interface for classes representing terms in a expression in LPD.
	 * @author Shou Matsumoto
	 */
	public abstract class IExpressionValue {
		/**
		 * @return: a string representation of a term in a expression (e.g. value between [0,1] for probability).
		 * It's a string so that non-numeric values can also be used.
		 */
		public abstract String getValue() throws InvalidProbabilityRangeException;
		
		/**
		 * The number {@link #getValue()} stands for, or NaN if it is not a number. Terms that compute a number override this
		 * to give it without going through a string: a table asks for each of its cells, and writing and reading strings took
		 * a tenth of the time of a query (#2684). An override must give exactly the float that reading the string gives.
		 * @return the value as a float; NaN if it isn't a number
		 * @throws InvalidProbabilityRangeException as {@link #getValue()}
		 */
		public float getNumber() throws InvalidProbabilityRangeException {
			String text = getValue();
			if (text.isEmpty()) {
				return Float.NaN;	// "cannot be calculated now": common, and an exception for each is slow
			}
			try {
				return Float.parseFloat(text);
			} catch (NumberFormatException e) {
				return Float.NaN;
			}
		}
		
		/**
		 * true if the value is fixed. False if value is
		 * dynamic (values changes depending on SSBN configuration)
		 */
		private boolean isFixedValue = true;

		/**
		 * @return true if the value is fixed. False if value is
		 * dynamic (values changes depending on SSBN configuration)
		 */
		public boolean isFixedValue() {
			return this.isFixedValue;
		}

		/**
		 * @param isFixedValue : true if the value is fixed. False if value is
		 * dynamic (values changes depending on SSBN configuration)
		 */
		public void setFixedValue(boolean isFixedValue) {
			this.isFixedValue = isFixedValue;
		}
		
		/**
		 * Subclasses must overwrite this method for representing non-numeric values in expressions.
		 * @return : true if this value represents a numeric value. False otherwise.
		 */
		public abstract boolean isNumeric();
	}
	
	/**
	 * Class representing a string label.
	 * @author Shou Matsumoto
	 */
	public class SimpleStringValue extends IExpressionValue {
		
		private String value = "";
		
		/**
		 * @param value : to be returned by {@link #getValue()}
		 */
		public SimpleStringValue(String value) {
			super();
			this.value = value;
		}

		/*
		 * (non-Javadoc)
		 * @see unbbayes.prs.mebn.compiler.Compiler.IExpressionValue#getValue()
		 */
		public String getValue() throws InvalidProbabilityRangeException {
			return value;
		}
		
		/**
		 * @param value the value to set
		 */
		public void setValue(String value) {
			this.value = value;
		}

		/*
		 * (non-Javadoc)
		 * @see unbbayes.prs.mebn.compiler.Compiler.IExpressionValue#isNumeric()
		 */
		public boolean isNumeric() {
			return false;
		}
		
	}
	
	/**
	 * Class representing a number (probability)
	 * @author Shou Matsumoto
	 */
	public class SimpleProbabilityValue extends IExpressionValue {
		private float value = Float.NaN;
		/**
		 * Represents a simple float value for a probability
		 * @param value
		 */
		SimpleProbabilityValue (float value) {
			this.value = value;
			this.setFixedValue(true);
		}
		public String getValue() throws InvalidProbabilityRangeException {
			return ""+this.value;
		}
		
		@Override
		public float getNumber() {
			return this.value;
		}
		
		/*
		 * (non-Javadoc)
		 * @see unbbayes.prs.mebn.compiler.Compiler.IExpressionValue#isNumeric()
		 */
		public boolean isNumeric() { return true;}
	}
	
	public class UniformComplementProbabilityValue extends IExpressionValue {

		private TempTableHeaderCell currentHeader;
//		private Entity entity;

		public UniformComplementProbabilityValue(TempTableHeaderCell currentHeader, Entity entity) {
			this.currentHeader = currentHeader;
//			this.entity = entity;
		}

		public String getValue() throws InvalidProbabilityRangeException {
			return "" + getNumber();
		}
		
		@Override
		public float getNumber() throws InvalidProbabilityRangeException {
			if (currentHeader == null || getSSBNNode() == null || getSSBNNode().getProbNode() == null) {
				return 0;
			}
			float sumOtherStates = 0;
			int declaredStates = 0;
			for (TempTableProbabilityCell cell : currentHeader.getCellList()) {
				if (this.getClass().isAssignableFrom(cell.getProbability().getClass())) {
					continue;	// ignore cells that are also dynamic like this class
				}
				declaredStates++;
				sumOtherStates += cell.getProbabilityValue();
			}
			if (Float.isNaN(sumOtherStates) || declaredStates <= 0 || sumOtherStates >= 1) {
				return 0;
			}
			return ((1-sumOtherStates)/(getSSBNNode().getProbNode().getStatesSize() - declaredStates));
		}
		

		/*
		 * (non-Javadoc)
		 * @see unbbayes.prs.mebn.compiler.Compiler.IExpressionValue#isNumeric()
		 */
		public boolean isNumeric() { return true;}
	}
	
	/**
	 * Class of binary (2-argument) operation, like *,/,+,-
	 * @author Shou Matsumoto
	 */
	public abstract class MathOperationProbabilityValue extends IExpressionValue {
		protected IExpressionValue op1 = null;
		protected IExpressionValue op2 = null;
		
		public abstract String getValue() throws InvalidProbabilityRangeException;

		/*
		 * (non-Javadoc)
		 * @see unbbayes.prs.mebn.compiler.Compiler.IExpressionValue#isNumeric()
		 */
		public boolean isNumeric() {
			if (op1 != null && op2 != null) {
				return op1.isNumeric() && op2.isNumeric();
			}
			return true;
		}
	}
	
	/**
	 * Class of "+" operation
	 * @author Shou Matsumoto
	 */
	public class AddOperationProbabilityValue extends MathOperationProbabilityValue {
		AddOperationProbabilityValue(IExpressionValue op1 , IExpressionValue op2) {
			this.op1 = op1;
			this.op2 = op2;
			this.setFixedValue(op1.isFixedValue()?op2.isFixedValue():false);
		}
		@Override
		public String getValue() throws InvalidProbabilityRangeException {
			try {
				return "" + (Float.parseFloat(this.op1.getValue()) + Float.parseFloat(this.op2.getValue()));
			} catch (NumberFormatException e) {}
			return "";
		}		
		@Override
		public float getNumber() throws InvalidProbabilityRangeException {
			float number1 = this.op1.getNumber();
			return Float.isNaN(number1) ? Float.NaN : number1 + this.op2.getNumber();
		}
	}
	
	/**
	 * Class of "-" (binary) operation
	 * @author Shou Matsumoto
	 */
	public class SubtractOperationProbabilityValue extends MathOperationProbabilityValue {
		SubtractOperationProbabilityValue(IExpressionValue op1 , IExpressionValue op2) {
			this.op1 = op1;
			this.op2 = op2;

			this.setFixedValue(op1.isFixedValue()?op2.isFixedValue():false);
		}
		@Override
		public String getValue() throws InvalidProbabilityRangeException {
			try {
				return "" + (Float.parseFloat(this.op1.getValue()) - Float.parseFloat(this.op2.getValue()));
			} catch (NumberFormatException e) {}
			return "";
		}		
		@Override
		public float getNumber() throws InvalidProbabilityRangeException {
			float number1 = this.op1.getNumber();
			return Float.isNaN(number1) ? Float.NaN : number1 - this.op2.getNumber();
		}
	}
	
	/**
	 * Class of "*" operation
	 * @author Shou Matsumoto
	 */
	public class MultiplyOperationProbabilityValue extends MathOperationProbabilityValue {
		MultiplyOperationProbabilityValue(IExpressionValue op1 , IExpressionValue op2) {
			this.op1 = op1;
			this.op2 = op2;
			this.setFixedValue(op1.isFixedValue()?op2.isFixedValue():false);
		}
		@Override
		public String getValue() throws InvalidProbabilityRangeException {
			try {
				return "" + (Float.parseFloat(this.op1.getValue()) * Float.parseFloat(this.op2.getValue()));
			} catch (NumberFormatException e) {}
			return "";
		}		
		@Override
		public float getNumber() throws InvalidProbabilityRangeException {
			float number1 = this.op1.getNumber();
			return Float.isNaN(number1) ? Float.NaN : number1 * this.op2.getNumber();
		}
	}
	
	/**
	 * Class of "/" operation
	 * @author Shou Matsumoto
	 */
	public class DivideOperationProbabilityValue extends MathOperationProbabilityValue {
		DivideOperationProbabilityValue(IExpressionValue op1 , IExpressionValue op2) {
			this.op1 = op1;
			this.op2 = op2;
			this.setFixedValue(op1.isFixedValue()?op2.isFixedValue():false);
		}
		@Override
		public String getValue() throws InvalidProbabilityRangeException {
			try {
				return "" + (Float.parseFloat(this.op1.getValue()) / Float.parseFloat(this.op2.getValue()));
			} catch (NumberFormatException e) {}
			return "";
		}		
		@Override
		public float getNumber() throws InvalidProbabilityRangeException {
			float number1 = this.op1.getNumber();
			return Float.isNaN(number1) ? Float.NaN : number1 / this.op2.getNumber();
		}
	}
	
	/**
	 * Class of "-" (unary) operation
	 * @author Shou Matsumoto
	 */
	public class NegativeOperationProbabilityValue extends MathOperationProbabilityValue {
		NegativeOperationProbabilityValue(IExpressionValue op1) {
			this.op1 = op1;
			this.op2 = op1;
			this.setFixedValue(op1.isFixedValue());
		}
		@Override
		public String getValue() throws InvalidProbabilityRangeException {
			try {
				return "" + ( -Float.parseFloat(this.op1.getValue()) );
			} catch (NumberFormatException e) {}
			return "";
		}		
		@Override
		public float getNumber() throws InvalidProbabilityRangeException {
			return -this.op1.getNumber();
		}
	}
	
	/**
	 * This class wrapps/adapts a {@link IUserDefinedFunctionBuilder} to {@link IExpressionValue}
	 * @author Shou Matsumoto
	 */
	public class ExternalFunctionProbabilityValue extends IExpressionValue {
		
		private IUserDefinedFunctionBuilder functionBuilder;

		public ExternalFunctionProbabilityValue(IUserDefinedFunctionBuilder functionBuilder) {
			this.functionBuilder = functionBuilder;
		}

		/** Delegates to {@link IUserDefinedFunction#getResult()} */
		public String getValue() throws InvalidProbabilityRangeException {
			IUserDefinedFunctionBuilder builder = getFunctionBuilder();
			IUserDefinedFunction func = builder.buildUserDefinedFunction();
			String result = func.getResult();
			if (result != null) {
				return result;
			}
			return "";
		}

		public IUserDefinedFunctionBuilder getFunctionBuilder() {return functionBuilder;}
		public void setFunctionBuilder(IUserDefinedFunctionBuilder functionBuilder) {this.functionBuilder = functionBuilder;}
		
		/*
		 * (non-Javadoc)
		 * @see unbbayes.prs.mebn.compiler.Compiler.IExpressionValue#isNumeric()
		 */
		public boolean isNumeric() {
			try {
				float ret = Float.parseFloat(getValue());
				return !Float.isNaN(ret);
			} catch (InvalidProbabilityRangeException e) {
			} catch (NumberFormatException e) {}
			return false;
		}
	}
	
	public class CardinalityProbabilityValue extends IExpressionValue {
		//private float value = Float.NaN;
		private String varSetName = null;		
		//private SSBNNode thisNode = null;
		
		private TempTableHeaderCell currentHeader = null;
		
		/**
		 * Represents a probability value from cardinality function
		 * It calculates the value using thisNode's parents set
		 * @param currentHeader: its currentParentSetMap should contain all considered parents at
		 * that point, mapped by resident's name and each elements should be lists of nodes
		 * containing SAME strong OV instances (e.g. ST0)
		 */
		CardinalityProbabilityValue (TempTableHeaderCell currentHeader, String varsetname) {
			this.currentHeader = currentHeader;
			this.varSetName= varsetname;
			this.setFixedValue(false);
		}

		public String getValue() throws InvalidProbabilityRangeException {
			
			if (this.currentHeader == null) {
				return "";
			}
			if (getSSBNNode() == null) {
				return "";
			}
			
			// if argument was not provided (i.e. it was "CARDINALITY()"), simply return total number of parents
			if (this.varSetName == null || this.varSetName.trim().isEmpty()) {
				return ""+getSSBNNode().getParents().size();
			}
			
			// look for the upper if clauses which has matching varsetname
			TempTableHeaderCell matchingHeader = this.currentHeader;
			while (!matchingHeader.getVarsetname().equalsIgnoreCase(this.varSetName)) {
				try{
					matchingHeader = (TempTableHeaderCell)matchingHeader.getUpperClause();
				} catch (ClassCastException e) {
					// we found a container other than TempTableHeaderCell
					// probably, it is a TempTable
					// so, there was no perfect match for varsetname...
					return "0";
				}
			}
			
			// if we reach this code, we found a perfect match for varsetname
			return ""+matchingHeader.getValidParentSetCount();
		}

		/*
		 * (non-Javadoc)
		 * @see unbbayes.prs.mebn.compiler.Compiler.IExpressionValue#isNumeric()
		 */
		public boolean isNumeric() { return true;}
	}
	
	
	public class ComparisionProbabilityValue extends IExpressionValue {
		private IExpressionValue arg0 = null;
		private IExpressionValue arg1 = null;
		private boolean isMax = false;
		/**
		 * Represents a comparision function between two values (MAX or MIN)
		 * @param arg0
		 * @param arg1
		 * @param isMax true if it represents a MAX function. If false, it represents a MIN
		 * function.
		 */
		ComparisionProbabilityValue (IExpressionValue arg0, IExpressionValue arg1, boolean isMax) {
			this.arg0 = arg0;
			this.arg1 = arg1;
			this.isMax = isMax;
			this.setFixedValue(arg0.isFixedValue()?arg1.isFixedValue():false);
		}
		public String getValue() throws InvalidProbabilityRangeException {
			Float prob0 = Float.NaN;
			try {
				prob0 = Float.parseFloat(this.arg0.getValue());
			} catch (NumberFormatException e) {
				prob0 = Float.NaN;
			}
			if (Float.isNaN(prob0)) {
				return "";
			}
			
			Float prob1 = Float.NaN;
			try {
				prob1 = Float.parseFloat(this.arg1.getValue());
			} catch (NumberFormatException e) {
				prob1 = Float.NaN;
			}
			if (Float.isNaN(prob1)) {
				return "";
			}
			
			/*
			 * the code below has the same meaning of:
			 * if (isMax) {
			 * 		if (prob0 > prob1) {
			 * 			return prob0;
			 * 		} else {
			 * 			return prob1;
			 * 		}
			 * } else {
			 * 		if (prob0 < prob1) {
			 * 			return prob0;
			 * 		} else {
			 * 			return prob1;
			 * 		}
			 * }
			 * 
			 */
			if (this.isMax == (prob0 > prob1)) {				
				return ""+prob0;
			} else {
				return ""+prob1;
			}
		}
		
		@Override
		public float getNumber() throws InvalidProbabilityRangeException {
			float number0 = this.arg0.getNumber();
			if (Float.isNaN(number0)) {
				return Float.NaN;
			}
			float number1 = this.arg1.getNumber();
			if (Float.isNaN(number1)) {
				return Float.NaN;
			}
			return this.isMax == (number0 > number1) ? number0 : number1;
		}
		
		/*
		 * (non-Javadoc)
		 * @see unbbayes.prs.mebn.compiler.Compiler.IExpressionValue#isNumeric()
		 */
		public boolean isNumeric() {
			if (arg0 != null && arg1 != null) {
				return arg0.isNumeric() && arg1.isNumeric();
			}
			return true;
		}

	}

	/**
	 * An alternative (compact) way to represent a particular state of
	 * a SSBNNode, by storing its current value (entity) and its current 
	 * arguments (arguments).
	 * For instance, if SSBNNode = DangerToSelf((st,ST0),(t,T0)) = [Phaser2Range |
	 * PulseCannonRange | TorpedoRange], then a possible value of EntityAndArguments 
	 * would be (Phaser2Range;[(st,ST0),(t,T0)]), which means that DangerToSelf
	 * is at value Phaser2Range when its arguments st=T0 and t=T0.
	 */
	public class EntityAndArguments {
		private Entity entity = null;
		List<OVInstance> arguments = null;
		/**
		 * Creates an alternative (compact) way to represent a particular state of
		 * a SSBNNode, by storing its current value (entity) and its current 
		 * arguments (arguments).
		 * For instance, if SSBNNode = DangerToSelf((st,ST0),(t,T0)) = [Phaser2Range |
		 * PulseCannonRange | TorpedoRange], then a possible value of EntityAndArguments 
		 * would be (Phaser2Range;[(st,ST0),(t,T0)]), which means that DangerToSelf
		 * is at value Phaser2Range when its arguments st=T0 and t=T0.
		 * @param entity
		 * @param arguments
		 */
		public EntityAndArguments (Entity entity, List<OVInstance> arguments) {
			this.entity = entity;
			this.arguments = arguments;
		}
		/**
		 * @return the entity
		 */
		public Entity getEntity() {
			return entity;
		}
		/**
		 * @param entity the entity to set
		 */
		public void setEntity(Entity entity) {
			this.entity = entity;
		}
		/**
		 * @return the arguments
		 */
		public List<OVInstance> getArguments() {
			return arguments;
		}
		/**
		 * @param arguments the arguments to set
		 */
		public void setArguments(List<OVInstance> arguments) {
			this.arguments = arguments;
		}
		/* (non-Javadoc)
		 * @see java.lang.Object#toString()
		 */
		public String toString() {
			
			return this.getEntity() + " = " +  this.arguments;
		}
	}



	/**
	 * If this class' constructor should return a singleton or not
	 * @return the singleton
	 */
	public static Boolean getSingleton() {
		return singleton;
	}


	/**
	 * If this class' constructor should return a singleton or not
	 * @param singleton the singleton to set
	 */
	public static void setSingleton(Boolean singleton) {
		Compiler.singleton = singleton;
	}


	/**
	 * This is a datastructure to store cache of CPTs used in {@link #generateLPD(SSBNNode)}
	 * @return the nameToParentProbValuesCache
	 */
	public Map<String, Map<List<INode>, IProbabilityFunction>> getNameToParentProbValuesCache() {
		return nameToParentProbValuesCache;
	}


	/**
	 * This is a datastructure to store cache of CPTs used in {@link #generateLPD(SSBNNode)}
	 * @param nameToParentProbValuesCache the nameToParentProbValuesCache to set
	 */
	public void setNameToParentProbValuesCache(
			Map<String, Map<List<INode>, IProbabilityFunction>> nameToParentProbValuesCache) {
		this.nameToParentProbValuesCache = nameToParentProbValuesCache;
	}


	/**
	 * This method clears all pre-cached compiled values of this compiler. 
	 * Use this method to guarantee that {@link #generateLPD(SSBNNode)} re-compiles
	 * LPD script (e.g. when the LPD script has been changed).
	 * It just removes the content of {@link #getNameToParentProbValuesCache()}.
	 * @see unbbayes.prs.mebn.compiler.ICompiler#clearCache()
	 */
	public void clearCache() {
		if (this.getNameToParentProbValuesCache() != null) {
			this.getNameToParentProbValuesCache().clear();
//			System.gc();
		}
	}


	/**
	 * Comparator used for {@link TreeMap}, which are the values in {@link #getNameToParentProbValuesCache()}
	 * @return the cacheParentsComparator
	 */
	public Comparator<List<INode>> getCacheParentsComparator() {
		return cacheParentsComparator;
	}


	/**
	 * *
	 * Comparator used for {@link TreeMap}, which are the values in {@link #getNameToParentProbValuesCache()}
	 * @param cacheParentsComparator the cacheParentsComparator to set
	 */
	public void setCacheParentsComparator(
			Comparator<List<INode>> cacheParentsComparator) {
		this.cacheParentsComparator = cacheParentsComparator;
	}


	/**
	 * @return : true if varSetName must use exact match for strong OVs. 
	 * False if all parents containing at least one of the OVs will be considered.
	 * @see TempTableHeaderCell#cleanUpByVarSetName(SSBNNode)
	 * @see TempTableHeaderCell#isParentSetName(String)
	 * @see #varsetname()
	 */
	public boolean isExactMatchStrongOV() {
		return isExactMatchStrongOV;
	}


	/**
	 * @param isExactMatchStrongOV : true if varSetName must use exact match for strong OVs. 
	 * False if all parents containing at least one of the OVs will be considered.
	 * @see TempTableHeaderCell#cleanUpByVarSetName(SSBNNode)
	 * @see TempTableHeaderCell#isParentSetName(String)
	 * @see #varsetname()
	 */
	public void setExactMatchStrongOV(boolean isExactMatchStrongOV) {
		this.isExactMatchStrongOV = isExactMatchStrongOV;
	}
	

	/**
	 * This is just a wrapper method.
	 * @return this.getNode().getMFrag().getMultiEntityBayesianNetwork()
	 */
	public MultiEntityBayesianNetwork getMEBN() {
		try {
			return this.getNode().getMFrag().getMultiEntityBayesianNetwork();
		} catch (NullPointerException npe) {
			try {
				Debug.println(this.getClass(), this.getNode() + " has no link to MEBN.", npe);
			} catch (Throwable t) {
				npe.printStackTrace();
				t.printStackTrace();
			}
		}
		return null;
	}
	

	/**
	 * This method is can be used with {@link #restoreMemento()}
	 * in order to undo changes.
	 * If you implement this method, you should also implement {@link #restoreMemento(Object)}
	 * in order to treat the returned object consistently.
	 * E.g. <br/>
	 *   memento = getMemento();<br/>
	 *   // do changes<br/>
	 *   restoreMemento(memento);// undo changes<br/>
	 * @return the current state of the compiler.
	 */
	public Object getMemento() {
		Map<String, Object> memento = new HashMap<String, Object>();
		memento.put("index", this.index);
		memento.put("look", this.look);
		memento.put("value", new String(this.value));
		memento.put("noCaseChangeValue", new String(this.noCaseChangeValue));
		memento.put("token", this.token);
		return memento;
	}
	

	/**
	 * This method can be used with {@link #getMemento()} in order to undo changes.
	 * If you implement this method, you should also implement {@link #getMemento()}
	 * in order to treat the parameter object consistently.
	 * E.g. <br/>
	 *   memento = getMemento();<br/>
	 *   // do changes<br/>
	 *   restoreMemento(memento);// undo changes<br/>
	 * @param memento
	 */
	public void restoreMemento(Object memento) {
		@SuppressWarnings("unchecked")
		Map<String, Object> temp = (Map<String, Object>)memento;
		this.index = (Integer)(temp.get("index"));
		this.look = (Character) temp.get("look");
		this.value = (String) temp.get("value");
		this.noCaseChangeValue = (String) temp.get("noCaseChangeValue");
		this.token = (Character) temp.get("token");
	}


	/**
	 * @return the resource
	 */
	public static ResourceBundle getResource() {
		return resource;
	}


	/**
	 * @param resource the resource to set
	 */
	public static void setResource(ResourceBundle resource) {
		Compiler.resource = resource;
	}


	/**
	 * @return the look
	 */
	protected char getLook() {
		return this.look;
	}


	/**
	 * @param look the look to set
	 */
	protected void setLook(char look) {
		this.look = look;
	}


	/**
	 * @return the text
	 */
	protected char[] getText() {
		return this.text;
	}


	/**
	 * @param text the text to set
	 */
	protected void setText(char[] text) {
		this.text = text;
	}


	/**
	 * @return the kwlist
	 */
	protected String[] getKwlist() {
		return this.kwlist;
	}


	/**
	 * @param kwlist the kwlist to set
	 */
	protected void setKwlist(String[] kwlist) {
		this.kwlist = kwlist;
	}


	/**
	 * @return the kwcode
	 */
	protected char[] getKwcode() {
		return this.kwcode;
	}


	/**
	 * @param kwcode the kwcode to set
	 */
	protected void setKwcode(char[] kwcode) {
		this.kwcode = kwcode;
	}


	/**
	 * @return the token
	 */
	protected char getToken() {
		return this.token;
	}


	/**
	 * @param token the token to set
	 */
	protected void setToken(char token) {
		this.token = token;
	}


	/**
	 * @return the value
	 */
	protected String getValue() {
		return this.value;
	}


	/**
	 * @param value the value to set
	 */
	protected void setValue(String value) {
		this.value = value;
	}


	/**
	 * @return the noCaseChangeValue
	 */
	protected String getNoCaseChangeValue() {
		return this.noCaseChangeValue;
	}


	/**
	 * @param noCaseChangeValue the noCaseChangeValue to set
	 */
	protected void setNoCaseChangeValue(String noCaseChangeValue) {
		this.noCaseChangeValue = noCaseChangeValue;
	}


	/**
	 * @return the ssbnnode
	 */
	protected SSBNNode getSsbnnode() {
		return this.ssbnnode;
	}


	/**
	 * @param ssbnnode the ssbnnode to set
	 */
	protected void setSsbnnode(SSBNNode ssbnnode) {
		this.ssbnnode = ssbnnode;
	}


	/**
	 * <pre>
	 * This temporally represents a parsed CPT, to make potential table generation easier, like:
	 * 
	 * (TempTableHeaderCell)      (TempTableHeaderCell)      (TempTableHeaderCell)
	 *          |                          |                            |
	 * (TempTableProbabilityCell) (TempTableProbabilityCell) (TempTableProbabilityCell)
	 *          |                          |                            |
	 * (TempTableProbabilityCell) (TempTableProbabilityCell) (TempTableProbabilityCell)
	 *          |                          |                            |
	 * (TempTableProbabilityCell) (TempTableProbabilityCell) (TempTableProbabilityCell)
	 *          |                          |                            |
	 * (TempTableProbabilityCell) (TempTableProbabilityCell) (TempTableProbabilityCell)
	 * </pre>
	 * 
	 * Where TempTableHeaderCell contains the parent and its expected value in the
	 * table. TempTableProbabilityCell represents a possible value of THIS node and
	 * its occurrence probability.
	 * 
	 * @return the tempTable
	 */
	protected TempTable getTempTable() {
		return this.tempTable;
	}


	/**
	 * <pre>
	 * This temporally represents a parsed CPT, to make potential table generation easier, like:
	 * 
	 * (TempTableHeaderCell)      (TempTableHeaderCell)      (TempTableHeaderCell)
	 *          |                          |                            |
	 * (TempTableProbabilityCell) (TempTableProbabilityCell) (TempTableProbabilityCell)
	 *          |                          |                            |
	 * (TempTableProbabilityCell) (TempTableProbabilityCell) (TempTableProbabilityCell)
	 *          |                          |                            |
	 * (TempTableProbabilityCell) (TempTableProbabilityCell) (TempTableProbabilityCell)
	 *          |                          |                            |
	 * (TempTableProbabilityCell) (TempTableProbabilityCell) (TempTableProbabilityCell)
	 * </pre>
	 * 
	 * Where TempTableHeaderCell contains the parent and its expected value in the
	 * table. TempTableProbabilityCell represents a possible value of THIS node and
	 * its occurrence probability.
	 * 
	 * @param tempTable the tempTable to set
	 */
	protected void setTempTable(TempTable tempTable) {
		this.tempTable = tempTable;
	}


	/**
	 * @return the originalTextLength
	 */
	protected int getOriginalTextLength() {
		return this.originalTextLength;
	}


	/**
	 * @param originalTextLength the originalTextLength to set
	 */
	protected void setOriginalTextLength(int originalTextLength) {
		this.originalTextLength = originalTextLength;
	}


	/**
	 * @param index the index to set
	 */
	protected void setIndex(int index) {
		this.index = index;
	}


	/**
	 * @return if true, then this compiler is assuming declaration of normalized values (i.e. probabilities).
	 * If false, then this compiler is assuming declaration of non-normalized values (e.g. utility)
	 */
	public boolean isToNormalize() {
		return isToNormalize;
	}


	/**
	 * @param isToNormalize : if true, then this compiler is assuming declaration of normalized values (i.e. probabilities).
	 * If false, then this compiler is assuming declaration of non-normalized values (e.g. utility)
	 */
	public void setToNormalize(boolean isToNormalize) {
		this.isToNormalize = isToNormalize;
	}


	/**
	 * @return the tableNormalizer : this is a {@link ITableFunction} responsible for normalizing a CPT at the end of {@link #getCPT()}.
	 * By default this is {@link #DEFAULT_NORMALIZE_TABLE_FUNCTION}
	 */
	public ITableFunction getTableNormalizer() {
		if (tableNormalizer == null) {
			tableNormalizer = DEFAULT_NORMALIZE_TABLE_FUNCTION;
		}
		return tableNormalizer;
	}


	/**
	 * @param tableNormalizer : this is a {@link ITableFunction} responsible for normalizing a CPT at the end of {@link #getCPT()}.
	 * By default this is {@link #DEFAULT_NORMALIZE_TABLE_FUNCTION}
	 */
	public void setTableNormalizer(ITableFunction tableNormalizer) {
		this.tableNormalizer = tableNormalizer;
	}


	/**
	 * @return the userFunctionPluginManager : this is used for loading user-defined functions.
	 * @see #function()
	 * @see #init(String, boolean)
	 */
	public UserDefinedFunctionPluginManager getUserFunctionPluginManager() {
		return userFunctionPluginManager;
	}


	/**
	 * @param userFunctionPluginManager : this is used for loading user-defined functions.
	 * @see #function()
	 * @see #init(String, boolean)
	 */
	public void setUserFunctionPluginManager(UserDefinedFunctionPluginManager userFunctionPluginManager) {
		this.userFunctionPluginManager = userFunctionPluginManager;
	}

	/*
	 * (non-Javadoc)
	 * @see unbbayes.prs.mebn.compiler.ICompiler#getKeyWords()
	 */
	public Collection<String> getKeyWords() {
		Collection<String> ret = new HashSet<String>();
		
		// basic keywords
		ret.add("any");
		ret.add("all");
		ret.add("have");
		ret.add("if");
		ret.add("else");
		ret.add("MIN");
		ret.add("MAX");
		ret.add("CARDINALITY");
		ret.add("UNIFORM");
		ret.add("=");
		ret.add("&");
		ret.add("|");
		ret.add("~");
		ret.add(",");
		ret.add(";");
		
		// possible states of this node
		for (Entity possibleValue : getNode().getPossibleValueList()) {
			ret.add(possibleValue.getName());
		}
		// arguments (limited to ordinary variables) of this node
		for (OrdinaryVariable ov : getNode().getOrdinaryVariablesInArgument()) {
			ret.add(ov.getName());
		}
		

		
		// handle  parents
		for (ResidentNode parent : getNode().getResidentNodeFatherList()) {
			ret.add(parent.getName());
			// add possible states
			for (Entity possibleValue : parent.getPossibleValueList()) {
				ret.add(possibleValue.getName());
			}
			// add argument OVs
			for (OrdinaryVariable ov : parent.getOrdinaryVariablesInArgument()) {
				ret.add(ov.getName());
			}
		}
		// handle input parents
		for (InputNode parent : getNode().getParentInputNodesList()) {
			ret.add(parent.getResidentNodePointer().getResidentNode().getName());
			// add possible states
			for (Entity possibleValue : parent.getResidentNodePointer().getResidentNode().getPossibleValueList()) {
				ret.add(possibleValue.getName());
			}
			// add argument OVs
			for (OrdinaryVariable ov : parent.getOrdinaryVariablesInArgument()) {
				ret.add(ov.getName());
			}
		}
		

		// external functions
		for (IUserDefinedFunctionBuilder functionBuilder : getUserFunctionPluginManager().getFunctionBuilders()) {
			ret.add(functionBuilder.getFunctionName());
		}

		// user-defined variables (if any)
		try {
			this.parse(getNode().getTableFunction());
			TempTable tempTable = getTempTable();
			if (tempTable != null) {
				for (String varName : tempTable.getUserDefinedVariablesRecursively(false).keySet()) {
					ret.add(varName);
				}
			}
		} catch (Exception e) {
			Debug.println(getClass(), e.getMessage(), e);
		}
		
		return ret;
	}

	/*
	 * (non-Javadoc)
	 * @see unbbayes.prs.mebn.compiler.ICompiler#getShorthandKeywords()
	 */
	public Collection<Entry<String, String>> getShorthandKeywords() {
		
		Collection<Entry<String, String>> ret = new ArrayList<>();
		
		// keep track of sample nodes (1st and 2nd parents to be used as placeholders)
		String nodeName = "Node";
		String stateName = "state";
		String nodeName2 = "Node2";
		String stateName2 = "state2";
		String varSetName = "ov1,ov2";
		
		// extract nodeName, stateName, and ovName from 1st and 2nd parents
		try {
			int found = 0;
			// look for resident nodes first
			for (ResidentNode parent : getNode().getResidentNodeFatherList()) {
				if (found <= 0) {
					nodeName = parent.getName();
					stateName = parent.getPossibleValueList().get(0).getName();
					varSetName = null;
					for (OrdinaryVariable ov : parent.getOrdinaryVariablesInArgument()) {
						if (varSetName == null) {
							varSetName = ov.getName();
						} else {
							varSetName += "," + ov.getName();
						}
					}
				} else {
					nodeName2 = parent.getName();
					stateName2 = parent.getPossibleValueList().get(0).getName();
				}
				found++;
				if (found >= 2) {
					break;
				}
			}
			if (found < 2) {
				// look for input nodes
				for (InputNode parent : getNode().getParentInputNodesList()) {
					if (found <= 0) {
						nodeName = parent.getResidentNodePointer().getResidentNode().getName();
						stateName = parent.getResidentNodePointer().getResidentNode().getPossibleValueList().get(0).getName();
						varSetName = null;
						for (OrdinaryVariable ov : parent.getOrdinaryVariablesInArgument()) {
							if (varSetName == null) {
								varSetName = ov.getName();
							} else {
								varSetName += "," + ov.getName();
							}
						}
					} else {
						nodeName2 = parent.getResidentNodePointer().getResidentNode().getName();
						stateName2 = parent.getResidentNodePointer().getResidentNode().getPossibleValueList().get(0).getName();
					}
					found++;
					if (found >= 2) {
						break;
					}
				}
			}
		} catch (Exception e) {
			Debug.println(getClass(), e.getMessage(), e);
		}
		
		// if-then-else
		
		ret.add(Collections.singletonMap(
				"any",
				"if any "+varSetName+" have ("+nodeName+"="+stateName+") []").entrySet().iterator().next());
		ret.add(Collections.singletonMap(
				"all",
				"if all "+varSetName+" have ("+nodeName+"="+stateName+") []").entrySet().iterator().next());
		ret.add(Collections.singletonMap(
				"if",
				"if any "+varSetName+" have ("+nodeName+"="+stateName+") []").entrySet().iterator().next());
		ret.add(Collections.singletonMap(
				"if",
	    		"if all "+varSetName+" have ("+nodeName+"="+stateName+") []").entrySet().iterator().next());
		ret.add(Collections.singletonMap(
	    		"else",
	    		"else []").entrySet().iterator().next());
		ret.add(Collections.singletonMap(
	    		"else",
	    		"else if any "+varSetName+" have ("+nodeName+"="+stateName+") []").entrySet().iterator().next());
		ret.add(Collections.singletonMap(
	    		"else",
	    		"else if all "+varSetName+" have ("+nodeName+"="+stateName+") []").entrySet().iterator().next());
//		ret.add(Collections.singletonMap(
//				"default",
//				"[]").entrySet().iterator().next());
		
		// built in functions
		ret.add(Collections.singletonMap(
	    		"min",
	    		"MIN(exp1 ; exp2)").entrySet().iterator().next());
		ret.add(Collections.singletonMap(
	    		"max",
	    		"MAX(exp1 ; exp2)").entrySet().iterator().next());
		ret.add(Collections.singletonMap(
	    		"cardinality",
	    		"CARDINALITY("+varSetName+")").entrySet().iterator().next());
		ret.add(Collections.singletonMap( 
	    		"cardinality",
	    		"CARDINALITY()").entrySet().iterator().next());
		ret.add(Collections.singletonMap( 
				"uniform",
				"UNIFORM()").entrySet().iterator().next());
		
		// external functions
		for (IUserDefinedFunctionBuilder functionBuilder : getUserFunctionPluginManager().getFunctionBuilders()) {
			ret.add(Collections.singletonMap( 
					functionBuilder.getFunctionName(),
					functionBuilder.getFunctionName() + "(arg1,arg2,...)").entrySet().iterator().next());
		}
		
		// boolean operators
		ret.add(Collections.singletonMap(
				"=",
				"name = value").entrySet().iterator().next());
		ret.add(Collections.singletonMap(
				"equal",
				"name = value").entrySet().iterator().next());
		ret.add(Collections.singletonMap(
				"~",
				" ~ " + nodeName).entrySet().iterator().next());
		ret.add(Collections.singletonMap(
				"not",
				" ~ " + nodeName).entrySet().iterator().next());
		ret.add(Collections.singletonMap(
				"&",
				nodeName + " = " + stateName + " & " + nodeName2 + " = " + stateName2).entrySet().iterator().next());
		ret.add(Collections.singletonMap(
				"and",
				nodeName + " = " + stateName + " & " + nodeName2 + " = " + stateName2).entrySet().iterator().next());
		ret.add(Collections.singletonMap(
				"|",
				nodeName + " = " + stateName + " | " + nodeName2 + " = " + stateName2).entrySet().iterator().next());
		ret.add(Collections.singletonMap(
				"or",
				nodeName + " = " + stateName + " | " + nodeName2 + " = " + stateName2).entrySet().iterator().next());
		
		
		
		
		
		// ParentName = parentState
		// Parent = ov
		//Parent1 = Parent2
		for (ResidentNode parent : getNode().getResidentNodeFatherList()) {
			// get the 1st state
			String state = "state";	// if no state is found, simply use this default value
			List<Entity> possibleValues = parent.getPossibleValueList();
			if (possibleValues!= null && !possibleValues.isEmpty()) {
				state = possibleValues.get(0).getName();
			}
			ret.add(Collections.singletonMap(
					parent.getName(),
					parent.getName() + " = " + state).entrySet().iterator().next());
			ret.add(Collections.singletonMap(
					parent.getName(),
					parent.getName() + " = OV" ).entrySet().iterator().next());
			
			try {
				// !parent.getName().equals(nodeName)
				if (!residentNameEquals(parent.getName(), nodeName)) {
					ret.add(Collections.singletonMap(
							parent.getName(),
							parent.getName() + " = " + nodeName).entrySet().iterator().next());
				} else {
					ret.add(Collections.singletonMap(
							parent.getName(),
							parent.getName() + " = " + nodeName2).entrySet().iterator().next());
				}
			} catch (Exception e) {
				Debug.println(getClass(), e.getMessage(), e);
			}
		}
		for (InputNode parent : getNode().getParentInputNodesList()) {
			// get the 1st state
			String state = "state";	// if no state is found, simply use this default value
			List<Entity> possibleValues = parent.getResidentNodePointer().getResidentNode().getPossibleValueList();
			if (possibleValues!= null && !possibleValues.isEmpty()) {
				state = possibleValues.get(0).getName();
			}
			ret.add(Collections.singletonMap(
					parent.getResidentNodePointer().getResidentNode().getName(),
					parent.getResidentNodePointer().getResidentNode().getName() + " = " + state).entrySet().iterator().next());
			ret.add(Collections.singletonMap(
					parent.getResidentNodePointer().getResidentNode().getName(),
					parent.getResidentNodePointer().getResidentNode().getName() + " = OV" ).entrySet().iterator().next());
			
			try {
				// !parent.getResidentNodePointer().getResidentNode().getName().equals(nodeName)
				if (!residentNameEquals(parent.getResidentNodePointer().getResidentNode().getName(), nodeName)
						) {
					ret.add(Collections.singletonMap(
							parent.getResidentNodePointer().getResidentNode().getName(),
							parent.getResidentNodePointer().getResidentNode().getName() + " = " + nodeName).entrySet().iterator().next());
				} else {
					ret.add(Collections.singletonMap(
							parent.getResidentNodePointer().getResidentNode().getName(),
							parent.getResidentNodePointer().getResidentNode().getName() + " = " + nodeName2).entrySet().iterator().next());
				}
			} catch (Exception e) {
				Debug.println(getClass(), e.getMessage(), e);
			}
		}
		
		
		// state = 100%
		try {
			for (Entity possibleValue : getNode().getPossibleValueList()) {
				ret.add(Collections.singletonMap(
						possibleValue.getName(),
						possibleValue.getName() + " = 1").entrySet().iterator().next());
			}
		} catch (Exception e) {
			Debug.println(getClass(), e.getMessage(), e);
		}
		
		
		// create a template with placeholders to be substituted later
		String template = null;
		int numStatesWithoutAbsurd = getNode().getPossibleValueList().size();
		try {
			String absurd = "absurd";
			try {
				// extract the absurd name from mebn
				absurd = getMEBN().getBooleanStatesEntityContainer().getAbsurdStateEntity().getName();
			} catch (Exception e) {
				Debug.println(getClass(), "Failed to extract absurd state from boolean states entity container of MEBN. Extracting from a new instance...", e);
				try {
					// extract the absurd name from new boolean states entity container
					absurd = new BooleanStatesEntityContainer().getAbsurdStateEntity().getName();
				} catch (Exception e2) {
					Debug.println(getClass(), "Failed to extract absurd state from new boolean states entity container. Using default = absurd.", e2);
					absurd = "absurd";
				}
			}
			
			// build distribution
			for (Entity possibleValue : getNode().getPossibleValueList()) {
				if (possibleValue.getName().equalsIgnoreCase(absurd)) {
					numStatesWithoutAbsurd--;
					continue;	// ignore absurd
				}
				if (template == null) {
					template = possibleValue + " = $VALUE_STATE0";
				} else {
					template += " , " + possibleValue + " = $VALUE_DEFAULT";
				}
			}
		} catch (Exception e) {
			Debug.println(getClass(), e.getMessage(), e);
		}
		
		// uniform (excluding absurd)
		try {
			ret.add(Collections.singletonMap( 
					"uniform",
					// just call replaceAll 2 times (to substitute $VALUE_STATE0 and then $VALUE_DEFAULT)
					template.replaceAll(
							"\\$VALUE_STATE0", "" + 1f/numStatesWithoutAbsurd
						).replaceAll(
							"\\$VALUE_DEFAULT", "" + 1f/numStatesWithoutAbsurd)
					).entrySet().iterator().next());	// extract entry
		} catch (Exception e) {
			Debug.println(getClass(), e.getMessage(), e);
		}
		
		// auto-fill by number of 1st state
		try {
			for (int i = 0; i < 100; i += 10) {
				ret.add(Collections.singletonMap( 
						"" + i,
						// just call replaceAll 2 times (to substitute $VALUE_STATE0 and then $VALUE_DEFAULT)
						template.replaceAll(
								"\\$VALUE_STATE0", "" + i/100f
								).replaceAll(
										"\\$VALUE_DEFAULT", "" + (1f-(i/100f))/(numStatesWithoutAbsurd-1f))
						).entrySet().iterator().next());	// extract entry
				
			}
		} catch (Exception e) {
			Debug.println(getClass(), e.getMessage(), e);
		}
		
		try {
			// suggestions to show by default (autocomplete for empty string)
			ret.add(Collections.singletonMap(
					"",
					"if any "+varSetName+" have ("+nodeName+"="+stateName+") ["
							+template.replaceAll(
									"\\$VALUE_STATE0", "" + 1f/numStatesWithoutAbsurd
									).replaceAll(
											"\\$VALUE_DEFAULT", "" + 1f/numStatesWithoutAbsurd)
											+"]").entrySet().iterator().next());
		} catch (Exception e) {
			Debug.println(getClass(), e.getMessage(), e);
		}
		try {
			ret.add(Collections.singletonMap(
					"",
					"[" + template.replaceAll(
							"\\$VALUE_STATE0", "" + 1f/numStatesWithoutAbsurd
							).replaceAll(
									"\\$VALUE_DEFAULT", "" + 1f/numStatesWithoutAbsurd)
									+"]").entrySet().iterator().next());
		} catch (Exception e) {
			Debug.println(getClass(), e.getMessage(), e);
		}
		
		
		return ret;
	}

	/**
	 * This method will append some if-else clauses to the resident node's LPD
	 * script so that if a context node is true it will use the original LPD, and if
	 * it fails then it will use default distribution.
	 * 
	 * For instance, if the original script looks like the following:
	 * 
	 * <pre>
	 * if ... [...]
	 * else [DEFAULT_DISTRIBUTION]
	 * </pre>
	 * 
	 * ...Then, the script will be converted to...
	 * 
	 * <pre>
	 * if all ov have (Context = true) [
	 * 
	 * if ... [...]
	 * else [DEFAULT_DISTRIBUTION]
	 * 
	 * ] else [DEFAULT_DISTRIBUTION]
	 * </pre>
	 * 
	 * @param node   : the owner of the LPD
	 * @param pointer : the parent node (used by the context node to refer to a
	 *                resident node).
	 * 
	 * @see #getSSBNNode()
	 * @see #init(SSBNNode)
	 * @see SSBNNode#getPredicateContextNodeParents()
	 * @see SSBNNode#getTableFunction()
	 * @see SSBNNode#setCustomLPDScript(String)
	 */
	public void augmentLPDScriptForContextParent() {
		
		SSBNNode ssbnNode = this.getSSBNNode();
		
		if (ssbnNode == null) {
			Debug.println(getClass(), "No SSBN node found for compiler " + this);
			return;
		}
		
		ResidentNode resident = ssbnNode.getResident();
		if (resident == null) {
			Debug.println(getClass(), "No resident node found for SSBN Node " + ssbnNode);
			return;
		}
		
		Collection<ResidentNodePointer> contextNodeParents = ssbnNode.getPredicateContextNodeParents();
		if (contextNodeParents == null || contextNodeParents.isEmpty()) {
			// no need to augment this LPD script
			// because there were no parents created from uncertain context nodes.
			Debug.println(getClass(), "Not augmenting LPD script of " + ssbnNode
					+ " because it is not associated with any parent context node.");
			return;
		}
		
		// extract the original LPD script stored in the resident node
		String originalScript = resident.getTableFunction();
		if (originalScript == null || originalScript.trim().isEmpty()) {
			// there is no need to change the script
			// because default and non-default are the same
			Debug.println(getClass(), "LPD script of " + resident
					+ " was not changed because no script was found (uniform distribution will be used by default).");
			return;
		}
		
		// Extract the DEFAULT_DISTRIBUTION.
		// It should contain the '[' and ']'
		String defaultBlock = null;
		if (resident.getCompiler() != null) {
			defaultBlock = resident.getCompiler().getDefaultScriptBlock(originalScript);
		} else {
			Debug.println(getClass(), "Resident node " + resident
					+ " was not associated with any LPD script compiler. A new instance will be created...");
			Compiler compiler = Compiler.getInstance(resident);
			resident.setCompiler(compiler);
			defaultBlock = compiler.getDefaultScriptBlock(originalScript);
		}
		
		// iteratively append if-else clauses to the script
		for (ResidentNodePointer pointer : contextNodeParents) {

			// Reset the script for the scope of current loop...
			// Note: ssbnNode.getTableFunction() returns the original LPD script from
			// the resident node if no custom LPD was set.
			String script = ssbnNode.getTableFunction();
			// The if below is probably redundant...
//			if (script == null || script.trim().isEmpty()) {
//				// there is no need to change the script
//				// because default and non-default are the same
//				Debug.println(getClass(), "LPD script of " + resident
//						+ " was not changed because no script was found (uniform distribution will be used by default).");
//				continue;
//			}

			Debug.println(getClass(),
					"Augmenting LPD script of " + ssbnNode + " based on parent context node " + pointer);
			
			// find any ov to use in the script
			Optional<OrdinaryVariable> anyOV = pointer.getOrdinaryVariableList().stream().findAny();
			if (!anyOV.isPresent()) {
				// this predicate does not have any parents.
				throw new UnsupportedOperationException("Current version cannot handle predicates with no arguments. Context = " + pointer);
			}
			
			// build the new script
			StringBuilder ret = new StringBuilder();
			
			// if all ov have (context = true) [
			ret.append("if all ");
			ret.append(anyOV.get().getName());
			ret.append(" have ( ");
			ret.append(pointer.getResidentNode().getName());
			ret.append(" = true ) [ \n");
			
			// <the original distribution>
			ret.append(script);
			
			// ] else [<copy of the last else block>]
			ret.append("\n ] else ");
			// default block supposedly starts with '[' and ends with ']' already
			ret.append(defaultBlock);
			
			// update the custom LPD that will override the resident's LPD script.
			// Each iteration will append a new if-clause to the custom script.
			ssbnNode.setCustomLPDScript(ret.toString());
		}
		
	}


}
