package unbbayes.gui.mebn.editor;

import unbbayes.controller.mebn.ModelController;

/** What a node, an MFrag or a model can't be called, whether the user types the name or a plug-in gives it. */
final class Names {

	private Names() {
	}

	/** @return why the file can't have this name, in the user's words, or null if it can. It says nothing of names that are taken */
	static String problem(String name, Words words) {
		if (name == null || name.isEmpty()) {
			return words.get("nameEmpty");
		}
		if (ModelController.isFileName(name)) {
			return null;
		}
		// the same name after a letter is right when only the digit at its start is wrong
		return words.get(ModelController.isFileName("a" + name) ? "nameDigit" : "nameLetters");
	}
}
