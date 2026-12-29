package unbbayes.gallery;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import org.json.JSONArray;
import org.json.JSONObject;
import org.json.JSONTokener;

/**
 * The models File &gt; Open from Gallery offers (issue #1801). They are read from the resource
 * {@code /unbbayes/gallery/catalogue.json}, which {@code tools/gallery/write_java_catalogue.py} writes from the
 * importer's {@code catalogue.py}; a test keeps the two equal.
 */
public final class GalleryCatalogue {

	/** Where the catalogue is in the class path. */
	public static final String RESOURCE = "/unbbayes/gallery/catalogue.json";

	private final List<GalleryEntry> entries;

	private GalleryCatalogue(List<GalleryEntry> entries) {
		this.entries = Collections.unmodifiableList(entries);
	}

	/** @return the bundled catalogue. */
	public static GalleryCatalogue load() throws IOException {
		try (InputStream in = GalleryCatalogue.class.getResourceAsStream(RESOURCE)) {
			if (in == null) {
				throw new IOException("Missing resource " + RESOURCE);
			}
			return parse(new InputStreamReader(in, StandardCharsets.UTF_8));
		}
	}

	/** @return the catalogue written in the JSON that {@code reader} gives. */
	public static GalleryCatalogue parse(Reader reader) throws IOException {
		try {
			JSONObject root = new JSONObject(new JSONTokener(reader));
			if (root.optInt("version") != 1) {
				throw new IOException("Unsupported gallery catalogue version " + root.opt("version"));
			}
			JSONArray models = root.getJSONArray("models");
			List<GalleryEntry> out = new ArrayList<GalleryEntry>();
			for (int i = 0; i < models.length(); i++) {
				JSONObject m = models.getJSONObject(i);
				out.add(new GalleryEntry(m.getString("id"), m.getString("title"), m.getString("url"), pin(m),
						m.getInt("nodes"), m.getInt("arcs"), str(m, "citation"), str(m, "doi"), str(m, "modelBy"),
						m.optString("source", null), str(m, "sourcePage"), m.optString("licence", null), str(m, "licenceEvidence"),
						str(m, "licencePages"), str(m, "note"), str(m, "originalTitle"), str(m, "authors"),
						m.optInt("decisions"), str(m, "about"), str(m, "aboutPt"), str(m, "notePt"), str(m, "changes"), str(m, "terms")));
			}
			return new GalleryCatalogue(out);
		} catch (org.json.JSONException e) {
			throw new IOException("Malformed gallery catalogue: " + e.getMessage(), e);
		}
	}

	/** A catalogue entry must carry a 64-digit SHA-256 pin: nothing unpinned can come from the catalogue (issue #1801). */
	private static String pin(JSONObject m) throws IOException {
		String sha = str(m, "sha256");
		if (sha == null || !sha.matches("[0-9a-fA-F]{64}")) {
			throw new IOException("Gallery catalogue entry " + m.optString("id") + " has no valid sha256 pin");
		}
		return sha;
	}

	private static String str(JSONObject m, String key) {
		return m.isNull(key) ? null : m.optString(key, null);
	}

	/** @return the entries, in catalogue order. */
	public List<GalleryEntry> getEntries() {
		return entries;
	}

	/** @return the entry with this id, or null. */
	public GalleryEntry find(String id) {
		for (GalleryEntry e : entries) {
			if (e.getId().equals(id)) {
				return e;
			}
		}
		return null;
	}
}
