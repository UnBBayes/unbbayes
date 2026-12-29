package unbbayes.web.gallery;

import java.io.IOException;
import java.io.InputStream;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.json.JSONArray;
import org.json.JSONObject;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

import unbbayes.web.network.NetworkService;

/**
 * The gallery's models (#1339), read from the jar: {@code gallery/models.json} lists every version there has ever been,
 * and {@code gallery/files} has their files. Nothing is written to the database, so a preview of a new release can't
 * publish a model early. Models that a maintainer publishes, and unpublishing, come later (#1361 to #1364).
 */
@Component
public class Gallery {

	/** {@code id@version}; the version has no leading zero. */
	private static final Pattern REF = Pattern.compile("([a-z0-9][a-z0-9-]{0,39})@([1-9][0-9]{0,5})");

	private final Map<String, GalleryModel> models = new LinkedHashMap<>();

	public Gallery() {
		for (GalleryModel model : read()) {
			if (models.put(model.ref(), model) != null) {
				throw new IllegalStateException("gallery model " + model.ref() + " is listed twice");
			}
		}
	}

	/** The model version named {@code id@version}; empty if there is none. */
	public Optional<GalleryModel> find(String ref) {
		return ref == null || !REF.matcher(ref).matches() ? Optional.empty() : Optional.ofNullable(models.get(ref));
	}

	/** The newest version of the model {@code id}. */
	public Optional<GalleryModel> newest(String id) {
		return models.values().stream().filter(model -> model.id().equals(id))
				.max(Comparator.comparingInt(GalleryModel::version));
	}

	/** Every version of every model, in the manifest's order. */
	public List<GalleryModel> versions() {
		return List.copyOf(models.values());
	}

	/** The newest version of every model, in the manifest's order. */
	public List<GalleryModel> list() {
		List<GalleryModel> ret = new ArrayList<>();
		models.values().stream().map(GalleryModel::id).distinct().forEach(id -> newest(id).ifPresent(ret::add));
		return ret;
	}

	/** What a copy of this version adds to its file: its version, name and starting findings. */
	public NetworkService.FromGallery asCopied(GalleryModel model) {
		JSONArray evidence = new JSONArray();
		model.evidence().forEach(finding -> evidence.put(new JSONObject().put("node", finding.node()).put("finding", finding.finding())));
		return new NetworkService.FromGallery(model.ref(), model.title(), evidence);
	}

	/** Whether {@code ref} is written as {@code id@version}. */
	public static boolean isRef(String ref) {
		Matcher matcher = ref == null ? null : REF.matcher(ref);
		return matcher != null && matcher.matches();
	}

	private static List<GalleryModel> read() {
		JSONArray entries = new JSONArray(new String(resource("gallery/models.json"), java.nio.charset.StandardCharsets.UTF_8));
		List<GalleryModel> ret = new ArrayList<>();
		for (int i = 0; i < entries.length(); i++) {
			JSONObject entry = entries.getJSONObject(i);
			byte[] content = resource("gallery/files/" + entry.getString("file"));
			String sha256 = sha256(content);
			// a file that changed without its entry is another model under the same name: never serve it as that version
			if (!sha256.equals(entry.getString("sha256"))) {
				throw new IllegalStateException("gallery model " + entry.getString("id") + ": " + entry.getString("file")
						+ " is not the file of version " + entry.getInt("version") + " (sha256 " + sha256 + ")");
			}
			JSONArray findings = entry.getJSONArray("evidence");
			List<GalleryModel.Finding> evidence = new ArrayList<>();
			for (int k = 0; k < findings.length(); k++) {
				evidence.add(new GalleryModel.Finding(findings.getJSONObject(k).getString("node"),
						findings.getJSONObject(k).getString("finding")));
			}
			ret.add(new GalleryModel(entry.getString("id"), entry.getInt("version"), entry.getString("title"),
					entry.getString("file"), sha256, entry.getString("authors"),
					entry.isNull("year") ? null : entry.getInt("year"), entry.getString("citation"), text(entry, "doi"),
					entry.getString("source"), entry.getString("licence"), text(entry, "changes"), List.copyOf(evidence),
					content));
		}
		return ret;
	}

	private static String text(JSONObject entry, String key) {
		return entry.isNull(key) ? null : entry.getString(key);
	}

	/** A resource's bytes, with line ends as {@code \n}, so a checkout's settings don't change its sha256. */
	private static byte[] resource(String path) {
		try (InputStream in = new ClassPathResource(path).getInputStream()) {
			// ISO-8859-1 keeps every byte, whatever the file is written in
			return new String(in.readAllBytes(), java.nio.charset.StandardCharsets.ISO_8859_1).replace("\r\n", "\n")
					.getBytes(java.nio.charset.StandardCharsets.ISO_8859_1);
		} catch (IOException e) {
			throw new IllegalStateException("the gallery's " + path + " is not in this build", e);
		}
	}

	private static String sha256(byte[] bytes) {
		try {
			return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
		} catch (NoSuchAlgorithmException e) {
			throw new IllegalStateException(e);
		}
	}
}
