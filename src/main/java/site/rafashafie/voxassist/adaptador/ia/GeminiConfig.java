package site.rafashafie.voxassist.adaptador.ia;

import com.google.genai.Client;
import com.google.genai.types.HttpOptions;
import com.google.genai.types.HttpRetryOptions;
import java.time.Duration;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.google.genai.GoogleGenAiChatModel;
import org.springframework.ai.google.genai.GoogleGenAiChatOptions;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Condition;
import org.springframework.context.annotation.ConditionContext;
import org.springframework.context.annotation.Conditional;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.retry.RetryPolicy;
import org.springframework.core.retry.RetryTemplate;
import org.springframework.core.type.AnnotatedTypeMetadata;

/** Liga o Gemini, só quando há chave. Sem ela, a aplicação sobe do mesmo jeito (spec 004, R14). */
@Configuration(proxyBeanMethods = false)
class GeminiConfig {

    @Bean
    @Conditional(ComChave.class)
    @ConditionalOnMissingBean(ChatModel.class)
    GoogleGenAiChatModel gemini(
            @Value("${voxassist.ia.chave}") String chave,
            @Value("${voxassist.ia.modelo}") String modelo,
            @Value("${voxassist.ia.tempo-limite}") Duration tempoLimite) {
        // Sem repetir, no SDK e no Spring AI: quem espera precisa da resposta logo
        HttpOptions http = HttpOptions.builder()
                .apiVersion("v1beta")
                .timeout(Math.toIntExact(tempoLimite.toMillis()))
                .retryOptions(HttpRetryOptions.builder().attempts(1))
                .build();
        return GoogleGenAiChatModel.builder()
                .genAiClient(Client.builder().vertexAI(false).apiKey(chave).httpOptions(http).build())
                .options(GoogleGenAiChatOptions.builder().model(modelo).build())
                .retryTemplate(new RetryTemplate(RetryPolicy.withMaxRetries(0)))
                .build();
    }

    /** Chave em branco conta como ausente. */
    static class ComChave implements Condition {
        @Override
        public boolean matches(ConditionContext contexto, AnnotatedTypeMetadata anotacoes) {
            return !contexto.getEnvironment().getProperty("voxassist.ia.chave", "").isBlank();
        }
    }
}
