package unbbayes.gui;

import java.awt.Component;
import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import javax.swing.JComponent;

/**
 * What a window knows of the example it was opened from (issue #4741). An example opens as a copy without a file, so a
 * plug-in that wants what lies beside the example, such as its evidence, asks here: {@code OpenedExample.of(component)}.
 * A window of the user's own has none; one that was opened as an example keeps it after it is saved.
 */
public final class OpenedExample {

	/** The client property of the window that holds it. */
	static final String PROPERTY = "unbbayes.openedExample";

	/** A set of evidence that comes with an example, as its {@code examples.json} lists it. */
	public static final class Evidence {
		private final File file;
		private final String name;
		private final String description;

		Evidence(File file, String name, String description) {
			this.file = file;
			this.name = name;
			this.description = description;
		}

		/** @return the file to load, where it is installed; only to be read */
		public File getFile() {
			return file;
		}

		/** @return the name to show, in the user's language; the file name if the list gives none */
		public String getName() {
			return name;
		}

		/** @return one line that says what is in it, in the user's language; may be empty */
		public String getDescription() {
			return description;
		}
	}

	private final File file;
	private final List<Evidence> evidence;

	OpenedExample(File file, List<Evidence> evidence) {
		this.file = file;
		this.evidence = Collections.unmodifiableList(new ArrayList<Evidence>(evidence));
	}

	/**
	 * @param component a window, or anything inside one
	 * @return the example it was opened from, or null if it shows none
	 */
	public static OpenedExample of(Component component) {
		for (Component c = component; c != null; c = c.getParent()) {
			Object example = (c instanceof JComponent) ? ((JComponent) c).getClientProperty(PROPERTY) : null;
			if (example instanceof OpenedExample) {
				return (OpenedExample) example;
			}
		}
		return null;
	}

	/** @return where the example is installed, only to be read; a folder for a model made of several files */
	public File getFile() {
		return file;
	}

	/** @return the sets of evidence the list names for it, in its order; empty if it names none, or if there is no list */
	public List<Evidence> getEvidence() {
		return evidence;
	}
}
