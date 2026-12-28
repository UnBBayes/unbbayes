/**
 * <b>Preview: may change until Learning 2.0.</b> Learning a network without a window (#3130): one request, one run and one
 * result, whatever the method. The design is {@code docs/design/learning-2-api.md}.
 * <ol>
 * <li>{@link unbbayes.learning.api.LearningData} is the table, read from a file or taken from a program.</li>
 * <li>{@link unbbayes.learning.api.LearningRequest} says what to learn and how. It can't change after it is built.</li>
 * <li>{@link unbbayes.learning.api.LearningRun} learns, once, on the thread that calls it.</li>
 * <li>{@link unbbayes.learning.api.LearningResult} has the arcs.</li>
 * </ol>
 */
package unbbayes.learning.api;
