package unbbayes.server.springframework.boot.rest.annotations;

import static java.lang.annotation.ElementType.PARAMETER;
import static java.lang.annotation.RetentionPolicy.RUNTIME;

import java.lang.annotation.Retention;
import java.lang.annotation.Target;

/**
 * Custom annotation that should behave as an aggregation of
 * {@link org.springframework.web.bind.annotation.RequestParam} and
 * {@link org.springframework.web.bind.annotation.RequestBody} for
 * {@link java.lang.String} data.
 * 
 * @author Shou Matsumoto
 */
@Retention(RUNTIME)
@Target(PARAMETER)
public @interface StringRequestParamOrBody {
	// No arguments
}
