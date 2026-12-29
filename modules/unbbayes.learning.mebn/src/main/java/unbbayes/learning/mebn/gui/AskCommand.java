package unbbayes.learning.mebn.gui;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Pattern;

import javax.swing.SwingUtilities;

import org.json.JSONException;

/**
 * Asks with {@code mebn-learning ask} (#3023) or {@code ask-both} (#3024), or saves the rows with {@code save-data} (#4121), a new process for each question. Its files are in a folder of their own that is deleted at the end:
 * they have values of the user's tables. What an UnBBayes leaves that is ended by force is removed when the learning window is opened the next time (#3994).
 */
final class AskCommand implements AskProgram, AskBothProgram, DataProgram {

	private static final String ERROR = "error: ";
	/** UnBBayes with MEBN Learning 0.2.0 and 0.3.0 made these in the system's temporary folder. */
	private static final Pattern OLD = Pattern.compile("mebn-learning-ask\\d+");
	private static final long DAY = 24 * 60 * 60 * 1000L;

	/** The questions that are going on, so that none is left behind when UnBBayes ends. */
	private static final Set<PipelineProcess> GOING = Collections.newSetFromMap(new ConcurrentHashMap<PipelineProcess, Boolean>());

	private final RunFolder folder;
	private final ProgramLocator locator;
	private final LearnRun run;
	private final File places;

	/** @param run the open run, whose Java is used when the user chose one, or null */
	AskCommand(RunFolder folder, ProgramLocator locator, LearnRun run) {
		this(folder, locator, run, places());
	}

	/** @param places where the folders of the questions are made */
	AskCommand(RunFolder folder, ProgramLocator locator, LearnRun run, File places) {
		this.folder = folder;
		this.locator = locator;
		this.run = run;
		this.places = places;
	}

	static File places() {
		return new File(new File(System.getProperty("user.home"), ".unbbayes"), "mebn-learning-questions");
	}

	/** Removes what questions have left whose UnBBayes was ended by force. */
	static void sweep(File places, File temp) throws IOException {
		CheckPlace.sweep(places);
		File[] old = temp.listFiles((dir, name) -> OLD.matcher(name).matches());
		if (old == null || old.length == 0) {
			return;
		}
		Path mine = Files.createTempFile("mebn-learning-owner", null); // whatever this user makes has this owner: on Windows it can be a group
		try {
			for (File dir : old) { // these have no lock, so an UnBBayes of before may still use a new one
				try {
					if (Files.isDirectory(dir.toPath(), LinkOption.NOFOLLOW_LINKS) && System.currentTimeMillis() - dir.lastModified() > DAY
							&& Files.getOwner(dir.toPath(), LinkOption.NOFOLLOW_LINKS).equals(Files.getOwner(mine))) {
						CheckPlace.remove(dir);
					}
				} catch (IOException e) {
					e.printStackTrace(); // it doesn't keep the others; the next start tries again
				}
			}
		} finally {
			Files.delete(mine);
		}
	}

	/** The same, for the places UnBBayes uses, and without waiting for it. */
	static void sweep() {
		Thread t = new Thread("mebn-learning old questions") {
			@Override
			public void run() {
				try {
					AskCommand.sweep(places(), new File(System.getProperty("java.io.tmpdir")));
				} catch (IOException e) {
					e.printStackTrace(); // the next start tries again
				}
			}
		};
		t.setDaemon(true);
		t.start();
	}

	static boolean isAnyGoing() {
		return !GOING.isEmpty();
	}

	static void cancelAll() {
		for (PipelineProcess p : GOING) {
			p.cancel();
		}
	}

	/** @return the arguments after the program's own; the folder gets the file of what was changed */
	List<String> arguments(Question q, File in, File java) throws IOException {
		List<String> all = new ArrayList<String>(Arrays.asList("ask", folder.data().getPath(), folder.theory().getPath(), "--node", q.column, "--row", String.valueOf(q.row)));
		if (q.changes.length() > 0) {
			File known = new File(in, "known.json");
			Files.write(known.toPath(), q.changes.toString().getBytes(StandardCharsets.UTF_8));
			all.addAll(Arrays.asList("--known", known.getPath()));
		}
		if (q.list) {
			all.add("--list");
		} else {
			if (q.before) {
				all.add("--before");
			}
			all.addAll(java(java));
		}
		all.addAll(Arrays.asList("--out", out(in).getPath()));
		return all;
	}

	private static List<String> java(File java) {
		return java != null ? Arrays.asList("--java", java.getPath()) : PipelineRun.ownJava(new File(System.getProperty("java.home")));
	}

	List<String> bothArguments(String node, String thing, File in, File java) {
		List<String> all = new ArrayList<String>(Arrays.asList("ask-both", folder.getDir().getPath(), "--node", node, "--entity", thing));
		all.addAll(java(java));
		all.addAll(Arrays.asList("--out", out(in).getPath()));
		return all;
	}

	/** What to ask, as the program's arguments. */
	private interface Arguments {
		List<String> of(File in, File java) throws IOException;
	}

	private static File out(File in) {
		return new File(in, "out.json");
	}

	@Override
	public Runnable ask(final Question question, Asker asker) {
		return start(new Arguments() {
			public List<String> of(File in, File java) throws IOException {
				return arguments(question, in, java);
			}
		}, asker);
	}

	@Override
	public Runnable askBoth(final String node, final String thing, Asker asker) {
		return start(new Arguments() {
			public List<String> of(File in, File java) {
				return bothArguments(node, thing, in, java);
			}
		}, asker);
	}

	@Override
	public Runnable facts(Asker asker) {
		return start(new Arguments() {
			public List<String> of(File in, File java) {
				return Arrays.asList("save-data", folder.getDir().getPath(), "--facts", out(in).getPath());
			}
		}, asker);
	}

	@Override
	public Runnable write(final String name, final String model, Asker asker) {
		return start(new Arguments() {
			public List<String> of(File in, File java) {
				return Arrays.asList("save-data", folder.getDir().getPath(), new File(in, name).getPath(), "--model-name", model);
			}
		}, name, asker);
	}

	private Runnable start(Arguments question, Asker asker) {
		return start(question, null, asker);
	}

	/** @param made the name of the file that the program makes instead of an answer, or null */
	private Runnable start(final Arguments question, final String made, final Asker asker) {
		final PipelineProcess[] process = new PipelineProcess[1];
		final boolean[] cancelled = new boolean[1]; // on the Swing thread
		final List<String> program = new ArrayList<String>();
		if (run != null && run.fake != null) {
			program.addAll(run.fake);
		} else {
			File located = locator.locate();
			if (located == null) {
				SwingUtilities.invokeLater(new Runnable() {
					public void run() {
						if (!cancelled[0]) {
							asker.answered(Reply.NO_PROGRAM);
						}
					}
				});
				return new Runnable() {
					public void run() {
						cancelled[0] = true;
					}
				};
			}
			program.add(located.getAbsolutePath());
		}
		final File java = run == null ? null : run.getJava();
		Thread t = new Thread("mebn-learning ask") {
			@Override
			public void run() {
				final Reply reply = reply(program, question, made, java, process);
				SwingUtilities.invokeLater(new Runnable() {
					public void run() {
						if (!cancelled[0]) {
							asker.answered(reply);
						}
					}
				});
			}
		};
		t.setDaemon(true); // closing UnBBayes doesn't wait for it
		t.start();
		return new Runnable() {
			public void run() {
				cancelled[0] = true;
				synchronized (process) {
					if (process[0] == null) {
						process[0] = new PipelineProcess(Collections.<String>emptyList(), null);
					}
					process[0].cancel(); // one that hasn't started yet won't
				}
			}
		};
	}

	private Reply reply(List<String> program, Arguments question, String made, File java, PipelineProcess[] process) {
		CheckPlace place = null;
		PipelineProcess p = null;
		try {
			place = CheckPlace.make(places, new File(places, "asked"));
			File in = place.getDir();
			List<String> argv = new ArrayList<String>(program);
			argv.addAll(question.of(in, java));
			p = new PipelineProcess(argv, folder.getDir());
			synchronized (process) {
				if (process[0] != null) {
					return new Reply(null, "");
				}
				process[0] = p;
			}
			final List<String> lines = new ArrayList<String>();
			GOING.add(p);
			int code = p.run(new PipelineProcess.LineSink() {
				public void line(String line) {
					lines.add(line);
				}
			});
			if (code == 0 && made != null) {
				return new Reply(null, null, Files.readAllBytes(new File(in, made).toPath()));
			}
			return code == 0 && out(in).isFile() ? new Reply(AskTables.read(out(in)), null) : new Reply(null, why(lines, code));
		} catch (IOException e) {
			return new Reply(null, String.valueOf(e.getMessage()));
		} catch (JSONException e) {
			return new Reply(null, String.valueOf(e.getMessage()));
		} catch (Throwable e) { // too little memory, for example: the page must not wait for ever
			e.printStackTrace();
			return new Reply(null, e.toString());
		} finally {
			if (place != null) {
				try {
					place.remove();
				} catch (IOException e) {
					e.printStackTrace(); // it goes at the next start
				}
			}
			if (p != null) {
				GOING.remove(p); // last: when UnBBayes ends, it waits for this
			}
		}
	}

	/** @return the program's last error, or its last line when it names none */
	static String why(List<String> lines, int code) {
		for (int i = lines.size() - 1; i >= 0; i--) {
			int at = lines.get(i).indexOf(ERROR);
			if (at >= 0 && lines.get(i).startsWith("mebn-learning")) {
				return lines.get(i).substring(at + ERROR.length());
			}
		}
		return lines.isEmpty() ? "exit " + code : lines.get(lines.size() - 1);
	}
}
