
package unbbayes.prs.mebn.ssbn;

import java.text.MessageFormat;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.ResourceBundle;
import java.util.Set;

import unbbayes.prs.mebn.IResidentNode;
import unbbayes.prs.mebn.InputNode;
import unbbayes.prs.mebn.OrdinaryVariable;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.compiler.lpd.LpdDiagnostic;
import unbbayes.prs.mebn.kb.KnowledgeBase;

/**
 * A warning is a situation that don't stop the evaluation of the SSBN algorithm. 
 * The process of generation of algorithm should have some warnings (situations
 * that don't is a error but is important communicate to the user). 
 * 
 * @author Laecio Lima dos Santos (laecio@gmail.com)
 *
 */
public class SSBNWarning {

	private SSBNNode nodeCause; 
	private Exception exception; 
	
	private Object[] arguments; 
	private int code; 
	
	private ResourceBundle resource = 
		unbbayes.util.ResourceController.newInstance().getBundle(unbbayes.prs.mebn.ssbn.resources.Resources.class.getName());
	
	//List of codes
	
	/**
	 * Arguments: 
	 * - List<OrdinaryVariable>
	 */
	public final static int ENTYTY_FAULT = 0x0001; 
	
	/**
	 * Arguments:
	 * - InputNode 
	 */
     public final static int OV_FAULT_EVALUATION_OF_CONTEXT_FOR_INPUT_INSTANCE = 0x0002; 
	
 	/**
 	 * Arguments:
 	 * - ResidentNode 
 	 */
      public final static int OV_FAULT_RESIDENT_CHILD = 0x0003; 

	/**
	 * The context nodes of an MFrag instance could not be evaluated, so the instance uses the
	 * default distribution (#339). Arguments:
	 * - MFragInstance
	 */
	public final static int CONTEXT_NODE_FAILURE = 0x0004; 

	/**
	 * A node's table names a variable that its MFrag doesn't have, so the condition is about no parent and the evidence of those
	 * parents counts for nothing (#3472). Arguments:
	 * - ResidentNode, the node that has the table
	 * - LpdDiagnostic, one or more: where the table names it
	 */
	public final static int UNKNOWN_VARIABLE_IN_TABLE = 0x0005; 

	/**
	 * What the tables of the network that are written in LPD 2 do without, such as an entity that the model doesn't have (#2594).
	 * Arguments:
	 * - String, one or more: a message in the user's language, which names the table
	 */
	public final static int TABLE_WARNINGS = 0x0006; 

	/**
	 * A node didn't end on the probabilities that the user gave it, because there are several such nodes and they move each other (#3482).
	 * Arguments:
	 * - String: which node, what the user gave and what is in the answer, in the user's language
	 * - String, only with the last of these warnings: why
	 */
	public final static int MISSED_NUMBERS = 0x0007; 

	/**
	 * Nobody observed a link such as Goal(F1), so every entity that it can be counted (#4173). The answer is right. Arguments:
	 * - String: the link's node
	 * - Integer: how many such links there are
	 * - String: the link itself if there is one, else some of their entities
	 * - Boolean: whether the link's node has no table, so that each entity counts with the same chance
	 */
	public final static int UNKNOWN_LINK = 0x0008; 

	/**
	 * Such links were left out, because a condition would have to search for them, as in all flights to an airport (#4183). The answer can be
	 * wrong. Arguments: as for {@link #UNKNOWN_LINK}, without the last one
	 */
	public final static int LINK_LEFT_OUT = 0x0009; 

	/** The Bayes-Ball Algorithm made the network, and it can miss a finding or a parent (#4204). It comes with each of its answers. */
	public final static int BAYES_BALL = 0x000A; 

	/** The findings couldn't be checked together, so some that don't bear on the question may contradict each other (#4652). */
	public final static int FINDINGS_NOT_CHECKED = 0x000B; 

	/** More names than this are only counted. */
	private static final int MOST_NAMES = 5;

	/**
	 * @param ssbn    the network after pruning
	 * @param leftOut what {@link #linksLeftOut} gave before
	 * @return at most one warning of each kind for each link's node
	 */
	public static List<SSBNWarning> unknownLinks(SSBN ssbn, Set<?> leftOut) {
		Set<LinkCases.Link> counted = new LinkedHashSet<LinkCases.Link>();
		for (SimpleSSBNNode node : ssbn.getSimpleSsbnNodeList()) {
			if (node.getLinkCases() != null && !node.isWithoutInfluence()) {
				for (LinkCases.Case each : node.getLinkCases()) {
					counted.addAll(each.links.keySet());
				}
			}
			if (node.getSearch() != null && !node.isWithoutInfluence()) {
				counted.addAll(node.getSearch().unknown);
			}
		}
		List<SSBNWarning> out = new ArrayList<SSBNWarning>();
		add(LINK_LEFT_OUT, leftOut, out);
		add(UNKNOWN_LINK, counted, out);
		return out;
	}

	/**
	 * Pruning can take a node away because it lacks the arc from what was left out, so this is asked before.
	 * @param ssbn the network before pruning
	 * @return the unknown links that were left out and can matter to the question
	 */
	public static Set<?> linksLeftOut(SSBN ssbn, KnowledgeBase kb) {
		return LeftOutLinks.of(ssbn, kb);
	}

	/** A knowledge base can answer h0 for the model's H0. */
	private static List<String> inTheModelsSpelling(LinkCases.Link link) {
		List<String> out = new ArrayList<String>(link.arguments);
		for (unbbayes.prs.mebn.entity.ObjectEntityInstance entity : link.node.getMFrag().getMultiEntityBayesianNetwork().getObjectEntityContainer().getListEntityInstances()) {
			out.replaceAll(name -> name.equalsIgnoreCase(entity.getName()) ? entity.getName() : name);
		}
		return out;
	}

	private static void add(int code, Set<?> links, List<SSBNWarning> out) {
		Map<ResidentNode, List<LinkCases.Link>> byNode = new LinkedHashMap<ResidentNode, List<LinkCases.Link>>();
		for (Object each : links) {
			LinkCases.Link link = (LinkCases.Link) each;
			byNode.computeIfAbsent(link.node, key -> new ArrayList<LinkCases.Link>()).add(link);
		}
		for (Map.Entry<ResidentNode, List<LinkCases.Link>> each : byNode.entrySet()) {
			List<String> names = new ArrayList<String>();
			for (LinkCases.Link link : each.getValue()) {
				String arguments = String.join(", ", inTheModelsSpelling(link));
				names.add(link.arguments.size() == 1 ? arguments : "(" + arguments + ")");
			}
			names.sort(java.util.Comparator.comparing(String::length).thenComparing(name -> name)); // F2 before F10
			boolean one = names.size() == 1;
			String some = one ? each.getKey().getName() + "(" + String.join(", ", inTheModelsSpelling(each.getValue().get(0))) + ")" : String.join(", ", names.subList(0, Math.min(MOST_NAMES, names.size())))
					+ (names.size() > MOST_NAMES ? ", …" : "");
			String table = each.getKey().getTableFunction();
			out.add(new SSBNWarning(code, null, null, each.getKey().getName(), names.size(), some, table == null || table.trim().isEmpty()));
		}
	}

	/** @return whether the answer can be wrong because something was left out (#4183), so that nobody may call it exact */
	public boolean isLeavingOut() {
		return code == LINK_LEFT_OUT || code == BAYES_BALL;
	}

	/** A node with more states than this has only those in its warning that are away from their numbers. */
	private static final int MOST_STATES = 6;

	/**
	 * @param missed the nodes, such as {@link SSBN#getMissedNumbers()} gives them after the propagation. Only the numbers of now are read
	 * @return a {@link #MISSED_NUMBERS} warning for each
	 */
	public static List<SSBNWarning> missedNumbers(List<NewProbabilities> missed) {
		ResourceBundle resource = unbbayes.util.ResourceController.newInstance().getBundle(unbbayes.prs.mebn.ssbn.resources.Resources.class.getName());
		List<SSBNWarning> warnings = new ArrayList<SSBNWarning>();
		for (NewProbabilities numbers : missed) {
			List<String> given = new ArrayList<String>(), inAnswer = new ArrayList<String>();
			for (int state = 0; state < numbers.getStatesSize(); state++) {
				boolean says = numbers.getStatesSize() > MOST_STATES ? numbers.isMissed(state)
						: numbers.getGiven(state) > 0 || numbers.getInAnswer(state) > 0 || !"absurd".equalsIgnoreCase(numbers.getStateName(state));
				if (says) {
					given.add(numbers.getStateName(state) + " " + numbers.givenText(state, resource.getLocale()));
					inAnswer.add(numbers.getStateName(state) + " " + numbers.inAnswerText(state, resource.getLocale()));
				}
			}
			String said = MessageFormat.format(resource.getString("missedNumbers"), numbers.getName(), String.join(", ", given), String.join(", ", inAnswer));
			warnings.add(warnings.size() < missed.size() - 1 ? new SSBNWarning(MISSED_NUMBERS, null, null, said)
					: new SSBNWarning(MISSED_NUMBERS, null, null, said, resource.getString("missedNumbersWhy")));
		}
		return warnings;
	}

	/**
	 * @param mFragInstance the MFrag instance whose context nodes could not be evaluated
	 * @param e the cause
	 * @return a {@link #CONTEXT_NODE_FAILURE} warning
	 */
	public static SSBNWarning contextNodeFailure(MFragInstance mFragInstance, Exception e) {
		return new SSBNWarning(CONTEXT_NODE_FAILURE, e, null, mFragInstance);
	}
	
	public SSBNWarning(int code, Exception e, SSBNNode nodeCause, Object... args){
		this.code = code; 
		this.exception = e; 
		this.nodeCause = nodeCause;
		this.arguments = args; 
	}
	
	public SSBNNode getNodeCause() {
		return nodeCause;
	}

	/** @return the warning code, like {@link #CONTEXT_NODE_FAILURE} */
	public int getCode() {
		return code;
	}

	/** @return the exception behind the warning, or null */
	public Exception getException() {
		return exception;
	}

	/** @return the arguments of the warning (see each code) */
	public Object[] getArguments() {
		return arguments;
	}
	
	public String getExplanation(){
		
		switch(code){
		
		case ENTYTY_FAULT:
			return resource.getString("OVProblem");
		
		case OV_FAULT_EVALUATION_OF_CONTEXT_FOR_INPUT_INSTANCE:
			return resource.getString("contextInputNodeProblem");
		
		case OV_FAULT_RESIDENT_CHILD:
			return resource.getString("contextInputNodeProblem");
			
		case CONTEXT_NODE_FAILURE:
			return resource.getString("contextNodeFailure");

		case UNKNOWN_VARIABLE_IN_TABLE:
			return resource.getString("unknownVariableInTable");

		case TABLE_WARNINGS:
			return resource.getString("tableWarnings");

		case MISSED_NUMBERS:
			return String.valueOf(arguments[0]);

		case UNKNOWN_LINK:
			return MessageFormat.format(resource.getString((Integer) arguments[1] == 1 ? "unknownLink" : "unknownLinks"), arguments);

		case LINK_LEFT_OUT:
			return MessageFormat.format(resource.getString((Integer) arguments[1] == 1 ? "linkLeftOut" : "linksLeftOut"), arguments);

		case BAYES_BALL:
			return resource.getString("bayesBall");

		case FINDINGS_NOT_CHECKED:
			return resource.getString("findingsNotChecked");
		default: 
				return ""; 
		
		}
	}
	
	public String getDetalhedExplanation(){
		
		StringBuilder explanation = new StringBuilder();
		
		switch(code){

		case ENTYTY_FAULT:
			if(arguments.length > 0){
				explanation.append("Ordinary Variables:" + (List<OrdinaryVariable>)arguments[0]);
			}
			break; 
		
		case OV_FAULT_EVALUATION_OF_CONTEXT_FOR_INPUT_INSTANCE:
			if(arguments.length > 0){
				explanation.append("Input Node in MFrag:" + ((InputNode)arguments[0]).getMFrag());
			}
			break; 			
			
		case OV_FAULT_RESIDENT_CHILD:
			if(arguments.length > 0){
				explanation.append("Input Node in MFrag:" + ((IResidentNode)arguments[0]).getMFrag() + "\n");
				explanation.append("Resident Node Child:" + ((IResidentNode)arguments[0]));
			}
			break; 		
			
		case CONTEXT_NODE_FAILURE:
			if(arguments.length > 0 && arguments[0] instanceof MFragInstance){
				MFragInstance mFragInstance = (MFragInstance)arguments[0];
				explanation.append("MFrag: " + mFragInstance.getMFragOrigin().getName() + "\n");
				explanation.append("Ordinary variables: " + mFragInstance.getOVInstanceList() + "\n");
			}
			if (exception != null) {
				explanation.append("Cause: " + exception.getMessage());
			}
			break; 

		case UNKNOWN_VARIABLE_IN_TABLE:
			ResidentNode table = (ResidentNode)arguments[0];
			explanation.append(MessageFormat.format(resource.getString("tableOfNode"), table.getName(), table.getMFrag().getName()));
			for (int i = 1; i < arguments.length; i++) {
				explanation.append("\n" + ((LpdDiagnostic)arguments[i]).getMessage());
			}
			break; 

		case TABLE_WARNINGS:
			for (Object argument : arguments) {
				explanation.append(explanation.length() == 0 ? "" : "\n").append(argument);
			}
			break; 

		case MISSED_NUMBERS:
			explanation.append(arguments.length > 1 ? arguments[1] : "");
			break; 

		case UNKNOWN_LINK:
			if ((Boolean) arguments[3]) {
				explanation.append(MessageFormat.format(resource.getString("unknownLinkWithoutTable"), arguments)).append(" ");
			}
			explanation.append(resource.getString("unknownLinkAdvice"));
			break; 

		case LINK_LEFT_OUT:
			explanation.append(resource.getString("linkLeftOutAdvice")).append(" ").append(resource.getString("unknownLinkAdvice"));
			break; 

		case BAYES_BALL:
			explanation.append(resource.getString("bayesBallAdvice"));
			break; 

		case FINDINGS_NOT_CHECKED:
			explanation.append(resource.getString("findingsNotCheckedAdvice"));
			break; 
		default: 
			break; 
		}
		
		return explanation.toString(); 
	}
	
}
