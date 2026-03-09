package com.qwenchat.translate;

import java.util.List;
import java.util.Map;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class LibreTranslateCompatController {

  private final OllamaTranslateService translateService;

  public LibreTranslateCompatController(OllamaTranslateService translateService) {
    this.translateService = translateService;
  }

  @GetMapping("/languages")
  public List<TranslateLanguage> languages() {
    return translateService.languages();
  }

  @GetMapping("/translate")
  public Object translateGet(@RequestParam Map<String, String> params) {
    if (!hasTranslateInput(params)) {
      return translateService.ping();
    }

    return translateService.translate(TranslateRequest.fromMap(params));
  }

  @PostMapping(value = "/translate", consumes = MediaType.APPLICATION_JSON_VALUE)
  public Object translateJson(
      @RequestBody(required = false) TranslateRequest request,
      @RequestParam Map<String, String> params
  ) {
    TranslateRequest mergedRequest = request == null ? TranslateRequest.fromMap(params) : request.merge(params);
    return mergedRequest.hasMessages()
        ? translateService.completeOpenAi(mergedRequest)
        : translateService.translate(mergedRequest);
  }

  @PostMapping(value = "/translate", consumes = MediaType.APPLICATION_FORM_URLENCODED_VALUE)
  public TranslateResponse translateForm(@RequestParam Map<String, String> params) {
    return translateService.translate(TranslateRequest.fromMap(params));
  }

  @PostMapping(value = "/detect", consumes = MediaType.APPLICATION_JSON_VALUE)
  public List<LanguageDetection> detectJson(@RequestBody DetectRequest request) {
    return translateService.detect(request);
  }

  @PostMapping(value = "/detect", consumes = MediaType.APPLICATION_FORM_URLENCODED_VALUE)
  public List<LanguageDetection> detectForm(@RequestParam Map<String, String> params) {
    return translateService.detect(DetectRequest.fromMap(params));
  }

  private boolean hasTranslateInput(Map<String, String> params) {
    return params.containsKey("q")
        || params.containsKey("text")
        || params.containsKey("query")
        || params.containsKey("content")
        || params.containsKey("target")
        || params.containsKey("to")
        || params.containsKey("target_lang")
        || params.containsKey("tl");
  }
}
