package site.rafashafie.voxassist.adaptador.ia;

import static org.assertj.core.api.Assertions.assertThat;

import com.google.genai.Client;
import com.google.genai.types.HttpOptions;
import com.google.genai.types.HttpRetryOptions;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.YearMonth;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.ai.audio.transcription.AudioTranscriptionPrompt;
import org.springframework.ai.audio.tts.TextToSpeechPrompt;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.google.genai.transcription.GoogleGenAiAudioTranscriptionOptions;
import org.springframework.ai.google.genai.transcription.GoogleGenAiTranscriptionConnectionDetails;
import org.springframework.ai.google.genai.transcription.GoogleGenAiTranscriptionModel;
import org.springframework.ai.google.genai.tts.GoogleGenAiAudioSpeechOptions;
import org.springframework.ai.google.genai.tts.GoogleGenAiTextToSpeechConnectionDetails;
import org.springframework.ai.google.genai.tts.GoogleGenAiTextToSpeechModel;
import org.springframework.beans.factory.support.StaticListableBeanFactory;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.retry.RetryPolicy;
import org.springframework.core.retry.RetryTemplate;
import site.rafashafie.voxassist.dominio.DadosDaFrase;
import site.rafashafie.voxassist.dominio.Dinheiro;

/**
 * Prova que a voz 3.8 e a transcrição do Gemini funcionam com o Spring AI (spec 005). A própria IA fala a frase,
 * então ninguém grava a voz. Usa a internet e gasta o limite, por isso só roda quando pedido, com GEMINI_API_KEY no
 * ambiente: ./mvnw test -Dtest=VozComIaDeVerdadeTest -Dia.real=true
 */
@EnabledIfSystemProperty(named = "ia.real", matches = "true")
class VozComIaDeVerdadeTest {

    private static final String VOZ = "gemini-3.8-flash-lite-tts";
    private static final String TRANSCRICAO = "gemini-3.5-transcribe";
    private static final String TEXTO = "gemini-3.5-flash-lite";
    /** Para ouvir depois. Fica fora do Git, e a voz e os valores são fictícios. */
    private static final Path PASTA = Path.of("target", "voz");

    @Test
    @DisplayName("CA1: fala, transcreve e entende o tablet de 3 mil")
    void tabletDeTresMil() throws IOException {
        DadosDaFrase dados = falarEOuvir("tablet", "E se eu comprar um tablet de três mil reais?");

        assertThat(dados.descricao()).containsIgnoringCase("tablet");
        assertThat(precoDe(dados)).isEqualTo(Dinheiro.emReais("3000.00"));
    }

    @Test
    @DisplayName("CA15 e R16: dez mil novecentos e noventa é R$ 10.990, e não R$ 10,99")
    void dezMilNovecentosENoventa() throws IOException {
        DadosDaFrase dados = falarEOuvir("computador", "Um computador de dez mil novecentos e noventa");

        assertThat(dados.descricao()).containsIgnoringCase("computador");
        assertThat(precoDe(dados)).isEqualTo(Dinheiro.emReais("10990.00"));
    }

    private static DadosDaFrase falarEOuvir(String nome, String frase) throws IOException {
        byte[] audio = falar(frase);
        // Salva antes de conferir, para dar para ouvir mesmo se a conferência falhar
        Path arquivo = Files.write(Files.createDirectories(PASTA).resolve(nome + ".wav"), audio);
        WavDeFala wav = WavDeFala.ler(audio);
        System.out.printf("%nÁudio: %s (%s)%n", arquivo.toAbsolutePath(), wav);

        // Transcreve antes de conferir o som, para um problema não esconder o outro
        String transcrita = transcrever(audio);
        System.out.printf("Falado: %s%nTranscrito: %s%n", frase, transcrita);
        wav.conferir();
        assertThat(transcrita).as("transcrição").isNotBlank();

        FerramentasDeMentira ferramentas = new FerramentasDeMentira();
        ChatModel gemini = new GeminiConfig().gemini(chave(), TEXTO, Duration.ofSeconds(20));
        var modelos = new StaticListableBeanFactory(Map.of("gemini", gemini)).getBeanProvider(ChatModel.class);
        new AssistenteComIa(modelos).atender(transcrita, ferramentas);
        assertThat(ferramentas.simuladas).as("simulação pedida a partir de: %s", transcrita).hasSize(1);
        System.out.printf("Dados: %s%n", ferramentas.simuladas.getFirst());
        return ferramentas.simuladas.getFirst();
    }

    private static Dinheiro precoDe(DadosDaFrase dados) {
        assertThat(dados.oQueFalta()).isEmpty();
        return dados.paraPedido(YearMonth.of(2027, 1)).preco();
    }

    private static byte[] falar(String frase) {
        // PCM faz o Spring AI devolver o que recebeu. As opções vão no pedido: só no modelo, ele ignora o PCM
        GoogleGenAiAudioSpeechOptions opcoes = GoogleGenAiAudioSpeechOptions.builder()
                .model(VOZ)
                .audioEncoding(GoogleGenAiAudioSpeechOptions.AudioEncoding.PCM)
                .build();
        byte[] audio = GoogleGenAiTextToSpeechModel.builder()
                .connectionDetails(GoogleGenAiTextToSpeechConnectionDetails.builder()
                        .genAiClient(cliente(Duration.ofSeconds(40)))
                        .build())
                .retryTemplate(semRepetir())
                .build()
                .call(new TextToSpeechPrompt(frase, opcoes))
                .getResult()
                .getOutput();
        return CabecalhoWav.garantir(audio);
    }

    private static String transcrever(byte[] audio) {
        return GoogleGenAiTranscriptionModel.builder()
                .connectionDetails(GoogleGenAiTranscriptionConnectionDetails.builder()
                        .client(cliente(Duration.ofSeconds(20)))
                        .build())
                .options(GoogleGenAiAudioTranscriptionOptions.builder().model(TRANSCRICAO).language("pt-BR").build())
                .retryTemplate(semRepetir())
                .build()
                // Sem nome de arquivo, o Spring AI informa audio/wav
                .call(new AudioTranscriptionPrompt(new ByteArrayResource(audio)))
                .getResult()
                .getOutput();
    }

    private static Client cliente(Duration tempoLimite) {
        HttpOptions http = HttpOptions.builder()
                .apiVersion("v1beta")
                .timeout(Math.toIntExact(tempoLimite.toMillis()))
                .retryOptions(HttpRetryOptions.builder().attempts(1))
                .build();
        return Client.builder().vertexAI(false).apiKey(chave()).httpOptions(http).build();
    }

    private static RetryTemplate semRepetir() {
        return new RetryTemplate(RetryPolicy.withMaxRetries(0));
    }

    private static String chave() {
        String chave = System.getenv("GEMINI_API_KEY");
        assertThat(chave != null && !chave.isBlank()).as("GEMINI_API_KEY no ambiente").isTrue();
        return chave;
    }
}
