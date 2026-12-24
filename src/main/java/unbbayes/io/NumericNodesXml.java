package unbbayes.io;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

import org.json.JSONException;
import org.json.JSONObject;

import unbbayes.prs.Graph;
import unbbayes.prs.Network;
import unbbayes.prs.Node;
import unbbayes.prs.bn.numeric.NumericPartText;

/**
 * Where an XMLBIF file keeps the distributions of its nodes (issue #2803): in one note ({@link XmlNotes}), a JSON object with the
 * texts of each node ({@link NumericPartText}). An older version skips it and reads nodes with states.
 */
public final class NumericNodesXml {

	private static final String NOTE = "UnBBayes_Numeric_Nodes";

	private NumericNodesXml() {
	}

	/** @return the XML with the distributions of the network's nodes; the same XML if there are none */
	public static String withComment(String xml, Graph network) {
		JSONObject all = new JSONObject();
		for (Node node : network.getNodes()) {
			Map<String, String> texts = NumericPartText.of(node);
			if (!texts.isEmpty()) {
				all.put(node.getName(), new JSONObject(texts));
			}
		}
		return XmlNotes.with(xml, NOTE, all.isEmpty() ? null : all.toString());
	}

	/** Gives the network's nodes the distributions that the file has. @return what wasn't taken over as the file has it */
	static List<LoadWarning> load(File xml, Network network) throws IOException {
		String note = XmlNotes.read(xml, NOTE);
		if (note == null) {
			return Collections.emptyList();
		}
		Map<Node, Map<String, String>> texts = new IdentityHashMap<Node, Map<String, String>>();
		List<LoadWarning> warnings = new ArrayList<LoadWarning>();
		try {
			JSONObject all = new JSONObject(note);
			Set<String> unused = new TreeSet<String>(all.keySet());
			for (Node node : network.getNodes()) {
				unused.remove(node.getName());
				JSONObject one = all.optJSONObject(node.getName());
				if (one != null) {
					Map<String, String> text = new LinkedHashMap<String, String>();
					one.keySet().stream().filter(NumericPartText::isKey).forEach(key -> text.put(key, one.get(key).toString()));
					texts.put(node, text);
				} else if (all.has(node.getName())) {
					warnings.add(LoadWarning.create(LoadWarning.NUMERIC_LEFT_OUT, node.getName(), 0, node.getName(), "its text is damaged."));
				}
			}
			unused.forEach(name -> warnings.add(LoadWarning.create(LoadWarning.NUMERIC_NO_NODE, null, 0, name)));
		} catch (JSONException e) {
			return Collections.singletonList(LoadWarning.create(LoadWarning.NUMERIC_NOT_READ, null, 0));
		}
		NumericPartText.restore(network, texts).forEach(problem -> warnings.add(LoadWarning.of(problem)));
		return warnings;
	}
}
