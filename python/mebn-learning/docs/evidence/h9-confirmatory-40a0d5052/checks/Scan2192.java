import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.*;
import org.json.JSONObject;
import unbbayes.learning.mebn.TheoryExporter;
import unbbayes.prs.mebn.*;

/** #2192's pattern on exported theories: in one MFrag, two ordinary variables of one type, each bound by its own context node "ov = F(...)". */
public class Scan2192 {
	public static void main(String[] a) throws Exception {
		File[] ts = new File(a[0]).listFiles(f -> f.isDirectory() && f.getName().startsWith("h9-"));
		Arrays.sort(ts);
		int mfrags = 0, hits = 0, eqNodes = 0;
		boolean dump = false;
		for (File t : ts) {
			JSONObject theory = new JSONObject(new String(Files.readAllBytes(new File(t, "theory.json").toPath()), StandardCharsets.UTF_8));
			TheoryExporter ex = new TheoryExporter();
			ex.setHubCounts(Boolean.parseBoolean(System.getProperty("scan.hub", "false"))); // false: the direct (judged) form; true: the hub form
			MultiEntityBayesianNetwork mebn = ex.export(theory, t.getName());
			for (MFrag m : mebn.getMFragList()) {
				mfrags++;
				Map<String, List<String>> boundByType = new TreeMap<>();
				for (ContextNode c : m.getContextNodeList()) {
					String s = c.toString();
					java.util.regex.Matcher mm = java.util.regex.Pattern.compile("^[\\s(]*(\\w+)\\s*=\\s*\\w+\\s*\\(").matcher(s);
					if (dump) System.out.println(t.getName() + " " + m.getName() + " CTX " + s);
					if (!mm.find()) continue;
					eqNodes++;
					String ov = mm.group(1);
					for (OrdinaryVariable o : m.getOrdinaryVariableList()) {
						if (o.getName().equals(ov)) boundByType.computeIfAbsent(o.getValueType().getName(), k -> new ArrayList<>()).add(ov + " <- " + s);
					}
				}
				for (Map.Entry<String, List<String>> e : boundByType.entrySet()) {
					Set<String> ovs = new TreeSet<>(); for (String v : e.getValue()) ovs.add(v.substring(0, v.indexOf(" <- ")));
					if (ovs.size() >= 2) {
						hits++;
						System.out.println("PATTERN " + t.getName() + " " + m.getName() + " type " + e.getKey() + ": " + e.getValue());
					}
				}
			}
		}
		System.out.println("SUMMARY form=" + (Boolean.getBoolean("scan.hub") ? "hub" : "direct") + " theories=" + ts.length + " mfrags=" + mfrags + " equality_context_nodes=" + eqNodes + " mfrags_with_pattern=" + hits);
	}
}
