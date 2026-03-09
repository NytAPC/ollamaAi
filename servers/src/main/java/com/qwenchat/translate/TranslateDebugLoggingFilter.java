package com.qwenchat.translate;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.regex.Pattern;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.util.ContentCachingRequestWrapper;
import org.springframework.web.util.ContentCachingResponseWrapper;

@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 20)
public class TranslateDebugLoggingFilter extends OncePerRequestFilter {

  private static final Logger log = LoggerFactory.getLogger(TranslateDebugLoggingFilter.class);
  private static final int PREVIEW_LIMIT = 600;
  private static final Pattern API_KEY_JSON_PATTERN = Pattern.compile("(?i)(\"(?:api_key|apiKey|key)\"\s*:\s*\")[^\"]*(\")");
  private static final Pattern API_KEY_FORM_PATTERN = Pattern.compile("(?i)((?:api_key|apiKey|key)=)[^&\s]*");

  @Override
  protected boolean shouldNotFilter(HttpServletRequest request) {
    String uri = request.getRequestURI();
    return !(uri.startsWith("/api/translate")
        || uri.equals("/v1/chat/completions")
        || uri.equals("/chat/completions")
        || uri.equals("/translate")
        || uri.equals("/detect")
        || uri.equals("/languages"));
  }

  @Override
  protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
      throws ServletException, IOException {
    ContentCachingRequestWrapper wrappedRequest = new ContentCachingRequestWrapper(request);
    ContentCachingResponseWrapper wrappedResponse = new ContentCachingResponseWrapper(response);
    long start = System.currentTimeMillis();

    if (isFormRequest(wrappedRequest)) {
      wrappedRequest.getParameterMap();
    }

    try {
      filterChain.doFilter(wrappedRequest, wrappedResponse);
    } finally {
      long durationMs = System.currentTimeMillis() - start;
      log.info(
          "翻译接口请求：method={} uri={} status={} origin={} userAgent={} accept={} contentType={} query={} params={} body={} durationMs={}",
          wrappedRequest.getMethod(),
          wrappedRequest.getRequestURI(),
          wrappedResponse.getStatus(),
          safeValue(wrappedRequest.getHeader("Origin")),
          safeValue(wrappedRequest.getHeader("User-Agent")),
          safeValue(wrappedRequest.getHeader("Accept")),
          safeValue(wrappedRequest.getContentType()),
          sanitizePayload(safeValue(wrappedRequest.getQueryString())),
          sanitizeParams(wrappedRequest.getParameterMap()),
          requestBodyPreview(wrappedRequest),
          durationMs
      );
      log.info(
          "翻译接口响应：method={} uri={} status={} contentType={} body={}",
          wrappedRequest.getMethod(),
          wrappedRequest.getRequestURI(),
          wrappedResponse.getStatus(),
          safeValue(wrappedResponse.getContentType()),
          responseBodyPreview(wrappedResponse)
      );
      wrappedResponse.copyBodyToResponse();
    }
  }

  private boolean isFormRequest(HttpServletRequest request) {
    String contentType = request.getContentType();
    return StringUtils.hasText(contentType)
        && contentType.toLowerCase().contains("application/x-www-form-urlencoded");
  }

  private String requestBodyPreview(ContentCachingRequestWrapper request) {
    return sanitizePayload(bodyPreview(request.getContentAsByteArray(), request.getCharacterEncoding(), request.getContentType()));
  }

  private String responseBodyPreview(ContentCachingResponseWrapper response) {
    return sanitizePayload(bodyPreview(response.getContentAsByteArray(), response.getCharacterEncoding(), response.getContentType()));
  }

  private String bodyPreview(byte[] body, String encodingName, String contentType) {
    if (body == null || body.length == 0) {
      return "";
    }

    Charset charset = StandardCharsets.UTF_8;
    if (StringUtils.hasText(encodingName) && !shouldForceUtf8(contentType, encodingName)) {
      try {
        charset = Charset.forName(encodingName);
      } catch (Exception ignored) {
        charset = StandardCharsets.UTF_8;
      }
    }
    String text = new String(body, charset).replaceAll("\\s+", " ").trim();
    if (text.length() <= PREVIEW_LIMIT) {
      return text;
    }
    return text.substring(0, PREVIEW_LIMIT) + "...";
  }

  private boolean shouldForceUtf8(String contentType, String encodingName) {
    return StringUtils.hasText(contentType)
        && contentType.toLowerCase().contains("application/json")
        && "ISO-8859-1".equalsIgnoreCase(encodingName);
  }

  private Map<String, String> sanitizeParams(Map<String, String[]> parameterMap) {
    Map<String, String> result = new LinkedHashMap<>();
    parameterMap.forEach((key, values) -> {
      String joined = values == null ? "" : String.join(",", Arrays.stream(values).map(this::shorten).toList());
      if ("api_key".equalsIgnoreCase(key) || "apiKey".equalsIgnoreCase(key) || "key".equalsIgnoreCase(key)) {
        result.put(key, "***");
      } else {
        result.put(key, joined);
      }
    });
    return result;
  }

  private String sanitizePayload(String payload) {
    if (!StringUtils.hasText(payload)) {
      return "";
    }

    String redacted = API_KEY_JSON_PATTERN.matcher(payload).replaceAll("$1***$2");
    redacted = API_KEY_FORM_PATTERN.matcher(redacted).replaceAll("$1***");
    return redacted;
  }

  private String shorten(String value) {
    if (!StringUtils.hasText(value)) {
      return "";
    }

    String normalized = value.replaceAll("\\s+", " ").trim();
    if (normalized.length() <= 120) {
      return normalized;
    }
    return normalized.substring(0, 120) + "...";
  }

  private String safeValue(String value) {
    return value == null ? "" : value;
  }
}
