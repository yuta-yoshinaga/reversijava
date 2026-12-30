package jp.gr.java_conf.yuta_yoshinaga.reversi.controller;

import java.io.IOException;

import jakarta.servlet.Filter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
import jakarta.servlet.annotation.WebFilter;
import jakarta.servlet.http.HttpServletResponse;

////////////////////////////////////////////////////////////////////////////////
/// @brief セキュリティヘッダーを設定するフィルター
////////////////////////////////////////////////////////////////////////////////
@WebFilter("/*")
public class SecureHeadersFilter implements Filter {
	////////////////////////////////////////////////////////////////////////////////
	/// @brief レスポンスにセキュリティヘッダーを設定する
	/// @param[in] request サーブレットリクエスト
	/// @param[in] response サーブレットレスポンス
	/// @param[in] chain 次のフィルター処理
	@Override
	public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain)
			throws IOException, ServletException {
		HttpServletResponse httpResponse = (HttpServletResponse) response;
		httpResponse.setHeader("X-Content-Type-Options", "nosniff");
		httpResponse.setHeader("Referrer-Policy", "same-origin");
		chain.doFilter(request, response);
	}
}
