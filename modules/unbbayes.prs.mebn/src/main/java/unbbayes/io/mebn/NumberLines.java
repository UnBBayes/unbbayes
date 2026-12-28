package unbbayes.io.mebn;

import java.io.PrintStream;
import java.text.MessageFormat;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.ResourceBundle;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import unbbayes.prs.bn.numeric.NumericModelException;
import unbbayes.prs.bn.numeric.NumericPart;
import unbbayes.prs.bn.numeric.NumericType;
import unbbayes.prs.mebn.MFrag;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.NodeNumber;
import unbbayes.prs.mebn.ResidentNode;

/**
 * The lines of a .ubf file for a resident node that stands for a number (#2595):
 * <pre>
 * Number_Type="Real[-50..150]"
 * Number_Unit="&amp;#176;C"
 * Number_Bins=24
 * Number_Own_Edges="25, 30"
 * </pre>
 * Numbers are in quotation marks, because the reader's own numbers lose digits. A character outside ASCII is written as a code, because
 * a .ubf file has the encoding of the computer that saved it. The .owl file only has a mark that the node is a number.
 */
final class NumberLines {

	static final String TYPE = "Number_Type";
	private static final String UNIT = "Number_Unit";
	private static final String BINS = "Number_Bins";
	private static final String OWN_EDGES = "Number_Own_Edges";

	private static final Pattern CODE = Pattern.compile("&#([0-9]{1,7});");

	/** What the file says of each node, until all of its lines are read. */
	private final Map<ResidentNode, Map<String, String>> found = new LinkedHashMap<ResidentNode, Map<String, String>>();

	static boolean isDeclarator(String word) {
		return TYPE.equals(word) || UNIT.equals(word) || BINS.equals(word) || OWN_EDGES.equals(word);
	}

	/** @param value null if the line has none; that is only a mistake where a number of steps should be */
	void add(ResidentNode node, String declarator, String value) {
		if (value == null) {
			if (!BINS.equals(declarator)) {
				return;
			}
			value = "";
		}
		found.computeIfAbsent(node, key -> new LinkedHashMap<String, String>()).put(declarator, value);
	}

	/** Makes the nodes numbers. One whose lines are missing or can't be used stays without a type, and a notice says why. */
	void apply(MFrag mfrag, ResourceBundle resource) {
		for (ResidentNode node : mfrag.getResidentNodeList()) {
			if (node.isNumberWithoutType()) {
				found.computeIfAbsent(node, key -> new LinkedHashMap<String, String>());
			}
		}
		found.forEach((node, lines) -> {
			try {
				if (!lines.containsKey(TYPE)) {
					throw new NumericModelException(TYPE + " is missing.");
				}
				NumericType type = NumericType.parse(lines.get(TYPE));
				if (lines.containsKey(UNIT)) {
					type = type.withUnit(decoded(lines.get(UNIT)));
				}
				node.setNumber(new NodeNumber(type, bins(lines.get(BINS)), edges(lines.get(OWN_EDGES))));
			} catch (NumericModelException | IllegalStateException e) {
				node.setNumberWithoutType(node.getPossibleValueLinkList().isEmpty());
				mfrag.getMultiEntityBayesianNetwork().addOpeningNotice(MessageFormat.format(resource.getString("NumberNotRead"), node.getName(), e.getMessage()));
			}
		});
		found.clear();
	}

	private static int bins(String text) {
		try {
			return text == null ? NumericPart.DEFAULT_BINS : Integer.parseInt(text.trim());
		} catch (NumberFormatException e) {
			throw new NumericModelException(text.isEmpty() ? BINS + " has no value." : BINS + ": " + text + " isn't a number of steps.");
		}
	}

	private static List<Double> edges(String text) {
		List<Double> edges = new ArrayList<Double>();
		for (String word : text == null ? new String[0] : text.trim().split("[,\\s]+")) {
			try {
				edges.add(Double.valueOf(word));
			} catch (NumberFormatException e) {
				throw new NumericModelException(OWN_EDGES + ": " + word + " isn't a number.");
			}
		}
		return edges;
	}

	/** Writes the lines of a node, or nothing if it isn't a number. */
	static void write(PrintStream out, ResidentNode node) {
		NodeNumber number = node.getNumber();
		if (number == null) {
			return;
		}
		String unit = number.getType().getUnit();
		out.println(TYPE + "=\"" + number.getType().withUnit(null) + '"');
		if (unit != null && !unit.isEmpty()) {
			out.println(UNIT + "=\"" + encoded(unit) + '"');
		}
		out.println(BINS + "=" + number.getWantedBins());
		if (!number.getOwnEdges().isEmpty()) {
			List<String> edges = new ArrayList<String>();
			for (double edge : number.getOwnEdges()) {
				edges.add(edge == Math.rint(edge) && Math.abs(edge) < 1e15 ? Long.toString((long) edge) : Double.toString(edge));
			}
			out.println(OWN_EDGES + "=\"" + String.join(", ", edges) + '"');
		}
	}

	private static String encoded(String text) {
		StringBuilder out = new StringBuilder();
		text.codePoints().forEach(c -> {
			if (c >= ' ' && c < 127 && c != '"' && c != '\\' && c != '&') {
				out.append((char) c);
			} else {
				out.append("&#").append(c).append(';');
			}
		});
		return out.toString();
	}

	private static String decoded(String text) {
		Matcher code = CODE.matcher(text);
		StringBuffer out = new StringBuffer();
		while (code.find()) {
			int c = Integer.parseInt(code.group(1));
			code.appendReplacement(out, Matcher.quoteReplacement(Character.isValidCodePoint(c) ? new String(Character.toChars(c)) : code.group()));
		}
		return code.appendTail(out).toString();
	}

	/** @return the names of the nodes that stand for a number, in the order of the model */
	static List<String> numbers(MultiEntityBayesianNetwork mebn) {
		List<String> names = new ArrayList<String>();
		for (MFrag mfrag : mebn.getDomainMFragList()) {
			for (ResidentNode node : mfrag.getResidentNodeList()) {
				if (node.getNumber() != null || node.isNumberWithoutType()) {
					names.add(node.getName());
				}
			}
		}
		return names;
	}

	/** Says so when the .owl file has numbers whose type isn't there, because its .ubf file wasn't opened. */
	static void noticeMissingTypes(MultiEntityBayesianNetwork mebn, ResourceBundle resource) {
		List<String> names = new ArrayList<String>();
		for (MFrag mfrag : mebn.getDomainMFragList()) {
			for (ResidentNode node : mfrag.getResidentNodeList()) {
				if (node.isNumberWithoutType()) {
					names.add(node.getName());
				}
			}
		}
		if (!names.isEmpty()) {
			mebn.addOpeningNotice(MessageFormat.format(resource.getString("NumberTypesMissing"), String.join(", ", names)));
		}
	}
}
