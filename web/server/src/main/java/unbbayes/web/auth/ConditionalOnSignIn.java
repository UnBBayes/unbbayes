package unbbayes.web.auth;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

import org.springframework.context.annotation.Condition;
import org.springframework.context.annotation.ConditionContext;
import org.springframework.context.annotation.Conditional;
import org.springframework.core.type.AnnotatedTypeMetadata;

/**
 * A bean that exists only with {@code unbbayes.web.auth.mode=on}. It reads the mode with {@link AuthMode#parse},
 * as {@link AuthProperties} does, so the two can never disagree about a value such as {@code " ON "}.
 */
@Target({ ElementType.TYPE, ElementType.METHOD })
@Retention(RetentionPolicy.RUNTIME)
@Documented
@Conditional(ConditionalOnSignIn.SignInOn.class)
public @interface ConditionalOnSignIn {

	/** True when the mode parses to {@link AuthMode#ON}. */
	class SignInOn implements Condition {
		@Override
		public boolean matches(ConditionContext context, AnnotatedTypeMetadata metadata) {
			return AuthMode.parse(context.getEnvironment().getProperty("unbbayes.web.auth.mode")) == AuthMode.ON;
		}
	}
}
