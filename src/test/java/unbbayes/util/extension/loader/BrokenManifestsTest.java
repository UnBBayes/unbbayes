package unbbayes.util.extension.loader;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.net.URL;

import org.java.plugin.ObjectFactory;
import org.java.plugin.registry.ManifestInfo;
import org.java.plugin.registry.ManifestProcessingException;
import org.java.plugin.registry.PluginRegistry;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

/** Files that can't be used, and plug-ins that don't fit together, come out as in JPF. */
public class BrokenManifestsTest {

	@Rule
	public final TemporaryFolder folder = new TemporaryFolder();

	private Manifests manifests() {
		return new Manifests(folder.getRoot());
	}

	/** Compares the two registries and returns ours. */
	private OwnPluginRegistry sameAsJpf(Manifests manifests) throws Exception {
		return sameAsJpf(manifests, true);
	}

	private OwnPluginRegistry sameAsJpf(Manifests manifests, boolean depending) throws Exception {
		URL[] urls = manifests.urls();
		PluginRegistry jpf = ObjectFactory.newInstance().createRegistry();
		OwnPluginRegistry ours = new OwnPluginRegistry();
		assertEquals(jpf.register(urls).keySet(), ours.register(urls).keySet());
		assertEquals(RegistryDump.of(jpf, depending), RegistryDump.of(ours, depending));
		return ours;
	}

	private void leftOut(String xml) throws Exception {
		Manifests manifests = new Manifests(folder.newFolder()).file(xml);
		OwnPluginRegistry ours = sameAsJpf(manifests);
		assertTrue(xml, ours.getPluginDescriptors().isEmpty());
		assertEquals(xml, 1, ours.getRegistrationReport().countErrors());
	}

	/** Broken files are left out. */
	@Test
	public void brokenFilesAreLeftOut() throws Exception {
		leftOut("<plugin id=\"a\">");
		leftOut("<plugin version=\"1.0.0\" id=\"a\">");
		leftOut("<plugin id=\"a\"/>"); // missing attribute
		leftOut("<plugin id=\"a\" version=\"1\"><surprise/></plugin>");
		leftOut("<plugin id=\"a\" version=\"1\" surprise=\"x\"/>");
		leftOut("<plugin id=\"a\" version=\"1\"><runtime/><requires><import plugin-id=\"b\"/></requires></plugin>");
		leftOut("<plugin id=\" \" version=\"1\"/>");
		leftOut("<plugin id=\"a\" version=\"1\"><requires><import plugin-id=\"a\"/></requires></plugin>");
		leftOut("<plugin id=\"a\" version=\"1\"><requires><import plugin-id=\"b\"/><import plugin-id=\"b\"/>"
				+ "</requires></plugin>");
		leftOut("<plugin id=\"a\" version=\"1\"><extension-point id=\"p\"/><extension-point id=\"p\"/></plugin>");
		leftOut("<plugin id=\"a\" version=\"1\"><extension-point id=\"p\"><parameter-def id=\"n\" type=\"number\" "
				+ "default-value=\"x\"/></extension-point></plugin>");
		leftOut("<plugin id=\"a\" version=\"1\"><extension plugin-id=\"b\" point-id=\"p\" id=\"e\"/></plugin>");
	}

	/** A file without document type is left out. */
	@Test
	public void aFileWithoutDocumentTypeIsLeftOut() throws Exception {
		OwnPluginRegistry ours = sameAsJpf(manifests().raw("<plugin id=\"a\" version=\"1\"/>"));
		assertTrue(ours.getPluginDescriptors().isEmpty());
	}

	/** As in JPF, they stay in the registry, and their imports don't match. */
	@Test
	public void missingImportsVersionsAndCyclesStayUnmatched() throws Exception {
		OwnPluginRegistry ours = sameAsJpf(manifests()
				.plugin("lonely", "<requires><import plugin-id=\"nobody\"/></requires>")
				.plugin("old", "<requires><import plugin-id=\"base\" plugin-version=\"2.0.0\"/></requires>")
				.plugin("base", "")
				.plugin("ring", "<requires><import plugin-id=\"gnir\"/></requires>")
				.plugin("gnir", "<requires><import plugin-id=\"ring\"/></requires>"), false);
		assertEquals(5, ours.getPluginDescriptors().size());
		assertFalse(ours.getPluginDescriptor("lonely").getPrerequisite("nobody").matches());
		assertFalse(ours.getPluginDescriptor("old").getPrerequisite("base").matches());
		// JPF overflows the stack here
		assertEquals(2, ours.getDependingPlugins(ours.getPluginDescriptor("ring")).size());
	}

	/** Every matching rule works as in JPF. */
	@Test
	public void everyMatchingRuleWorksAsInJpf() throws Exception {
		Manifests manifests = manifests().file("<plugin id=\"base\" version=\"2.3.4\"/>");
		int number = 0;
		for (String rule : new String[] { "equal", "equivalent", "compatible", "greater-or-equal" }) {
			for (String version : new String[] { "2.3.4", "2.3.0", "2.0.0", "1.0.0", "3.0.0", "2.4.0" }) {
				manifests.plugin("p" + number++, "<requires><import plugin-id=\"base\" plugin-version=\"" + version
						+ "\" match=\"" + rule + "\"/></requires>");
			}
		}
		sameAsJpf(manifests);
	}

	/** The higher version of two is taken. */
	@Test
	public void theHigherVersionOfTwoIsTaken() throws Exception {
		OwnPluginRegistry ours = sameAsJpf(manifests().file("<plugin id=\"a\" version=\"2.0.0\"/>")
				.file("<plugin id=\"a\" version=\"1.0.0\"/>"));
		assertEquals("a@2.0.0", ours.getPluginDescriptor("a").getUniqueId());
		assertEquals(1, ours.getRegistrationReport().countErrors());
	}

	/** A registered plugin is not replaced. */
	@Test
	public void aRegisteredPluginIsNotReplaced() throws Exception {
		URL[] urls = manifests().file("<plugin id=\"a\" version=\"1.0.0\"/>")
				.file("<plugin id=\"a\" version=\"2.0.0\"/>").urls();
		OwnPluginRegistry ours = new OwnPluginRegistry();
		ours.register(new URL[] { urls[0] });
		assertTrue(ours.register(new URL[] { urls[1] }).isEmpty());
		assertEquals("a@1.0.0", ours.getPluginDescriptor("a").getUniqueId());
	}

	/**
	 * A later registration connects what was waiting for it. JPF keeps an extension's first answer, so it doesn't
	 * connect one that was asked about before its point's plug-in was there; ours asks again.
	 */
	@Test
	public void registeringAgainConnectsExtensions() throws Exception {
		URL[] urls = manifests()
				.plugin("a", "<requires><import plugin-id=\"b\"/></requires><extension plugin-id=\"b\" point-id=\"p\" id=\"e\"/>")
				.plugin("b", "<extension-point id=\"p\"/>").urls();
		PluginRegistry jpf = ObjectFactory.newInstance().createRegistry();
		OwnPluginRegistry ours = new OwnPluginRegistry();
		jpf.register(new URL[] { urls[0] });
		ours.register(new URL[] { urls[0] });
		assertEquals(RegistryDump.of(jpf), RegistryDump.of(ours));
		assertFalse(ours.getPluginDescriptor("a").getExtension("e").isValid());
		jpf.register(new URL[] { urls[1] });
		ours.register(new URL[] { urls[1] });
		assertFalse(jpf.getPluginDescriptor("a").getExtension("e").isValid());
		assertTrue(ours.getPluginDescriptor("a").getExtension("e").isValid());
		assertEquals(1, ours.getExtensionPoint("b", "p").getConnectedExtensions().size());
	}

	/** Manifest info is read without registering. */
	@Test
	public void manifestInfoIsReadWithoutRegistering() throws Exception {
		URL url = manifests().file("<plugin id=\"a\" version=\"1.2.3\" vendor=\"v\"/>").urls()[0];
		OwnPluginRegistry ours = new OwnPluginRegistry();
		assertEquals("a", ours.readManifestInfo(url).getId());
		assertEquals("1.2.3", ours.readManifestInfo(url).getVersion().toString());
		assertEquals("v", ours.readManifestInfo(url).getVendor());
		assertTrue(ours.getPluginDescriptors().isEmpty());
		ManifestInfo theirs = ObjectFactory.newInstance().createRegistry().readManifestInfo(url);
		assertEquals(theirs.getVendor(), ours.readManifestInfo(url).getVendor());
		assertEquals(theirs.getPluginId(), ours.readManifestInfo(url).getPluginId());
		assertEquals(theirs.getMatchingRule(), ours.readManifestInfo(url).getMatchingRule());
		URL bare = manifests().file("<plugin id=\"b\" version=\"1\"/>").urls()[0];
		assertEquals(ObjectFactory.newInstance().createRegistry().readManifestInfo(bare).getVendor(),
				ours.readManifestInfo(bare).getVendor());
	}

	/** Manifest info of a broken file fails. */
	@Test(expected = ManifestProcessingException.class)
	public void manifestInfoOfABrokenFileFails() throws Exception {
		new OwnPluginRegistry().readManifestInfo(manifests().file("<plugin>").urls()[0]);
	}

	/** An unknown plugin is refused. */
	@Test(expected = IllegalArgumentException.class)
	public void anUnknownPluginIsRefused() {
		new OwnPluginRegistry().getPluginDescriptor("nobody");
	}

	/** An unused method names itself. */
	@Test
	public void anUnusedMethodNamesItself() {
		try {
			new OwnPluginRegistry().unregister(new String[0]);
		} catch (UnsupportedOperationException e) {
			assertTrue(e.getMessage(), e.getMessage().startsWith("PluginRegistry.unregister "));
			return;
		}
		throw new AssertionError("expected UnsupportedOperationException");
	}
}
