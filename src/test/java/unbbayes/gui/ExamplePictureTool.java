package unbbayes.gui;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.json.JSONArray;
import org.json.JSONObject;

/**
 * Writes the small pictures of {@code release-examples/examples.json} (#4513) from the network files. It reads the places from the
 * file's own text, because UnBBayes moves a node with a coordinate of 0 when it opens a file.
 * <p>
 * Run {@code main} after a change to a network with a picture, and put each printed line into its entry as {@code "picture"}.
 */
public final class ExamplePictureTool {

	private static final Pattern NODE = Pattern.compile(
			"(?m)^\\s*(node|decision|utility|continuous\\s+node|discrete\\s+node)\\s+(\\w+)\\s*\\{([^{}]*)\\}");
	private static final Pattern POSITION = Pattern.compile("position\\s*=\\s*\\(\\s*(-?\\d+)\\s+(-?\\d+)\\s*\\)");
	private static final Pattern POTENTIAL = Pattern.compile("(?m)^\\s*potential\\s*\\(\\s*(\\w+)\\s*(?:\\|([^)]*))?\\)");

	private ExamplePictureTool() {
	}

	/** @return the picture of a network in a {@code .net} file */
	static JSONObject of(File net) throws IOException {
		String text = new String(Files.readAllBytes(net.toPath()), StandardCharsets.ISO_8859_1);
		Map<String, Integer> index = new LinkedHashMap<String, Integer>();
		JSONArray nodes = new JSONArray();
		for (Matcher node = NODE.matcher(text); node.find();) {
			Matcher place = POSITION.matcher(node.group(3));
			if (!place.find()) {
				throw new IOException(net + ": no position for " + node.group(2));
			}
			index.put(node.group(2), index.size());
			nodes.put(new JSONArray().put(Integer.parseInt(place.group(1))).put(Integer.parseInt(place.group(2)))
					.put(node.group(1).equals("decision") ? "d" : node.group(1).equals("utility") ? "u" : "c"));
		}
		JSONArray arcs = new JSONArray();
		for (Matcher table = POTENTIAL.matcher(text); table.find();) {
			if (table.group(2) != null && !table.group(2).trim().isEmpty()) {
				for (String parent : table.group(2).trim().split("\\s+")) {
					arcs.put(new JSONArray().put((int) index.get(parent)).put((int) index.get(table.group(1))));
				}
			}
		}
		return new JSONObject().put("nodes", nodes).put("arcs", arcs);
	}

	/** @return the file that the distribution puts into {@code examples/}: see {@code src/assembly/dist.xml} */
	static File fileOf(String path) {
		File shipped = new File("release-examples", path);
		return shipped.isFile() ? shipped : new File("examples", path);
	}

	public static void main(String[] args) throws IOException {
		List<String> files = new ArrayList<String>();
		JSONArray entries = new JSONObject(new String(Files.readAllBytes(new File("release-examples/examples.json").toPath()),
				StandardCharsets.UTF_8)).getJSONArray("examples");
		for (int i = 0; i < entries.length(); i++) {
			if (entries.getJSONObject(i).has("picture")) {
				files.add(entries.getJSONObject(i).getString("file"));
			}
		}
		for (String file : args.length > 0 ? java.util.Arrays.asList(args) : files) {
			JSONObject picture = of(fileOf(file));
			System.out.println(file + "\t{\"nodes\": " + picture.getJSONArray("nodes") + ", \"arcs\": " + picture.getJSONArray("arcs")
					+ "}");
		}
	}
}
