/**
 * 
 */
package unbbayes.io.mebn.prowl2.owlapi;

import java.util.stream.Collectors;

import org.semanticweb.owlapi.model.OWLObject;
import org.semanticweb.owlapi.model.OWLOntology;
import org.semanticweb.owlapi.model.OWLOntologyManager;
import org.semanticweb.owlapi.model.PrefixManager;
import org.semanticweb.owlapi.model.parameters.Imports;
import org.semanticweb.owlapi.util.DefaultPrefixManager;

import unbbayes.io.mebn.SaverPrOwlIO;

/**
 * I/O classes using PR-OWL2 ontology models should implement this class
 * @author Shou Matsumoto
 *
 */
public interface IPROWL2ModelUser {
	/** This is the default URI of a PR-OWL2 ontology */
	public static final String PROWL2_NAMESPACEURI =  "http://www.pr-owl.org/pr-owl2.owl";

	/**
	 * The ontologies of PR-OWL 2 Decision, the format of MEDG. Their classes describe nodes, so they aren't types of a
	 * model: a reader that took them for types waited for ever for the parent class, which is one of PR-OWL 2 (#3333).
	 */
	public static final java.util.List<String> DECISION_NAMESPACEURIS = java.util.Collections.unmodifiableList(java.util.Arrays.asList(
			"http://www.pr-owl.org/pr-owl-decision.owl", "http://www.pr-owl.org/pr-owl2-decision.owl",
			"http://www.pr-owl.org/pr-owl1-decision.owl"));

	/** The classes of decision and utility nodes in {@link #DECISION_NAMESPACEURIS}. */
	public static final java.util.List<String> DECISION_NODE_CLASSES = java.util.Collections.unmodifiableList(java.util.Arrays.asList(
			"DomainDecisionNode", "DomainUtilityNode"));

	/** What a utility node of {@link #DECISION_NAMESPACEURIS} has in place of states. It is no state that the author made (#3869). */
	public static final String UTILITY_MARK = "utility";

	/** This is the default URI of a PR-OWL 1 (old) ontology */
	public static final String OLD_PROWL_NAMESPACEURI = "http://www.pr-owl.org/pr-owl.owl";

	/** This is the default path to a local PR-OWL2 schema file */
	public static final String PROWL2_MODEL_FILE_PATH =  "pr-owl/pr-owl2.owl";
	
	/** This is a prefix manager for {@value IPROWL2ModelUser#PROWL2_NAMESPACEURI} */
	public static final PrefixManager PROWL2_DEFAULTPREFIXMANAGER = new DefaultPrefixManager(IPROWL2ModelUser.PROWL2_NAMESPACEURI + '#');
	
	/** this is a suffix appended to all individuals of {@link #DECLARATIVEDISTRIBUTION} */
	public static final String DECLARATIVE_DISTRO_SUFIX = "_Table";
	/** A string to be used as prefixes of MExpressions' names */
	public static final String MEXPRESSION_PREFIX = "MEXPRESSION_";
	/** A string to be used as prefixes of RV' names */
	public static final String RANDOMVARIABLE_PREFIX = "RV_";
	/** String to be used in order to separate names of arguments from its ordering number.*/
	public static final String ARGUMENT_NUMBER_SEPARATOR = "_";
	/** A string to be used as suffixes of MExpressions which are also types of individuals of MExpressionArgument */
	public static final String INNERMEXPRESSION_SUFFIX = "_inner";

	/** This is simply a prefix on OWL named individuals which represents findings (usually for n-tuples) */
	public static final String FINDING_PREFIX = "FINDING_"; 

	/** this is a suffix appended to all individuals of {@link #PROWLTABLE} */
	public static final String PROWLTABLE_SUFIX = DECLARATIVE_DISTRO_SUFIX;
	/** 
	 * A string to be used as suffixes of object entity's types, when MEBN or ontology uses Types internally. 
	 * @deprecated Typer will not be used in future releases
	 */
	@Deprecated
	public static final String TYPE_LABEL_SUFFIX = "_label";
	
	/** name of the individual equivalent to {@link #ABSURD}*/
	public static final String ABSURD_INDIVIDUAL = "absurd";
	
	// Some names of the classes in PR_OWL2 definition File

	public static final String ABSURD = "Absurd";
	public static final String ARGUMENT = "Argument";

	public static final String MAPPINGARGUMENT = "MappingArgument";
	
	public static final String CONTEXTNODE = "ContextNode";
	public static final String DOMAINMFRAG = "DomainMFrag";
	public static final String DOMAINRESIDENT = "DomainResidentNode";	//
	public static final String GENERATIVEINPUT = "GenerativeInputNode";//
	public static final String MTHEORY = "MTheory";	
	public static final String ORDINARYVARIABLE = "OrdinaryVariable";
	public static final String CONDRELATIONSHIP = "CondRelationship";
	public static final String EXEMPLAR = "Exemplar";
	public static final String MFRAG = "MFrag";
	public static final String NODE = "Node";
	public static final String PROBABILITYASSIGNMENT = "ProbabilityAssignment";
	public static final String PROBABILITYDISTRIBUTION = "ProbabilityDistribution";//
	
	public static final String RANDOMVARIABLE = "RandomVariable";
	public static final String BOOLEANRANDOMVARIABLE = "BooleanRandomVariable";
	
	public static final String ORDINARYVARIABLEARGUMENT = "OrdinaryVariableArgument";
	public static final String CONSTANTARGUMENT = "ConstantArgument";

	public static final String MEXPRESSIONARGUMENT = "MExpressionArgument";
	public static final String MEXPRESSION = "MExpression";
	public static final String BOOLEANMEXPRESSION = "BooleanMExpression";
	public static final String SIMPLEMEXPRESSION = "SimpleMExpression";
	public static final String DECLARATIVEDISTRIBUTION = "DeclarativeDistribution";

	public static final String PROWLTABLE = "PR-OWLTable";
	
	public static final String LOGICALOPERATOR = "LogicalOperator";
	public static final String QUANTIFIER = "Quantifier";
	
	/** Name of the object property linking MFrag to Resident node */
	public static final String HASRESIDENTNODE = "hasResidentNode";
	/** Inverse of {@link #HASRESIDENTNODE} */
	public static final String ISRESIDENTNODEIN = "isResidentNodeIn"; 
	/** Name of the object property linking MFrag to Input node */
	public static final String HASINPUTNODE = "hasInputNode";
	/** Inverse of {@link #HASINPUTNODE} */
	public static final String ISINPUTNODEIN = "isInputNodeIn"; 
	/** Name of the object property linking MFrag to Context node */
	public static final String HASCONTEXTNODE = "hasContextNode";
	/** Inverse of {@link #HASCONTEXTNODE} */
	public static final String ISCONTEXTNODEIN = "isContextNodeIn"; 
	
	/** Name of the object property linking MFrag to ordinary variables */
	public static final String HASOVARIABLE = "hasOrdinaryVariable";
	/** Name of the datatype property linking ordinary variables to the URI of its possible value*/
	public static final String ISSUBSTITUTEDBY = "isSubstitutedBy";
	/** Name of datatype property specifying individual's unique ID */
	public static final String HASUID = "hasUID";
	

	/** Name of the object property linking nodes to mexpression */
	public static final String HASMEXPRESSION = "hasMExpression";
	/** Name of the object property linking mexpression to its type*/
	public static final String TYPEOFMEXPRESSION = "typeOfMExpression";
	/** inverse of {@link #TYPEOFMEXPRESSION}*/
	public static final String ISTYPEOFMEXPRESSION = "isTypeOfMExpression";
	/** Name of the object property linking mexpressions to nodes */
	public static final String ISMEXPRESSIONOF = "isMExpressionOf";
	/** Name of the object property linking mexpressions to arguments */
	public static final String HASARGUMENT = "hasArgument";
	/** Inverse of {@link #HASARGUMENT} */
	public static final String ISARGUMENTOF = "isArgumentOf";
	/** Name of the object property linking arguments to its type (owl object)*/
	public static final String TYPEOFARGUMENT = "typeOfArgument";
	/** Name of the object property linking arguments to its type (literal type)*/
	public static final String TYPEOFDATAARGUMENT = "typeOfDataArgument";
	/** inverse of {@link #TYPEOFARGUMENT}*/
	public static final String ISTYPEOFARGUMENTIN = "isTypeOfArgumentIn";
	/** Name of the object property linking arguments to a counter (this counter is used for ordering the arguments)*/
	public static final String HASARGUMENTNUMBER = "hasArgumentNumber";
	/** Name of the object property linking MTheory to MFrag*/
	public static final String HASMFRAG = "hasMFrag";
	/** inverse of {@link #HASMFRAG}*/
	public static final String ISMFRAGOF = "isMFragOf";
	
	
	/** Name of the object property linking nodes to its parents*/
	public static final String HASPARENT = "hasParent";
	/** Inverse of {@link #HASPARENT}*/
	public static final String ISPARENTOF = "isParentOf";
	
	/**  Name of the object property linking resident nodes to input nodes pointing to them*/
	public static final String HASINPUTINSTANCE = "hasInputInstance";
	/**  Name of the object property linking resident nodes or random variables to probability distribution functions*/
	public static final String HASPROBABILITYDISTRIBUTION = "hasProbabilityDistribution";
	/**  Name of the object property linking probability distribution functions to its actual contents*/
	public static final String HASDECLARATION= "hasDeclaration";
	/**  Name of the object property linking probability distribution functions to a label indicating its syntax*/
	public static final String ISREPRESENTEDAS= "isRepresentedAs";
	/**  Name of the data property specifying the possible values of a random variable*/
	public static final String HASPOSSIBLEVALUES = "hasPossibleValues";

	/**  Name of the data property specifying the owl property related to a random variable in a PR-OWL2 ontology */
	public static final String DEFINESUNCERTAINTYOF = "definesUncertaintyOf";
	/**  Name of the data property specifying the owl property related to an argument of a random variable in a PR-OWL2 ontology */
	public static final String ISSUBJECTIN = "isSubjectIn";
	/**  Name of the data property specifying the owl property related to an argument of a random variable in a PR-OWL2 ontology */
	public static final String ISOBJECTIN = "isObjectIn";

	/** Name of the object property that connects a {@link #PROWLTABLE} to its conditions {@link #PROBABILITYASSIGNMENT} */
	public static final String HASPROBABILITYASSIGNMENT = "hasProbabilityAssignment";
	/** Name of the data property that specifies the state of a cell in the {@link #PROBABILITYASSIGNMENT} */
	public static final String HASSTATENAME = "hasStateName";
	/** Name of the data property that specifies the probability of a cell in the {@link #PROBABILITYASSIGNMENT} */
	public static final String HASSTATEPROBABILITY = "hasStateProbability";
	
	/** Name of the object entity representing owl:Thing */
	public static final String THING = "Thing";
	
	/** Prefix to be used for the names of OWL individuals that represent a {@link #DOMAINRESIDENT} */
	public static final String RESIDENT_NAME_PREFIX = SaverPrOwlIO.RESIDENT_NAME_PREFIX;

	/** Prefix to be used for the names of OWL individuals of {@link #PROBABILITYASSIGNMENT} */
	public static final String PROBABILITY_ASSIGNMENT_PREFIX = PROBABILITYASSIGNMENT + "_";

	/** Name of the annotation property which stores the X position of an SSBN node */
	public static final String HASSSBNNODEPOSITION_X = "hasSSBNNodePositionX";
	/** Name of the annotation property which stores the Y position of an SSBN node */
	public static final String HASSSBNNODEPOSITION_Y = "hasSSBNNodePositionY";

	/** Possible ranges of pr-owl:isRepresentedAs. */
	public enum DeclarativeDistributionFormat {
		BIF,
		BNIF,
		Ergo_ENT,
		Genie_DSL,
		Hugin_NET,
		IDEAL_IDE,
		MS_DSC,
		MS_XBN,
		Netica_DNE,
		Other,
		PROWL_MEBN("PR-OWL_MEBN"),
		Quiddity_SPI,
		UnBBayes;
		
		private String label;

		private DeclarativeDistributionFormat() {
			label = this.name();
		}
		
		private DeclarativeDistributionFormat(String label) {
			this.label = label;
		}

		@Override
		public String toString() {
			return label;
		}
	}
	
	/**
	 * Obtains the default prefix manager, which will be used in order to extract classes by name/ID.
	 * If ontology == null, it returns {@link #PROWL2_DEFAULTPREFIXMANAGER} 
	 * (thus, if ontology == null, it returns a PR-OWL ontology prefix).
	 * @param ontology : ontology being read.
	 * @return a prefix manager or null if it could not be created at all
	 */
	public PrefixManager getOntologyPrefixManager(OWLOntology ontology);
	
	/**
	 * Extracts a user-friendly name from an OWL object
	 * @param owlObject
	 * @return
	 */
	public String extractName(OWLObject owlObject);

	/**
	 * Modify the ontology to make sure all individuals are different
	 * 
	 * @param ontology : the ontology to modify
	 */
	public static void makeAllIndividualsDifferent(OWLOntology ontology) {
		if (ontology == null) {
			return;
		}
		unbbayes.util.Debug.println(IPROWL2ModelUser.class,
				"Making sure the individuals in the ontology are different. Ontology = " + ontology);
		// extract the manager of current ontology
		OWLOntologyManager manager = ontology.getOWLOntologyManager();
		// use the manager to add an owl:AllDifferent axiom to ontology
		manager.addAxiom(ontology,
				// obtain the owl:AllDifferent axiom
				manager.getOWLDataFactory().getOWLDifferentIndividualsAxiom(
						// extract all individuals in this ontology
						ontology.individualsInSignature(Imports.INCLUDED).collect(Collectors.toSet())));
	}
}
