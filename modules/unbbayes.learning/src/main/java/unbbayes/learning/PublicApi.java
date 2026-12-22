package unbbayes.learning;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Marks a class or interface of the Learning module as public API (issue #1720): other modules, such as
 * {@code unbbayes.learning.mebn}, build on it, so its public and protected members stay as they are within
 * a major version. Adding a member is compatible, and removing or changing one is a break. The
 * {@code PublicApiTest} pins both on purpose: it compares each marked class with the list in
 * {@code src/test/resources/unbbayes/learning/public-api.txt} and fails on any difference, so a new member is
 * added to the list in the same change (the diff of the list is the review), while a removed or changed line
 * is a break for every module that uses the class and needs a new major version of Learning and the
 * Uber TL's review ({@code gate:tl}).
 * <p>
 * Every marked class is also named in the test's list of marked classes, and the test fails if the two differ.
 * <p>
 * Only the classes named in the issue carry this mark; the rest of the module is internal and may change
 * (Learning 2.0.0's API design is #1154).
 */
@Documented
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.TYPE)
public @interface PublicApi {
}
