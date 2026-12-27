package unbbayes.util.extension.install;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import org.java.plugin.registry.Version;
import org.junit.Test;

/** What else changes with an update, and what would stop (#4066). */
public class UpdatePlanTest {

	private static final Version CORE = Version.parse("5.0.0");

	private final Map<String, String> published = new TreeMap<String, String>();
	private final List<InstalledPlugin> installed = new ArrayList<InstalledPlugin>();

	/** @param needs an id, then the oldest version that fits; the same major version */
	private void publish(String id, String version, String... needs) {
		publishFor("5.0.0", id, version, needs);
	}

	private void publishFor(String core, String id, String version, String... needs) {
		StringBuilder all = new StringBuilder();
		for (int i = 0; i < needs.length; i += 2) {
			all.append(i == 0 ? "" : ", ").append("'" + needs[i] + "': " + Zips.from(needs[i + 1]));
		}
		publishZip(id, Zips.version(version, core, "'" + id + "': '" + version + "'", all.toString()));
	}

	private void publishZip(String name, String version) {
		published.merge(name, version, (before, more) -> before + ", " + more);
	}

	private void install(String id, String version, String... needs) {
		Map<String, PluginNeed> all = new LinkedHashMap<String, PluginNeed>();
		for (int i = 0; i < needs.length; i += 2) {
			all.put(needs[i], PluginNeed.from(Version.parse(needs[i + 1]), true));
		}
		installed.add(new InstalledPlugin(id, Version.parse(version), all));
	}

	/** @return what changes, as <i>wanted | also updated | also installed | stopping</i>; null if it isn't possible */
	private String plan(String name, String version) throws Exception {
		StringBuilder all = new StringBuilder();
		published.forEach((each, versions) -> all.append(all.length() == 0 ? "" : ", ").append("'" + each + "': {'versions': [" + versions + "]}"));
		PluginList list = PluginList.read(Zips.list(all.toString()));
		PluginRelease wanted = list.getReleases(name).stream().filter(each -> each.getVersion().equals(version)).findFirst().get();
		UpdatePlan plan = UpdatePlan.of(Collections.singleton(wanted), installed, list, CORE);
		return plan == null ? null : plan.getWanted() + " | " + plan.getAlsoUpdated() + " | " + plan.getAlsoInstalled() + " | " + plan.getStopping();
	}

	@Test
	public void nothingElse() throws Exception {
		install("base", "2.0.0");
		install("user", "1.0.0", "base", "2.0.0");
		publish("base", "2.1.0");
		publish("user", "1.1.0", "base", "2.0.0");
		assertEquals("a newer version that isn't needed isn't pulled in", "[base 2.1.0] | [] | [] | []", plan("base", "2.1.0"));
	}

	/** The Uber TL's first case: the update would stop <i>user</i>, and there is a version of it that fits. */
	@Test
	public void theOneThatWouldStopIsUpdatedToo() throws Exception {
		install("base", "2.0.0");
		install("user", "1.0.0", "base", "2.0.0");
		publish("base", "3.0.0");
		publish("user", "1.5.0", "base", "2.0.0");
		publish("user", "2.0.0", "base", "3.0.0");
		publishFor("5.1.0", "user", "2.1.0", "base", "3.0.0");
		assertEquals("[base 3.0.0] | [user 2.0.0] | [] | []", plan("base", "3.0.0"));
	}

	/** The second case: there is none, so it is named. */
	@Test
	public void theOneThatWouldStopIsNamed() throws Exception {
		install("base", "2.0.0");
		install("user", "1.0.0", "base", "2.0.0");
		install("user.of.user", "1.0.0", "user", "1.0.0");
		install("by.hand", "7.0.0", "base", "2.0.0");
		install("other", "1.0.0");
		publish("base", "3.0.0");
		publish("user", "1.5.0", "base", "2.0.0");
		publishFor("5.1.0", "user", "2.1.0", "base", "3.0.0"); // needs a newer UnBBayes
		assertEquals("[base 3.0.0] | [] | [] | [user 1.0.0, user.of.user 1.0.0, by.hand 7.0.0]", plan("base", "3.0.0"));
	}

	@Test
	public void whatTheNewVersionNeeds() throws Exception {
		install("base", "2.0.0");
		install("core.part", "5.0.0");
		publish("user", "2.0.0", "base", "2.1.0", "missing", "1.0.0", "core.part", "5.0.0");
		publish("base", "2.1.0");
		publish("base", "2.2.0", "deeper", "1.0.0");
		publish("missing", "1.3.0", "deeper", "1.0.0");
		publish("deeper", "1.0.0");
		String plan = plan("user", "2.0.0");
		assertEquals(plan, "[user 2.0.0] | [base 2.2.0] | ", plan.substring(0, plan.indexOf("[", 30)));
		assertTrue(plan, plan.contains("missing 1.3.0") && plan.contains("deeper 1.0.0") && plan.endsWith(" | []"));
	}

	/** The newest <i>base</i> would stop <i>user</i>, and an older one does as well. */
	@Test
	public void aVersionThatStopsNothingIsBetter() throws Exception {
		install("base", "2.0.0");
		install("user", "1.0.0", "base", "2.0.0");
		publish("new", "1.0.0", "base", "2.1.0");
		published.put("new", published.get("new").replace("'sameMajor': true}}", "'sameMajor': false}}"));
		publish("base", "3.0.0");
		publish("base", "2.1.0");
		assertEquals("[new 1.0.0] | [base 2.1.0] | [] | []", plan("new", "1.0.0"));
	}

	@Test
	public void notPossible() throws Exception {
		publish("user", "2.0.0", "base", "2.0.0");
		publish("base", "1.0.0");
		publishFor("5.1.0", "base", "2.0.0");
		publishFor("5.1.0", "later", "1.0.0");
		assertNull("what it needs is only there for a newer UnBBayes", plan("user", "2.0.0"));
		assertNull(plan("later", "1.0.0"));
		install("base", "3.0.0");
		assertNull("an older version of what is installed wouldn't be loaded", plan("user", "2.0.0"));
	}

	/** It was stopped before, so the update doesn't stop it. */
	@Test
	public void oneThatCannotBeUsedAlready() throws Exception {
		install("base", "3.0.0");
		install("old", "1.0.0", "base", "2.0.0");
		publish("base", "3.1.0");
		assertEquals("[base 3.1.0] | [] | [] | []", plan("base", "3.1.0"));
	}

	/** The new ZIP of <i>base</i> has only one of its two plug-ins. */
	@Test
	public void aPluginThatLeavesTheZip() throws Exception {
		install("base", "2.0.0");
		install("extra", "2.0.0");
		install("user", "1.0.0", "extra", "2.0.0");
		publishZip("base", Zips.version("2.0.0", "5.0.0", "'base': '2.0.0', 'extra': '2.0.0'", ""));
		publish("base", "2.1.0");
		assertEquals("[base 2.1.0] | [] | [] | [extra 2.0.0, user 1.0.0]", plan("base", "2.1.0"));
	}

	/** Thirty plug-ins that would stop, with ten versions each that don't help: it has to end soon. */
	@Test(timeout = 20000)
	public void manyThatWouldStop() throws Exception {
		install("base", "2.0.0");
		publish("base", "3.0.0");
		for (int i = 10; i < 40; i++) {
			install("user" + i, "1.0.0", "base", "2.0.0");
			for (int minor = 1; minor <= 10; minor++) {
				publish("user" + i, "1." + minor + ".0", "base", "2.0.0");
			}
		}
		String plan = plan("base", "3.0.0");
		assertEquals("all are named", 30, plan.split("user").length - 1);
	}
}
