package vn.rikkei.exam.vehiclereservation.config;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.ai.chat.messages.Message;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

@Configuration
public class AiConfig {

    @Bean
    public ChatMemory chatMemory() {
        return new ChatMemory() {
            private final Map<String, List<Message>> memory = new ConcurrentHashMap<>();

            @Override
            public void add(String conversationId, List<Message> messages) {
                memory.computeIfAbsent(conversationId, k -> new ArrayList<>()).addAll(messages);
            }

            @Override
            public List<Message> get(String conversationId) {
                return new ArrayList<>(memory.getOrDefault(conversationId, Collections.emptyList()));
            }

            @Override
            public void clear(String conversationId) {
                memory.remove(conversationId);
            }
        };
    }

    @Bean
    public ChatClient chatClient(ChatClient.Builder chatClientBuilder) {
        return chatClientBuilder.build();
    }
}
