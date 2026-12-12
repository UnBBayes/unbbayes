package unbbayes.datamining.utils;

import java.io.BufferedInputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.ObjectInputFilter;
import java.io.ObjectInputStream;

/**
 * Opens the files the data-mining tools save with Java serialization (ID3 and C4.5 trees, CNM
 * and neural-network models, batch-evaluation scripts) with an allow-list of classes (#369).
 * A plain {@link ObjectInputStream} creates any serializable class on the class path that the
 * file names, which a crafted file can abuse; this one only accepts UnBBayes classes and the
 * basic JDK value and collection classes these models are made of, and rejects everything else
 * with an {@link java.io.InvalidClassException}.
 */
public final class ModelObjectInput {

	/**
	 * The {@link ObjectInputFilter} pattern for the data-mining model files: UnBBayes classes,
	 * java.lang (String, boxed numbers, Object[]), java.util collections and java.math numbers.
	 * Arrays are checked by their element type; arrays of primitives are allowed.
	 */
	public static final String MODEL_CLASSES = "unbbayes.**;java.lang.*;java.util.*;java.math.*;!*";

	private ModelObjectInput() {
	}

	/** @return the filter {@link #open(File)} and {@link #wrap(InputStream)} install */
	public static ObjectInputFilter filter() {
		return ObjectInputFilter.Config.createFilter(MODEL_CLASSES);
	}

	/** Opens a saved model or script file for reading, with the allow-list installed. */
	public static ObjectInputStream open(File file) throws IOException {
		return wrap(new BufferedInputStream(new FileInputStream(file)));
	}

	/** Wraps a stream in an {@link ObjectInputStream} with the allow-list installed. */
	public static ObjectInputStream wrap(InputStream in) throws IOException {
		ObjectInputStream objectIn = new ObjectInputStream(in);
		objectIn.setObjectInputFilter(filter());
		return objectIn;
	}
}
