package com.qwenchat.translate;

import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping
public class OpenAiCompatController {

  private final OllamaTranslateService translateService;

  public OpenAiCompatController(OllamaTranslateService translateService) {
    this.translateService = translateService;
  }

  @PostMapping(value = {"/v1/chat/completions", "/chat/completions"}, consumes = MediaType.APPLICATION_JSON_VALUE)
  public OpenAiChatCompletionResponse complete(@RequestBody(required = false) TranslateRequest request) {
    return translateService.completeOpenAi(request);
  }
}
