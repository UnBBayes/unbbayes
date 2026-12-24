package unbbayes.web;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import java.lang.reflect.RecordComponent;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.MethodParameter;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.mvc.method.RequestMappingInfo;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

/**
 * The server never fetches a gallery model or a file at an address for a visitor (#1800, the Uber TL's decision): the
 * visitor's browser does. So no endpoint is about the gallery or a proxy, and none takes an address to read.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class NoGalleryProxyTest {

	@Autowired
	@Qualifier("requestMappingHandlerMapping")
	private RequestMappingHandlerMapping mappings;

	@Test
	void noEndpointFetchesForAVisitor() {
		Map<RequestMappingInfo, HandlerMethod> all = mappings.getHandlerMethods();
		assertFalse(all.isEmpty(), "the service's endpoints are listed");
		all.forEach((info, method) -> {
			for (String path : info.getPatternValues()) {
				assertEquals(List.of(), named(path, Set.of("gallery", "proxy", "fetch", "download-from")), path);
			}
			for (MethodParameter parameter : method.getMethodParameters()) {
				Class<?> type = parameter.getParameterType();
				assertFalse(isAddress(type, parameter.getParameter().getName()), method + " takes an address");
				if (type.isRecord()) { // a request body's fields
					for (RecordComponent field : type.getRecordComponents()) {
						assertFalse(isAddress(field.getType(), field.getName()), method + " takes an address: " + field);
					}
				}
			}
		});
	}

	private static boolean isAddress(Class<?> type, String name) {
		return type == java.net.URI.class || type == java.net.URL.class
				|| Set.of("url", "uri").contains(name.toLowerCase(Locale.ROOT));
	}

	private static List<String> named(String path, Set<String> words) {
		return words.stream().filter(path.toLowerCase(Locale.ROOT)::contains).toList();
	}
}
