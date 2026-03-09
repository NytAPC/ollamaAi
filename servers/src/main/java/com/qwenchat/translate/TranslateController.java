package com.qwenchat.translate;

import java.util.List;
import java.util.Map;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/translate")
public class TranslateController {

  private final OllamaTranslateService translateService;

  public TranslateController(OllamaTranslateService translateService) {
    this.translateService = translateService;
  }

  @GetMapping({"", "/ping"})
  public Map<String, Object> ping() {
    return translateService.ping();
  }

  @GetMapping("/languages")
  public List<TranslateLanguage> languages() {
    return translateService.languages();
  }

  @PostMapping(value = "", consumes = MediaType.APPLICATION_JSON_VALUE)
  public Object translateJson(
      @RequestBody(required = false) TranslateRequest request,
      @RequestParam Map<String, String> params
  ) {
    TranslateRequest mergedRequest = request == null ? TranslateRequest.fromMap(params) : request.merge(params);
    return mergedRequest.hasMessages()
        ? translateService.completeOpenAi(mergedRequest)
        : translateService.translate(mergedRequest);
  }

  @PostMapping(value = "", consumes = MediaType.APPLICATION_FORM_URLENCODED_VALUE)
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
}
