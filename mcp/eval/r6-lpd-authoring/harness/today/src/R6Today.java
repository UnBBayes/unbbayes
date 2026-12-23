import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;

import org.json.*;

import unbbayes.prs.Node;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.mebn.*;
import unbbayes.prs.mebn.compiler.ICompiler;
import unbbayes.prs.mebn.entity.*;
import unbbayes.prs.mebn.ssbn.OVInstance;
import unbbayes.prs.mebn.ssbn.SSBNNode;

/**
 * R6 pilot, harness 1: scores an LPD script of today's language with the real
 * unbbayes.prs.mebn.compiler.Compiler. Builds the smallest MEBN (one MFrag with the child, one
 * input node per parent, one resident MFrag per parent) and the matching SSBN nodes, then asks the
 * compiler for the child's table. No production code is changed.
 *
 * usage: R6Today input.json    (prints one JSON object on stdout; a JSON array of inputs gives an array)
 */
public class R6Today {

	public static void main(String[] args) throws Exception {
		PrintStream realOut = System.out;
		// the compiler and the MEBN classes print to stdout and stderr; keep stdout for the answer
		System.setOut(System.err);
		String text = new String(Files.readAllBytes(Paths.get(args[0])), StandardCharsets.UTF_8).trim();
		Object result;
		if (text.startsWith("[")) {
			// batch: a JSON array of inputs gives a JSON array of answers
			JSONArray ins = new JSONArray(text);
			JSONArray outs = new JSONArray();
			for (int i = 0; i < ins.length(); i++) {
				outs.put(safeScore(ins.getJSONObject(i)));
			}
			result = outs;
		} else {
			result = safeScore(new JSONObject(text));
		}
		realOut.println(result.toString());
		realOut.flush();
		System.exit(0);
	}

	static JSONObject safeScore(JSONObject in) throws JSONException {
		try {
			return score(in);
		} catch (Throwable t) {
			JSONObject r = new JSONObject();
			r.put("ok", false);
			r.put("stage", "harness");
			r.put("diagnostics", "harness error: " + t);
			return r;
		}
	}

	/** Builds the entity container, an MFrag and OVs; returns the JSON answer. */
	static JSONObject score(JSONObject in) throws Exception {
		String script = in.getString("script");
		JSONObject childJ = in.getJSONObject("child");
		JSONArray parentsJ = in.getJSONArray("parents");
		JSONObject grounding = in.getJSONObject("grounding");

		MultiEntityBayesianNetwork mebn = new MultiEntityBayesianNetwork("r6");

		// entities of the grounding
		Map<String, ObjectEntity> types = new LinkedHashMap<String, ObjectEntity>();
		for (Iterator<String> it = grounding.keys(); it.hasNext();) {
			String type = it.next();
			ObjectEntity oe = mebn.getObjectEntityContainer().createObjectEntity(type);
			JSONArray names = grounding.getJSONArray(type);
			for (int i = 0; i < names.length(); i++) {
				oe.addInstance(names.getString(i));
			}
			types.put(type, oe);
		}

		// the child's MFrag, with one ordinary variable per distinct name
		MFrag frag = new MFrag("Frag", mebn);
		mebn.addDomainMFrag(frag);
		Map<String, OrdinaryVariable> ovs = new LinkedHashMap<String, OrdinaryVariable>();
		List<JSONObject> allVars = new ArrayList<JSONObject>();
		addVars(childJ.getJSONArray("vars"), allVars);
		for (int i = 0; i < parentsJ.length(); i++) {
			addVars(parentsJ.getJSONObject(i).getJSONArray("vars"), allVars);
		}
		for (JSONObject v : allVars) {
			String n = v.getString("name");
			if (ovs.containsKey(n)) {
				continue;
			}
			ObjectEntity oe = types.get(v.getString("type"));
			OrdinaryVariable ov = new OrdinaryVariable(n, oe.getType(), frag);
			frag.addOrdinaryVariable(ov);
			ovs.put(n, ov);
		}

		// child resident node
		ResidentNode child = new ResidentNode(childJ.getString("name"), frag);
		frag.addResidentNode(child);
		for (JSONObject v : vars(childJ.getJSONArray("vars"))) {
			child.addArgument(ovs.get(v.getString("name")), true);
		}
		setStates(mebn, child, childJ.getJSONArray("states"));

		// parents: a resident node in an MFrag of its own, an input node in the child's MFrag
		List<ResidentNode> parentResidents = new ArrayList<ResidentNode>();
		for (int i = 0; i < parentsJ.length(); i++) {
			JSONObject pj = parentsJ.getJSONObject(i);
			MFrag pfrag = new MFrag("Frag_" + pj.getString("name"), mebn);
			mebn.addDomainMFrag(pfrag);
			ResidentNode pr = new ResidentNode(pj.getString("name"), pfrag);
			pfrag.addResidentNode(pr);
			for (JSONObject v : vars(pj.getJSONArray("vars"))) {
				OrdinaryVariable pov = new OrdinaryVariable(v.getString("name"), types.get(v.getString("type")).getType(), pfrag);
				pfrag.addOrdinaryVariable(pov);
				pr.addArgument(pov, true);
			}
			setStates(mebn, pr, pj.getJSONArray("states"));
			parentResidents.add(pr);

			InputNode input = new InputNode(pj.getString("name"), frag);
			frag.addInputNode(input);
			input.setInputInstanceOf(pr);
			// bind the input node's arguments to the child MFrag's variables, by position
			List<JSONObject> pv = vars(pj.getJSONArray("vars"));
			for (int k = 0; k < pv.size(); k++) {
				input.getResidentNodePointer().addOrdinaryVariable(ovs.get(pv.get(k).getString("name")), k);
			}
			child.addParent(input);
		}

		// the SSBN: one node per parent instance, one for the child
		ProbabilisticNetwork net = new ProbabilisticNetwork("r6net");
		SSBNNode childS = SSBNNode.getInstance(net, child, new ProbabilisticNode());
		JSONObject binding = in.getJSONObject("child_binding");
		for (JSONObject v : vars(childJ.getJSONArray("vars"))) {
			childS.addArgument(ovs.get(v.getString("name")), binding.getString(v.getString("name")));
		}
		List<SSBNNode> parentNodes = new ArrayList<SSBNNode>();
		for (int i = 0; i < parentsJ.length(); i++) {
			JSONObject pj = parentsJ.getJSONObject(i);
			List<JSONObject> pv = vars(pj.getJSONArray("vars"));
			JSONArray insts = pj.getJSONArray("instances");
			for (int j = 0; j < insts.length(); j++) {
				JSONArray ent = insts.getJSONArray(j);
				SSBNNode ps = SSBNNode.getInstance(net, parentResidents.get(i), new ProbabilisticNode());
				List<OVInstance> list = new ArrayList<OVInstance>();
				for (int k = 0; k < pv.size(); k++) {
					OrdinaryVariable ov = ovs.get(pv.get(k).getString("name"));
					ps.addArgument(ov, ent.getString(k));
					list.add(ps.getArgumentByOrdinaryVariable(ov));
				}
				ps.addArgumentsForMFrag(frag, list);
				childS.addParent(ps, false);
				parentNodes.add(ps);
			}
		}

		// stage 1: parse
		ICompiler compiler = child.getCompiler();
		child.setTableFunction(script);
		compiler.init(script);
		try {
			compiler.parse();
		} catch (Throwable t) {
			return fail("parse", t);
		}

		// stage 2: evaluate the script on every column of the child's table
		PotentialTable table;
		try {
			childS.setCustomLPDScript(script);
			compiler.generateLPD(childS);
			table = childS.getProbNode().getProbabilityFunction();
		} catch (Throwable t) {
			return fail("eval", t);
		}

		// read the table in the canonical order, by state name
		ProbabilisticNode cn = childS.getProbNode();
		List<String> childStates = jsonList(childJ.getJSONArray("states"));
		int nVars = table.variableCount();
		int[] coord = new int[nVars];
		int[] pos = new int[parentNodes.size()];
		for (int i = 0; i < parentNodes.size(); i++) {
			pos[i] = table.indexOfVariable(parentNodes.get(i).getProbNode());
			if (pos[i] < 0) {
				throw new IllegalStateException("parent not in the child's table: " + parentNodes.get(i));
			}
		}
		int cpos = table.indexOfVariable(cn);
		List<List<String>> parentStates = new ArrayList<List<String>>();
		int pi = 0;
		for (int i = 0; i < parentsJ.length(); i++) {
			int n = parentsJ.getJSONObject(i).getJSONArray("instances").length();
			for (int j = 0; j < n; j++) {
				parentStates.add(jsonList(parentsJ.getJSONObject(i).getJSONArray("states")));
			}
		}
		// does the compiler's node carry states that the item does not have (the absurd state)?
		List<String> extraChild = new ArrayList<String>();
		for (int s = 0; s < cn.getStatesSize(); s++) {
			if (!containsIgnoreCase(childStates, cn.getStateAt(s))) {
				extraChild.add(cn.getStateAt(s));
			}
		}
		JSONArray rows = new JSONArray();
		double maxExtra = 0;
		int[] idx = new int[parentNodes.size()];
		boolean done = false;
		while (!done) {
			JSONArray pst = new JSONArray();
			for (int i = 0; i < idx.length; i++) {
				String st = parentStates.get(i).get(idx[i]);
				pst.put(st);
				coord[pos[i]] = stateIndex(parentNodes.get(i).getProbNode(), st);
			}
			JSONObject dist = new JSONObject();
			for (String cs : childStates) {
				coord[cpos] = stateIndex(cn, cs);
				dist.put(cs, asDecimal(table.getValue(coord)));
			}
			for (String ex : extraChild) {
				coord[cpos] = stateIndex(cn, ex);
				maxExtra = Math.max(maxExtra, Math.abs(asDecimal(table.getValue(coord))));
			}
			JSONObject row = new JSONObject();
			row.put("parents", pst);
			row.put("dist", dist);
			rows.put(row);
			// first instance varies slowest
			int d = idx.length - 1;
			while (d >= 0) {
				idx[d]++;
				if (idx[d] < parentStates.get(d).size()) {
					break;
				}
				idx[d] = 0;
				d--;
			}
			done = d < 0;
		}
		JSONObject out = new JSONObject();
		out.put("ok", true);
		out.put("rows", rows);
		// not part of the contract: how the compiler's own table differs from the item
		out.put("extra_states", new JSONArray(extraChild));
		out.put("extra_state_max_mass", maxExtra);
		return out;
	}

	/**
	 * The compiler's tables hold floats. The float is reported as the decimal number with the
	 * fewest digits that names it (0.1f is reported as 0.1), so that a script that lands on the
	 * nearest float of the intended number compares equal to it.
	 */
	static double asDecimal(float f) {
		return Double.parseDouble(Float.toString(f));
	}

	static boolean containsIgnoreCase(List<String> l, String s) {
		for (String x : l) {
			if (x.equalsIgnoreCase(s)) {
				return true;
			}
		}
		return false;
	}

	static int stateIndex(ProbabilisticNode n, String name) {
		for (int s = 0; s < n.getStatesSize(); s++) {
			if (n.getStateAt(s).equalsIgnoreCase(name)) {
				return s;
			}
		}
		throw new IllegalStateException("state " + name + " not in node " + n.getName());
	}

	static List<String> jsonList(JSONArray a) {
		List<String> l = new ArrayList<String>();
		for (int i = 0; i < a.length(); i++) {
			l.add(a.getString(i));
		}
		return l;
	}

	static List<JSONObject> vars(JSONArray a) {
		List<JSONObject> l = new ArrayList<JSONObject>();
		addVars(a, l);
		return l;
	}

	static void addVars(JSONArray a, List<JSONObject> l) {
		for (int i = 0; i < a.length(); i++) {
			l.add(a.getJSONObject(i));
		}
	}

	static void setStates(MultiEntityBayesianNetwork mebn, ResidentNode node, JSONArray states) throws Exception {
		List<String> st = jsonList(states);
		boolean bool = st.size() == 2 && st.contains("true") && st.contains("false");
		if (bool) {
			node.setTypeOfStates(IResidentNode.BOOLEAN_RV_STATES);
			node.addPossibleValueLink(mebn.getBooleanStatesEntityContainer().getTrueStateEntity());
			node.addPossibleValueLink(mebn.getBooleanStatesEntityContainer().getFalseStateEntity());
		} else {
			node.setTypeOfStates(IResidentNode.CATEGORY_RV_STATES);
			for (String s : st) {
				node.addPossibleValueLink(mebn.getCategoricalStatesEntityContainer().createCategoricalEntity(s));
			}
		}
	}

	static JSONObject fail(String stage, Throwable t) throws JSONException {
		JSONObject out = new JSONObject();
		out.put("ok", false);
		out.put("stage", stage);
		String msg = t.getMessage();
		if (msg == null || msg.isEmpty()) {
			msg = t.toString();
		}
		out.put("diagnostics", msg);
		out.put("exception", t.getClass().getName());
		return out;
	}
}
