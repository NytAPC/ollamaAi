package com.qwenchat.translate;

import jakarta.servlet.http.HttpServletRequest;
import java.util.LinkedHashMap;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.BindException;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.server.ResponseStatusException;

@RestControllerAdvice(assignableTypes = {
    TranslateController.class,
    LibreTranslateCompatController.class,
    OpenAiCompatController.class
})
public class TranslateExceptionHandler {

  private static final Logger log = LoggerFactory.getLogger(TranslateExceptionHandler.class);

  @ExceptionHandler(ResponseStatusException.class)
  public ResponseEntity<Map<String, Object>> handleResponseStatus(
      ResponseStatusException exception,
      HttpServletRequest request
  ) {
    log.warn(
        "翻译接口异常：method={} path={} status={} message={}",
        request.getMethod(),
        request.getRequestURI(),
        exception.getStatusCode().value(),
        exception.getReason()
    );
    return buildResponse(exception.getStatusCode().value(), exception.getReason(), request.getRequestURI());
  }

  @ExceptionHandler({
      HttpMessageNotReadableException.class,
      MethodArgumentTypeMismatchException.class,
      MethodArgumentNotValidException.class,
      BindException.class,
      MissingServletRequestParameterException.class
  })
  public ResponseEntity<Map<String, Object>> handleBadRequest(Exception exception, HttpServletRequest request) {
    log.warn(
        "翻译请求格式错误：method={} path={} message={}",
        request.getMethod(),
        request.getRequestURI(),
        exception.getMessage()
    );
    return buildResponse(HttpStatus.BAD_REQUEST.value(), "请求体格式错误，请检查 JSON 或表单字段。", request.getRequestURI());
  }

  @ExceptionHandler(HttpMediaTypeNotSupportedException.class)
  public ResponseEntity<Map<String, Object>> handleMediaTypeNotSupported(
      HttpMediaTypeNotSupportedException exception,
      HttpServletRequest request
  ) {
    log.warn(
        "翻译请求内容类型不支持：method={} path={} contentType={} supported={}",
        request.getMethod(),
        request.getRequestURI(),
        exception.getContentType(),
        exception.getSupportedMediaTypes()
    );
    return buildResponse(HttpStatus.UNSUPPORTED_MEDIA_TYPE.value(), "当前接口仅支持 JSON、表单或带查询参数的 GET 请求。", request.getRequestURI());
  }

  @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
  public ResponseEntity<Map<String, Object>> handleMethodNotSupported(
      HttpRequestMethodNotSupportedException exception,
      HttpServletRequest request
  ) {
    log.warn(
        "翻译请求方法不支持：method={} path={} supported={}",
        request.getMethod(),
        request.getRequestURI(),
        exception.getSupportedHttpMethods()
    );
    return buildResponse(HttpStatus.METHOD_NOT_ALLOWED.value(), "当前路径不支持该请求方法。", request.getRequestURI());
  }

  @ExceptionHandler(Exception.class)
  public ResponseEntity<Map<String, Object>> handleUnexpected(Exception exception, HttpServletRequest request) {
    log.error(
        "翻译接口未处理异常：method={} path={} message={}",
        request.getMethod(),
        request.getRequestURI(),
        exception.getMessage(),
        exception
    );
    return buildResponse(HttpStatus.INTERNAL_SERVER_ERROR.value(), "翻译服务内部错误，请查看后端控制台日志。", request.getRequestURI());
  }

  private ResponseEntity<Map<String, Object>> buildResponse(int status, String message, String path) {
    Map<String, Object> body = new LinkedHashMap<>();
    body.put("status", status);
    body.put("error", resolveError(status));
    body.put("message", message);
    body.put("path", path);
    return ResponseEntity.status(status).body(body);
  }

  private String resolveError(int status) {
    HttpStatus httpStatus = HttpStatus.resolve(status);
    if (httpStatus == null) {
      return status >= 500 ? "Internal Server Error" : status >= 400 ? "Bad Request" : "OK";
    }

    return httpStatus.getReasonPhrase();
  }
}
