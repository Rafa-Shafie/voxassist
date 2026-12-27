package site.rafashafie.voxassist.adaptador.ia;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.AssistantMessage.ToolCall;
import org.springframework.ai.chat.metadata.ChatGenerationMetadata;
import org.springframework.ai.chat.metadata.FinishReasonCategory;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.ChatOptions;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.model.tool.ToolCallingChatOptions;

/** Uma IA que responde o que o teste mandar e guarda tudo o que recebeu. Não usa a internet. */
class IaDeMentira implements ChatModel {

    final List<Prompt> recebidos = new ArrayList<>();
    private final List<Generation> respostas;
    private final RuntimeException falha;

    private IaDeMentira(List<Generation> respostas, RuntimeException falha) {
        this.respostas = respostas;
        this.falha = falha;
    }

    static IaDeMentira escreve(String texto) {
        return new IaDeMentira(List.of(new Generation(new AssistantMessage(texto),
                ChatGenerationMetadata.builder().finishReasonCategory(FinishReasonCategory.COMPLETED).build())), null);
    }

    /** Todas as chamadas em uma resposta só. */
    static IaDeMentira chama(ToolCall... chamadas) {
        return new IaDeMentira(List.of(resposta(chamadas)), null);
    }

    /** Uma resposta para cada chamada. */
    static IaDeMentira chamaEmRespostasSeparadas(ToolCall... chamadas) {
        return new IaDeMentira(Arrays.stream(chamadas).map(chamada -> resposta(chamada)).toList(), null);
    }

    static IaDeMentira falha(RuntimeException falha) {
        return new IaDeMentira(List.of(), falha);
    }

    /** Aceita aspas simples no JSON. */
    static ToolCall chamada(String ferramenta, String argumentos) {
        return new ToolCall("id", "function", ferramenta, argumentos.replace('\'', '"'));
    }

    private static Generation resposta(ToolCall... chamadas) {
        return new Generation(AssistantMessage.builder().content("").toolCalls(List.of(chamadas)).build());
    }

    @Override
    public ChatResponse call(Prompt prompt) {
        recebidos.add(prompt);
        if (falha != null) {
            throw falha;
        }
        return new ChatResponse(respostas);
    }

    @Override
    public ChatOptions getOptions() {
        return ToolCallingChatOptions.builder().build();
    }
}
