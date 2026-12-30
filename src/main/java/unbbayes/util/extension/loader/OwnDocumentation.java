package unbbayes.util.extension.loader;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;

import org.java.plugin.registry.Documentation;
import org.java.plugin.registry.Identity;
import org.w3c.dom.Element;

/** A plug-in's {@code <doc>}: UnBBayes reads its caption. */
final class OwnDocumentation<T extends Identity> implements Documentation<T> {

	private final T owner;
	private final String caption;
	private final String text;
	private final List<Reference<T>> references = new ArrayList<Reference<T>>();

	OwnDocumentation(T owner, Element doc) {
		this.owner = owner;
		String written = Xml.attribute(doc, "caption");
		caption = Xml.isBlank(written) ? "" : written;
		Element body = Xml.child(doc, "doc-text");
		text = body == null ? "" : body.getTextContent();
		for (Element reference : Xml.children(doc, "doc-ref")) {
			final String path = Xml.attribute(reference, "path");
			final String title = Xml.attribute(reference, "caption");
			references.add(new Reference<T>() {
				@Override
				public String getRef() {
					return path;
				}

				@Override
				public String getCaption() {
					return title;
				}

				@Override
				public T getDeclaringIdentity() {
					return OwnDocumentation.this.owner;
				}
			});
		}
	}

	@Override
	public String getCaption() {
		return caption;
	}

	@Override
	public String getText() {
		return text;
	}

	@Override
	public Collection<Reference<T>> getReferences() {
		return Collections.unmodifiableList(references);
	}

	@Override
	public T getDeclaringIdentity() {
		return owner;
	}
}
