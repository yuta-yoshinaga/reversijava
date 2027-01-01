package jp.gr.java_conf.yuta_yoshinaga.reversi.test;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.PrintWriter;
import java.io.StringWriter;
import java.lang.reflect.Proxy;
import java.util.HashMap;
import java.util.Map;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.junit.jupiter.api.Test;

import jp.gr.java_conf.yuta_yoshinaga.reversi.controller.VersionServlet;

class VersionServletTest {
	private record Reply(String body, String contentType, String encoding, Map<String, String> headers) {}

	private Reply get(String version) throws Exception {
		StringWriter body = new StringWriter();
		Map<String, String> headers = new HashMap<>();
		String[] contentType = { null };
		String[] encoding = { null };
		HttpServletRequest request = (HttpServletRequest) Proxy.newProxyInstance(getClass().getClassLoader(),
				new Class<?>[] { HttpServletRequest.class }, (proxy, method, args) -> method.getName().equals("getMethod") ? "GET" : null);
		HttpServletResponse response = (HttpServletResponse) Proxy.newProxyInstance(getClass().getClassLoader(),
				new Class<?>[] { HttpServletResponse.class }, (proxy, method, args) -> {
					if (method.getName().equals("getWriter")) return new PrintWriter(body, true);
					if (method.getName().equals("setContentType")) contentType[0] = (String) args[0];
					if (method.getName().equals("setCharacterEncoding")) encoding[0] = (String) args[0];
					if (method.getName().equals("setHeader")) headers.put((String) args[0], (String) args[1]);
					return null;
				});
		new VersionServlet(version).service(request, response);
		return new Reply(body.toString(), contentType[0], encoding[0], headers);
	}

	@Test
	void returnsConfiguredRevisionWithHeaders() throws Exception {
		Reply reply = get("a1b2c3");
		assertEquals("a1b2c3\n", reply.body());
		assertEquals("text/plain", reply.contentType());
		assertEquals("utf-8", reply.encoding());
		assertEquals("no-store", reply.headers().get("Cache-Control"));
	}

	@Test
	void returnsUnknownWhenRevisionIsMissingOrEmpty() throws Exception {
		assertEquals("unknown\n", get(null).body());
		assertEquals("unknown\n", get("").body());
	}
}
