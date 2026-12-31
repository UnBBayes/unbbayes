package unbbayes.util.extension.install;

import java.io.ByteArrayInputStream;
import java.io.DataInputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.net.URL;
import java.net.URLConnection;
import java.net.URLStreamHandler;
import java.nio.charset.StandardCharsets;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

import org.java.plugin.registry.ManifestProcessingException;
import org.java.plugin.registry.MatchingRule;
import org.java.plugin.registry.PluginDescriptor;
import org.java.plugin.registry.PluginPrerequisite;
import org.java.plugin.registry.PluginRegistry;
import org.java.plugin.registry.Version;
import org.json.JSONException;
import org.json.JSONObject;

import unbbayes.util.Debug;
import unbbayes.util.extension.loader.PluginLoaders;

/**
 * A plug-in as it is on the disk now. One that this package installed is one copy for the whole ZIP, which can have several folders, each
 * with a plug-in. For everything else, each folder is a copy of its own.
 * <p>
 * <b>Not yet public API.</b>
 */
public final class PluginCopy {

	/** The folder for the notes of what this package installed, inside the folder for plug-ins. */
	static final String INSTALLED = ".installed";
	static final String MANIFEST = "plugin.xml";
	/** the id under which UnBBayes itself is a plug-in; the loader has the same */
	static final String CORE = "unbbayes.util.extension.core";

	private final String key;
	private final String name;
	private final String version;
	private final boolean installed;
	private final boolean changeable;
	private final List<String> folders;
	private final PluginNeed unbbayes;
	private final Map<String, Version> contains;
	private final Map<String, PluginNeed> needs;
	/** the folder that has its folders */
	private final Path root;
	/** whether it is in the folder that UnBBayes 4 uses too */
	private final boolean shared;
	/** as its <code>plugin.xml</code> names it; null if it names nobody */
	private final String author;

	private PluginCopy(String key, String name, String version, boolean installed, boolean changeable, List<String> folders,
			PluginNeed unbbayes, Map<String, Version> contains, Map<String, PluginNeed> needs, Path root, boolean shared, String author) {
		this.key = key;
		this.name = name;
		this.version = version;
		this.installed = installed;
		this.changeable = changeable;
		this.folders = Collections.unmodifiableList(folders);
		this.unbbayes = unbbayes;
		this.contains = Collections.unmodifiableMap(contains);
		this.needs = Collections.unmodifiableMap(needs);
		this.root = root;
		this.shared = shared;
		this.author = author;
	}

	/**
	 * @param plugins the folder for the user's plug-ins, see {@link PluginInstaller#getFolder(int)}
	 * @return what is there, in the order of the names of the folders; empty if there is no such folder. A folder whose
	 *         <code>plugin.xml</code> can't be read is left out, as UnBBayes doesn't load it either. One that only our loader
	 *         refuses (#2395) is in the list, so that it can be removed
	 */
	public static List<PluginCopy> readUserFolder(File plugins) throws IOException {
		return read(plugins.toPath().toAbsolutePath().normalize(), true, false);
	}

	/** Reads a folder that this package never changes, such as the one of the UnBBayes download. */
	public static List<PluginCopy> readOtherFolder(File plugins) throws IOException {
		return read(plugins.toPath().toAbsolutePath().normalize(), false, false);
	}

	/** Reads the folder that UnBBayes 4 uses too. This package never changes it either. */
	public static List<PluginCopy> readSharedFolder(File plugins) throws IOException {
		return read(plugins.toPath().toAbsolutePath().normalize(), false, true);
	}

	private static List<PluginCopy> read(Path plugins, boolean changeable, boolean shared) throws IOException {
		List<PluginCopy> copies = new ArrayList<PluginCopy>();
		if (!Files.isDirectory(plugins)) {
			return copies;
		}
		Map<String, Path> all = new TreeMap<String, Path>();
		try (DirectoryStream<Path> each = Files.newDirectoryStream(plugins)) {
			each.forEach(one -> all.put(one.getFileName().toString(), one));
		}
		Set<String> noted = new HashSet<String>();
		if (changeable && Files.isDirectory(plugins.resolve(INSTALLED))) {
			Map<String, Path> notes = new TreeMap<String, Path>();
			try (DirectoryStream<Path> each = Files.newDirectoryStream(plugins.resolve(INSTALLED), "*.json")) {
				each.forEach(one -> notes.put(one.getFileName().toString(), one));
			}
			for (Path note : notes.values()) {
				PluginCopy copy = readInstalled(note, all, plugins);
				if (copy != null) {
					copies.add(copy);
					noted.addAll(copy.folders);
				}
			}
		}
		for (Map.Entry<String, Path> each : all.entrySet()) {
			PluginDescriptor plugin = noted.contains(each.getKey()) ? null : descriptor(each.getValue(), manifest(each.getValue()));
			if (plugin != null) {
				Reader reader = new Reader();
				reader.add(plugin);
				// a slash is in no name of a ZIP, so the keys of the two kinds are never the same
				copies.add(new PluginCopy((changeable ? each.getKey() : each.getValue().toString()) + "/", plugin.getId(),
						plugin.getVersion().toString(), false, changeable, Collections.singletonList(each.getKey()), reader.unbbayes,
						reader.contains, reader.needs, plugins, shared, getAuthor(plugin)));
			}
		}
		return copies;
	}

	/** @return null if the note doesn't fit what is there: then the folders count as added by hand */
	private static PluginCopy readInstalled(Path note, Map<String, Path> all, Path root) {
		try {
			JSONObject text = new JSONObject(new String(Files.readAllBytes(note), StandardCharsets.UTF_8));
			JSONObject folders = text.getJSONObject("folders");
			JSONObject files = text.getJSONObject("files");
			List<String> names = new ArrayList<String>();
			Reader reader = new Reader();
			for (String published : new TreeSet<String>(folders.keySet())) {
				String folder = folders.getString(published);
				byte[] manifest = all.containsKey(folder) ? manifest(all.get(folder)) : null;
				// somebody can have unzipped another version over it
				if (manifest != null && sha256(manifest).equals(files.optString(published + "/" + MANIFEST))) {
					PluginDescriptor plugin = descriptor(all.get(folder), manifest);
					if (plugin != null) {
						reader.add(plugin);
						names.add(folder);
					}
				}
			}
			if (names.isEmpty()) {
				return null;
			}
			String name = text.getString("name");
			if (!note.getFileName().toString().equals(name + ".json")) {
				throw new JSONException("the note is for " + name);
			}
			return new PluginCopy(name, name, text.getString("version"), true, true, names, reader.unbbayes, reader.contains, reader.needs, root, false, null);
		} catch (IOException | JSONException e) {
			Debug.println(PluginCopy.class, "Can't read " + note, e);
			return null;
		}
	}

	private static String getAuthor(PluginDescriptor plugin) {
		String name = plugin.getVendor();
		return name == null || name.trim().isEmpty() ? null : name.trim();
	}

	/** @return where its folders are, each with one plug-in */
	List<File> getFiles() {
		List<File> all = new ArrayList<File>();
		folders.forEach(each -> all.add(root.resolve(each).toFile()));
		return all;
	}

	/** @return whether it is in the folder that UnBBayes 4 uses too */
	boolean isShared() {
		return shared;
	}

	/** @return whether it is in the folder of UnBBayes itself */
	boolean isInProgram() {
		return !changeable && !shared;
	}

	/** @return who made it, for one that was added by hand; null if it doesn't say so */
	String getAuthor() {
		return author;
	}

	/** @return the name of the ZIP that a note is about; null if it can't be read, or if that is no name for a file */
	static String getNameIn(Path note) {
		try {
			String name = new JSONObject(new String(Files.readAllBytes(note), StandardCharsets.UTF_8)).getString("name");
			return name.matches("[A-Za-z0-9._-]+") ? name : null;
		} catch (IOException | JSONException e) {
			Debug.println(PluginCopy.class, "Can't read " + note, e);
			return null;
		}
	}

	/** Puts together what the plug-ins of one copy hold and need. */
	private static final class Reader {

		private PluginNeed unbbayes = PluginNeed.ANY;
		private final Map<String, Version> contains = new LinkedHashMap<String, Version>();
		private final Map<String, PluginNeed> needs = new LinkedHashMap<String, PluginNeed>();

		private void add(PluginDescriptor plugin) {
			contains.put(plugin.getId(), plugin.getVersion());
			// one that names no version was made for UnBBayes 4, see UnBBayesPluginContextHolder; UnBBayes itself needs no UnBBayes
			PluginNeed own = plugin.getId().equals(CORE) ? PluginNeed.ANY : PluginNeed.from(new Version(4, 0, 0, null), true);
			for (PluginPrerequisite each : plugin.getPrerequisites()) {
				Version from = each.getPluginVersion();
				// the rarer rules EQUAL and EQUIVALENT allow less than this. The loader is stricter then, and says so
				PluginNeed need = from == null ? PluginNeed.ANY
						: PluginNeed.from(from, each.getMatchingRule() != MatchingRule.GREATER_OR_EQUAL);
				if (each.getPluginId().equals(CORE)) {
					// UnBBayes itself takes only the same major version, also from "greater-or-equal" (#5116), see PluginCopies
					own = from == null || from.getMajor() == 0 ? own : PluginNeed.from(from, true);
				} else if (!each.isOptional()) {
					PluginNeed other = needs.get(each.getPluginId());
					if (other == null || other.getFrom() == null || from != null && from.compareTo(other.getFrom()) > 0) {
						needs.put(each.getPluginId(), need);
					}
				}
			}
			if (unbbayes.getFrom() == null || own.getFrom() != null && own.getFrom().compareTo(unbbayes.getFrom()) > 0) {
				unbbayes = own;
			}
		}
	}

	/** @return the bytes of its plugin.xml; null if it isn't a plug-in */
	private static byte[] manifest(Path plugin) {
		try {
			if (Files.isDirectory(plugin)) {
				Path manifest = plugin.resolve(MANIFEST);
				return Files.isRegularFile(manifest) ? Files.readAllBytes(manifest) : null;
			}
			String name = plugin.getFileName().toString().toLowerCase(Locale.ROOT);
			if (!name.endsWith(".zip") && !name.endsWith(".jar")) {
				return null;
			}
			// not through a jar: address, which would keep the file open, so that Windows couldn't move it
			try (ZipFile zip = new ZipFile(plugin.toFile())) {
				ZipEntry entry = zip.getEntry(MANIFEST);
				if (entry == null) {
					return null;
				}
				byte[] bytes = new byte[(int) entry.getSize()];
				try (DataInputStream in = new DataInputStream(zip.getInputStream(entry))) {
					in.readFully(bytes);
				}
				return bytes;
			}
		} catch (IOException e) {
			Debug.println(PluginCopy.class, "Can't read " + plugin, e);
			return null;
		}
	}

	private static String sha256(byte[] bytes) {
		MessageDigest digest = PluginDownload.sha256();
		digest.update(bytes);
		return PluginDownload.hex(digest);
	}

	/** Reads it as the loader does, with its reader, and also what our loader refuses for the form of its manifest. */
	private static PluginDescriptor descriptor(Path plugin, byte[] manifest) {
		if (manifest == null) {
			return null;
		}
		try {
			URL address = new URL("memory", "", -1, "/" + MANIFEST, new URLStreamHandler() {
				@Override
				protected URLConnection openConnection(URL url) {
					return new URLConnection(url) {
						@Override
						public void connect() {
							// there is nothing to connect to
						}

						@Override
						public InputStream getInputStream() {
							return new ByteArrayInputStream(manifest);
						}
					};
				}
			});
			PluginRegistry registry = PluginLoaders.newListingRegistry();
			registry.register(new URL[] { address });
			Collection<PluginDescriptor> found = registry.getPluginDescriptors();
			return found.isEmpty() ? null : found.iterator().next();
		} catch (IOException | ManifestProcessingException e) {
			Debug.println(PluginCopy.class, "Can't read the " + MANIFEST + " of " + plugin, e);
			return null;
		}
	}

	/** @return what a change of this copy is called, see {@link WaitingChange#getKey()} */
	public String getKey() {
		return key;
	}

	/** @return the name of the ZIP; for one that this package didn't install, the id of the plug-in */
	public String getName() {
		return name;
	}

	public String getVersion() {
		return version;
	}

	/** @return whether this package installed it. If not, somebody added it by hand, or it came with UnBBayes */
	public boolean isInstalled() {
		return installed;
	}

	/** @return whether it is in the user's folder, so that it can be removed */
	public boolean isChangeable() {
		return changeable;
	}

	/** @return the names of its folders, or of its ZIP, in the folder for plug-ins */
	List<String> getFolders() {
		return folders;
	}

	/** @return the versions of UnBBayes that can use it */
	public PluginNeed getUnBBayes() {
		return unbbayes;
	}

	/** @return the plug-ins in it, by id */
	public Map<String, Version> getContains() {
		return contains;
	}

	/** @return what they need of other plug-ins, by id */
	public Map<String, PluginNeed> getNeeds() {
		return needs;
	}

	@Override
	public String toString() {
		return name + " " + version;
	}
}
