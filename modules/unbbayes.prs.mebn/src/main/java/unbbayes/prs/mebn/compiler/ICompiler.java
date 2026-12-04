package unbbayes.prs.mebn.compiler;

import java.util.Collection;
import java.util.Map.Entry;

import unbbayes.prs.bn.IProbabilityFunction;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.mebn.compiler.exception.UndeclaredTableException;
import unbbayes.prs.mebn.exception.MEBNException;
import unbbayes.prs.mebn.ssbn.SSBNNode;

public interface ICompiler {

	/**
	 * Initializes compiler. Sets the text to parse by
	 * parse() method
	 * @param text: text to parse
	 * @throws UndeclaredTableException when parameter is empty
	 * @see unbbayes.gui.UnBBayesFrame.prs.mebn.compiler.ICompiler#parse()
	 */
	public abstract void init(String text) ;
	
	/**
	 * Parse the string passed by init method
	 * @see unbbayes.gui.UnBBayesFrame.prs.mebn.compiler.ICompiler#init(String)
	 */
	public abstract void parse() throws MEBNException;
	
	/**
	 * Use this method to determine where the error has occurred
	 * @return Returns the last read index.
	 */
	public abstract int getIndex();
	
	
	/**
	 * generates CPT using a pseudocode.
	 * @param ssbnnode: a SSBN-generation time node containing informations about a
	 * resident node having a pseudocode to parse, every parent-child structure previously
	 * built and a reference to a ProbabilisticNode which the generated CPT should be 
	 * whitten.
	 * @return a reference to the generated PotentialTable (which also can be accessed from
	 * the ProbabilisticNode contained inside the ssbnnode).
	 * @deprecated use {@link #generateLPD(SSBNNode)} instead
	 */
	public PotentialTable generateCPT(SSBNNode ssbnnode) throws MEBNException;
	
	/**
	 * generates Local Probability Distribution using a pseudocode.
	 * @param ssbnnode: a SSBN-generation time node containing informations about a
	 * resident node having a pseudocode to parse, every parent-child structure previously
	 * built and a reference to a ProbabilisticNode which the generated CPT should be 
	 * whitten.
	 * @return a reference to the generated IProbabilityFunction (which also can be accessed from
	 * the ProbabilisticNode contained inside the ssbnnode).
	 */
	public IProbabilityFunction generateLPD(SSBNNode ssbnnode) throws MEBNException;
	
	
	/**
	 * This method just fills the node's probabilistic tables w/ equal values.
	 * For instance, if a node has 4 possible values, then the table will contain
	 * only cells w/ 25% value (1/4).
	 * @param probNode
	 */
	public IProbabilityFunction generateLinearDistroCPT(ProbabilisticNode probNode);
	
	/**
	 * @return a collection of keywords that is supported by this compiler.
	 * This can be used for auto-completion.
	 */
	public Collection<String> getKeyWords();
	
	/**
	 * @return a collection of pairs keyword -> shorthand completions supported by this compiler.
	 * For instance, keyword may be "if" and the shorthand completion may return "if any x have (Node=state) []"
	 */
	public Collection<Entry<String, String>> getShorthandKeywords();

	/**
	 * @param script
	 * 
	 * @return Extracts the block of this script which declares the default
	 *         distribution. It may be null/empty if the script does not explicitly
	 *         declare any default distribution. It will be a block delimited by the
	 *         block delimiters inclusively (i.e., the returned string will start
	 *         with '[' and end with ']')
	 */
	public String getDefaultScriptBlock(String script);
	
}