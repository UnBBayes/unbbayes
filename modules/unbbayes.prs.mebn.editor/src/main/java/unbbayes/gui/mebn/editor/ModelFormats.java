package unbbayes.gui.mebn.editor;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import unbbayes.io.BaseIO;
import unbbayes.io.LoadWarning;
import unbbayes.io.exception.LoadException;
import unbbayes.io.extension.jpf.PluginAwareFileExtensionIODelegator;
import unbbayes.io.mebn.UbfIO;
import unbbayes.prs.Graph;
import unbbayes.util.extension.manager.UnBBayesPluginContextHolder;

/**
 * The file formats of a window: MEBN's own, and the ones that plug-ins add with the extension point <code>MEBNIO</code>, such as
 * PR-OWL 2. A model is saved in the format it was opened in. When that isn't known and several formats fit the file, the main
 * window asks, as for any {@link MoreThanOneCompatibleIOException}.
 */
class ModelFormats extends PluginAwareFileExtensionIODelegator {

	/** What a window does around the writing of a file. */
	interface Saving {

		/** @param write writes the file. It is called once, or not at all if the window can't save now */
		void save(Write write) throws IOException;
	}

	/** Writes a model to a file. */
	interface Write {

		void run() throws IOException;
	}

	private Saving saving;

	/** The format that the model was opened in or saved in last; null if there is none, or if the last save failed. */
	private Format own;

	/** The format that the model was opened in or saved in last, also after a save that failed; null if there is none. */
	private Format last;

	/** @param holder has the plug-ins */
	ModelFormats(Saving saving, UnBBayesPluginContextHolder holder) {
		this.saving = saving;
		setUnbbayesPluginContextHolder(holder);
		setCorePluginID("unbbayes.prs.mebn");
		setExtensionPointID("MEBNIO");
		reloadPlugins();
	}

	/**
	 * Also when the user reloads the plug-ins: the model's format is then the new object of the same class. If its plug-in is gone, the old
	 * object stays, also in the list to choose from. Otherwise a save would write the file in another format without a question. That is so
	 * after a refused save too, when the next one asks: a list with one format is no question.
	 */
	@Override
	public final void reloadPlugins() {
		if (saving == null) {
			return; // the constructor above hasn't said which plug-ins yet
		}
		List<BaseIO> found = new ArrayList<BaseIO>(loadIOAsPlugins());
		if (found.isEmpty()) {
			found.add(UbfIO.getInstance());
		}
		List<BaseIO> formats = new ArrayList<BaseIO>();
		for (BaseIO format : found) {
			formats.add(new Format(format));
		}
		if (last != null) {
			// not by its name, which changes with the language; and the plug-in may have a new class loader, so the classes aren't the same object
			String type = last.format.getClass().getName();
			BaseIO now = formats.stream().filter(one -> ((Format) one).format.getClass().getName().equals(type)).findFirst().orElse(last);
			if (now == last) {
				formats.add(last);
			}
			last = (Format) now;
			own = own == null ? null : last;
		}
		setDelegators(formats);
	}

	/** To save, the model's own format wins, so that there is no question; see {@link #ownFirst}. */
	@Override
	public List<BaseIO> getWriters(File output, Graph graph) {
		return ownFirst(super.getWriters(output, graph), own, output, graph);
	}

	/**
	 * @param writers the formats that can save the model, or only those that are needed for it
	 * @param own the model's format, which needn't be one of them: a window can take it over from another one
	 * @return the model's own format alone, unless it can't save the model or another one is needed for it
	 */
	static List<BaseIO> ownFirst(List<BaseIO> writers, BaseIO own, File output, Graph graph) {
		if (own == null || !own.canSave(output, graph)) {
			return writers;
		}
		boolean otherNeeded = !writers.isEmpty() && writers.get(0).isNeededToSave(output, graph) && !own.isNeededToSave(output, graph);
		return otherNeeded ? writers : Collections.singletonList(own);
	}

	/** None: the model's own format is what wins here, and after a refused save the next one asks. */
	@Override
	protected BaseIO writtenLast(File file) {
		return null;
	}

	/** The format of the model: the one of the list that does what {@link #last} does, which may be another object. */
	@Override
	public BaseIO getPresentFormat(File file) {
		if (last == null) {
			return null;
		}
		return getDelegators().stream().filter(one -> ((Format) one).format.getClass().getName().equals(last.format.getClass().getName()))
				.findFirst().orElse(null);
	}

	/**
	 * Takes over the format that another window opened the model in, before this window was made. After a save that failed
	 * there, this window knows that format too, so that it can say what another format would replace (#2223), and like the
	 * other window it asks for the format at the next save.
	 */
	void openedBy(ModelFormats other) {
		last = other.last == null ? null : new Format(other.last.format);
		own = other.own == null ? null : last;
	}

	/** A format, with what the window does when it saves. The main window may call it by itself, after it has asked for the format. */
	final class Format implements BaseIO {

		private final BaseIO format;

		Format(BaseIO format) {
			this.format = format;
		}

		@Override
		public boolean canSave(File output, Graph graph) {
			return format.canSave(output, graph);
		}

		@Override
		public boolean isNeededToSave(File output, Graph graph) {
			return format.isNeededToSave(output, graph);
		}

		@Override
		public String getSaveSummary(Graph graph) {
			return format.getSaveSummary(graph);
		}

		@Override
		public String getSaveOverQuestion(Graph graph) {
			return format.getSaveOverQuestion(graph);
		}

		@Override
		public Class<? extends BaseIO> getFormatClass() {
			return format.getFormatClass();
		}

		@Override
		public String getSaveOption(Graph graph) {
			return format.getSaveOption(graph);
		}

		@Override
		public void setSaveOption(boolean ticked) {
			format.setSaveOption(ticked);
		}

		@Override
		public String getReaderId() {
			return format.getReaderId();
		}

		@Override
		public boolean recognises(File file) throws IOException {
			return format.recognises(file); // else no model file is opened without the question
		}

		@Override
		public Graph load(File input) throws LoadException, IOException {
			Graph model = format.load(input);
			own = this;
			last = this;
			return model;
		}

		@Override
		public void save(File output, Graph net) throws IOException {
			// If it fails, the next save asks for the format: the message may say that another format keeps the model as it is
			own = null;
			saving.save(() -> format.save(output, net));
			own = this;
			last = this;
		}

		@Override
		public boolean supports(File file, boolean isLoadOnly) {
			return format.supports(file, isLoadOnly);
		}

		@Override
		public String[] getSupportedFileExtensions(boolean isLoadOnly) {
			return format.getSupportedFileExtensions(isLoadOnly);
		}

		@Override
		public String getSupportedFilesDescription(boolean isLoadOnly) {
			return format.getSupportedFilesDescription(isLoadOnly);
		}

		@Override
		public String getName() {
			return format.getName();
		}

		@Override
		public void setName(String name) {
			format.setName(name);
		}

		@Override
		public List<LoadWarning> getLoadWarnings() {
			return format.getLoadWarnings();
		}

		@Override
		public List<File> getFilesWritten(File output, Graph graph) {
			return format.getFilesWritten(output, graph);
		}
	}
}
