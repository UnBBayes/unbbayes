package unbbayes.prs.mebn.kb.extension.triplestore;

import java.io.File;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;

import org.semanticweb.owlapi.model.IRI;
import org.semanticweb.owlapi.model.OWLDataFactory;
import org.semanticweb.owlapi.model.OWLObjectProperty;
import org.semanticweb.owlapi.model.OWLOntology;
import org.semanticweb.owlapi.model.OWLProperty;
import org.semanticweb.owlapi.reasoner.OWLReasoner;

import unbbayes.controller.mebn.IMEBNMediator;
import unbbayes.io.exception.UBIOException;
import unbbayes.io.mebn.owlapi.IOWLAPIStorageImplementorDecorator;
import unbbayes.prs.mebn.Argument;
import unbbayes.prs.mebn.ContextNode;
import unbbayes.prs.mebn.DefaultMappingArgumentExtractor;
import unbbayes.prs.mebn.IMappingArgumentExtractor;
import unbbayes.prs.mebn.IRIAwareMultiEntityBayesianNetwork;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.OrdinaryVariable;
import unbbayes.prs.mebn.RandomVariableFinding;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.entity.Entity;
import unbbayes.prs.mebn.entity.ObjectEntity;
import unbbayes.prs.mebn.entity.ObjectEntityInstance;
import unbbayes.prs.mebn.entity.StateLink;
import unbbayes.prs.mebn.entity.Type;
import unbbayes.prs.mebn.kb.KnowledgeBase;
import unbbayes.prs.mebn.kb.SearchResult;
import unbbayes.prs.mebn.kb.extension.ontology.protege.ConditionNotAnsweredException;
import unbbayes.prs.mebn.kb.extension.ontology.protege.ConditionNotAnsweredException.Reason;
import unbbayes.prs.mebn.kb.extension.ontology.protege.ContextCondition;
import unbbayes.prs.mebn.ssbn.OVInstance;
import unbbayes.prs.mebn.ssbn.exception.OVInstanceFaultException;
import unbbayes.triplestore.TriplestoreController;
import unbbayes.triplestore.exception.InvalidQuerySintaxException;
import unbbayes.triplestore.exception.TriplestoreQueryEvaluationException;
import unbbayes.triplestore.exception.TriplestoreException;
import unbbayes.util.Debug;

public class TriplestoreKnowledgeBase implements KnowledgeBase {

	private MultiEntityBayesianNetwork defaultMEBN;

	private TriplestoreController triplestoreController; 
	
	private static final String GENERAL_PREFIX_DECLARATION = 
			"PREFIX rdf: <http://www.w3.org/1999/02/22-rdf-syntax-ns#> " + 
	        "PREFIX owl: <http://www.w3.org/2002/07/owl#> "; 

	/**
	 * This is the default instance of {@link #getMappingArgumentExtractor()}.
	 */
	public IMappingArgumentExtractor DEFAULT_MAPPING_ARGUMENT_EXTRACTOR = 
			DefaultMappingArgumentExtractor.newInstance();

	private IMappingArgumentExtractor mappingArgumentExtractor = DEFAULT_MAPPING_ARGUMENT_EXTRACTOR;

	public TriplestoreKnowledgeBase(){
		triplestoreController = new TriplestoreController(); 
	}

	/**
	 * This is just a call to {@link #getInstance(null, MultiEntityBayesianNetwork, IMEBNMediator)}
	 */
	public static KnowledgeBase getInstance(MultiEntityBayesianNetwork mebn) {
		TriplestoreKnowledgeBase ret = new TriplestoreKnowledgeBase();
		ret.setDefaultMEBN(mebn);
		return ret;
	}

	public void setDefaultMEBN(MultiEntityBayesianNetwork defaultMEBN) {
		this.defaultMEBN = defaultMEBN;
	}

	public TriplestoreController getTriplestoreController() {
		return triplestoreController;
	}

	/* 
	 * The user can't delete the knowledge base using UnBBayes. He should do 
	 * this using the database manager. 
	 */
	public void clearKnowledgeBase() {
		Debug.println(this.getClass(), "Can't clear the knowledge base. Try to do it using the triplestore manager. ");
		return;
	}

	/* 
	 * The user can't delete the knowledge base using UnBBayes. He should do 
	 * this using the database manager. 
	 */
	public void clearFindings() {
		Debug.println(this.getClass(), "Can't clear the findings of knowledge base. Try to do it using the triplestore manager. ");
		return;
	}

	@Override
	//TODO Implement 
	public void createGenerativeKnowledgeBase(
			MultiEntityBayesianNetwork mebn) {

		Debug.println(this.getClass(), "Method don't implemented for triplestore databases. ");
		
//		for(ObjectEntity entity: mebn.getObjectEntityContainer().getListEntity()){
//			createEntityDefinition(entity);
//		}
//
//		for(MFrag mfrag: mebn.getDomainMFragList()){
//			for(ResidentNode resident: mfrag.getResidentNodeList()){
//				createRandomVariableDefinition(resident);
//			}
//		}
	}


	@Override
	public void saveGenerativeMTheory(MultiEntityBayesianNetwork mebn, File file) {
		throw new IllegalStateException("Method don't implemented for triplestore databases"); 
	}

	@Override
	public void saveFindings(MultiEntityBayesianNetwork mebn, File file) {
		throw new IllegalStateException("Method don't implemented for triplestore databases"); 
	}

	@Override
	public void loadModule(File file, boolean findingModule)
			throws UBIOException {
		throw new IllegalStateException("Method don't implemented for triplestore databases"); 
	}

	@Override
	public boolean supportsLocalFile(boolean isLoad) {
		return false;
	}

	@Override
	public String[] getSupportedLocalFileExtension(boolean isLoad) {
		String[] supportedLocalFileExtension = new String[0]; 
		return supportedLocalFileExtension;
	}

	@Override
	public void fillFindings(ResidentNode resident) {
		throw new IllegalStateException("Method don't implemented for triplestore databases"); 
	}

	//--------------------------------------------------------------------------
	// Inserting elements and definitions into base 
	//--------------------------------------------------------------------------

	@Override
	public void createEntityDefinition(ObjectEntity entity) {
		throw new IllegalStateException("Method don't implemented for triplestore databases"); 
	}

	@Override
	public void createRandomVariableDefinition(ResidentNode resident) {
		throw new IllegalStateException("Method don't implemented for triplestore databases"); 
	}

	@Override
	public void insertEntityInstance(ObjectEntityInstance entityInstance) {
		// TODO Auto-generated method stub
	}

	@Override
	public void insertRandomVariableFinding(
			RandomVariableFinding randomVariableFinding) {
		// TODO Auto-generated method stub
	}


	//--------------------------------------------------------------------------
	// Evaluation of FOL formulas 
	//--------------------------------------------------------------------------

	/**
	 * Asks the triplestore whether the condition of a context node holds. What the triplestore doesn't say is false.
	 *
	 * @throws ConditionNotAnsweredException if {@link ConditionQuery} has no query for the condition, or the query failed (#3583)
	 * @see unbbayes.prs.mebn.kb.KnowledgeBase#evaluateContextNodeFormula(unbbayes.prs.mebn.ContextNode, java.util.List)
	 */
	@Override
	public Boolean evaluateContextNodeFormula(ContextNode context, List<OVInstance> ovInstances) {
		triplestoreController.checkConnected();
		try {
			String query = new ConditionQuery(this, context, ovInstances, Collections.<OrdinaryVariable>emptyList()).ask();
			Debug.println(getClass(), "Query = " + query);
			return triplestoreController.executeAskQuery(query);
		} catch (ConditionNotAnsweredException e) {
			throw e;
		} catch (Exception e) {
			throw new ConditionNotAnsweredException(Reason.QUERY_FAILED, context, e.getLocalizedMessage(), e);
		}
	}

	public List<String> evaluateSingleSearchContextNodeFormula(ContextNode context, List<OVInstance> ovInstanceList)throws OVInstanceFaultException {
		
		List<OrdinaryVariable> ovFaultList = context.getOVFaultForOVInstanceSet(ovInstanceList); 
		
		if(ovFaultList.size() != 1){
			throw new IllegalStateException("Method Evaluated Single Search Context Node Formula called with more than one ordinary variable don't filled.");	
		}
		
		// delegate query to another method
		SearchResult result = this.evaluateSearchContextNodeFormula(context, ovInstanceList);
		
		// prepare list to return
		List<String> ret = new ArrayList<String>();
		
		if (result == null) {
			return ret;
		}else{
			// fill list
			for (String[] values : result.getValuesResultList()) {
				if (values == null) {
					throw new IllegalStateException("Invalid result in evaluation of search context node.");	
				}else{
					if (values.length != 1){
						throw new IllegalStateException("Invalid result in evaluation of search context node.");	
					}else{
						ret.add(values[0]); 
					}
				}
			}

			return ret;
		}
	}

	/**
	 * Asks the triplestore for the values of the missing variables with which the condition of a context node holds.
	 *
	 * @return the values, or null if there are none
	 * @throws ConditionNotAnsweredException if {@link ConditionQuery} has no query for the condition, or the query failed (#3583)
	 * @see unbbayes.prs.mebn.kb.KnowledgeBase#evaluateSearchContextNodeFormula(unbbayes.prs.mebn.ContextNode, java.util.List)
	 */
	@Override
	public SearchResult evaluateSearchContextNodeFormula(ContextNode context, List<OVInstance> ovInstanceList) {
		List<OrdinaryVariable> missing = context.getOVFaultForOVInstanceSet(ovInstanceList);
		if (missing.isEmpty()) {
			throw new IllegalArgumentException("Search Context Node Method called for formula without empty ordinary variables.");
		}
		triplestoreController.checkConnected();
		List<String[]> rows;
		try {
			ContextCondition.checkEntities(context, ovInstanceList, defaultMEBN);
			String query = new ConditionQuery(this, context, ovInstanceList, missing).select();
			Debug.println(getClass(), "Query = " + query);
			rows = triplestoreController.executeSelectQuery(query);
		} catch (ConditionNotAnsweredException e) {
			throw e;
		} catch (Exception e) {
			throw new ConditionNotAnsweredException(Reason.QUERY_FAILED, context, e.getLocalizedMessage(), e);
		}
		if (rows == null || rows.isEmpty()) {
			return null;
		}
		SearchResult result = new SearchResult(missing.toArray(new OrdinaryVariable[missing.size()]));
		for (String[] row : rows) {
			result.addResult(row);
		}
		return result;
	}

	/*
	 * Several context nodes with ordinary variables don't filled. Search on base the values of ordinary 
	 * variables that satisfies all context nodes on the same time. 
	 * 
	 * @see unbbayes.prs.mebn.kb.KnowledgeBase#evaluateMultipleSearchContextNodeFormula(java.util.List, java.util.List)
	 */
	
	//TODO Maybe remove this method. It isn't used in SSBN algorithm and is complicate to implement 
	//(PowerLoom uses a quantifier to implement).  
	
	public Map<OrdinaryVariable, List<String>> evaluateMultipleSearchContextNodeFormula(
			List<ContextNode> contextList, List<OVInstance> ovInstances) {
		// TODO Auto-generated method stub
		return null;
	}

	@Override
	public boolean existEntity(String name) {
		// TODO Auto-generated method stub
		return false;
	}

	@Override
	public StateLink searchFinding(ResidentNode residentNode,
			Collection<OVInstance> listArguments) {

		//We have to analyze the quantity of ordinary variables and verify the
		//property "definesUncertaintyOf"

		// initial assertions
		if (residentNode == null) {
			// it is impossible to search a finding if no variable is provided
			Debug.println(this.getClass(), "Attempted to search finding for null resident node.");
			return null;
		}
		
		if (residentNode.getArgumentList() == null || listArguments == null) {
			throw new IllegalArgumentException("This knowledge base cannot handle resident nodes with null arguments. Resident node = " + residentNode);
		}

		if (residentNode.getArgumentList().size() != listArguments.size()) {
			throw new IllegalArgumentException("Searching finding for node " + residentNode + " fail. Node have " + 
		                                       residentNode.getArgumentList().size() + " ovs, but method was called with " + listArguments.size() + " ovs.");
		}

		if (listArguments.size() == 0) {
			// This version cannot represent resident nodes with no arguments
			throw new IllegalArgumentException("This knowledge base cannot handle resident nodes with 0 arguments. Resident node = " + residentNode);
		}

		// a clear message instead of a query against no repository (#606)
		triplestoreController.checkConnected();

		
		String query = null; 

		// extract IRI of the property pointed by the resident node
		IRI propertyIRI = IRIAwareMultiEntityBayesianNetwork.getDefineUncertaintyFromMEBN(this.getDefaultMEBN(), residentNode);
		
		if (propertyIRI == null) {
			throw new IllegalStateException("Fail in search finding to node " + residentNode + "." + "\n" + 
		                    this.getDefaultMEBN() + " does not contain references to the OWL property related to resident node " + residentNode);
		}
		
		if (listArguments.size() == 1) {

			//01 - Boolean Node: should be a data property to boolean value  
			if (residentNode.getTypeOfStates() == ResidentNode.BOOLEAN_RV_STATES){

				query = GENERAL_PREFIX_DECLARATION + 
						"SELECT ?X " + 
						"WHERE { " + "<" + toIRI(listArguments.iterator().next())
						+ ">" + " " + "<" + propertyIRI + ">" + " " + "?X" + " . }"; 

			}else{ 
				//02 - Other Cases: this is a functional format (e.g. F(x) = y), but the 
				//possible state can be the subject (functional) or object (inverse functional) 

				Map<Argument, Map<OWLProperty<?,?>, Integer>> argumentMappings = 
						getMappingArgumentExtractor().getOWLPropertiesOfArgumentsOfSelectedNode(
								residentNode, residentNode.getMFrag().getMultiEntityBayesianNetwork(), getOWLOntology());
				
				if (argumentMappings != null) {
					// extract the mapping of the only argument
					Map<OWLProperty<?,?>, Integer> singleArgMap = argumentMappings.get(residentNode.getArgumentList().get(0));
					if (singleArgMap != null) {
						// checking consistency
						if (singleArgMap.size() != 1) {
							throw new IllegalArgumentException("Found " + singleArgMap.size() + " mappings to arguments of node " + residentNode);
						}
						if (!singleArgMap.keySet().iterator().next().getIRI().equals(propertyIRI)) {
							throw new IllegalArgumentException("Node " + residentNode + " is defining uncertainty of " + propertyIRI 
									+ ", but its argument was mapped to owl property " + singleArgMap.keySet().iterator().next());
						}
						
						// at this pint, we know there are 1 argument and 1 mapping
						if (singleArgMap.values().iterator().next().equals(IMappingArgumentExtractor.OBJECT_CODE)) {
							query = GENERAL_PREFIX_DECLARATION + 
									"SELECT ?X " + 
									"WHERE { " + "?X" + " " + "<" + propertyIRI + ">" + " " + 
									"<" + toIRI(listArguments.iterator().next()) + ">" + " "  + " . }"; 
						}
					} // Argument was not mapped with isSubjectIn or isObjectIn. Assume default
					if(query == null){
						query = GENERAL_PREFIX_DECLARATION + 
								"SELECT ?X " + 
								"WHERE { " + "<" + toIRI(listArguments.iterator().next())
								+ ">" + " " + "<" + propertyIRI + ">" + " " + "?X" + " . }"; 
					}
				}
			}
		} else {
			//Deal with more than one argument 
			if ((listArguments.size() == 2) && 
					(residentNode.getTypeOfStates() == ResidentNode.BOOLEAN_RV_STATES)){
				// 2 arguments. This is a simple binary relationship

				// extract the values of the arguments
				Iterator<OVInstance> it = listArguments.iterator();
				
				OVInstance ovi1 = it.next(); 
				OVInstance ovi2 = it.next();
				
				String subjectName = null; 
				String objectName = null; 
				
				if(residentNode.getOrdinaryVariableByIndex(0).equals(ovi1.getOv())){
					subjectName = toIRI(ovi1);
					objectName = toIRI(ovi2); 
				}else{
					subjectName = toIRI(ovi2);
					objectName = toIRI(ovi1); 
				}
				
				Map<Argument, Map<OWLProperty<?,?>, Integer>> argumentMappings = getMappingArgumentExtractor().getOWLPropertiesOfArgumentsOfSelectedNode(
						residentNode, residentNode.getMFrag().getMultiEntityBayesianNetwork(), getOWLOntology());
				
				Argument arg1 = residentNode.getArgumentList().get(0); 
				Argument arg2 = residentNode.getArgumentList().get(1); 
				
				if(!residentNode.getOrdinaryVariableByIndex(0).equals(arg1.getOVariable())){
					Argument temp = arg1;
					arg1 = arg2; 
					arg2 = arg1; 
				}
				
				if (argumentMappings != null) {
					// we know that at this point the resident node has 2 arguments (because the number of arguments in resident and number of entries in listArguments match)
					Map<OWLProperty<?,?>, Integer> argMap1 = argumentMappings.get(arg1); // extract the mapping of the 1st argument
					if (argMap1 != null) {
						// checking consistency
						if (argMap1.size() != 1) {
							throw new IllegalArgumentException("Found " + argMap1.size() + " mappings to 1st argument of node " + residentNode);
						}
						if (!argMap1.keySet().iterator().next().getIRI().equals(propertyIRI)) {
							throw new IllegalArgumentException("Node " + residentNode + " is defining uncertainty of " + propertyIRI 
									+ ", but its 1st argument was mapped to owl property " + argMap1.keySet().iterator().next());
						}
						// at this point, we know there is 1 mapping to this argument
						if (argMap1.values().iterator().next().equals(IMappingArgumentExtractor.OBJECT_CODE)) {
							// 1st argument is object, so swap the subjectName and objectName (because at this point the subject was assumed to be the 1st argument)
							String temp = objectName;
							objectName = subjectName;
							subjectName = temp;
						}	// if argument is either subject or unknown, then use default behavior
					}else{ 
						//Only is necessary see arg 2 if arg 1 is null
						Map<OWLProperty<?,?>, Integer> argMap2 = argumentMappings.get(arg2); // extract the mapping of the 2nd argument
						if (argMap2 != null) {
							// checking consistency
							if (argMap2.size() != 1) {
								throw new IllegalArgumentException("Found " + argMap2.size() + " mappings to 2nd argument of node " + residentNode);
							}
							if (!argMap2.keySet().iterator().next().getIRI().equals(propertyIRI)) {
								throw new IllegalArgumentException("Node " + residentNode + " is defining uncertainty of " + propertyIRI 
										+ ", but its 2nd argument was mapped to owl property " + argMap2.keySet().iterator().next());
							}
							// at this point, we know there is 1 mapping to this argument
							if (argMap2.values().iterator().next().equals(IMappingArgumentExtractor.SUBJECT_CODE)) {
								// 2nd argument is subject, so swap the subjectName and objectName (because at this point the subject was assumed to be the 1st argument)
								String temp = objectName;
								objectName = subjectName;
								subjectName = temp;
							}	// if argument is either subject or unknown, then use default behavior
						}
					}
				}
				
				query = GENERAL_PREFIX_DECLARATION + 
						"ASK WHERE { " + 
						"<" + subjectName + ">" + " " +
						"<" + propertyIRI + ">" + " " + 
						"<" + objectName + ">" + "}"; 
				
			}else{
				
				//Boolean with more than two arguments or others cases with more than one
				
				// get the owl properties related (by subjectIn or objectIn) to the arguments of this node
				Map<Argument, Map<OWLProperty<?,?>, Integer>> propertiesPerArgument = 
						getMappingArgumentExtractor().getOWLPropertiesOfArgumentsOfSelectedNode(
								residentNode, residentNode.getMFrag().getMultiEntityBayesianNetwork(), getOWLOntology());

				if (propertiesPerArgument == null || propertiesPerArgument.isEmpty()) {
					// a node with no arguments mapped to OWL properties cannot have findings anyway
					try {
						Debug.println(getClass(), "There is no mapping specified for n-ary relationship of node " + residentNode);
					} catch (Throwable t) {
						t.printStackTrace();
					}
					return null;
				}
				if (propertiesPerArgument.size() != residentNode.getArgumentList().size()) {
					try {
						Debug.println(getClass(), "The n-ary relationship of node " + residentNode + " is not fully mapped to OWL properties.");
					} catch (Throwable t) {
						t.printStackTrace();
					}
					return null;
				}

				// translate the mapping to a map of ordinary variables to properties, because listArguments uses ordinary variables as reference
				Map<OrdinaryVariable, Map<OWLProperty<?,?>, Integer>> propertiesPerOV = 
						new HashMap<OrdinaryVariable, Map<OWLProperty<?,?>,Integer>>();

				for (Entry<Argument, Map<OWLProperty<?,?>, Integer>> entry : propertiesPerArgument.entrySet()) {
					propertiesPerOV.put(entry.getKey().getOVariable(), entry.getValue());
				}

				OWLDataFactory factory = getOWLOntology().getOWLOntologyManager().getOWLDataFactory();

				// Extract the OWL object property pointed by definesUncertaintyOf.
				// At least 1 argument must be using it either in subjectIn or objectIn. 
				// If not, by default the 1st unspecified argument will be considered as the subject of this property

				OWLObjectProperty mainProperty = factory.getOWLObjectProperty(propertyIRI);

				
				if (residentNode.getTypeOfStates() == ResidentNode.BOOLEAN_RV_STATES){
					
					query = GENERAL_PREFIX_DECLARATION + 
							"ASK WHERE { " ; 
					
					// Note: we already checked at the beginning of this method that listArgument.size() == resident.getArgumentList().size()
					for (Iterator<OVInstance> iterator = listArguments.iterator(); iterator.hasNext(); ) {
						// I'm using an explicit iterator, because expressionToParse shall include an "and" at the end of expression
						OVInstance argInstance = iterator.next();

						// if there is no valid mapping, use default (use the one in definesUncertaintyOf, and isSubjectIn)
						OWLProperty<?,?> property = null; 
						boolean isSubjectIn = true;
						
						// check if there is any argument without mapping. If not, use default behavior (use the property specified in definesUncertaintyOf)
						Map<OWLProperty<?,?>, Integer> propertyMap = propertiesPerOV.get(argInstance.getOv());
						if (propertyMap != null) {
							// Note: the signature allows multiple mappings per argument, but here we use only 1 (the first one which is not IMappingArgumentExtractor.UNDEFINED_CODE). 
							for (Entry<OWLProperty<?,?>, Integer> entry : propertyMap.entrySet()) {
								if (entry.getValue().equals(IMappingArgumentExtractor.OBJECT_CODE)) {
									isSubjectIn = false;
									property = entry.getKey();
									break;
								} else if (entry.getValue().equals(IMappingArgumentExtractor.SUBJECT_CODE)) {
									isSubjectIn = true;
									property = entry.getKey();
									break;
								} 
								// or else, entry.getValue() == IMappingArgumentExtractor.UNDEFINED_CODE), so find next
							}
						}else{
							throw new IllegalArgumentException("Argument " + argInstance + " of " + residentNode + " has no mapping to OWL property.");
						}

						if(isSubjectIn){
							query+= "<" + toIRI(argInstance) + "> " + 
									"<" + property.getIRI() + ">" + " " + 
									"_:a1" + " " + 
									"." + " "; 
						}else{
							query+= " _:a1" + " " + 
									"<" + property.getIRI() + ">" + " " +   
									"<" + toIRI(argInstance) + "> " + 
									"." + " "; 
						}
					}

					query+= "}"; 
					
				}else{
					// this is a non boolean n-ary relationship with n => 2

					// from the mapping, create an expression that returns the subject if the subject has a link to object.
					// example 1: inverse inv_MTI value Slow and inverse inv_MTI_RPT value Rpt2 and inverse inv_MTI_T value T1
					// example 2: MTI value Fast and MTI_RPT value Rpt1 and MTI_T value T1
					
					query = GENERAL_PREFIX_DECLARATION + 
							"SELECT ?X WHERE { _:a1 " + "<" + mainProperty.getIRI() + "> " + " ?X . "; 
					
					// Note: we already checked at the beginning of this method that listArgument.size() == resident.getArgumentList().size()
					for (Iterator<OVInstance> iterator = listArguments.iterator(); iterator.hasNext(); ) {
						// I'm using an explicit iterator, because expressionToParse shall include an "and" at the end of expression
						OVInstance argInstance = iterator.next();

						// if there is no valid mapping, use default (use the one in definesUncertaintyOf, and isSubjectIn)
						OWLProperty<?,?> property = null; 
						boolean isSubjectIn = true;
						
						// check if there is any argument without mapping. If not, use default behavior (use the property specified in definesUncertaintyOf)
						Map<OWLProperty<?,?>, Integer> propertyMap = propertiesPerOV.get(argInstance.getOv());
						if (propertyMap != null) {
							// Note: the signature allows multiple mappings per argument, but here we use only 1 (the first one which is not IMappingArgumentExtractor.UNDEFINED_CODE). 
							for (Entry<OWLProperty<?,?>, Integer> entry : propertyMap.entrySet()) {
								if (entry.getValue().equals(IMappingArgumentExtractor.OBJECT_CODE)) {
									isSubjectIn = false;
									property = entry.getKey();
									break;
								} else if (entry.getValue().equals(IMappingArgumentExtractor.SUBJECT_CODE)) {
									isSubjectIn = true;
									property = entry.getKey();
									break;
								} 
								// or else, entry.getValue() == IMappingArgumentExtractor.UNDEFINED_CODE), so find next
							}
						}else{
							throw new IllegalArgumentException("Argument " + argInstance + " of " + residentNode + " has no mapping to OWL property.");
						}

						if(isSubjectIn){
							query+= "<" + toIRI(argInstance) + "> " + 
									"<" + property.getIRI() + ">" + " " + 
									"_:a1" + " " + 
									"." + " "; 
						}else{
							query+= " _:a1" + " " + 
									"<" + property.getIRI() + ">" + " " +   
									"<" + toIRI(argInstance) + "> " + 
									"." + " "; 
						}
					}

					query+= "}"; 
				}
			}
		} // if 
		
		Debug.println(this.getClass(), "Expression: " + query);

		if((residentNode.getTypeOfStates() == ResidentNode.BOOLEAN_RV_STATES) && 
				residentNode.getArgumentList().size() > 1) {

			try {
				boolean result = triplestoreController.executeAskQuery(query);

				//This are relations on base. If we don't have the predicate, we don't have a finding, so return null. 
				//Triplestores only are able to keep positive facts, so, only positive answers will be a fact. The others need the 
				//treatment of uncertainty. 
				if(result == false){
					return null; 
				}else{
					StateLink link = residentNode.getPossibleValueByName("" + result); 

					if(link != null){
						System.out.println("Returned: " + link);
						return link; 
					}
				}
			} catch (InvalidQuerySintaxException e) {
				// TODO Auto-generated catch block
				e.printStackTrace();
			} catch (TriplestoreQueryEvaluationException e) {
				// TODO Auto-generated catch block
				e.printStackTrace();
			} catch (TriplestoreException e) {
				// TODO Auto-generated catch block
				e.printStackTrace();
			} 

		}else{
			
			List<String[]> resultList = null;

			try {
				//TODO Booolean Node case (except for the case with only one ordinary variable, 
				//     the others don't will return true or false. 
				resultList = triplestoreController.executeSelectQuery(query);
			} catch (InvalidQuerySintaxException e1) {
				// TODO Auto-generated catch block
				e1.printStackTrace();
			} catch (TriplestoreException e1) {
				// TODO Auto-generated catch block
				e1.printStackTrace();
			} catch (TriplestoreQueryEvaluationException e1) {
				// TODO Auto-generated catch block
				e1.printStackTrace();
			} 

			if(resultList == null){
				return null; 
			}

			//We don't have the information on the base, so we don't have a finding in this case. 
			if(resultList.size() == 0){
				//TODO Analyse this change in methods that use searchFinding for evaluate context nodes. 
//				if ((residentNode.getTypeOfStates() == ResidentNode.BOOLEAN_RV_STATES)&&
//						(residentNode.getArgumentList().size() == 1)){
//					//Closed World Assumption - If the base haven't a statement, it is false
//					return residentNode.getPossibleValueByName("false"); 
//				}else{
				return null; 
//				}
			}

			if(resultList.size() > 1){
				throw new IllegalStateException("Query returned more than one result!");
			}

			String[] resultLine = resultList.get(0); 
			if(resultLine.length > 1){
				throw new IllegalStateException("Query returned more than one result!");
			}

			System.out.println(resultLine[0]);

			if (residentNode.getTypeOfStates() == ResidentNode.BOOLEAN_RV_STATES){

				StateLink link = residentNode.getPossibleValueByName(resultLine[0]); 

				if(link != null){
					System.out.println("Returned: " + link);
					return link; 
				}
			} else{
				if(residentNode.getTypeOfStates() == ResidentNode.CATEGORY_RV_STATES){
					String iriStateReturned = resultLine[0];
					System.out.println("State Returned = " + iriStateReturned);

					Entity stateFinding = null; 

					for(Entity entity: residentNode.getPossibleValueList()){
						IRI entityIRIWhenLoaded = IRIAwareMultiEntityBayesianNetwork.getIRIFromMEBN(this.getDefaultMEBN(), entity);
						System.out.println(entityIRIWhenLoaded);
						if(entityIRIWhenLoaded != null){
							if(entityIRIWhenLoaded.toString().equals(iriStateReturned)){
								stateFinding = entity; 
								System.out.println("Finding state = " + stateFinding);
							}
						}else{
							if(!entity.getName().equals("absurd")){
								Debug.println("Error trying find IRI for possible state entity = " + entity);
							}
						}
					}

					if(stateFinding!=null){
						StateLink link = residentNode.getPossibleValueByName(stateFinding.getName()); 
						System.out.println("Link = " + link);
						return link; 
					}else{
						Debug.println("Finding for a state not possible");
					}

				}else{
					if (residentNode.getTypeOfStates() == ResidentNode.OBJECT_ENTITY){
						Entity e = residentNode.getPossibleValueList().get(0); 
						if (e instanceof ObjectEntity){
							ObjectEntityInstance oei = new ObjectEntityInstance(resultLine[0], (ObjectEntity)e); 
							StateLink link = new StateLink(oei); 
							return link; 
						}
					}
				}
			}
		}
		
		return null; 
	}
	
	
	public List<String> getEntityByType(String type) {

		List<String> resultList = new ArrayList<String>(); 

		Type typeMEBN = this.defaultMEBN.getTypeContainer().getType(type); 
		
		if(typeMEBN == null){
			//TODO Use same Exception scheme
			System.out.println("Type not found: " + type);
			return null; 
		}

		ObjectEntity objectEntity = 
				this.defaultMEBN.getObjectEntityContainer().getObjectEntityByType(typeMEBN); 
		
		if(objectEntity == null){
			System.out.println("Object Entity not found for type " + type);
			return null; 
		}

		IRI entityIRIWhenLoaded = IRIAwareMultiEntityBayesianNetwork.getIRIFromMEBN(this.defaultMEBN, objectEntity);

		if(entityIRIWhenLoaded == null){
			System.out.println("IRI for Object Entity not found" + type);
			return null; 
		}else{
			Debug.println("IRI = " + entityIRIWhenLoaded );		
		}

		String query = GENERAL_PREFIX_DECLARATION + 
				"SELECT ?X " + 
				"WHERE { ?X rdf:type " + "<" + entityIRIWhenLoaded + ">" + " . }"; 

		Debug.println("Query = " + query);

		List<String[]> listResults = null;  
		
		try {
			listResults = triplestoreController.executeSelectQuery(query);
		} catch (InvalidQuerySintaxException e) {
			// TODO Auto-generated catch block
			e.printStackTrace();
		} catch (TriplestoreException e) {
			// TODO Auto-generated catch block
			e.printStackTrace();
		} catch (TriplestoreQueryEvaluationException e) {
			// TODO Auto-generated catch block
			e.printStackTrace();
		}

		if(listResults != null){ 
			
			for(String[] listEntities: listResults){
				for(String entity: listEntities){
					resultList.add(entity); 
				}
			}
		}

		return resultList;
	}

	public MultiEntityBayesianNetwork getDefaultMEBN() {
		return defaultMEBN;
	}


	public OWLOntology getOWLOntology(){

		//In the actual version, is necessary have the OWL reasoner running, because we 
		//use it for get the original OWL ontology. 
		//TODO This have to be changed in future versions... 

		OWLReasoner reasoner = this.getDefaultOWLReasoner(); 

		if (reasoner == null) {
			throw new IllegalStateException("No OWL reasoner provided.");
		}

		return reasoner.getRootOntology(); 
		
	}

	private OWLReasoner getDefaultOWLReasoner() {

		OWLReasoner reasoner = null;
		try {
			if (this.getDefaultMEBN() != null
					&& this.getDefaultMEBN().getStorageImplementor() != null 
					&& this.getDefaultMEBN().getStorageImplementor() instanceof IOWLAPIStorageImplementorDecorator) {
				reasoner = ((IOWLAPIStorageImplementorDecorator)this.getDefaultMEBN().getStorageImplementor()).getOWLReasoner();
			}
		} catch (Throwable t) {
			// it is OK, because we can try extracting the reasoner when KB methods are called and MEBN is passed as arguments
			try {
				Debug.println(this.getClass(), "Could not extract reasoner from MEBN " + this.getDefaultMEBN(), t);
			} catch (Throwable e) {
				e.printStackTrace();
			}
		}
		// if reasoner is not available, use the one extracted from MEBN
		Debug.println(this.getClass(), "Extracted reasoner from MEBN: " + reasoner);

		return reasoner;

	}

	/**
	 * This object is used in order to handle the mappings (between OWL and MEBN) of arguments of nodes.
	 * The method {@link IMappingArgumentExtractor#getOWLPropertiesOfArgumentsOfSelectedNode(unbbayes.prs.INode, MultiEntityBayesianNetwork, OWLOntology)}
	 * is used for example in {@link #searchFinding(ResidentNode, Collection)} and {@link #evaluateSearchContextNodeFormula(ContextNode, List)} in order to get what
	 * OWL properties are referenced by objectIn or subjectIn.
	 * @return the mappingArgumentExtractor
	 */
	public IMappingArgumentExtractor getMappingArgumentExtractor() {
		return mappingArgumentExtractor;
	}

	@Override
	public String getSupportedLocalFileDescription(boolean isLoad) {
		// TODO Auto-generated method stub
		return null;
	}

	/**
	 * The IRI of an ordinary variable's value, to write between angle brackets in a SPARQL query (#606).
	 * <p>
	 * The Query dialog and the MEBN editor name individuals by their short names ({@code procurement1}), which
	 * SPARQL rejects as relative IRIs. A short name is resolved against the namespace of its type's IRI, as the
	 * ontology was loaded: {@code procurement1} of type {@code ...ProcurementFraud.owl#Procurement} becomes
	 * {@code ...ProcurementFraud.owl#procurement1}. If the type has no IRI, the ontology's own IRI is used. Names
	 * that are IRIs already (the triplestore returns full IRIs) are kept.
	 *
	 * <p>
	 * The IRI is escaped by {@link #escapeIRI(String)}, so a name with {@code >}, a space or a brace can't end
	 * the IRI and change the query (#342).
	 *
	 * @param ovInstance an ordinary variable and its value
	 * @return the value's IRI, escaped, without angle brackets
	 */
	protected String toIRI(OVInstance ovInstance) {
		Type type = ovInstance.getEntity().getType();
		if (type == null && ovInstance.getOv() != null) {
			type = ovInstance.getOv().getValueType();
		}
		return toIRI(ovInstance.getEntity().getInstanceName(), type);
	}

	/**
	 * @param name the short name or IRI of an individual
	 * @param type its type, or null
	 * @return its IRI, in the namespace of its type or else of the ontology
	 */
	String toIRI(String name, Type type) {
		if (name == null || isAbsoluteIRI(name)) {
			return escapeIRI(name);
		}
		String namespace = null;
		if (type != null && defaultMEBN != null) {
			ObjectEntity entity = defaultMEBN.getObjectEntityContainer().getObjectEntityByType(type);
			IRI typeIRI = (entity == null) ? null : IRIAwareMultiEntityBayesianNetwork.getIRIFromMEBN(defaultMEBN, entity);
			if (typeIRI != null) {
				namespace = namespaceOf(typeIRI.toString());
			}
		}
		if (namespace == null) {
			try {
				// no IRI for the type: fall back to the ontology's IRI, if a reasoner keeps the ontology
				IRI ontologyIRI = getOWLOntology().getOntologyID().getOntologyIRI();
				if (ontologyIRI != null) {
					namespace = ontologyIRI.toString() + "#";
				}
			} catch (RuntimeException e) {
				Debug.println(getClass(), "No ontology IRI to resolve " + name, e);
			}
		}
		return escapeIRI((namespace == null) ? name : namespace + name);
	}

	/**
	 * Escapes text to write between the angle brackets of a SPARQL IRI ({@code IRIREF}), so the text can
	 * never end the IRI and be read as more of the query (#342).
	 * <p>
	 * SPARQL 1.1 forbids {@code < > " { } | ^ ` \} and the characters up to U+0020 inside an IRI. Each one
	 * is written percent-encoded ({@code %3E} for {@code >}, {@code %20} for a space), as RFC 3987 maps
	 * them to a URI. Every other character, non-ASCII letters included, is kept, so the IRIs of an ontology
	 * come out unchanged.
	 *
	 * @param iri an IRI or a name; null is returned as null
	 * @return the text, safe between {@code <} and {@code >}
	 */
	static String escapeIRI(String iri) {
		if (iri == null) {
			return null;
		}
		StringBuilder escaped = null;
		for (int i = 0; i < iri.length(); i++) {
			char c = iri.charAt(i);
			if (c <= 0x20 || "<>\"{}|^`\\".indexOf(c) >= 0) {
				if (escaped == null) {
					escaped = new StringBuilder(iri.length() + 8).append(iri, 0, i);
				}
				escaped.append('%').append(Character.toUpperCase(Character.forDigit(c >> 4, 16)))
						.append(Character.toUpperCase(Character.forDigit(c & 0xF, 16)));
			} else if (escaped != null) {
				escaped.append(c);
			}
		}
		return (escaped == null) ? iri : escaped.toString();
	}

	/**
	 * @param name a name or an IRI
	 * @return true if it starts with a scheme ({@code http:}, {@code urn:}...), as an absolute IRI does
	 */
	static boolean isAbsoluteIRI(String name) {
		return name.matches("[A-Za-z][A-Za-z0-9+.-]*:.*");
	}

	/**
	 * @param iri an absolute IRI
	 * @return the IRI up to and including its last {@code #} or {@code /}, or null if it has neither
	 */
	static String namespaceOf(String iri) {
		int end = Math.max(iri.lastIndexOf('#'), iri.lastIndexOf('/'));
		return (end < 0) ? null : iri.substring(0, end + 1);
	}

	
}
