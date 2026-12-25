package unbbayes.gui.mebn.extension.kb.triplestore;

import java.util.Collections;
import java.util.List;
import java.util.ResourceBundle;

import unbbayes.gui.mebn.plugin.KnowledgeBaseSection;
import unbbayes.prs.mebn.kb.KnowledgeBase;
import unbbayes.prs.mebn.kb.extension.triplestore.TriplestoreKnowledgeBase;
import unbbayes.triplestore.TriplestoreController;
import unbbayes.util.ResourceController;

/**
 * What the MEBN 2.0 editor's <i>Knowledge base</i> button and menu say about a triplestore (#2879): whether it is connected, and to
 * which repository, as {@link TriplestoreToolBar} does in the classic editor. Connecting is done in the options. UnBBayes only
 * reads a triplestore, so the menu has nothing that loads or saves; it still clears what was added in the editor.
 */
public class TriplestoreSection implements KnowledgeBaseSection {

	private final ResourceBundle resource;

	/** The plug-in mechanism needs a constructor without parameters. */
	public TriplestoreSection() {
		this(ResourceController.newInstance().getBundle(
				unbbayes.gui.mebn.extension.kb.triplestore.resources.Resources.class.getName(),
				ResourceController.newInstance().getDefaultLocale(),
				TriplestoreSection.class.getClassLoader())); // the program's own class loader doesn't see a plug-in's classes
	}

	TriplestoreSection(ResourceBundle resource) {
		this.resource = resource;
	}

	@Override
	public boolean isFor(KnowledgeBase knowledgeBase) {
		return knowledgeBase instanceof TriplestoreKnowledgeBase;
	}

	@Override
	public String getTitle(KnowledgeBase knowledgeBase) {
		return resource.getString(controller(knowledgeBase).isConnected() ? "TriplestoreConnected" : "TriplestoreNotConnected");
	}

	/** @return the repository's address; nothing while there is none */
	@Override
	public List<String> getDetails(KnowledgeBase knowledgeBase) {
		TriplestoreController controller = controller(knowledgeBase);
		String address = controller.isConnected() ? controller.getTriplestore().getRepositoryURI() : null;
		return address == null ? Collections.<String>emptyList() : Collections.singletonList(address);
	}

	@Override
	public boolean canLoadAndSave(KnowledgeBase knowledgeBase) {
		return false;
	}

	private static TriplestoreController controller(KnowledgeBase knowledgeBase) {
		return ((TriplestoreKnowledgeBase) knowledgeBase).getTriplestoreController();
	}
}
