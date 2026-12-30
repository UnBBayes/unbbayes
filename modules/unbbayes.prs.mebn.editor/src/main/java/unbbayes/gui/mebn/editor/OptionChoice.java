package unbbayes.gui.mebn.editor;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

import javax.swing.JComponent;

import unbbayes.controller.mebn.MEBNController;
import unbbayes.gui.mebn.extension.kb.IKBOptionPanelBuilder;
import unbbayes.gui.mebn.extension.ssbn.ISSBNOptionPanelBuilder;
import unbbayes.gui.mebn.extension.ssbn.LaskeyAlgorithmOptionPanelBuilder;
import unbbayes.prs.mebn.kb.KnowledgeBase;
import unbbayes.prs.mebn.kb.extension.IKnowledgeBaseBuilder;
import unbbayes.prs.mebn.kb.powerloom.PowerLoomKB;
import unbbayes.prs.mebn.ssbn.ISSBNGenerator;
import unbbayes.prs.mebn.ssbn.extension.ISSBNGeneratorBuilder;

/**
 * One line of the options (#2884): an algorithm or a knowledge base, with its settings. The settings are the same objects as
 * in the classic editor's dialog: the plug-in makes the panel, and takes what is written in it.
 *
 * @param <T> {@link ISSBNGenerator} or {@link KnowledgeBase}
 */
final class OptionChoice<T> {

	/** The default one, or the plug-in's id and the extension's. */
	final String id;
	final String name;
	/** What it does, in one line; null for none. */
	final String line;
	/** What is written above its settings. */
	final String settingsTitle;
	private final Supplier<T> engine;
	/** Null if it has no settings. */
	private final Supplier<JComponent> panel;
	private final Runnable commit;
	private final Runnable discard;

	private OptionChoice(String id, String name, String line, String settingsTitle, Supplier<T> engine, Supplier<JComponent> panel,
			Runnable commit, Runnable discard) {
		this.id = id;
		this.name = name;
		this.line = line;
		this.settingsTitle = settingsTitle;
		this.engine = engine;
		this.panel = panel;
		this.commit = commit;
		this.discard = discard;
	}

	/** One without settings. */
	private OptionChoice(String id, String name, String line, T engine) {
		this(id, name, line, null, () -> engine, null, () -> { }, () -> { });
	}

	/** @return the algorithm or the knowledge base itself */
	T getEngine() {
		return engine.get();
	}

	boolean hasSettings() {
		return panel != null;
	}

	/** @return the panel with the settings, made by the plug-in; null if there is none */
	JComponent getPanel() {
		return panel == null ? null : panel.get();
	}

	/** Uses what is written in the panel. A plug-in may throw an exception for what it can't use. */
	void commit() {
		commit.run();
	}

	/** Puts back in the panel what was used last. */
	void discard() {
		discard.run();
	}

	/** @return the algorithms: the default one, then the plug-ins' by name */
	static List<OptionChoice<ISSBNGenerator>> algorithms(Words words, EditorPlugins plugins) {
		List<OptionChoice<ISSBNGenerator>> all = new ArrayList<OptionChoice<ISSBNGenerator>>();
		for (EditorPlugins.Engine<ISSBNGeneratorBuilder, ISSBNOptionPanelBuilder> one : plugins.engines("SSBN",
				ISSBNGeneratorBuilder.class, ISSBNOptionPanelBuilder.class)) {
			try {
				one.builder.setName(one.nameInDescriptor);
				String name = one.name == null ? one.builder.getName() : one.name;
				ISSBNGenerator algorithm = one.builder.buildSSBNGenerator();
				ISSBNOptionPanelBuilder settings = one.settings;
				if (settings == null) {
					all.add(new OptionChoice<ISSBNGenerator>(one.id, name, one.line, algorithm));
				} else {
					settings.setSSBNGenerator(algorithm);
					all.add(new OptionChoice<ISSBNGenerator>(one.id, name, one.line, words.get("settingsFor", name),
							settings::getSSBNGenerator, settings::getPanel, settings::commitChanges, settings::discardChanges));
				}
			} catch (Exception | LinkageError e) {
				failed(one.id, e);
			}
		}
		plugins.sortByName(all, one -> one.name);
		LaskeyAlgorithmOptionPanelBuilder own = new LaskeyAlgorithmOptionPanelBuilder();
		JComponent panel = new DefaultAlgorithmSettings(own, words);
		all.add(0, new OptionChoice<ISSBNGenerator>("defaultAlgorithm", words.get("algorithmDefault"), words.get("algorithmDefaultLine"),
				words.get("settingsForDefault"), own::getSSBNGenerator, () -> panel, own::commitChanges, own::discardChanges));
		return all;
	}

	/**
	 * @param controller what the plug-ins' knowledge bases ask for the model
	 * @return the knowledge bases: PowerLoom, then the plug-ins' by name. Hold the engine: it makes one of each
	 */
	static List<OptionChoice<KnowledgeBase>> knowledgeBases(Words words, EditorPlugins plugins, MEBNController controller) {
		List<OptionChoice<KnowledgeBase>> all = new ArrayList<OptionChoice<KnowledgeBase>>();
		for (EditorPlugins.Engine<IKnowledgeBaseBuilder, IKBOptionPanelBuilder> one : plugins.engines("KnowledgeBase",
				IKnowledgeBaseBuilder.class, IKBOptionPanelBuilder.class)) {
			try {
				one.builder.setName(one.nameInDescriptor);
				String name = one.name == null ? one.builder.getName() : one.name;
				IKBOptionPanelBuilder settings = one.settings;
				KnowledgeBase base = build(one.builder, controller);
				KnowledgeBase inUse = controller.getModelController().getKnowledgeBaseInUse();
				if (inUse != null && inUse.getClass() == base.getClass()) {
					base = inUse; // the one a model was opened with: its settings are the ones to show and to change
				}
				if (settings == null) {
					all.add(new OptionChoice<KnowledgeBase>(one.id, name, one.line, base));
				} else {
					settings.setKB(base);
					all.add(new OptionChoice<KnowledgeBase>(one.id, name, one.line, words.get("settingsFor", name),
							settings::getKB, settings::getPanel, settings::commitChanges, settings::discardChanges));
				}
			} catch (Exception | LinkageError e) {
				failed(one.id, e);
			}
		}
		plugins.sortByName(all, one -> one.name);
		KnowledgeBase now = controller.getKnowledgeBase();
		KnowledgeBase powerLoom = now.getClass() == PowerLoomKB.class ? now : PowerLoomKB.getNewInstanceKB();
		all.add(0, new OptionChoice<KnowledgeBase>("defaultKnowledgeBase", words.get("baseDefault"), words.get("baseDefaultLine"), null, () -> {
			KnowledgeBase inUse = controller.getModelController().getKnowledgeBaseInUse();
			return inUse != null && inUse.getClass() == PowerLoomKB.class ? inUse : powerLoom; // the one with the evidence
		}, null, () -> { }, () -> { }));
		return all;
	}

	@SuppressWarnings("deprecation") // an older plug-in may only have the old method
	private static KnowledgeBase build(IKnowledgeBaseBuilder builder, MEBNController controller) throws InstantiationException {
		try {
			return builder.buildKB(controller.getMultiEntityBayesianNetwork(), controller);
		} catch (Exception | LinkageError e) {
			e.printStackTrace();
			return builder.buildKB();
		}
	}

	private static void failed(String id, Throwable e) {
		System.err.println("The MEBN options can't use " + id + ": " + e);
		e.printStackTrace();
	}
}
