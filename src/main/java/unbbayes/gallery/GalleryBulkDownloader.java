package unbbayes.gallery;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;

/**
 * Get All Gallery Models (issue #1801): downloads every catalogue model, each from its own source on the user's machine,
 * into {@code <folder>/<id>/<id>.net} with a {@code CREDITS.txt} (credit, source, licence, the pinned SHA-256). A model whose
 * source is down, or whose file fails its pin, is skipped and reported; the others carry on. A model already saved with the
 * same pin is not downloaded again.
 */
public class GalleryBulkDownloader {

	/** What happened to one model. */
	public enum State {
		/** Saved now. */
		SAVED,
		/** Already there with the same pin; nothing downloaded. */
		UP_TO_DATE,
		/** Not saved; see {@link Result#getReason()}. */
		SKIPPED,
		/** The run was cancelled before this model. */
		NOT_STARTED
	}

	/** The outcome for one model. */
	public static final class Result {
		private final GalleryEntry entry;
		private final State state;
		private final String reason;
		private final GalleryException.Kind kind;

		Result(GalleryEntry entry, State state, String reason, GalleryException.Kind kind) {
			this.entry = entry;
			this.state = state;
			this.reason = reason;
			this.kind = kind;
		}

		/** @return the model. */
		public GalleryEntry getEntry() { return entry; }
		/** @return what happened. */
		public State getState() { return state; }
		/** @return why it was skipped, or null. */
		public String getReason() { return reason; }
		/** @return the failure kind behind a skip, or null (for the dialog's translated message). */
		public GalleryException.Kind getKind() { return kind; }
	}

	/** Told as the run goes; called from the thread that runs it. */
	public interface Listener {
		/** A model is starting. */
		void started(GalleryEntry entry);
		/** A model is finished. */
		void finished(Result result);
		/** @return true to stop after the current model, keeping what is done. */
		boolean cancelled();
	}

	private final GalleryFetcher fetcher;

	public GalleryBulkDownloader(GalleryFetcher fetcher) {
		this.fetcher = fetcher;
	}

	/** Downloads all the entries into {@code folder}; returns one result per entry, in order. */
	public List<Result> downloadAll(List<GalleryEntry> entries, File folder, Listener listener) {
		List<Result> out = new ArrayList<Result>();
		for (GalleryEntry e : entries) {
			if (listener != null && listener.cancelled()) {
				out.add(new Result(e, State.NOT_STARTED, null, null));
				continue;
			}
			if (listener != null) {
				listener.started(e);
			}
			Result r = one(e, folder);
			out.add(r);
			if (listener != null) {
				listener.finished(r);
			}
		}
		return out;
	}

	private Result one(GalleryEntry e, File folder) {
		File dir = new File(folder, e.getId());
		File net = new File(dir, e.getId() + ".net");
		File credits = new File(dir, "CREDITS.txt");
		try {
			if (net.isFile() && credits.isFile() && new String(Files.readAllBytes(credits.toPath()), StandardCharsets.UTF_8)
					.contains("SHA-256 of the download: " + e.getSha256())) {
				return new Result(e, State.UP_TO_DATE, null, null);
			}
			if (!dir.isDirectory() && !dir.mkdirs()) {
				throw new IOException("Cannot create " + dir);
			}
			fetcher.fetch(e, net, null);
			Files.write(credits.toPath(), creditsText(e).getBytes(StandardCharsets.UTF_8));
			return new Result(e, State.SAVED, null, null);
		} catch (GalleryException ex) {
			return new Result(e, State.SKIPPED, ex.getMessage(), ex.getKind());
		} catch (IOException ex) {
			return new Result(e, State.SKIPPED, ex.getMessage(), null);
		}
	}

	/** @return the text of a model's CREDITS.txt: who made it, where it came from, under what licence, and the pin. */
	static String creditsText(GalleryEntry e) {
		StringBuilder s = new StringBuilder();
		s.append(e.getTitle()).append('\n');
		if (e.getModelBy() != null) {
			s.append("Model by: ").append(e.getModelBy()).append('\n');
		}
		if (e.getOriginalTitle() != null) {
			s.append("Original title: ").append(e.getOriginalTitle()).append('\n');
		}
		if (e.getCitation() != null || e.getDoi() != null) {
			s.append("Citation:");
			if (e.getCitation() != null) {
				s.append(' ').append(e.getCitation());
			}
			if (e.getDoi() != null) {
				s.append(" doi:").append(e.getDoi());
			}
			s.append('\n');
		}
		if (e.getChanges() != null) {
			s.append("Source: ").append(e.getSource()).append(", ").append(e.getSourcePage()).append('\n');
			s.append("File: a copy converted by UnBBayes, ").append(e.getUrl()).append('\n');
		} else {
			s.append("Source: ").append(e.getSource()).append(", ").append(e.getUrl()).append('\n');
		}
		s.append("Licence of the file: ").append(e.getLicence());
		if (e.getLicenceEvidence() != null) {
			s.append(" (").append(e.getLicenceEvidence()).append(')');
		}
		s.append('\n');
		if (e.getLicencePages() != null) {
			s.append("Licence of the source's pages: ").append(e.getLicencePages()).append('\n');
		}
		if (e.getChanges() != null) {
			s.append("What UnBBayes changed: ").append(e.getChanges()).append('\n');
		}
		if (e.getTerms() != null) {
			s.append(e.getTerms()).append('\n');
		}
		if (e.getNote() != null) {
			s.append("Note: ").append(e.getNote()).append('\n');
		}
		s.append("SHA-256 of the download: ").append(e.getSha256()).append('\n');
		s.append("Downloaded ").append(e.getChanges() == null ? "from the source " : "").append("by UnBBayes on this computer and checked against that SHA-256.\n");
		return s.toString();
	}
}
