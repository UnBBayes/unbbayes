package unbbayes.learning;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Marks a class or interface of the Learning module as public API (issue #1720): other modules, such as
 * {@code unbbayes.learning.mebn}, build on it, so its public and protected members stay as they are within
 * a major version. A change that adds a member is fine; one that removes or changes a signature breaks
 * {@code PublicApiTest}, which compares the marked classes with the list in
 * {@code src/test/resources/unbbayes/learning/public-api.txt}. Changing that list is a review decision
 * (the Uber TL's, {@code gate:tl}): it is a break for every module that uses the class, and needs a new
 * major version of Learning.
 * <p>
 * Only the classes named in the issue carry this mark; the rest of the module is internal and may change
 * (Learning 2.0.0's API design is #1154).
 */
@Documented
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.TYPE)
public @interface PublicApi {
}
