package unbbayes.io.mebn.prowl2.ssbn.owlapi;

import org.semanticweb.owlapi.model.PrefixManager;
import org.semanticweb.owlapi.util.DefaultPrefixManager;

import unbbayes.io.BaseIO;
import unbbayes.io.mebn.prowl2.owlapi.INonPROWLClassExtractor;
import unbbayes.io.mebn.prowl2.owlapi.IOWLAPIOntologyUser;
import unbbayes.io.mebn.prowl2.owlapi.IPROWL2ModelUser;

/**
 * This is a common interface for I/O classes that loads or stores an SSBN (or a
 * classic Bayes net generated from scratch) in PR-OWL 2 format, with the PR-OWL
 * 2 SSBN schema (<a href=
 * "https://pr-owl.org/pr-owl-ssbn.owl">https://pr-owl.org/pr-owl-ssbn.owl</a>).
 * 
 * @see unbbayes.io.mebn.prowl2.owlapi.OWLAPICompatiblePROWL2IO
 * 
 * @author cardialfly
 */
public interface IPROWL2SSBNIO extends BaseIO, IPROWL2ModelUser, IOWLAPIOntologyUser, INonPROWLClassExtractor {

	// TODO develop a wrapper plugin to save a BN from scratch (see OWLAPICompatiblePROWL2IO)

	// TODO develop a Module plugin (wizard) to choose an SSBN (from a set of loaded SSBNs) to open in GUI (see OWLAPICompatiblePROWL2IO).

	/** This is the default URI of a PR-OWL2 SSBN ontology schema */
	public static final String PROWL2_SSBN_NAMESPACEURI = "http://www.pr-owl.org/pr-owl-ssbn.owl";

	/** This is the default path to a local PR-OWL2 SSBN schema file */
	public static final String PROWL2_SSBN_MODEL_FILE_PATH = "pr-owl/pr-owl-ssbn.owl";

	/** This is a prefix manager for {@link IPROWL2SSBNIO#PROWL2_SSBN_NAMESPACEURI} */
	public static final PrefixManager PROWL2_SSBN_DEFAULTPREFIXMANAGER = new DefaultPrefixManager(
			IPROWL2SSBNIO.PROWL2_SSBN_NAMESPACEURI + '#');

	/** Class that represents an SSBN */
	public static final String SSBN_OWL_CLASS = "SSBN";

	/** Class that represents a condition in the PR-OWLTable of nodes in the SSBN */
	public static final String SSBNCONDITIONINGSTATE_CLASS = "SSBNConditioningState";

	/** Object property that connects a Bayes net's node ({@link IPROWL2ModelUser#RANDOMVARIABLE}) to its parent */
	public static final String HASSSBNPARENT = "hasSSBNParent";

	/** Object property that connects an {@link #SSBN} to its nodes ({@link IPROWL2ModelUser#RANDOMVARIABLE}) */
	public static final String HASSSBNNODE = "hasSSBNNode";

	/** Object property that connects a {@link IPROWL2ModelUser#PROBABILITYASSIGNMENT} to {@link #SSBNCONDITIONINGSTATE_CLASS} */
	public static final String HASSSBNCONDITIONINGSTATE = "hasSSBNConditioningState";

	/** This is the inverse of {@link #HASSSBNCONDITIONINGSTATE} */
	public static final String ISSSBNCONDITIONINGSTATEOF = "isSSBNConditioningStateOf";

	/** Object property that connects {@link #SSBNCONDITIONINGSTATE_CLASS} to {@link IPROWL2ModelUser#RANDOMVARIABLE}
	 * (i.e., the parent/condition) */
	public static final String HASPARENTINTABLE = "hasParentInTable";

	/** Data property that connects {@link #SSBNCONDITIONINGSTATE_CLASS} to the URI of a state of
	 * the parent specified by {@link #HASPARENTINTABLE}. */
	public static final String HASPARENTSTATEINTABLE = "hasParentStateInTable";

	/** Prefix to be used in names of SSBNs */
	public static final String SSBN_NAME_PREFIX = "SSBN_";

	/** Prefix to be used in names of individuals of {@link #SSBNCONDITIONINGSTATE_CLASS} */
	public static final String SSBNCONDITIONINGSTATE_PREFIX = SSBNCONDITIONINGSTATE_CLASS + "_";

	/** Object property that connects an {@link #SSBN} to {@link IPROWL2ModelUser#MTHEORY} */
	public static final String ISSSBNOF = "isSSBNOf";

	/** Object property that connects the {@link IPROWL2ModelUser#MEXPRESSION} of an {@link unbbayes.prs.mebn.ssbn.SSBNNode}
	 * to the {@link IPROWL2ModelUser#MEXPRESSION} of its {@link unbbayes.prs.mebn.ssbn.SSBNNode#getResident()} */
	public static final String HASORIGINALMEXPRESSION = "hasOriginalMExpression";
}
