package unbbayes.util.extension.loader;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.net.URL;
import java.util.ArrayList;
import java.util.List;

import org.java.plugin.ObjectFactory;
import org.java.plugin.registry.Extension;
import org.java.plugin.registry.ExtensionPoint;
import org.java.plugin.registry.IntegrityCheckReport.ReportItem;
import org.java.plugin.registry.PluginRegistry;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

/** Which extensions fit their extension point's parameter definitions, and why one doesn't. */
public class BrokenExtensionsTest {

	@Rule
	public final TemporaryFolder folder = new TemporaryFolder();

	private static final String HOST = "<extension-point id=\"p\">"
			+ "<parameter-def id=\"name\"/>"
			+ "<parameter-def id=\"flag\" type=\"boolean\" multiplicity=\"none-or-one\"/>"
			+ "<parameter-def id=\"count\" type=\"number\" multiplicity=\"any\"/>"
			+ "<parameter-def id=\"day\" type=\"date\" multiplicity=\"none-or-one\"/>"
			+ "<parameter-def id=\"hour\" type=\"time\" multiplicity=\"none-or-one\"/>"
			+ "<parameter-def id=\"moment\" type=\"date-time\" multiplicity=\"none-or-one\"/>"
			+ "<parameter-def id=\"color\" type=\"fixed\" custom-data=\"red | blue\" multiplicity=\"none-or-one\"/>"
			+ "<parameter-def id=\"owner\" type=\"plugin-id\" multiplicity=\"none-or-one\"/>"
			+ "<parameter-def id=\"point\" type=\"extension-point-id\" custom-data=\"host@base\" multiplicity=\"none-or-one\"/>"
			+ "<parameter-def id=\"other\" type=\"extension-id\" custom-data=\"host@base\" multiplicity=\"none-or-one\"/>"
			+ "<parameter-def id=\"file\" type=\"resource\" multiplicity=\"none-or-one\"/>"
			+ "<parameter-def id=\"free\" type=\"any\" multiplicity=\"none-or-one\"/>"
			+ "<parameter-def id=\"nothing\" type=\"null\" multiplicity=\"none-or-one\"/>"
			+ "<parameter-def id=\"group\" type=\"null\" multiplicity=\"none-or-one\">"
			+ "<parameter-def id=\"inner\" multiplicity=\"one-or-more\"/></parameter-def>"
			+ "<parameter-def id=\"defaulted\" default-value=\"d\" multiplicity=\"none-or-one\"/>"
			+ "</extension-point>"
			+ "<extension-point id=\"base\"/>"
			+ "<extension-point id=\"child\" parent-point-id=\"base\"/>"
			+ "<extension plugin-id=\"host\" point-id=\"child\" id=\"good\"/>"
			+ "<extension plugin-id=\"host\" point-id=\"p\" id=\"plain\"><parameter id=\"name\" value=\"n\"/></extension>";

	private static final String NAME = "<parameter id=\"name\" value=\"n\"/>";

	/** Extensions of {@code host@p}: the parameters, and the one that JPF would leave the extension out for. */
	private static final String[][] CASES = {
			{ NAME, null },
			{ "", "name" },
			{ NAME + NAME, "name" },
			{ NAME + "<parameter id=\"surprise\" value=\"1\"/>", "surprise" },
			{ NAME + "<parameter id=\"flag\" value=\" true \"/>", null },
			{ NAME + "<parameter id=\"flag\" value=\"TRUE\"/>", "flag" },
			{ NAME + "<parameter id=\"flag\" value=\"\"/>", null },
			{ NAME + "<parameter id=\"count\" value=\"1abc\"/><parameter id=\"count\" value=\"2\"/>", null },
			{ NAME + "<parameter id=\"count\" value=\"abc\"/>", "count" },
			{ NAME + "<parameter id=\"day\" value=\"2026-12-01\"/><parameter id=\"hour\" value=\"10:00:00\"/>"
					+ "<parameter id=\"moment\" value=\"2026-12-01 10:00:00\"/>", null },
			{ NAME + "<parameter id=\"day\" value=\"today\"/>", "day" },
			{ NAME + "<parameter id=\"hour\" value=\"ten\"/>", "hour" },
			{ NAME + "<parameter id=\"moment\" value=\"2026-12-01\"/>", "moment" },
			{ NAME + "<parameter id=\"color\" value=\"blue\"/>", null },
			{ NAME + "<parameter id=\"color\" value=\"green\"/>", "color" },
			{ NAME + "<parameter id=\"owner\" value=\"host\"/>", null },
			{ NAME + "<parameter id=\"owner\" value=\"nobody\"/>", "owner" },
			{ NAME + "<parameter id=\"point\" value=\"host@child\"/>", null },
			{ NAME + "<parameter id=\"point\" value=\"host@p\"/>", "point" },
			{ NAME + "<parameter id=\"point\" value=\"host@none\"/>", "point" },
			{ NAME + "<parameter id=\"other\" value=\"host@good\"/>", null },
			{ NAME + "<parameter id=\"other\" value=\"host@plain\"/>", "other" },
			{ NAME + "<parameter id=\"other\" value=\"host@none\"/>", "other" },
			{ NAME + "<parameter id=\"file\" value=\"icons/x.png\"/>", null },
			{ NAME + "<parameter id=\"free\"><parameter id=\"x\"><parameter id=\"y\"/></parameter></parameter>", null },
			{ NAME + "<parameter id=\"nothing\" value=\"whatever\"/>", null },
			{ NAME + "<parameter id=\"group\"><parameter id=\"inner\" value=\"1\"/></parameter>", null },
			{ NAME + "<parameter id=\"group\"/>", "group/inner" },
			{ NAME + "<parameter id=\"group\"><parameter id=\"out\"/></parameter>", "group/out" },
			{ NAME + "<parameter id=\"defaulted\"/>", null },
			{ NAME + "<parameter id=\"defaulted\" value=\"a\"><value>b</value></parameter>", null },
	};

	/** Where JPF throws an exception, ours leaves the extension out. */
	@Test
	public void whatJpfFailsOnIsLeftOut() throws Exception {
		URL[] urls = new Manifests(folder.getRoot())
				.plugin("host", "<extension-point id=\"orphan\" parent-point-id=\"gone\"/>"
						+ "<extension-point id=\"p\"><parameter-def id=\"ext\" type=\"extension-id\" multiplicity=\"any\"/>"
						+ "<parameter-def id=\"color\" type=\"fixed\" multiplicity=\"any\"/></extension-point>")
				.plugin("guest", guest("<extension plugin-id=\"host\" point-id=\"orphan\" id=\"a\">"
						+ "<parameter id=\"x\"/></extension>"
						+ "<extension plugin-id=\"host\" point-id=\"p\" id=\"b\"><parameter id=\"ext\" value=\"bare\"/></extension>"
						+ "<extension plugin-id=\"host\" point-id=\"p\" id=\"c\">"
						+ "<parameter id=\"ext\" value=\"nobody@x\"/></extension>"
						+ "<extension plugin-id=\"host\" point-id=\"p\" id=\"d\"><parameter id=\"color\" value=\"red\"/></extension>"
						+ "<extension plugin-id=\"host\" point-id=\"none\" id=\"e\"><parameter id=\"x\"/></extension>"))
				.urls();
		OwnPluginRegistry ours = new OwnPluginRegistry();
		ours.register(urls);
		for (Extension extension : ours.getPluginDescriptor("guest").getExtensions()) {
			assertFalse(extension.getId(), extension.isValid());
		}
		assertNull(ours.getPluginDescriptor("guest").getExtension("a").getParameter("x").getDefinition());
		assertNull(ours.getPluginDescriptor("guest").getExtension("e").getParameter("x").getDefinition());
	}

	private static String guest(String body) {
		return "<requires><import plugin-id=\"host\"/></requires>" + body;
	}

	/** Parameters are checked as in JPF. */
	@Test
	public void parametersAreCheckedAsInJpf() throws Exception {
		StringBuilder extensions = new StringBuilder();
		for (int i = 0; i < CASES.length; i++) {
			extensions.append("<extension plugin-id=\"host\" point-id=\"p\" id=\"e" + i + "\">" + CASES[i][0]
					+ "</extension>");
		}
		extensions.append("<extension plugin-id=\"host\" point-id=\"none\" id=\"nowhere\"/>");
		URL[] urls = new Manifests(folder.getRoot()).plugin("host", HOST)
				.plugin("guest", guest(extensions.toString())).urls();
		PluginRegistry jpf = ObjectFactory.newInstance().createRegistry();
		OwnPluginRegistry ours = new OwnPluginRegistry();
		jpf.register(urls);
		ours.register(urls);
		for (int i = 0; i < CASES.length; i++) {
			Extension extension = ours.getPluginDescriptor("guest").getExtension("e" + i);
			assertEquals(CASES[i][0], jpf.getPluginDescriptor("guest").getExtension("e" + i).isValid(),
					extension.isValid());
			assertEquals(CASES[i][0], CASES[i][1] == null, extension.isValid());
		}
		assertEquals(RegistryDump.of(jpf), RegistryDump.of(ours));

		// one line for each extension left out, naming the plug-in, the extension and the parameter
		List<String> lines = new ArrayList<String>();
		for (ReportItem item : ours.getRegistrationReport().getItems()) {
			lines.add(item.getMessage());
		}
		int broken = 0;
		for (int i = 0; i < CASES.length; i++) {
			if (CASES[i][1] != null) {
				broken++;
				String start = "Plug-in guest: extension e" + i + " is left out: parameter " + CASES[i][1] + ": ";
				assertEquals(start, 1, lines.stream().filter(line -> line.startsWith(start)).count());
			}
		}
		assertEquals(broken + 1, lines.size()); // and the extension of no point
	}

	/** Extension multiplicity and inherited definitions are as in JPF. */
	@Test
	public void extensionMultiplicityAndInheritedDefinitionsAreAsInJpf() throws Exception {
		URL[] urls = new Manifests(folder.getRoot())
				.plugin("host", "<extension-point id=\"one\" extension-multiplicity=\"one\"/>"
						+ "<extension-point id=\"two\" extension-multiplicity=\"one\"/>"
						+ "<extension-point id=\"empty\" extension-multiplicity=\"one\"/>"
						+ "<extension-point id=\"none\" extension-multiplicity=\"none\"/>"
						+ "<extension-point id=\"each\" extension-multiplicity=\"one-per-plugin\"/>"
						+ "<extension-point id=\"base\"><parameter-def id=\"a\"/><parameter-def id=\"b\"/></extension-point>"
						+ "<extension-point id=\"child\" parent-point-id=\"base\">"
						+ "<parameter-def id=\"b\" multiplicity=\"any\"/></extension-point>"
						+ "<extension-point id=\"orphan\" parent-plugin-id=\"host\" parent-point-id=\"gone\"/>")
				.plugin("guest", guest("<extension plugin-id=\"host\" point-id=\"one\" id=\"a\"/>"
						+ "<extension plugin-id=\"host\" point-id=\"two\" id=\"b\"/>"
						+ "<extension plugin-id=\"host\" point-id=\"two\" id=\"c\"/>"
						+ "<extension plugin-id=\"host\" point-id=\"none\" id=\"d\"/>"
						+ "<extension plugin-id=\"host\" point-id=\"each\" id=\"e\"/>"
						+ "<extension plugin-id=\"host\" point-id=\"each\" id=\"f\"/>"
						+ "<extension plugin-id=\"host\" point-id=\"child\" id=\"g\"><parameter id=\"a\" value=\"1\"/></extension>"
						+ "<extension plugin-id=\"host\" point-id=\"child\" id=\"h\"/>"))
				.urls();
		PluginRegistry jpf = ObjectFactory.newInstance().createRegistry();
		OwnPluginRegistry ours = new OwnPluginRegistry();
		jpf.register(urls);
		ours.register(urls);
		assertTrue(ours.getPluginDescriptor("guest").getExtension("g").isValid());
		assertEquals(RegistryDump.of(jpf), RegistryDump.of(ours));
	}

	/** Parents that go in a circle answer instead of overflowing the stack; a point that is its own parent, as JPF. */
	@Test
	public void parentsInACircleDoNotOverflow() throws Exception {
		URL[] urls = new Manifests(folder.getRoot())
				.plugin("self", "<extension-point id=\"p\" parent-point-id=\"p\"><parameter-def id=\"x\"/></extension-point>"
						+ "<extension-point id=\"a\" parent-point-id=\"b\"><parameter-def id=\"y\"/></extension-point>"
						+ "<extension-point id=\"b\" parent-point-id=\"a\"><parameter-def id=\"z\"/></extension-point>"
						+ "<extension-point id=\"other\"/>")
				.urls();
		PluginRegistry jpf = ObjectFactory.newInstance().createRegistry();
		OwnPluginRegistry ours = new OwnPluginRegistry();
		jpf.register(urls);
		ours.register(urls);
		assertTrue(jpf.isExtensionPointAvailable("self", "p"));
		assertTrue(ours.isExtensionPointAvailable("self", "p"));
		assertEquals(1, ours.getExtensionPoint("self", "p").getParameterDefinitions().size());
		assertTrue(ours.isExtensionPointAvailable("self", "a"));
		assertEquals(2, ours.getExtensionPoint("self", "a").getParameterDefinitions().size());
		ExtensionPoint other = ours.getExtensionPoint("self", "other");
		assertFalse(ours.getExtensionPoint("self", "a").isSuccessorOf(other));
		assertFalse(ours.getExtensionPoint("self", "p").isSuccessorOf(other));
		assertTrue(ours.getExtensionPoint("self", "a").isSuccessorOf(ours.getExtensionPoint("self", "b")));
	}

	/** Checking an extension can ask whether its own point is valid, which counts the point's extensions. */
	@Test
	public void aPointThatItsExtensionsNameDoesNotOverflow() throws Exception {
		int set = 0;
		for (String multiplicity : new String[] { "any", "one", "one-per-plugin", "none" }) {
			for (String[] named : new String[][] { { "extension-point-id", "", "h@p" },
					{ "extension-id", " custom-data=\"h@p\"", "h@e" } }) {
				URL[] urls = new Manifests(folder.newFolder("set" + set++))
						.plugin("h", "<extension-point id=\"p\" extension-multiplicity=\"" + multiplicity + "\">"
								+ "<parameter-def id=\"to\" type=\"" + named[0] + "\"" + named[1] + "/></extension-point>"
								+ "<extension plugin-id=\"h\" point-id=\"p\" id=\"e\">"
								+ "<parameter id=\"to\" value=\"" + named[2] + "\"/></extension>")
						.urls();
				PluginRegistry jpf = ObjectFactory.newInstance().createRegistry();
				OwnPluginRegistry ours = new OwnPluginRegistry();
				jpf.register(urls);
				ours.register(urls);
				String where = multiplicity + " " + named[0];
				assertEquals(where, jpf.isExtensionPointAvailable("h", "p"), ours.isExtensionPointAvailable("h", "p"));
				assertEquals(where, jpf.getPluginDescriptor("h").getExtension("e").isValid(),
						ours.getPluginDescriptor("h").getExtension("e").isValid());
			}
		}
	}

	/** JPF overflows on some of these, so ours only has to answer. */
	@Test
	public void circlesWithAMultiplicityOnlyHaveToAnswer() throws Exception {
		String one = "\" extension-multiplicity=\"one\"><parameter-def id=\"to\" type=\"extension-point-id\"/>"
				+ "</extension-point>";
		URL[] urls = new Manifests(folder.getRoot())
				.plugin("h", "<extension-point id=\"p\" parent-point-id=\"p" + one
						+ "<extension-point id=\"a\" parent-point-id=\"b" + one
						+ "<extension-point id=\"b\" parent-point-id=\"a" + one
						+ "<extension plugin-id=\"h\" point-id=\"p\" id=\"e\"><parameter id=\"to\" value=\"h@p\"/></extension>"
						+ "<extension plugin-id=\"h\" point-id=\"a\" id=\"f\"><parameter id=\"to\" value=\"h@b\"/></extension>"
						+ "<extension plugin-id=\"h\" point-id=\"b\" id=\"g\"><parameter id=\"to\" value=\"h@a\"/></extension>")
				.urls();
		OwnPluginRegistry ours = new OwnPluginRegistry();
		ours.register(urls);
		for (ExtensionPoint point : ours.getPluginDescriptor("h").getExtensionPoints()) {
			assertTrue(point.getId(), point.isValid());
			assertEquals(point.getId(), 1, point.getConnectedExtensions().size());
		}
	}

	/** A parameter may name a point that exists but isn't valid. */
	@Test
	public void aNamedPointNeedNotBeValid() throws Exception {
		URL[] urls = new Manifests(folder.getRoot())
				.plugin("h", "<extension-point id=\"empty\" extension-multiplicity=\"one\"/>"
						+ "<extension-point id=\"p\"><parameter-def id=\"to\" type=\"extension-point-id\"/></extension-point>"
						+ "<extension plugin-id=\"h\" point-id=\"p\" id=\"e\"><parameter id=\"to\" value=\"h@empty\"/></extension>")
				.urls();
		PluginRegistry jpf = ObjectFactory.newInstance().createRegistry();
		OwnPluginRegistry ours = new OwnPluginRegistry();
		jpf.register(urls);
		ours.register(urls);
		assertFalse(ours.isExtensionPointAvailable("h", "empty"));
		assertTrue(jpf.getPluginDescriptor("h").getExtension("e").isValid());
		assertTrue(ours.getPluginDescriptor("h").getExtension("e").isValid());
	}
}
