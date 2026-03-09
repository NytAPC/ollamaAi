package com.qwenchat.chat;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import org.springframework.stereotype.Service;

@Service
public class ConversationMemoryService {

  private static final int MAX_MESSAGES = 24;

  private final ConcurrentMap<String, List<ConversationMessage>> conversations = new ConcurrentHashMap<>();

  public List<ConversationMessage> getMessages(String conversationId) {
    return conversations.getOrDefault(conversationId, List.of());
  }

  public void appendExchange(String conversationId, ConversationMessage userMessage, ConversationMessage assistantMessage) {
    conversations.compute(conversationId, (key, current) -> {
      List<ConversationMessage> next = new ArrayList<>(current == null ? List.of() : current);
      next.add(userMessage);
      next.add(assistantMessage);

      int fromIndex = Math.max(0, next.size() - MAX_MESSAGES);
      return List.copyOf(next.subList(fromIndex, next.size()));
    });
  }

  public void clear(String conversationId) {
    conversations.remove(conversationId);
  }
}