package unbbayes.gui.mebn.extension.kb.triplestore;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.lang.reflect.Proxy;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Collections;

import org.junit.Test;

import unbbayes.gui.mebn.extension.kb.triplestore.resources.Resources;
import unbbayes.gui.mebn.extension.kb.triplestore.resources.Resources_pt;
import unbbayes.prs.mebn.kb.KnowledgeBase;
import unbbayes.prs.mebn.kb.extension.triplestore.TriplestoreKnowledgeBase;
import unbbayes.triplestore.Triplestore;
import unbbayes.triplestore.TriplestoreController;
import unbbayes.util.ResourceController;

/** The MEBN 2.0 editor only shows a triplestore's state and address (#2879). */
public class TriplestoreSectionTest {

	private static final String ADDRESS = "http://localhost:8080/repositories/ships";

	/** @return a triplestore that says it is connected, without a server */
	private static KnowledgeBase connected() {
		Triplestore store = (Triplestore) Proxy.newProxyInstance(TriplestoreSectionTest.class.getClassLoader(),
				new Class<?>[] {Triplestore.class},
				(proxy, method, arguments) -> method.getName().equals("getRepositoryURI") ? ADDRESS : null);
		TriplestoreController controller = new TriplestoreController() {
			@Override
			public boolean isConnected() {
				return true;
			}

			@Override
			public Triplestore getTriplestore() {
				return store;
			}
		};
		return new TriplestoreKnowledgeBase() {
			@Override
			public TriplestoreController getTriplestoreController() {
				return controller;
			}
		};
	}

	@Test
	public void itSaysTheStateAndTheAddress() {
		TriplestoreSection section = new TriplestoreSection(new Resources());
		KnowledgeBase unconnected = new TriplestoreKnowledgeBase();
		assertTrue(section.isFor(unconnected));
		assertFalse(section.isFor(null));
		assertEquals("Triplestore: not connected", section.getTitle(unconnected));
		assertTrue(section.getDetails(unconnected).isEmpty());
		assertEquals("Triplestore: connected", section.getTitle(connected()));
		assertEquals(Collections.singletonList(ADDRESS), section.getDetails(connected()));
		assertEquals("Triplestore: conectada", new TriplestoreSection(new Resources_pt()).getTitle(connected()));
	}

	/** In the installed program, the usual class loader for texts doesn't see this plug-in, and the section was left out (#2217). */
	@Test
	public void itFindsItsTextsInAPlugIn() {
		ResourceController resources = ResourceController.newInstance();
		ClassLoader before = resources.getDefaultClassLoader();
		resources.setDefaultClassLoader(ClassLoader.getSystemClassLoader().getParent());
		try {
			assertFalse(new TriplestoreSection().getTitle(new TriplestoreKnowledgeBase()).isEmpty());
		} finally {
			resources.setDefaultClassLoader(before);
		}
	}

	@Test
	public void itsEvidenceIsNotLoadedSavedOrClearedHere() {
		assertFalse(new TriplestoreSection(new Resources()).canLoadAndSave(connected()));
	}

	@Test
	public void thePluginNamesTheClass() throws Exception {
		String xml = new String(Files.readAllBytes(new File("plugins/unbbayes.prs.mebn.prowl2rl/plugin.xml").toPath()),
				StandardCharsets.UTF_8);
		assertTrue(xml.contains("point-id=\"EditorKnowledgeBaseSection\""));
		assertTrue(xml.contains("value=\"" + TriplestoreSection.class.getName() + "\""));
	}
}
