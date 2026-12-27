package site.rafashafie.voxassist.adaptador.ia;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Arrays;
import java.util.Base64;
import java.util.List;
import java.util.function.Consumer;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.ai.audio.transcription.TranscriptionModel;
import org.springframework.ai.audio.tts.TextToSpeechModel;
import org.springframework.boot.test.context.assertj.AssertableApplicationContext;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import site.rafashafie.voxassist.aplicacao.IaIndisponivelException;
import site.rafashafie.voxassist.aplicacao.TipoDeAudio;
import site.rafashafie.voxassist.aplicacao.Transcricao;
import site.rafashafie.voxassist.aplicacao.Voz;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** A transcrição e a voz, com o Spring AI e o SDK de verdade falando com um Gemini de mentira (spec 005). */
@ExtendWith(OutputCaptureExtension.class)
class AudioComGeminiTest {

    private static final String CHAVE = "chave-ficticia";
    private static final byte[] AUDIO = "audio ficticio".getBytes(StandardCharsets.US_ASCII);
    private static final byte[] SOM = {1, 0, 2, 0, 3, 0, 4, 0};
    private static final String FALA = "E se eu comprar um tablet de 3 mil reais?";
    private static final String RESPOSTA = "Resultado: cabe usando a reserva.";

    private final GeminiDeMentira gemini = new GeminiDeMentira();

    @AfterEach
    void desliga() {
        gemini.desligar();
    }

    @ParameterizedTest
    @EnumSource(TipoDeAudio.class)
    @DisplayName("R1: o tipo enviado vem do que foi conferido no conteúdo")
    void informaOTipoDoAudio(TipoDeAudio tipo) throws IOException {
        gemini.ligar(200, comTexto(FALA), Duration.ZERO);

        comGemini(contexto -> assertThat(contexto.getBean(Transcricao.class).transcrever(AUDIO, tipo))
                .isEqualTo(FALA));

        assertThat(corpoDoUnicoPedido().at("/contents/0/parts/0/inlineData/mimeType").asString())
                .isEqualTo("audio/" + tipo.name().toLowerCase());
    }

    @Test
    @DisplayName("CA8 e R2: a transcrição é um pedido só, com o áudio e a instrução em português do Brasil")
    void transcricaoRecebeSoOAudioEAInstrucao() throws IOException {
        gemini.ligar(200, comTexto(FALA), Duration.ZERO);

        comGemini(contexto -> contexto.getBean(Transcricao.class).transcrever(AUDIO, TipoDeAudio.OGG));

        assertThat(gemini.pedidos).singleElement().asString()
                .startsWith("/v1beta/models/gemini-3.5-transcribe:generateContent ");
        assertThat(corpoDoUnicoPedido()).isEqualTo(json("""
                {"contents": [{"role": "user", "parts": [
                  {"inlineData": {"data": "%s", "mimeType": "audio/ogg"}},
                  {"text": "Transcribe the audio. The audio language is pt-BR."}]}]}"""
                .formatted(Base64.getEncoder().encodeToString(AUDIO))));
    }

    @Test
    @DisplayName("CA8 e R5: a voz é um pedido só, com o texto a ler e nada mais")
    void vozRecebeSoOTexto() throws IOException {
        gemini.ligar(200, comAudio(SOM), Duration.ZERO);

        comGemini(contexto -> contexto.getBean(Voz.class).falar(RESPOSTA));

        assertThat(gemini.pedidos).singleElement().asString()
                .startsWith("/v1beta/models/gemini-3.8-flash-lite-tts:generateContent ");
        JsonNode corpo = corpoDoUnicoPedido();
        assertThat(corpo.propertyNames()).containsExactlyInAnyOrder("contents", "generationConfig");
        assertThat(corpo.get("contents")).isEqualTo(json("""
                [{"role": "user", "parts": [{"text": "%s"}]}]""".formatted(RESPOSTA)));
        assertThat(corpo.get("generationConfig").toString()).doesNotContain(RESPOSTA);
    }

    @Test
    @DisplayName("R5: o som sem cabeçalho volta como um WAV, com o mesmo som")
    void poeOCabecalhoNoSom() throws IOException {
        gemini.ligar(200, comAudio(SOM), Duration.ZERO);

        comGemini(contexto -> assertThat(contexto.getBean(Voz.class).falar(RESPOSTA))
                .isEqualTo(CabecalhoWav.garantir(SOM)));
    }

    @Test
    @DisplayName("R5: o WAV pronto do Gemini, com o bloco depois do som, volta inteiro")
    void naoMexeNoWavDoGemini() throws IOException {
        byte[] assinatura = "C2PA    assinatura".getBytes(StandardCharsets.US_ASCII);
        byte[] wav = CabecalhoWav.garantir(SOM);
        byte[] pronto = Arrays.copyOf(wav, wav.length + assinatura.length);
        System.arraycopy(assinatura, 0, pronto, wav.length, assinatura.length);
        gemini.ligar(200, comAudio(pronto), Duration.ZERO);

        comGemini(contexto -> assertThat(contexto.getBean(Voz.class).falar(RESPOSTA)).isEqualTo(pronto));
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "{}",
        "{\"candidates\": [{\"finishReason\": \"STOP\"}]}",
        "{\"candidates\": [{\"finishReason\": \"STOP\", \"content\": {\"role\": \"model\", \"parts\": []}}]}"})
    @DisplayName("CA3 e R3: sem fala, a transcrição volta vazia")
    void semFala(String corpo) throws IOException {
        gemini.ligar(200, corpo, Duration.ZERO);

        comGemini(contexto -> assertThat(contexto.getBean(Transcricao.class).transcrever(AUDIO, TipoDeAudio.WAV))
                .isEmpty());
    }

    @ParameterizedTest
    @ValueSource(strings = {"SAFETY", "RECITATION", "OTHER"})
    @DisplayName("CA6 e R14: transcrição interrompida pelo Gemini é falha da IA, e não áudio sem fala")
    void transcricaoInterrompida(String motivo) throws IOException {
        gemini.ligar(200, """
                {"candidates": [{"finishReason": "%s"}]}""".formatted(motivo), Duration.ZERO);

        comGemini(contexto -> esperaIndisponivel(chamada(contexto, "na transcrição")));

        assertThat(gemini.pedidos).hasSize(1);
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "{}",
        "{\"candidates\": [{\"finishReason\": \"SAFETY\"}]}",
        "{\"candidates\": [{\"finishReason\": \"STOP\", \"content\": {\"role\": \"model\", \"parts\": []}}]}",
        "{\"candidates\": [{\"finishReason\": \"STOP\", \"content\": {\"role\": \"model\", \"parts\": "
                + "[{\"inlineData\": {\"mimeType\": \"audio/pcm\", \"data\": \"\"}}]}}]}"})
    @DisplayName("CA7 e R8: resposta sem áudio, ou com ele vazio, é falha da voz")
    void semAudio(String corpo) throws IOException {
        gemini.ligar(200, corpo, Duration.ZERO);

        comGemini(contexto -> esperaIndisponivel(() -> contexto.getBean(Voz.class).falar(RESPOSTA)));

        assertThat(gemini.pedidos).hasSize(1);
    }

    @ParameterizedTest
    @CsvSource({"429, na transcrição", "503, na transcrição", "429, na voz", "503, na voz"})
    @DisplayName("CA6, CA7, CA13 e R15: no limite ou fora do ar, um pedido só, e o log mostra só a etapa e o código")
    void naoRepeteNemRegistraDetalhes(int status, String etapa, CapturedOutput log) throws IOException {
        // O provedor pode devolver na mensagem o que recebeu
        gemini.ligar(status, """
                {"error": {"code": %d, "status": "INDISPONIVEL", "message": "%s %s %s"}}"""
                .formatted(status, FALA, RESPOSTA, CHAVE), Duration.ZERO);

        comGemini(contexto -> esperaIndisponivel(chamada(contexto, etapa)));

        assertThat(gemini.pedidos).hasSize(1);
        assertThat(log.getAll().lines().filter(linha -> linha.contains("A IA falhou")))
                .singleElement().asString()
                .contains(etapa, "código " + status);
        assertThat(log.getAll()).doesNotContain(FALA, "tablet", RESPOSTA, CHAVE, "INDISPONIVEL");
    }

    @ParameterizedTest
    @CsvSource({"transcricao, na transcrição", "voz, na voz"})
    @DisplayName("CA6, CA7 e R15: se demora além do tempo limite da etapa, desiste sem repetir")
    void respeitaOTempoLimite(String propriedade, String etapa) throws IOException {
        gemini.ligar(200, "{}", Duration.ofSeconds(10));

        comGemini(contexto -> {
            long inicio = System.nanoTime();
            esperaIndisponivel(chamada(contexto, etapa));
            assertThat(Duration.ofNanos(System.nanoTime() - inicio)).isLessThan(Duration.ofSeconds(2));
        }, "voxassist.ia." + propriedade + ".tempo-limite=500ms");

        assertThat(gemini.pedidos).hasSize(1);
    }

    @Test
    @DisplayName("CA13 e R12: quando dá certo, a frase transcrita e o texto lido não vão para o log")
    void naoRegistraAFala(CapturedOutput log) throws IOException {
        gemini.ligar(200, comTexto(FALA), Duration.ZERO);
        comGemini(contexto -> contexto.getBean(Transcricao.class).transcrever(AUDIO, TipoDeAudio.WAV));
        gemini.desligar();
        gemini.ligar(200, comAudio(SOM), Duration.ZERO);
        comGemini(contexto -> contexto.getBean(Voz.class).falar(RESPOSTA));

        assertThat(log.getAll())
                .doesNotContain("tablet", RESPOSTA, CHAVE, Base64.getEncoder().encodeToString(AUDIO));
    }

    @Test
    @DisplayName("CA6 e R14: sem chave, as duas etapas explicam, e nada é pedido")
    void semChave() throws IOException {
        gemini.ligar(200, "{}", Duration.ZERO);

        GeminiConfigTest.adaptadorDaIa().withPropertyValues("voxassist.ia.chave=").run(contexto -> {
            assertThat(contexto).hasNotFailed()
                    .doesNotHaveBean(TranscriptionModel.class)
                    .doesNotHaveBean(TextToSpeechModel.class);
            for (String etapa : List.of("na transcrição", "na voz")) {
                assertThatThrownBy(chamada(contexto, etapa))
                        .isInstanceOf(IaIndisponivelException.class)
                        .hasMessageContaining("falta configurar a chave");
            }
        });

        assertThat(gemini.pedidos).isEmpty();
    }

    @Test
    @DisplayName("Com outra transcrição e outra voz no contexto, as do Gemini não são criadas")
    void comOutraIa() {
        GeminiConfigTest.adaptadorDaIa()
                .withBean("outraTranscricao", TranscriptionModel.class, () -> mock(TranscriptionModel.class))
                .withBean("outraVoz", TextToSpeechModel.class, () -> mock(TextToSpeechModel.class))
                .withPropertyValues("voxassist.ia.chave=" + CHAVE)
                .run(contexto -> {
                    assertThat(contexto).hasSingleBean(TranscriptionModel.class);
                    assertThat(contexto).hasSingleBean(TextToSpeechModel.class);
                });
    }

    @Test
    @DisplayName("Os modelos das duas etapas podem ser trocados por variáveis de ambiente")
    void modelosDasVariaveisDeAmbiente() throws IOException {
        gemini.ligar(200, comAudio(SOM), Duration.ZERO);

        GeminiConfigTest.adaptadorDaIa()
                .withSystemProperties("GEMINI_API_KEY=" + CHAVE,
                        "GEMINI_MODELO_TRANSCRICAO=transcricao-ficticia", "GEMINI_MODELO_VOZ=voz-ficticia")
                .run(contexto -> {
                    contexto.getBean(Transcricao.class).transcrever(AUDIO, TipoDeAudio.WAV);
                    contexto.getBean(Voz.class).falar(RESPOSTA);
                });

        assertThat(gemini.pedidos).satisfiesExactly(
                pedido -> assertThat(pedido).startsWith("/v1beta/models/transcricao-ficticia:generateContent "),
                pedido -> assertThat(pedido).startsWith("/v1beta/models/voz-ficticia:generateContent "));
    }

    private static ThrowingCallable chamada(AssertableApplicationContext contexto, String etapa) {
        return etapa.equals("na voz")
                ? () -> contexto.getBean(Voz.class).falar(RESPOSTA)
                : () -> contexto.getBean(Transcricao.class).transcrever(AUDIO, TipoDeAudio.WAV);
    }

    private static void esperaIndisponivel(ThrowingCallable chamada) {
        assertThatThrownBy(chamada)
                .isInstanceOf(IaIndisponivelException.class)
                .hasMessageContaining("indisponível agora")
                .hasNoCause();
    }

    private void comGemini(Consumer<AssertableApplicationContext> teste, String... propriedades) {
        GeminiConfigTest.adaptadorDaIa()
                .withPropertyValues("voxassist.ia.chave=" + CHAVE)
                .withPropertyValues(propriedades)
                .run(teste::accept);
    }

    private JsonNode corpoDoUnicoPedido() {
        assertThat(gemini.pedidos).hasSize(1);
        String pedido = gemini.pedidos.getFirst();
        return json(pedido.substring(pedido.indexOf(' ') + 1));
    }

    private static JsonNode json(String texto) {
        return new JsonMapper().readTree(texto);
    }

    private static String comTexto(String texto) {
        return """
                {"candidates": [{"finishReason": "STOP", "content": {"role": "model", "parts": [
                  {"text": "%s"}]}}]}""".formatted(texto);
    }

    private static String comAudio(byte[] audio) {
        // Serve às duas etapas no teste das variáveis de ambiente: a transcrição não acha texto
        return """
                {"candidates": [{"finishReason": "STOP", "content": {"role": "model", "parts": [
                  {"inlineData": {"mimeType": "audio/pcm", "data": "%s"}}]}}]}"""
                .formatted(Base64.getEncoder().encodeToString(audio));
    }
}
