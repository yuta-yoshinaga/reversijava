package jp.gr.java_conf.yuta_yoshinaga.reversi.controller;

import java.io.IOException;

import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/** Reports the source revision used to build this deployment. */
@WebServlet("/version")
public class VersionServlet extends HttpServlet {
	private static final long serialVersionUID = 1L;			//!< シリアルバージョン
	private final String version;			//!< The revision, or unknown

	/** Reads the revision supplied by Render at container startup. */
	public VersionServlet() {
		this(System.getenv("RENDER_GIT_COMMIT"));
	}

	/**
	 * Creates a servlet for the supplied revision.
	 * @param version revision from the deployment environment, or null when unset
	 */
	public VersionServlet(String version) {
		this.version = version == null || version.isEmpty() ? "unknown" : version;
	}

	/**
	 * Writes the deployment revision without creating a session.
	 * @param request HTTP request
	 * @param response HTTP response
	 * @throws IOException if the response cannot be written
	 */
	@Override
	protected void doGet(HttpServletRequest request, HttpServletResponse response) throws IOException {
		response.setContentType("text/plain");
		response.setCharacterEncoding("utf-8");
		response.setHeader("Cache-Control", "no-store");
		response.getWriter().append(version).append('\n');
	}
}
