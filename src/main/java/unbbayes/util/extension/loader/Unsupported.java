package unbbayes.util.extension.loader;

/** For the methods of JPF's interfaces that nothing in UnBBayes calls. */
final class Unsupported {

	private Unsupported() {
	}

	/** @return the exception to throw, naming the method */
	static UnsupportedOperationException method(String name) {
		return new UnsupportedOperationException(name + " isn't supported by UnBBayes' plug-in loader");
	}
}
