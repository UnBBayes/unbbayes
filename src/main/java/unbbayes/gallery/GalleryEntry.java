package unbbayes.gallery;

/**
 * One model the desktop can fetch from its source (issue #1801): where it is, which bytes to expect, and what to
 * show the user before opening it (credit and licence). Immutable; read from the catalogue by {@link GalleryCatalogue}.
 */
public final class GalleryEntry {

	private final String id, title, url, sha256, citation, doi, modelBy, source, sourcePage, licence, licenceEvidence,
			licencePages, note;
	private final int nodes, arcs;

	public GalleryEntry(String id, String title, String url, String sha256, int nodes, int arcs, String citation,
			String doi, String modelBy, String source, String sourcePage, String licence, String licenceEvidence,
			String licencePages, String note) {
		this.id = id;
		this.title = title;
		this.url = url;
		this.sha256 = sha256 == null ? null : sha256.toLowerCase(java.util.Locale.ROOT);
		this.nodes = nodes;
		this.arcs = arcs;
		this.citation = citation;
		this.doi = doi;
		this.modelBy = modelBy;
		this.source = source;
		this.sourcePage = sourcePage;
		this.licence = licence;
		this.licenceEvidence = licenceEvidence;
		this.licencePages = licencePages;
		this.note = note;
	}

	/** @return the short id, such as {@code asia}. */
	public String getId() { return id; }
	/** @return the name shown in the list. */
	public String getTitle() { return title; }
	/** @return where the original file is downloaded from (the gzipped .net). */
	public String getUrl() { return url; }
	/** @return the pinned SHA-256 (lower-case hex) of the downloaded bytes, or null for a free URL (no pin). */
	public String getSha256() { return sha256; }
	/** @return the number of nodes. */
	public int getNodes() { return nodes; }
	/** @return the number of arcs. */
	public int getArcs() { return arcs; }
	/** @return the citation of the model. */
	public String getCitation() { return citation; }
	/** @return the DOI of the model's paper, or null. */
	public String getDoi() { return doi; }
	/** @return who made the model, when it is UnBBayes's own file of someone else's model; else null. */
	public String getModelBy() { return modelBy; }
	/** @return the name of the source repository. */
	public String getSource() { return source; }
	/** @return the page of the model at its source. */
	public String getSourcePage() { return sourcePage; }
	/** @return what the gallery may say about the licence of the file. */
	public String getLicence() { return licence; }
	/** @return where the licence statement comes from. */
	public String getLicenceEvidence() { return licenceEvidence; }
	/** @return the licence of the source's web pages. */
	public String getLicencePages() { return licencePages; }
	/** @return an extra note to show with the model (for example a copy that differs from the original), or null. */
	public String getNote() { return note; }

	@Override
	public String toString() {
		return title;
	}
}
