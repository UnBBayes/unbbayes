package unbbayes.actions;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import javax.swing.undo.UndoableEdit;

import org.json.JSONArray;
import org.json.JSONObject;

import unbbayes.prs.Node;
import unbbayes.prs.NodeHierarchy;
import unbbayes.prs.bn.ExplanationPhrase;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.undo.ExplanationEdit;
import unbbayes.prs.undo.HierarchyEdit;

/**
 * {@code set_explanation} (issue #970): makes a chance node an explanation node or a plain
 * (description) node, and sets its explanation text and phrases, as the desktop's explanation
 * properties dialog does. The .net format keeps them ({@code %descricao} and {@code %frase}).
 * <p>
 * A phrase belongs to another chance node, the evidence, and says what kind of evidence it is
 * for this node: trigger, necessary, complementary, exclusive or na (not applicable). Phrases
 * are keyed by the evidence node's name, as in the core, so a node has at most one phrase per
 * evidence node.
 */
final class SetExplanation extends AbstractAction {

	/** Longest explanation text taken, in characters. */
	static final int MAX_DESCRIPTION = 4000;
	/** Longest phrase taken, in characters. */
	static final int MAX_PHRASE = 1000;

	/** The evidence types by name, in the order of {@link ExplanationPhrase}'s constants (0 to 4). */
	static final String[] TYPES = { "trigger", "necessary", "complementary", "exclusive", "na" };

	SetExplanation() {
		super("set_explanation",
				"Makes a chance node an explanation node (explanation true) or a plain one (false), and sets "
						+ "its explanation text and phrases, as the desktop's explanation properties do. Each phrase "
						+ "names another chance node (the evidence), its type (trigger, necessary, complementary, "
						+ "exclusive or na) and the text; at most one phrase per evidence node. Without description "
						+ "or phrases the current ones stay; with explanation false the phrases are cleared, and the "
						+ "text stays as the node's notes (a description given then replaces them). Saved in .net "
						+ "files. Undo puts the old explanation back.",
				Schema.object().required("name", Schema.string("The chance node"))
						.required("explanation", Schema.bool("True for an explanation node, false for a plain one"))
						.optional("description", Schema.string("The explanation text"))
						.optional("phrases", Schema.list("Replaces every phrase",
								new JSONObject().put("type", "object")
										.put("properties", new JSONObject()
												.put("node", Schema.string("The evidence node"))
												.put("type", Schema.choice("The kind of evidence", TYPES))
												.put("phrase", Schema.string("The text")))
										.put("required", new JSONArray().put("node").put("type").put("phrase"))
										.put("additionalProperties", false))),
				false);
	}

	@Override
	protected ActionResult run(NetworkSession session, Args args) throws ActionException {
		session.requireNetwork();
		ProbabilisticNode node = StructureActions.chanceNode(session, args.string("name"));
		if (!args.has("explanation")) {
			throw new ActionException(ActionException.INVALID_ARGUMENTS, "set_explanation needs explanation",
					"Give explanation: true for an explanation node, false for a plain one.");
		}
		boolean explanation = args.optBoolean("explanation", false);
		String description = args.optString("description");
		JSONArray phraseArgs = args.optArray("phrases");
		if (!explanation && phraseArgs != null && phraseArgs.length() > 0) {
			throw new ActionException(ActionException.INVALID_ARGUMENTS, "a plain node has no phrases",
					"Give explanation: true with them, or leave them out.");
		}
		if (description != null && description.length() > MAX_DESCRIPTION) {
			throw new ActionException(ActionException.TOO_LARGE,
					"the explanation text has " + description.length() + " characters; the limit is " + MAX_DESCRIPTION);
		}
		List<JSONObject> warnings = new ArrayList<JSONObject>();
		List<ExplanationPhrase> phrases = phraseArgs == null ? null : phrases(session, node, phraseArgs, warnings);

		ExplanationEdit.State before = ExplanationEdit.capture(node);
		NodeHierarchy hierarchy = HierarchyEdit.capture(session.getNetwork());
		if (explanation && node.getInformationType() != Node.EXPLANATION_TYPE) {
			// the hierarchy holds description nodes only, as on the desktop (#969)
			HierarchyActions.forget(session.getNetwork(), node);
		}
		JSONObject back = argsOf(node.getName(), before);
		if (explanation) {
			node.setInformationType(Node.EXPLANATION_TYPE);
			if (description != null) {
				node.setExplanationDescription(description);
			}
			if (phrases != null) {
				node.setPhrasesMap(ExplanationEdit.phraseMap(phrases));
			}
		} else {
			node.setInformationType(Node.DESCRIPTION_TYPE);
			if (description != null) {
				node.setExplanationDescription(description); // else the text stays: it is where a plain node's notes are (#2986)
			}
			node.setPhrasesMap(ExplanationEdit.phraseMap(new ArrayList<ExplanationPhrase>()));
		}
		String name = StructureActions.RESOURCES.getString("explanationEdit");
		UndoableEdit edit = HierarchyActions.withHierarchy(session, session.getNetwork(),
				ExplanationEdit.between(node, before, name, session.refreshHook()), hierarchy, name);
		if (edit != null) {
			session.recordLabel(edit);
		}
		JSONObject data = argsOf(node.getName(), ExplanationEdit.capture(node));
		String summary = explanation
				? node.getName() + " is an explanation node with " + node.getPhrasesMap().size()
						+ (node.getPhrasesMap().size() == 1 ? " phrase." : " phrases.")
				: node.getName() + " is a plain node.";
		if (!warnings.isEmpty()) {
			data.put("warnings", new JSONArray(warnings));
			summary += " Note: " + warnings.size() + (warnings.size() == 1 ? " warning" : " warnings")
					+ " about the phrases; see warnings.";
		}
		return ok(summary, data, edit != null).withInverse("set_explanation", back);
	}

	/** The checked phrases. */
	private static List<ExplanationPhrase> phrases(NetworkSession session, Node node, JSONArray list,
			List<JSONObject> warnings) throws ActionException {
		List<ExplanationPhrase> ret = new ArrayList<ExplanationPhrase>();
		Set<String> seen = new HashSet<String>();
		for (int i = 0; i < list.length(); i++) {
			Object item = list.get(i);
			if (!(item instanceof JSONObject)) {
				throw new ActionException(ActionException.INVALID_ARGUMENTS, "phrase " + (i + 1) + " is not an object",
						"Give each phrase as {\"node\": ..., \"type\": ..., \"phrase\": ...}.");
			}
			Args phrase = new Args("set_explanation", (JSONObject) item);
			String name = phrase.string("node");
			// phrases are keyed by name, as in the core and .net, and stay when their node is renamed
			// or removed; whatever describe_network lists is taken back (issue #970), so a name that
			// is not a chance node here is kept as it is, with a warning
			if (name.isEmpty()) {
				throw new ActionException(ActionException.INVALID_ARGUMENTS, "phrase " + (i + 1) + " names no node",
						"Give the evidence node's name.");
			}
			// order (issue #995): the exact node name; a name the node already has a phrase under (the
			// key stays, even if another node's description equals it); then the label lookup
			Node evidence = session.getNetwork().getNode(name);
			boolean moved = false;
			if (evidence == null && !node.getPhrasesMap().containsKey(name)) {
				try {
					evidence = session.node(name); // a node's label also names it, unless exact names are on
					moved = evidence != null && !name.equals(evidence.getName());
				} catch (ActionException unknown) {
					evidence = null;
				}
			}
			if (evidence == node) {
				throw new ActionException(ActionException.INVALID_ARGUMENTS,
						"a node gives no evidence about itself: " + node.getName(), "Name another chance node.");
			}
			if (evidence == null) {
				warnings.add(new JSONObject().put("code", "unknown_node").put("node", name).put("message",
						"there is no node named " + name + "; its phrase is kept under that name"));
			} else if (!"chance".equals(NetworkSession.typeOf(evidence))) {
				warnings.add(new JSONObject().put("code", "unsupported_node").put("node", name).put("message",
						name + " is a " + NetworkSession.typeOf(evidence) + " node; its phrase is kept but means nothing"));
			}
			String key = evidence == null ? name : evidence.getName();
			if (moved) {
				warnings.add(new JSONObject().put("code", "phrase_moved").put("node", name).put("message",
						"the phrase for " + name + " is now kept under " + key + ", the node with that label"));
			}
			if (!seen.add(key)) {
				throw new ActionException(ActionException.INVALID_ARGUMENTS,
						"two phrases for " + key, "Give at most one phrase per evidence node.");
			}
			int type = typeOf(phrase.string("type"));
			String text = phrase.optString("phrase");
			if (text == null) {
				text = "";
			}
			if (text.length() > MAX_PHRASE) {
				throw new ActionException(ActionException.TOO_LARGE, "the phrase for " + key + " has "
						+ text.length() + " characters; the limit is " + MAX_PHRASE);
			}
			ret.add(new ExplanationPhrase(text, key, type));
		}
		return ret;
	}

	private static int typeOf(String name) throws ActionException {
		for (int i = 0; i < TYPES.length; i++) {
			if (TYPES[i].equals(name)) {
				return i;
			}
		}
		throw new ActionException(ActionException.INVALID_ARGUMENTS, "unknown evidence type " + name,
				"Use trigger, necessary, complementary, exclusive or na.");
	}

	/** The name of an evidence type number, or "na" for a number out of range. */
	static String typeName(int type) {
		return type >= 0 && type < TYPES.length ? TYPES[type] : "na";
	}

	/** The phrases as JSON, in the node's order. */
	static JSONArray phrasesJSON(List<ExplanationPhrase> phrases) {
		JSONArray ret = new JSONArray();
		for (ExplanationPhrase phrase : phrases) {
			ret.put(new JSONObject().put("node", phrase.getNode()).put("type", typeName(phrase.getEvidenceType()))
					.put("phrase", phrase.getPhrase() == null ? "" : phrase.getPhrase()));
		}
		return ret;
	}

	/** The arguments that set {@code state} on the node: also the inverse. */
	private static JSONObject argsOf(String name, ExplanationEdit.State state) {
		JSONObject ret = new JSONObject().put("name", name).put("explanation", state.isExplanation());
		// a plain node has its notes there, so the call that puts it back has to name them too
		ret.put("description", state.getDescription() == null ? "" : state.getDescription());
		if (state.isExplanation()) {
			ret.put("phrases", phrasesJSON(state.getPhrases()));
		}
		return ret;
	}

	/**
	 * The node's explanation for describe_network, or null for a node that is not an
	 * explanation node.
	 */
	static JSONObject describe(Node node) {
		if (node.getInformationType() != Node.EXPLANATION_TYPE) {
			return null;
		}
		ExplanationEdit.State state = ExplanationEdit.capture(node);
		return new JSONObject().put("description", state.getDescription() == null ? "" : state.getDescription())
				.put("phrases", phrasesJSON(state.getPhrases()));
	}
}
