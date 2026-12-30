package unbbayes.util.extension.install;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.regex.Pattern;

import org.java.plugin.registry.Version;

import unbbayes.util.Debug;

/**
 * What the start of UnBBayes does with its own folder for plug-ins, before any plug-in is loaded (#4072): it takes the lock of the folder, makes the
 * changes that wait for the restart and keeps the user's files of what was taken out (#4067, #4068). The lock stays for as long as the program runs,
 * and the plug-in manager uses the same one.
 * <p>
 * <b>Not yet public API.</b>
 */
public final class PluginStart {

	/** How long to wait for the UnBBayes that has just asked for the restart, when something waits for it. */
	private static final long PATIENCE_MS = 5000;

	private PluginStart() {
	}

	/**
	 * Does nothing that can stop the start: what fails is said in the console, and the plug-ins are loaded as they are.
	 * @param folder UnBBayes' own folder for plug-ins, see {@link PluginInstaller#getFolder(int)}
	 * @param program the folder of the plug-ins that came with UnBBayes
	 * @param shared the folder that UnBBayes 4 uses too; it may be <code>folder</code> or null
	 * @param core the version of the UnBBayes that is starting
	 */
	public static void run(File folder, File program, File shared, Version core) {
		try {
			boolean waiting = new File(folder, PluginInstaller.ARRIVING + "/" + PluginExchange.JOURNAL).exists()
					|| new File(folder, PluginInstaller.ARRIVING + "/" + WaitingChanges.CHANGES).exists();
			PluginFolderLock lock = PluginShelf.lock(folder, waiting ? PATIENCE_MS : 0);
			try {
				if (lock.isAlone()) {
					List<PluginCopy> others = new ArrayList<PluginCopy>(PluginCopy.readOtherFolder(program));
					if (shared != null && !shared.getAbsoluteFile().equals(folder.getAbsoluteFile())) {
						others.addAll(PluginCopy.readSharedFolder(shared));
					}
					List<WaitingChange> done = PluginExchange.run(folder, others, core, lock).getDone();
					remember(folder, others, done);
					rememberKept(folder, KeptFiles.keep(folder, KeptFiles.getFolder(), lock));
				}
			} finally {
				lock.started(); // others may start now
			}
		} catch (IOException | RuntimeException e) {
			System.err.println("[WARNING] The changes of plug-ins in " + folder + " weren't made: " + e.getMessage());
			Debug.println(PluginStart.class, "Can't exchange plug-ins in " + folder, e);
		}
	}

	/** The row of a changed plug-in says which of the user's files were kept, and shows them (#4558). */
	static void rememberKept(File folder, Collection<KeptFiles.Kept> kept) {
		StartMemory memory = StartMemory.read(folder);
		boolean has = false;
		for (KeptFiles.Kept each : kept) {
			// NAME-VERSION; a name can have a hyphen itself, so the longest one that fits
			String name = memory.getChanged().keySet().stream().filter(one -> each.getPlugin().matches(Pattern.quote(one) + "-\\d.*"))
					.max(Comparator.comparingInt(String::length)).orElse(null);
			if (name != null) {
				StartMemory.Change done = memory.getChanged().get(name);
				memory.getChanged().put(name, new StartMemory.Change(done.from(), done.isRemoved(), each.getFolder().getAbsolutePath(),
						each.isWhole() ? 0 : each.getFiles().size()));
				has = true;
			}
		}
		if (has) {
			memory.write();
		}
	}

	/** A plug-in that the user removed isn't named at the start any more, also if a copy for UnBBayes 4 stays. */
	private static void remember(File folder, Collection<PluginCopy> others, Collection<WaitingChange> done) {
		StartMemory memory = StartMemory.read(folder);
		boolean forgot = !memory.getChanged().isEmpty();
		memory.getChanged().clear(); // only what this start did is news; what the start before did is over, seen or not (#4558)
		for (WaitingChange each : done) {
			memory.getChanged().put(each.getName(), new StartMemory.Change(each.getVersionBefore(), each.getRelease() == null));
			memory.getRemoved().removeIf(one -> one.startsWith(each.getName() + " ")); // installed again, or removed anew
			if (each.getRelease() == null) {
				others.stream().filter(copy -> copy.getName().equals(each.getName()) || copy.getContains().containsKey(each.getName()))
						.forEach(copy -> memory.getRemoved().add(each.getName() + " " + copy.getVersion()));
			}
		}
		if (forgot || !done.isEmpty()) {
			memory.write();
		}
	}
}
