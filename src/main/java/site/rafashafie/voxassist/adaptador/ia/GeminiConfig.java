package site.rafashafie.voxassist.adaptador.ia;

import com.google.genai.Client;
import com.google.genai.types.HttpOptions;
import com.google.genai.types.HttpRetryOptions;
import java.time.Duration;
import org.springframework.ai.audio.transcription.TranscriptionModel;
import org.springframework.ai.audio.tts.TextToSpeechModel;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.google.genai.GoogleGenAiChatModel;
import org.springframework.ai.google.genai.GoogleGenAiChatOptions;
import org.springframework.ai.google.genai.transcription.GoogleGenAiAudioTranscriptionOptions;
import org.springframework.ai.google.genai.transcription.GoogleGenAiTranscriptionConnectionDetails;
import org.springframework.ai.google.genai.transcription.GoogleGenAiTranscriptionModel;
import org.springframework.ai.google.genai.tts.GoogleGenAiAudioSpeechOptions;
import org.springframework.ai.google.genai.tts.GoogleGenAiTextToSpeechConnectionDetails;
import org.springframework.ai.google.genai.tts.GoogleGenAiTextToSpeechModel;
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

/** Liga o Gemini, só quando há chave. Sem ela, a aplicação sobe do mesmo jeito (specs 004 e 005, R14). */
@Configuration(proxyBeanMethods = false)
class GeminiConfig {

    @Bean
    @Conditional(ComChave.class)
    @ConditionalOnMissingBean(ChatModel.class)
    GoogleGenAiChatModel gemini(
            @Value("${voxassist.ia.chave}") String chave,
            @Value("${voxassist.ia.modelo}") String modelo,
            @Value("${voxassist.ia.tempo-limite}") Duration tempoLimite) {
        return GoogleGenAiChatModel.builder()
                .genAiClient(cliente(chave, tempoLimite))
                .options(GoogleGenAiChatOptions.builder().model(modelo).build())
                .retryTemplate(semRepetir())
                .build();
    }

    @Bean
    @Conditional(ComChave.class)
    @ConditionalOnMissingBean(TranscriptionModel.class)
    GoogleGenAiTranscriptionModel transcricaoDoGemini(
            @Value("${voxassist.ia.chave}") String chave,
            @Value("${voxassist.ia.transcricao.modelo}") String modelo,
            @Value("${voxassist.ia.transcricao.tempo-limite}") Duration tempoLimite) {
        return GoogleGenAiTranscriptionModel.builder()
                .connectionDetails(GoogleGenAiTranscriptionConnectionDetails.builder()
                        .client(cliente(chave, tempoLimite))
                        .build())
                // Em português do Brasil (spec 005, R2)
                .options(GoogleGenAiAudioTranscriptionOptions.builder().model(modelo).language("pt-BR").build())
                .retryTemplate(semRepetir())
                .build();
    }

    @Bean
    @Conditional(ComChave.class)
    @ConditionalOnMissingBean(TextToSpeechModel.class)
    GoogleGenAiTextToSpeechModel vozDoGemini(
            @Value("${voxassist.ia.chave}") String chave,
            @Value("${voxassist.ia.voz.modelo}") String modelo,
            @Value("${voxassist.ia.voz.tempo-limite}") Duration tempoLimite) {
        return GoogleGenAiTextToSpeechModel.builder()
                .connectionDetails(GoogleGenAiTextToSpeechConnectionDetails.builder()
                        .genAiClient(cliente(chave, tempoLimite))
                        .build())
                .options(GoogleGenAiAudioSpeechOptions.builder().model(modelo).build())
                .retryTemplate(semRepetir())
                .build();
    }

    /** Sem repetir, no SDK e no Spring AI: quem espera precisa da resposta logo, e cada pedido gasta o limite. */
    private static Client cliente(String chave, Duration tempoLimite) {
        HttpOptions http = HttpOptions.builder()
                .apiVersion("v1beta")
                .timeout(Math.toIntExact(tempoLimite.toMillis()))
                .retryOptions(HttpRetryOptions.builder().attempts(1))
                .build();
        return Client.builder().vertexAI(false).apiKey(chave).httpOptions(http).build();
    }

    private static RetryTemplate semRepetir() {
        return new RetryTemplate(RetryPolicy.withMaxRetries(0));
    }

    /** Chave em branco conta como ausente. */
    static class ComChave implements Condition {
        @Override
        public boolean matches(ConditionContext contexto, AnnotatedTypeMetadata anotacoes) {
            return !contexto.getEnvironment().getProperty("voxassist.ia.chave", "").isBlank();
        }
    }
}
