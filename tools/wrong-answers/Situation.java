/** The situations of #4275, in which each method is tried. */
enum Situation {
	NOTHING("nothing entered"),
	STATE("one finding"),
	NOT("not this state"),
	UNCERTAIN("an uncertain finding"),
	NEW_PROBABILITIES("new probabilities"),
	SEVERAL("several, one after another"),
	TAKEN_BACK("one taken back"),
	CLEARED("Clear evidence"),
	CONTRADICTION("can't all be true"),
	TABLE("a changed table"),
	ARC("a changed arc"),
	EARLY("stopped early"),
	SAVED("saved and opened again");

	final String text;

	Situation(String text) {
		this.text = text;
	}
}
