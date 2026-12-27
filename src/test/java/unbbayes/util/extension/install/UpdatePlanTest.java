package unbbayes.util.extension.install;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.stream.Collectors;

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

	/** @return what changes, as <i>wanted | also updated | also installed | stopping</i>; <i>not possible</i> if it isn't */
	private String plan(String name, String version) throws Exception {
		StringBuilder all = new StringBuilder();
		published.forEach((each, versions) -> all.append(all.length() == 0 ? "" : ", ").append("'" + each + "': {'versions': [" + versions + "]}"));
		PluginList list = PluginList.read(Zips.list(all.toString()));
		PluginRelease wanted = list.getReleases(name).stream().filter(each -> each.getVersion().equals(version)).findFirst().get();
		UpdatePlan plan = UpdatePlan.of(Collections.singleton(wanted), installed, list, CORE);
		assertTrue("everything was tried", plan.isCertain());
		return !plan.isPossible() ? "not possible" : plan.getWanted() + " | " + plan.getAlsoUpdated() + " | " + plan.getAlsoInstalled() + " | " + plan.getStopping();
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
		assertEquals("what it needs is only there for a newer UnBBayes", "not possible", plan("user", "2.0.0"));
		assertEquals("not possible", plan("later", "1.0.0"));
		install("base", "3.0.0");
		assertEquals("an older version of what is installed wouldn't be loaded", "not possible", plan("user", "2.0.0"));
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

	/** <i>extra</i> leaves the ZIP of <i>base</i> and gets one of its own: nothing has to stop. */
	@Test
	public void aPluginThatGetsAZipOfItsOwn() throws Exception {
		install("base", "2.0.0");
		install("extra", "2.0.0");
		install("user", "1.0.0", "extra", "2.0.0");
		publishZip("base", Zips.version("2.0.0", "5.0.0", "'base': '2.0.0', 'extra': '2.0.0'", ""));
		publish("base", "2.1.0");
		publish("base", "2.2.0");
		publish("extra", "2.1.0");
		assertEquals("[base 2.1.0] | [extra 2.1.0] | [] | []", plan("base", "2.1.0"));

		installed.clear(); // after that, extra has nothing to do with the ZIP of base any more
		install("base", "2.1.0");
		install("extra", "2.1.0");
		assertEquals("[base 2.2.0] | [] | [] | []", plan("base", "2.2.0"));
	}

	/** The newest <i>base</i> doesn't hold <i>extra</i> any more, and an older one is good enough for <i>new</i>. */
	@Test
	public void aVersionThatStillHoldsItIsBetter() throws Exception {
		install("base", "2.0.0");
		install("extra", "2.0.0");
		publish("new", "1.0.0", "base", "2.1.0");
		publishZip("base", Zips.version("2.0.0", "5.0.0", "'base': '2.0.0', 'extra': '2.0.0'", ""));
		publishZip("base", Zips.version("2.1.0", "5.0.0", "'base': '2.1.0', 'extra': '2.1.0'", ""));
		publish("base", "2.2.0");
		assertEquals("[new 1.0.0] | [base 2.1.0] | [] | []", plan("new", "1.0.0"));
	}

	// ---- compared with every possible choice

	private static boolean pick(Random random, int percent) {
		return random.nextInt(100) < percent;
	}

	/** Five ids, and up to four ZIPs with two or three versions each. Some hold several plug-ins, and some lose one. */
	private void makeUp(Random random) {
		published.clear();
		installed.clear();
		Map<String, String[]> needsOf = new TreeMap<String, String[]>();
		String[] ids = { "aa", "bb", "cc", "dd", "ee" };
		for (int zip = 0; zip < 4; zip++) {
			for (int i = 1; i <= 3; i++) {
				String version = (i == 3 ? 2 : 1) + "." + (i == 2 ? 1 : 0) + "." + zip; // no two ZIPs hold the same version of a plug-in
				List<String> inside = new ArrayList<String>(Collections.singleton(ids[zip]));
				if (pick(random, 30)) {
					inside.add(ids[(zip + 1) % ids.length]);
				}
				List<String> needs = new ArrayList<String>();
				for (String id : ids) {
					if (!inside.contains(id) && pick(random, 25)) {
						needs.add(id);
						needs.add(pick(random, 60) ? "1.0.0" : pick(random, 50) ? "1.1.0" : "2.0.0");
					}
				}
				if (pick(random, 85)) {
					StringBuilder all = new StringBuilder();
					for (int k = 0; k < needs.size(); k += 2) {
						all.append(k == 0 ? "" : ", ").append("'" + needs.get(k) + "': " + Zips.from(needs.get(k + 1)));
					}
					publishZip(ids[zip], Zips.version(version, "5.0.0",
							inside.stream().map(each -> "'" + each + "': '" + version + "'").collect(Collectors.joining(", ")), all.toString()));
					inside.forEach(each -> needsOf.put(each + version, needs.toArray(new String[0])));
				}
			}
		}
		for (String id : ids) {
			if (pick(random, 65)) {
				String version = (pick(random, 70) ? "1.0." : "1.1.") + random.nextInt(5); // some were never published
				String needed = ids[random.nextInt(ids.length)];
				install(id, version, needsOf.getOrDefault(id + version, needed.equals(id) ? new String[0] : new String[] { needed, "1.0.0" }));
			}
		}
	}

	private static boolean met(Map<String, PluginNeed> needs, Map<String, Version> there) {
		return needs.entrySet().stream().allMatch(each -> each.getValue().allows(there.get(each.getKey())));
	}

	private List<InstalledPlugin> usable() {
		List<InstalledPlugin> usable = new ArrayList<InstalledPlugin>(installed);
		Map<String, Version> there = new TreeMap<String, Version>();
		usable.forEach(each -> there.put(each.getId(), each.getVersion()));
		while (usable.removeIf(each -> !met(each.getNeeds(), there) && there.remove(each.getId()) != null)) {
			// one that stops can stop others
		}
		return usable;
	}

	/** Written without a look at the search: what a user has after this choice. @return the ids that stop; null if the choice doesn't work */
	private Collection<String> stoppedBy(Collection<PluginRelease> choice, Collection<PluginRelease> wanted, PluginList list) {
		Map<String, Version> before = new TreeMap<String, Version>();
		installed.forEach(each -> before.put(each.getId(), each.getVersion()));
		Map<String, Version> brought = new TreeMap<String, Version>();
		for (PluginRelease release : choice) {
			for (Map.Entry<String, Version> each : release.getContains().entrySet()) {
				Version old = before.get(each.getKey());
				if (!wanted.contains(release) && old != null && old.compareTo(each.getValue()) > 0) {
					return null;
				}
				brought.merge(each.getKey(), each.getValue(), (x, y) -> x.compareTo(y) >= 0 ? x : y);
			}
		}
		List<InstalledPlugin> old = new ArrayList<InstalledPlugin>();
		for (InstalledPlugin each : usable()) {
			Version now = brought.get(each.getId());
			boolean known = list.getNames().stream().flatMap(name -> list.getReleases(name).stream())
					.anyMatch(one -> each.getVersion().equals(one.getContains().get(each.getId())));
			boolean gone = choice.stream().anyMatch(release -> !release.getContains().containsKey(each.getId()) && list.getReleases(release.getName())
					.stream().map(one -> one.getContains().get(each.getId())).anyMatch(one -> known ? each.getVersion().equals(one) : one != null));
			if (!gone && (now == null || now.compareTo(each.getVersion()) <= 0)) {
				old.add(each);
			}
		}
		Map<String, Version> there = new TreeMap<String, Version>();
		do {
			there.clear();
			there.putAll(brought);
			old.forEach(each -> there.put(each.getId(), each.getVersion()));
		} while (old.removeIf(each -> !met(each.getNeeds(), there)));
		if (!choice.stream().allMatch(each -> met(each.getNeeds(), there))) {
			return null;
		}
		return usable().stream().map(InstalledPlugin::getId).filter(each -> !there.containsKey(each)).collect(Collectors.toCollection(TreeSet::new));
	}

	/** <i>x</i> has to stop. The newest <i>y</i> would stop <i>z</i> as well, and an older one doesn't. */
	@Test
	public void asFewAsPossibleStop() throws Exception {
		install("base", "2.0.0");
		install("x.old", "1.0.0", "base", "2.0.0");
		install("y.user", "1.0.0", "x.old", "1.0.0");
		install("z.user", "1.0.0", "y.user", "1.0.0");
		publish("base", "3.0.0");
		publish("y.user", "2.0.0");
		publish("y.user", "1.5.0");
		assertEquals("[base 3.0.0] | [y.user 1.5.0] | [] | [x.old 1.0.0]", plan("base", "3.0.0"));
	}

	/** The search ends early. Then the plan doesn't say that there is no other way. */
	@Test
	public void notEverythingWasTried() throws Exception {
		install("base", "2.0.0");
		install("user", "1.0.0", "base", "2.0.0");
		publish("base", "3.0.0");
		publish("user", "2.1.0", "base", "3.0.0", "missing", "1.0.0");
		publish("user", "2.0.0", "base", "3.0.0");
		assertEquals("[base 3.0.0] | [user 2.0.0] | [] | []", plan("base", "3.0.0"));
		StringBuilder all = new StringBuilder();
		published.forEach((each, versions) -> all.append(all.length() == 0 ? "" : ", ").append("'" + each + "': {'versions': [" + versions + "]}"));
		PluginList list = PluginList.read(Zips.list(all.toString()));
		Collection<PluginRelease> wanted = Collections.singleton(list.getNewest("base", CORE));

		UpdatePlan plan = UpdatePlan.of(wanted, installed, list, CORE, 2);
		assertTrue(plan.isPossible());
		assertEquals("[user 1.0.0]", plan.getStopping().toString());
		assertFalse("user 2.0.0 wasn't tried", plan.isCertain());

		plan = UpdatePlan.of(wanted, installed, list, CORE, 0);
		assertFalse(plan.isPossible() || plan.isCertain());
		assertEquals("[base 3.0.0]", plan.getWanted().toString());
	}

	/** Small lists that are made up, always the same ones. The plan has to be as good as the best of all choices. */
	@Test
	public void asGoodAsTheBestOfAllChoices() throws Exception {
		Random random = new Random(Integer.getInteger("plans.seed", 4066));
		int plans = 0;
		int stopping = 0;
		int impossible = 0;
		StringBuilder wrong = new StringBuilder();
		int bad = 0;
		for (int round = 0; round < Integer.getInteger("plans.rounds", 1500); round++) {
			makeUp(random);
			PluginList list = PluginList.read(Zips.list(published.entrySet().stream()
					.map(each -> "'" + each.getKey() + "': {'versions': [" + each.getValue() + "]}").collect(Collectors.joining(", "))));
			List<List<PluginRelease>> choices = new ArrayList<List<PluginRelease>>(Collections.singleton(Collections.<PluginRelease>emptyList()));
			for (String name : list.getNames()) {
				for (List<PluginRelease> each : new ArrayList<List<PluginRelease>>(choices)) {
					for (PluginRelease release : list.getReleases(name)) {
						List<PluginRelease> more = new ArrayList<PluginRelease>(each);
						more.add(release);
						choices.add(more);
					}
				}
			}
			for (String name : list.getNames()) {
				PluginRelease asked = list.getReleases(name).get(0);
				if (installed.stream().anyMatch(each -> asked.getContains().containsKey(each.getId())
						&& asked.getContains().get(each.getId()).compareTo(each.getVersion()) < 0)) {
					continue; // nobody asks for an older one
				}
				List<PluginRelease> wanted = Collections.singletonList(asked);
				int best = choices.stream().filter(each -> each.contains(asked)).map(each -> stoppedBy(each, wanted, list)).filter(each -> each != null)
						.mapToInt(Collection::size).min().orElse(-1);
				UpdatePlan plan = UpdatePlan.of(wanted, installed, list, CORE);
				List<PluginRelease> all = new ArrayList<PluginRelease>(wanted);
				all.addAll(plan.getAlsoUpdated());
				all.addAll(plan.getAlsoInstalled());
				Collection<String> said = plan.getStopping().stream().map(InstalledPlugin::getId).collect(Collectors.toCollection(TreeSet::new));
				boolean right = plan.isCertain() && plan.isPossible() == (best >= 0)
						&& (best < 0 || said.equals(stoppedBy(all, wanted, list)) && said.size() == best);
				plans++;
				stopping += best > 0 ? 1 : 0;
				impossible += best < 0 ? 1 : 0;
				if (!right && bad++ < 5) {
					wrong.append("\ninstalled ").append(installed.stream().map(each -> each + " " + each.getNeeds().keySet()).collect(Collectors.toList()))
							.append("\npublished ").append(list.getNames().stream().flatMap(each -> list.getReleases(each).stream())
									.map(each -> "\n  " + each + " with " + each.getContains() + " needs " + each.getNeeds()).collect(Collectors.joining())).append("\nasked ").append(asked).append(", plan ").append(all).append(" stops ")
							.append(said).append(" possible ").append(plan.isPossible()).append(", best stops ").append(best).append("\n");
				}
			}
		}
		assertEquals(bad + " of " + plans + " plans aren't the best: " + wrong, 0, bad);
		assertTrue(plans + " plans, " + stopping + " have to stop something, " + impossible + " aren't possible",
				plans > 3000 && stopping > 50 && impossible > 50);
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
