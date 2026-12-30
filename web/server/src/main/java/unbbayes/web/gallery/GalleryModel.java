package unbbayes.web.gallery;

import java.util.List;

/**
 * One version of a gallery model (#1339): a file of the repository with its credit and its starting evidence. A version
 * never changes; a change to the file, its evidence, licence or source is a new version with a new entry.
 *
 * @param id       the model's id, such as {@code asia}
 * @param version  1, 2, ...
 * @param title    the model's name, which a copy gets too
 * @param file     the file's name, which the reader goes by (XMLBIF or Hugin)
 * @param sha256   of the file's bytes with line ends as {@code \n}
 * @param authors  who made the model
 * @param year     when; null if not known
 * @param citation what to cite
 * @param doi      null if it has none
 * @param source   the page it comes from
 * @param licence  why we may serve it
 * @param changes  how our file differs from the original; null if it doesn't
 * @param evidence the starting findings, each {@code {"node": ..., "finding": ...}}; empty for none
 * @param content  the file's bytes
 */
public record GalleryModel(String id, int version, String title, String file, String sha256, String authors, Integer year,
		String citation, String doi, String source, String licence, String changes, List<Finding> evidence,
		byte[] content) {

	/** One starting finding. */
	public record Finding(String node, String finding) {
	}

	/** The fixed name of this version, such as {@code asia@1}. */
	public String ref() {
		return id + "@" + version;
	}
}
