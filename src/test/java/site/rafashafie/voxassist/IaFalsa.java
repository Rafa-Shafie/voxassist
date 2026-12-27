package site.rafashafie.voxassist;

import java.util.ArrayList;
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

/** Uma IA que responde o que o teste mandar e anota tudo o que recebeu. Não usa a internet. */
class IaFalsa implements ChatModel {

    private final List<String> recebidos = new ArrayList<>();
    private AssistantMessage resposta;

    void vaiEscrever(String texto) {
        recebidos.clear();
        resposta = new AssistantMessage(texto);
    }

    /** Cada chamada é o nome da ferramenta seguido dos argumentos, com aspas simples no JSON. */
    void vaiChamar(String... chamadas) {
        recebidos.clear();
        List<ToolCall> ferramentas = new ArrayList<>();
        for (String chamada : chamadas) {
            String[] partes = chamada.split(" ", 2);
            ferramentas.add(new ToolCall(
                    "chamada-" + ferramentas.size(), "function", partes[0], partes[1].replace('\'', '"')));
        }
        resposta = AssistantMessage.builder().content("").toolCalls(ferramentas).build();
    }

    void vaiFalhar() {
        recebidos.clear();
        resposta = null;
    }

    List<String> recebidos() {
        return recebidos;
    }

    @Override
    public ChatResponse call(Prompt prompt) {
        recebidos.add(prompt.getContents());
        if (resposta == null) {
            throw new IllegalStateException("limite de uso atingido");
        }
        return new ChatResponse(List.of(new Generation(resposta,
                ChatGenerationMetadata.builder().finishReasonCategory(FinishReasonCategory.COMPLETED).build())));
    }

    @Override
    public ChatOptions getOptions() {
        return ToolCallingChatOptions.builder().build();
    }
}
