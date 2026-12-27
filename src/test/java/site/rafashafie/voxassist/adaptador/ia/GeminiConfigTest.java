package site.rafashafie.voxassist.adaptador.ia;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.google.genai.Client;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.Executors;
import java.util.function.Consumer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.google.genai.GoogleGenAiChatModel;
import org.springframework.boot.convert.ApplicationConversionService;
import org.springframework.boot.test.context.ConfigDataApplicationContextInitializer;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import site.rafashafie.voxassist.aplicacao.IaIndisponivelException;
import site.rafashafie.voxassist.aplicacao.RespostaDoComando;

/** A configuração do Gemini. O "Gemini" destes testes é um servidor no próprio computador. */
@ExtendWith(OutputCaptureExtension.class)
class GeminiConfigTest {

    private static final String CHAVE = "chave-ficticia";

    private final ApplicationContextRunner aplicacao = new ApplicationContextRunner()
            .withInitializer(new ConfigDataApplicationContextInitializer())
            .withInitializer(contexto -> contexto.getBeanFactory()
                    .setConversionService(ApplicationConversionService.getSharedInstance()))
            .withUserConfiguration(GeminiConfig.class, AssistenteComIa.class);

    private final List<String> pedidos = new ArrayList<>();
    private HttpServer servidor;

    @AfterEach
    void desliga() {
        Client.setDefaultBaseUrls(Optional.empty(), Optional.empty());
        if (servidor != null) {
            servidor.stop(0);
        }
    }

    @Test
    @DisplayName("CA12 e R14: sem chave, ou com ela em branco, a aplicação sobe sem IA e explica")
    void semChave() {
        for (String chave : new String[] {"", "   "}) {
            aplicacao.withPropertyValues("voxassist.ia.chave=" + chave).run(contexto -> {
                assertThat(contexto).hasNotFailed().doesNotHaveBean(ChatModel.class);
                assertThatThrownBy(() -> contexto.getBean(AssistenteComIa.class)
                        .atender("oi", new FerramentasDeMentira()))
                        .isInstanceOf(IaIndisponivelException.class);
            });
        }
    }

    @Test
    @DisplayName("R13: a chave e o modelo vêm de variáveis de ambiente, e a chave não aparece")
    void comChave(CapturedOutput log) {
        aplicacao.withSystemProperties("GEMINI_API_KEY=" + CHAVE, "GEMINI_MODELO=modelo-ficticio")
                .run(contexto -> {
                    GoogleGenAiChatModel modelo = contexto.getBean(GoogleGenAiChatModel.class);
                    assertThat(modelo.getOptions().getModel()).isEqualTo("modelo-ficticio");
                    assertThat(modelo.toString()).doesNotContain(CHAVE);
                    assertThat(contexto.getEnvironment().getProperty("voxassist.ia.tempo-limite")).isEqualTo("20s");
                });
        assertThat(log.getAll()).doesNotContain(CHAVE);
    }

    @Test
    @DisplayName("Com outra IA no contexto, o Gemini não é criado")
    void comOutraIa() {
        aplicacao.withBean(ChatModel.class, () -> IaDeMentira.escreve("oi"))
                .withPropertyValues("voxassist.ia.chave=" + CHAVE)
                .run(contexto -> assertThat(contexto).doesNotHaveBean(GoogleGenAiChatModel.class));
    }

    @Test
    @DisplayName("CA14 e R12: com o Gemini de verdade no código, é um pedido só, sem o resultado")
    void umPedidoSo() throws IOException {
        ligarServidor(200, """
                {"candidates": [{"finishReason": "STOP", "content": {"role": "model", "parts": [
                  {"functionCall": {"name": "consultarComprasConfirmadas", "args": {}}}]}}]}""", Duration.ZERO);
        FerramentasDeMentira ferramentas = new FerramentasDeMentira();

        comGemini("20s", assistente -> assertThat(assistente.atender("Quais compras já confirmei?", ferramentas))
                .map(RespostaDoComando::texto)
                .contains(FerramentasDeMentira.CONSULTADO));

        assertThat(ferramentas.consultas).isEqualTo(1);
        assertThat(pedidos).singleElement().asString()
                .startsWith("/v1beta/models/modelo-ficticio:generateContent ")
                .contains("Quais compras já confirmei?", "simularCompra", "consultarComprasConfirmadas")
                .doesNotContain(FerramentasDeMentira.CONSULTADO);
    }

    @Test
    @DisplayName("CA12: no limite de uso ou fora do ar, o pedido não é repetido")
    void naoRepete() throws IOException {
        for (int status : new int[] {429, 503}) {
            desliga();
            pedidos.clear();
            ligarServidor(status, "{}", Duration.ZERO);

            comGemini("20s", this::esperaIndisponivel);

            assertThat(pedidos).hasSize(1);
        }
    }

    @Test
    @DisplayName("R14: resposta do Gemini vazia, bloqueada, cortada ou malformada é falha da IA")
    void respostaQueNaoTerminouBem() throws IOException {
        for (String corpo : List.of(
                "{}",
                "{\"promptFeedback\": {\"blockReason\": \"SAFETY\"}}",
                "{\"candidates\": [{\"finishReason\": \"MALFORMED_FUNCTION_CALL\"}]}",
                "{\"candidates\": [{\"finishReason\": \"SAFETY\"}]}",
                "{\"candidates\": [{\"finishReason\": \"MAX_TOKENS\", \"content\": "
                        + "{\"role\": \"model\", \"parts\": [{\"text\": \"ca\"}]}}]}")) {
            desliga();
            ligarServidor(200, corpo, Duration.ZERO);

            comGemini("20s", this::esperaIndisponivel);
        }
    }

    @Test
    @DisplayName("CA6 e CA15: texto do Gemini que terminou bem, sem ferramenta, não é falha")
    void textoSemFerramenta() throws IOException {
        ligarServidor(200, """
                {"candidates": [{"finishReason": "STOP", "content": {"role": "model", "parts": [
                  {"text": "cabe, pode comprar"}]}}]}""", Duration.ZERO);

        comGemini("20s", assistente ->
                assertThat(assistente.atender("Vai chover amanhã?", new FerramentasDeMentira())).isEmpty());
    }

    @Test
    @DisplayName("R14: se a IA demora além do tempo limite, desiste sem repetir")
    void respeitaOTempoLimite() throws IOException {
        ligarServidor(200, "{}", Duration.ofSeconds(10));
        long inicio = System.nanoTime();

        comGemini("500ms", this::esperaIndisponivel);

        assertThat(Duration.ofNanos(System.nanoTime() - inicio)).isLessThan(Duration.ofSeconds(8));
        assertThat(pedidos).hasSize(1);
    }

    private void esperaIndisponivel(AssistenteComIa assistente) {
        assertThatThrownBy(() -> assistente.atender("oi", new FerramentasDeMentira()))
                .isInstanceOf(IaIndisponivelException.class);
    }

    private void comGemini(String tempoLimite, Consumer<AssistenteComIa> teste) {
        aplicacao.withPropertyValues("voxassist.ia.chave=" + CHAVE, "voxassist.ia.modelo=modelo-ficticio",
                        "voxassist.ia.tempo-limite=" + tempoLimite)
                .run(contexto -> teste.accept(contexto.getBean(AssistenteComIa.class)));
    }

    /** Anota o caminho e o corpo de cada pedido. */
    private void ligarServidor(int status, String corpo, Duration demora) throws IOException {
        servidor = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        servidor.setExecutor(Executors.newVirtualThreadPerTaskExecutor());
        servidor.createContext("/", troca -> {
            String recebido = new String(troca.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
            synchronized (pedidos) {
                pedidos.add(troca.getRequestURI().getPath() + " " + recebido);
            }
            try {
                Thread.sleep(demora);
            } catch (InterruptedException parado) {
                return;
            }
            byte[] resposta = corpo.getBytes(StandardCharsets.UTF_8);
            troca.getResponseHeaders().add("Content-Type", "application/json");
            troca.sendResponseHeaders(status, resposta.length);
            troca.getResponseBody().write(resposta);
            troca.close();
        });
        servidor.start();
        Client.setDefaultBaseUrls(
                Optional.of("http://127.0.0.1:" + servidor.getAddress().getPort()), Optional.empty());
    }
}
