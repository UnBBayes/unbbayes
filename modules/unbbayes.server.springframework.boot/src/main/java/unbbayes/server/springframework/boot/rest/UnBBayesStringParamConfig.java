package unbbayes.server.springframework.boot.rest;

import java.util.Collections;
import java.util.List;
import java.util.Optional;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.MethodParameter;
import org.springframework.http.converter.HttpMessageConverter;
import org.springframework.http.converter.StringHttpMessageConverter;
import org.springframework.web.bind.support.WebDataBinderFactory;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.method.annotation.RequestParamMethodArgumentResolver;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.method.support.HandlerMethodArgumentResolverComposite;
import org.springframework.web.method.support.ModelAndViewContainer;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;
import org.springframework.web.servlet.mvc.method.annotation.RequestResponseBodyMethodProcessor;

import unbbayes.server.springframework.boot.rest.annotations.StringRequestParamOrBody;

/**
 * This is a spring configuration component for customizing the MVC behavior of
 * REST web services. For instance, we use it to resolve custom annotations that
 * can read HTTP request body (often a JSON String) or parameters (i.e.,
 * get/post query parameters) as a String argument for the REST controller.
 * 
 * @author Shou Matsumoto
 * 
 * @see unbbayes.server.springframework.boot.rest.UnBBayesRestController
 * @see unbbayes.server.springframework.boot.rest.annotations.StringRequestParamOrBody
 */
@Configuration
public class UnBBayesStringParamConfig implements WebMvcConfigurer {

	private Logger logger = LoggerFactory.getLogger(getClass());

	/**
	 * Handle request parameters or request body as simple {@link String}
	 */
	private HttpMessageConverter<String> defaultConverter = new StringHttpMessageConverter();

	/**
	 * Injects a simple String converter by default.
	 * 
	 * @see #getDefaultConverter()
	 */
	@Override
	public void configureMessageConverters(List<HttpMessageConverter<?>> converters) {
		converters.add(getDefaultConverter());
	}

	/**
	 * All composite objects included in {@link #addArgumentResolvers(List)} will
	 * use this method to check if a parameter is supported.
	 * 
	 * @see HandlerMethodArgumentResolver#supportsParameter(MethodParameter)
	 */
	public boolean supportsParameter(MethodParameter parameter) {
		return parameter.getParameterAnnotation(StringRequestParamOrBody.class) != null;
	}

	/**
	 * Injects a {@link RequestParamMethodArgumentResolver} (to handle request
	 * parameters) and a {@link RequestResponseBodyMethodProcessor} (to handle
	 * request body).
	 * 
	 * @see #getDefaultConverter()
	 */
	@Override
	public void addArgumentResolvers(List<HandlerMethodArgumentResolver> resolvers) {

		// create a composite resolver that supports the custom annotation
		HandlerMethodArgumentResolverComposite composite = new CustomHandlerMethodArgumentResolverComposite();

		composite.clear();

		// Make sure the composite resolver can resolve request param and request body

		// Add support for input passed in request params (query/form params)
		composite.addResolver(new RequestParamMethodArgumentResolver(
				// do not auto-resolve those arguments without annotations
				false) {
			@Override
			public boolean supportsParameter(MethodParameter parameter) {
				// just call the same method
				return UnBBayesStringParamConfig.this.supportsParameter(parameter);
			}
		});

		// Add support for input passed in request body
		composite.addResolver(new RequestResponseBodyMethodProcessor(Collections.singletonList(
				// reuse the same string message converter
				getDefaultConverter())) {
			@Override
			public boolean supportsParameter(MethodParameter parameter) {
				// just call the same method
				return UnBBayesStringParamConfig.this.supportsParameter(parameter);
			}
		});

		resolvers.add(composite);
	}

	/**
	 * A custom argument resolver that can extract a text input parameter either
	 * from a POST /GET query parameter (x-www-form-urlencoded), or from a POST raw
	 * request body. For the REST controller, it will be transparent whether a text
	 * parameter was passed as a form query parameter or a POST body.
	 */
	protected class CustomHandlerMethodArgumentResolverComposite extends HandlerMethodArgumentResolverComposite {

		@Override
		public boolean supportsParameter(MethodParameter parameter) {
			// just call the same method
			return UnBBayesStringParamConfig.this.supportsParameter(parameter);
		}

		/** Delegate to all supported resolvers instead of running only the 1st match */
		@Override
		public Object resolveArgument(MethodParameter parameter, ModelAndViewContainer mavContainer,
				NativeWebRequest webRequest, WebDataBinderFactory binderFactory) throws Exception {

			// extract all solvers that can handle this argument
			List<HandlerMethodArgumentResolver> supportedResolvers = this.getResolvers().stream()
					.filter(item -> item.supportsParameter(parameter)).toList();

			// Do not stop when no resolver was found.
			// Just ignore the parameter...
			if (supportedResolvers.isEmpty()) {
				logger.warn("Ignoring parameter... No resolver found for {}", parameter);
				return Optional.empty();
			}

			// The superclass does not iterate on all solvers,
			// so it may stop with the 1st error/null.
			// Instead, we continue with next resolver if failed or null.
			Optional<Object> resolution = Optional.empty();
			for (HandlerMethodArgumentResolver resolver : supportedResolvers) {
				try {
					Object ret = resolver.resolveArgument(parameter, mavContainer, webRequest, binderFactory);

					// returned value may be Optional or Object
					if (ret instanceof Optional<?> opt) {
						// Convert Optional<?> to Optional<Object>
						resolution = Optional.ofNullable(opt.orElse(null));
					} else {
						resolution = Optional.ofNullable(ret);
					}
				} catch (Exception e) {
					getLogger().debug("Argument resolver '{}' failed when handling parameter '{}'. Trying next...",
							resolver, parameter, e);
					resolution = Optional.empty();
				}

				// just use the 1st effective non-null resolution
				if (resolution.isPresent()) {
					break;
				}
			}

			// use any resolution
			// (just using the 1st if there are multiple matches)
			return resolution;

		} // end of resolveArgument
	}

	/**
	 * @return the default message converter. By default, it will handle messages as
	 *         {@link String}.
	 */
	public HttpMessageConverter<String> getDefaultConverter() {
		return defaultConverter;
	}

	/**
	 * @param defaultConverter : the default message converter. By default, it will
	 *                         handle messages as {@link String}.
	 */
	public void setDefaultConverter(HttpMessageConverter<String> defaultConverter) {
		this.defaultConverter = defaultConverter;
	}

	/**
	 * @return the logger
	 */
	public Logger getLogger() {
		return logger;
	}

	/**
	 * @param logger the logger to set
	 */
	public void setLogger(Logger logger) {
		this.logger = logger;
	}

}
