package unbbayes.web.homework;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

import org.springframework.context.annotation.Condition;
import org.springframework.context.annotation.ConditionContext;
import org.springframework.context.annotation.Conditional;
import org.springframework.core.type.AnnotatedTypeMetadata;

import unbbayes.web.auth.AuthMode;

/**
 * For the beans of homework (#3892): only with {@code unbbayes.web.homework.enabled=true} on a server with sign-in,
 * since the teacher needs an account. Without them the server answers as for anything that doesn't exist.
 */
@Target({ ElementType.TYPE, ElementType.METHOD })
@Retention(RetentionPolicy.RUNTIME)
@Documented
@Conditional(ConditionalOnHomework.On.class)
public @interface ConditionalOnHomework {

	/** Whether homework is on. */
	class On implements Condition {
		@Override
		public boolean matches(ConditionContext context, AnnotatedTypeMetadata metadata) {
			return context.getEnvironment().getProperty("unbbayes.web.homework.enabled", Boolean.class, false)
					&& AuthMode.parse(context.getEnvironment().getProperty("unbbayes.web.auth.mode")) == AuthMode.ON;
		}
	}
}
