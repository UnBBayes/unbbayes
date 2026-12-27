package unbbayes.prs.mebn.kb.extension.triplestore;

import java.util.List;
import java.util.Map;

import org.semanticweb.owlapi.model.IRI;
import org.semanticweb.owlapi.model.OWLProperty;

import unbbayes.prs.mebn.Argument;
import unbbayes.prs.mebn.ContextNode;
import unbbayes.prs.mebn.IMappingArgumentExtractor;
import unbbayes.prs.mebn.IRIAwareMultiEntityBayesianNetwork;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.OrdinaryVariable;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.ResidentNodePointer;
import unbbayes.prs.mebn.builtInRV.BuiltInRVAnd;
import unbbayes.prs.mebn.builtInRV.BuiltInRVOr;
import unbbayes.prs.mebn.context.NodeFormulaTree;
import unbbayes.prs.mebn.entity.Entity;
import unbbayes.prs.mebn.entity.ObjectEntity;
import unbbayes.prs.mebn.entity.ObjectEntityInstance;
import unbbayes.prs.mebn.entity.StateLink;
import unbbayes.prs.mebn.entity.Type;
import unbbayes.prs.mebn.kb.extension.ontology.protege.ConditionNotAnsweredException;
import unbbayes.prs.mebn.kb.extension.ontology.protege.ConditionNotAnsweredException.Reason;
import unbbayes.prs.mebn.kb.extension.ontology.protege.ContextCondition;
import unbbayes.prs.mebn.ssbn.OVInstance;

/**
 * The SPARQL query for a context node's condition (#3583): a yes-or-no node or a comparison with <code>=</code>, with or without
 * <code>&not;</code> in front, and any of these joined by <code>&#8743;</code> and <code>&#8744;</code>. Any other condition stops with a
 * {@link ConditionNotAnsweredException}.
 * <p>
 * Each part becomes a group <code>{ ... }</code> of its own, in which every missing variable has its type, so that
 * <code>FILTER</code> sees a value for it. What the store doesn't say is false, so <code>&not;</code> is
 * <code>FILTER NOT EXISTS</code>. The missing variables are <code>?X0</code>, <code>?X1</code>, ... in the order of the context
 * node's list of missing variables.
 */
class ConditionQuery {

	private static final String PREFIXES = "PREFIX rdf: <http://www.w3.org/1999/02/22-rdf-syntax-ns#> "
			+ "PREFIX owl: <http://www.w3.org/2002/07/owl#> ";

	private final TriplestoreKnowledgeBase knowledge;
	private final ContextNode context;
	private final List<OVInstance> known;
	private final List<OrdinaryVariable> missing;

	/** number of the next variable that stands for an individual with the arguments of a node (n-ary relation) */
	private int nextTuple;

	/**
	 * @param knowledge the knowledge base, which knows the IRIs
	 * @param context   the context node
	 * @param known     the values that are known
	 * @param missing   the variables without a value
	 */
	ConditionQuery(TriplestoreKnowledgeBase knowledge, ContextNode context, List<OVInstance> known, List<OrdinaryVariable> missing) {
		this.knowledge = knowledge;
		this.context = context;
		this.known = known;
		this.missing = missing;
	}

	/** @return the query for whether the condition holds */
	String ask() {
		return PREFIXES + "ASK WHERE " + group(context.getFormulaTree());
	}

	/** @return the query for the values of the missing variables */
	String select() {
		StringBuilder query = new StringBuilder(PREFIXES).append("SELECT DISTINCT");
		for (int i = 0; i < missing.size(); i++) {
			query.append(" ?X").append(i);
		}
		query.append(" WHERE { ");
		for (OrdinaryVariable variable : missing) { // one branch of an "or" may leave a variable out
			query.append(type(variable));
		}
		return query.append(group(context.getFormulaTree())).append(" }").toString();
	}

	private String group(NodeFormulaTree tree) {
		Object operator = tree == null ? null : tree.getNodeVariable();
		if (operator instanceof BuiltInRVAnd || operator instanceof BuiltInRVOr) {
			StringBuilder parts = new StringBuilder("{ ");
			for (NodeFormulaTree part : tree.getChildren()) {
				if (parts.length() > 2) {
					parts.append(operator instanceof BuiltInRVOr ? " UNION " : " ");
				}
				parts.append(group(part));
			}
			return parts.append(" }").toString();
		}
		ContextCondition condition = ContextCondition.of(context, tree);
		if (condition == null) {
			throw new ConditionNotAnsweredException(Reason.NOT_SUPPORTED, context, null, null);
		}
		String pattern = condition.isComparison() ? comparison(condition.getLeft(), condition.getRight())
				: types(condition.getLeft()) + node((ResidentNodePointer) condition.getLeft(), null);
		if (condition.isPositive()) {
			return "{ " + pattern + "}";
		}
		return "{ " + types(condition.getLeft()) + types(condition.getRight()) + "FILTER NOT EXISTS { " + pattern + "} }";
	}

	private String comparison(Object left, Object right) {
		String types = types(left) + types(right);
		if (left instanceof ResidentNodePointer) {
			return types + node((ResidentNodePointer) left, term(right));
		}
		if (right instanceof ResidentNodePointer) {
			return types + node((ResidentNodePointer) right, term(left));
		}
		if (left.equals(right) && missing.contains(left)) {
			return types; // true for each value; Sesame loses other parts of an "and" beside FILTER (?X0 = ?X0)
		}
		String one = term(left);
		String other = term(right);
		return "{ " + types + "FILTER (" + one + " = " + other + ") } UNION { " + types + one + " owl:sameAs " + other + " . } UNION { "
				+ types + other + " owl:sameAs " + one + " . } ";
	}

	/**
	 * @param pointer the node with the condition's variables as arguments
	 * @param value   the value it must have, or null for a yes-or-no node that must be true
	 */
	private String node(ResidentNodePointer pointer, String value) {
		ResidentNode node = pointer.getResidentNode();
		MultiEntityBayesianNetwork model = knowledge.getDefaultMEBN();
		IRI property = IRIAwareMultiEntityBayesianNetwork.getDefineUncertaintyFromMEBN(model, node);
		if (property == null) {
			throw new IllegalStateException("Node " + node + " has no OWL property.");
		}
		Map<Argument, Map<OWLProperty<?, ?>, Integer>> mappings = knowledge.getMappingArgumentExtractor()
				.getOWLPropertiesOfArgumentsOfSelectedNode(node, node.getMFrag().getMultiEntityBayesianNetwork(), knowledge.getOWLOntology());
		int size = node.getOrdinaryVariableList().size();
		if (size == 1 && value == null) {
			return triple(term(pointer.getArgument(0)), property, "true");
		}
		if (size == 1 || size == 2 && value == null) {
			// a property between two individuals: the 1st argument is the subject, unless the mapping says otherwise
			boolean turned = isObject(mapping(node, 0, mappings), property) || size == 2 && isSubject(mapping(node, 1, mappings), property);
			String first = term(pointer.getArgument(0));
			String second = size == 1 ? value : term(pointer.getArgument(1));
			return turned ? triple(second, property, first) : triple(first, property, second);
		}
		String tuple = "?tuple" + nextTuple++;
		StringBuilder pattern = new StringBuilder(value == null ? "" : triple(tuple, property, value));
		for (int i = 0; i < size; i++) {
			Map<OWLProperty<?, ?>, Integer> mapping = mapping(node, i, mappings);
			if (mapping == null || mapping.isEmpty()) {
				throw new IllegalStateException("Argument " + (i + 1) + " of node " + node + " has no OWL property.");
			}
			Map.Entry<OWLProperty<?, ?>, Integer> entry = mapping.entrySet().iterator().next();
			String argument = term(pointer.getArgument(i));
			IRI argumentProperty = ((org.semanticweb.owlapi.model.OWLEntity) entry.getKey()).getIRI();
			pattern.append(IMappingArgumentExtractor.OBJECT_CODE.equals(entry.getValue()) ? triple(tuple, argumentProperty, argument)
					: triple(argument, argumentProperty, tuple));
		}
		return pattern.toString();
	}

	private static String triple(String subject, IRI property, String object) {
		return subject + " <" + property + "> " + object + " . ";
	}

	/** @return the mapping of the node's argument at this place, or null; the lists of variables and arguments can differ in order */
	private static Map<OWLProperty<?, ?>, Integer> mapping(ResidentNode node, int place,
			Map<Argument, Map<OWLProperty<?, ?>, Integer>> mappings) {
		if (mappings != null) {
			for (Map.Entry<Argument, Map<OWLProperty<?, ?>, Integer>> entry : mappings.entrySet()) {
				if (node.getOrdinaryVariableList().get(place).equals(entry.getKey().getOVariable())) {
					return entry.getValue();
				}
			}
		}
		return null;
	}

	private static boolean isObject(Map<OWLProperty<?, ?>, Integer> mapping, IRI property) {
		return has(mapping, property, IMappingArgumentExtractor.OBJECT_CODE);
	}

	private static boolean isSubject(Map<OWLProperty<?, ?>, Integer> mapping, IRI property) {
		return has(mapping, property, IMappingArgumentExtractor.SUBJECT_CODE);
	}

	private static boolean has(Map<OWLProperty<?, ?>, Integer> mapping, IRI property, Integer code) {
		if (mapping != null) {
			for (Map.Entry<OWLProperty<?, ?>, Integer> entry : mapping.entrySet()) {
				if (code.equals(entry.getValue()) && property.equals(((org.semanticweb.owlapi.model.OWLEntity) entry.getKey()).getIRI())) {
					return true;
				}
			}
		}
		return false;
	}

	/** @return the types of the missing variables on one side of a comparison, or in a node */
	private String types(Object side) {
		if (side instanceof OrdinaryVariable) {
			return type((OrdinaryVariable) side);
		}
		StringBuilder types = new StringBuilder();
		if (side instanceof ResidentNodePointer) {
			ResidentNodePointer pointer = (ResidentNodePointer) side;
			for (int i = 0; i < pointer.getResidentNode().getOrdinaryVariableList().size(); i++) {
				types.append(type(pointer.getArgument(i)));
			}
		}
		return types.toString();
	}

	private String type(OrdinaryVariable variable) {
		if (!missing.contains(variable)) {
			return "";
		}
		MultiEntityBayesianNetwork model = knowledge.getDefaultMEBN();
		ObjectEntity entity = model.getObjectEntityContainer().getObjectEntityByType(variable.getValueType());
		IRI type = entity == null ? null : IRIAwareMultiEntityBayesianNetwork.getIRIFromMEBN(model, entity);
		if (type == null) {
			throw new IllegalStateException("The type of variable " + variable + " has no OWL class.");
		}
		return term(variable) + " rdf:type <" + type + "> . ";
	}

	/** @return a variable, a state or an individual, as SPARQL writes it */
	private String term(Object value) {
		if (value instanceof OrdinaryVariable) {
			for (OVInstance instance : known) {
				if (instance.getOv().equals(value)) {
					return "<" + knowledge.toIRI(instance) + ">";
				}
			}
			int index = missing.indexOf(value);
			if (index < 0) {
				throw new IllegalArgumentException("Variable " + value + " has no value.");
			}
			return "?X" + index;
		}
		Entity entity = value instanceof StateLink ? ((StateLink) value).getState() : (Entity) value;
		IRI iri = IRIAwareMultiEntityBayesianNetwork.getIRIFromMEBN(knowledge.getDefaultMEBN(), entity);
		if (iri != null) {
			return "<" + iri + ">";
		}
		if (entity instanceof ObjectEntityInstance) {
			ObjectEntityInstance individual = (ObjectEntityInstance) entity;
			Type type = individual.getInstanceOf() == null ? individual.getType() : individual.getInstanceOf().getType();
			return "<" + knowledge.toIRI(individual.getInstanceName(), type) + ">";
		}
		throw new IllegalStateException("State " + entity + " has no OWL individual.");
	}
}
