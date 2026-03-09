package com.qwenchat.chat;

import jakarta.validation.Valid;
import java.util.List;
import java.util.Map;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.StreamingResponseBody;

@RestController
@RequestMapping("/api/chat")
public class ChatController {

  private final OllamaChatService ollamaChatService;

  public ChatController(OllamaChatService ollamaChatService) {
    this.ollamaChatService = ollamaChatService;
  }

  @GetMapping("/ping")
  public Map<String, Object> ping() {
    return ollamaChatService.ping();
  }

  @GetMapping("/models")
  public List<ChatModelInfo> models() {
    return ollamaChatService.listModels();
  }

  @PostMapping({"/echo", "/completions"})
  public ChatResponse complete(@Valid @RequestBody ChatRequest request) {
    return ollamaChatService.chat(request);
  }

  @PostMapping(value = "/stream", produces = "application/x-ndjson")
  public StreamingResponseBody stream(@Valid @RequestBody ChatRequest request) {
    return outputStream -> ollamaChatService.streamChat(request, outputStream);
  }

  @DeleteMapping("/conversations/{conversationId}")
  public Map<String, String> clearConversation(@PathVariable String conversationId) {
    ollamaChatService.clearConversation(conversationId);
    return Map.of("status", "ok", "conversationId", conversationId);
  }
}