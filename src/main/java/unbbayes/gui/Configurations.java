package unbbayes.gui;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class Configurations implements Serializable{

	/**
	 * Number of the version of the configurations... Be carefull
	 */
	private static final long serialVersionUID = 1L;

	//Eagle Loader
	private boolean eagleLoaderEnable; 
	
	private boolean preLoaderPowerloom; 
	private boolean preloaderProtege; 

	private static final int MAX_RECENT_FILE_LIST = 10;  
	
	
	//Files controller
	private List<String> previewOpenFiles; 
	/** When each of them was opened last, in milliseconds; null in a file that an earlier version wrote (#2992). */
	private Map<String, Long> previewOpenedAt;

	/** The reader that the user chose for a file, by {@link unbbayes.io.BaseIO#getReaderId()}; kept with the recent files. */
	private Map<String, String> readers;
	/** The file that <i>File &gt; Open as</i> is opening, which asks again. */
	private transient String askAgain;

	/** The reader of each file opened by a choice in this run, remembered or not. */
	private transient Map<String, String> inUse;

	public Configurations(){
	}

	/** @return the id of the reader that was chosen for the file in this run, or else the remembered one; or null */
	public String getReaderInUse(String file) {
		String id = inUse == null ? null : inUse.get(file);
		return id == null ? getReader(file) : id;
	}

	/** Keeps, for this run only, the reader that the file was opened with. */
	public void setReaderInUse(String file, String id) {
		if (inUse == null) {
			inUse = new HashMap<String, String>();
		}
		inUse.put(file, id);
	}

	/** @return the id of the reader that the user chose for the file, or null */
	public String getReader(String file) {
		return readers == null ? null : readers.get(file);
	}

	/** Remembers the reader for the file, or forgets it if the id is null. */
	public void setReader(String file, String id) {
		if (readers == null) {
			readers = new HashMap<String, String>();
		}
		if (id == null) {
			readers.remove(file);
		} else {
			readers.put(file, id);
		}
	}

	/** The next {@link #takeAskAgain(String)} of the file says yes. */
	public void askAgain(String file) {
		askAgain = file;
	}

	/** @return whether the user asked to choose the reader of the file again; only once */
	public boolean takeAskAgain(String file) {
		boolean yes = file.equals(askAgain);
		if (yes) {
			askAgain = null;
		}
		return yes;
	}

	public boolean isEagleLoaderEnable() {
		return eagleLoaderEnable;
	}

	public void setEagleLoaderEnable(boolean eagleLoaderEnable) {
		this.eagleLoaderEnable = eagleLoaderEnable;
	}

	public boolean isPreLoaderPowerloom() {
		return preLoaderPowerloom;
	}

	public void setPreLoaderPowerloom(boolean preLoaderPowerloom) {
		this.preLoaderPowerloom = preLoaderPowerloom;
	}

	public boolean isPreloaderProtege() {
		return preloaderProtege;
	}

	public void setPreloaderProtege(boolean preloaderProtege) {
		this.preloaderProtege = preloaderProtege;
	}

	public List<String> getPreviewOpenFiles() {
		if(previewOpenFiles==null){
		    previewOpenFiles = new ArrayList();
		}
		return previewOpenFiles; 
	}
	
	/** Puts a file that was opened at the end of the list. If the list is full, the file that was opened longest ago leaves it (#2992). */
	public void addPreviewFile(String name){
		getPreviewOpenFiles().remove(name);
		if (getPreviewOpenFiles().size() >= MAX_RECENT_FILE_LIST) {
			getPreviewOpenFiles().remove(0);
		}
		getPreviewOpenFiles().add(name);
		if (previewOpenedAt == null) {
			previewOpenedAt = new HashMap<String, Long>();
		}
		previewOpenedAt.put(name, System.currentTimeMillis());
		previewOpenedAt.keySet().retainAll(getPreviewOpenFiles());
		if (readers != null) {
			readers.keySet().retainAll(getPreviewOpenFiles());
		}
	}

	/** @return puts the recent files and their days back as they are now, for what is opened without being one, such as an example */
	public Runnable rememberPreviewFiles() {
		List<String> files = new ArrayList<String>(getPreviewOpenFiles());
		Map<String, Long> days = previewOpenedAt == null ? null : new HashMap<String, Long>(previewOpenedAt);
		Map<String, String> chosen = readers == null ? null : new HashMap<String, String>(readers);
		return () -> {
			readers = chosen;
			previewOpenFiles = files;
			previewOpenedAt = days;
		};
	}

	/** @return when this recent file was opened last, in milliseconds, or 0 if that isn't known */
	public long getPreviewOpenedAt(String name) {
		Long time = previewOpenedAt == null ? null : previewOpenedAt.get(name);
		return time == null ? 0 : time;
	}

	public void setPreviewOpenFiles(List<String> previewOpenFiles) {
		this.previewOpenFiles = previewOpenFiles;
	}
	
}
