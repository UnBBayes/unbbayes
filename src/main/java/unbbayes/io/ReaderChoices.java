package unbbayes.io;

import java.io.File;
import java.util.HashMap;
import java.util.Map;

/**
 * Which reader the user chose for a file that more than one can read. The reading code asks here, so that it does not
 * depend on the window's settings; the application says where the choices are kept with {@link #setStore(Store)}.
 *
 * @since 5.0.0
 */
public final class ReaderChoices {

	/** Where the remembered choices are kept, by file path and {@link BaseIO#getReaderId()}. */
	public interface Store {
		/** @return the id of the remembered reader of the file, or null */
		String get(String file);

		/** Remembers the reader of the file, or forgets it if the id is null. */
		void set(String file, String id);
	}

	/** Until the application gives a store, the choices last as long as the program. */
	private static Store store = new Store() {
		private final Map<String, String> readers = new HashMap<String, String>();

		@Override
		public String get(String file) {
			return readers.get(file);
		}

		@Override
		public void set(String file, String id) {
			readers.put(file, id);
		}
	};

	/** The reader of each file read or written in this run, remembered or not. */
	private static final Map<String, String> IN_USE = new HashMap<String, String>();

	private static String askAgain;

	private ReaderChoices() {
	}

	/**
	 * Says where the remembered choices are kept from now on; the application calls it once, with its settings.
	 *
	 * @param kept the store that every later question and choice goes to; not null
	 */
	public static synchronized void setStore(Store kept) {
		store = kept;
	}

	/** @return the id of the remembered reader of the file, or null */
	public static synchronized String remembered(File file) {
		return store.get(file.toString());
	}

	/** Remembers the reader of the file, or forgets it if the id is null. */
	public static synchronized void remember(File file, String id) {
		store.set(file.toString(), id);
	}

	/** @return the id of the reader that the file was last read or written with, else the remembered one; or null */
	public static synchronized String inUse(File file) {
		String id = IN_USE.get(file.toString());
		return id == null ? remembered(file) : id;
	}

	/**
	 * Says that the file was just read or written with this reader. A choice remembered for the file is replaced by it,
	 * since the old one may no longer read what was saved; where nothing was remembered, nothing is from now on.
	 */
	public static synchronized void used(File file, String id) {
		IN_USE.put(file.toString(), id);
		if (remembered(file) != null) {
			remember(file, id);
		}
	}

	/** The next {@link #takeAskAgain(File)} of the file says yes. */
	public static synchronized void askAgain(File file) {
		askAgain = file.toString();
	}

	/** @return whether the user asked to choose the reader of the file again; only once */
	public static synchronized boolean takeAskAgain(File file) {
		boolean yes = file.toString().equals(askAgain);
		if (yes) {
			askAgain = null;
		}
		return yes;
	}
}
