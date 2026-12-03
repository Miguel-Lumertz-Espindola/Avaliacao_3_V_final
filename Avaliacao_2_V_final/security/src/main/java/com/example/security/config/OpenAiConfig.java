package com.example.security.config;
import dev.langchain4j.model.chat.ChatModel;
import dev.langchain4j.model.openai.OpenAiChatModel;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.*;
import org.springframework.core.type.AnnotatedTypeMetadata;
import java.time.Duration;
// O nome é do protocolo do cliente. O servidor e o modelo são locais (Ollama).
@Configuration @EnableConfigurationProperties(MestreIaProperties.class)
public class OpenAiConfig {
    @Bean @Conditional(OllamaConfigurado.class)
    ChatModel rpgChatModel(MestreIaProperties properties) {
        return OpenAiChatModel.builder().baseUrl(properties.getBaseUrl()).apiKey("ollama")
                .modelName(properties.getModel()).temperature(0.8).maxTokens(500)
                .timeout(Duration.ofSeconds(120)).maxRetries(0)
                .logRequests(false).logResponses(false).build();
    }
    static class OllamaConfigurado implements Condition {
        public boolean matches(ConditionContext context, AnnotatedTypeMetadata metadata) {
            var env=context.getEnvironment(); var properties=new MestreIaProperties();
            properties.setEnabled(env.getProperty("guildaquest.ia.enabled",Boolean.class,true));
            properties.setBaseUrl(env.getProperty("guildaquest.ia.base-url",properties.getBaseUrl()));
            properties.setModel(env.getProperty("guildaquest.ia.model",properties.getModel()));
            return properties.disponivel();
        }
    }
}
