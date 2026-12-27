package site.rafashafie.voxassist.adaptador.ia;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.YearMonth;
import java.util.regex.Pattern;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.boot.test.context.assertj.AssertableApplicationContext;
import org.springframework.boot.test.context.runner.ContextConsumer;
import org.springframework.core.io.ClassPathResource;
import site.rafashafie.voxassist.aplicacao.TipoDeAudio;
import site.rafashafie.voxassist.aplicacao.Transcricao;
import site.rafashafie.voxassist.aplicacao.Voz;
import site.rafashafie.voxassist.dominio.DadosDaFrase;
import site.rafashafie.voxassist.dominio.Dinheiro;

/**
 * Prova que a voz 3.8 e a transcrição do Gemini funcionam com o Spring AI (spec 005). A própria IA fala a frase,
 * então ninguém grava a voz. Usa a internet e gasta o limite, por isso só roda quando pedido, com GEMINI_API_KEY no
 * ambiente: ./mvnw test -Dtest=VozComIaDeVerdadeTest -Dia.real=true
 */
@EnabledIfSystemProperty(named = "ia.real", matches = "true")
class VozComIaDeVerdadeTest {

    /** Para ouvir depois. Fica fora do Git, e a voz e os valores são fictícios. */
    private static final Path PASTA = Path.of("target", "voz");

    /** "2.300", "2300" ou "2.300,00", sem ser parte de um número maior, ou por extenso. */
    private static final Pattern DOIS_MIL_E_TREZENTOS = Pattern.compile(
            "(?<![\\d.,])2\\.?300(?!\\d|\\.\\d)|dois mil e trezentos", Pattern.CASE_INSENSITIVE);

    @Test
    @DisplayName("CA1: fala, transcreve e entende o tablet de 3 mil, e a resposta falada diz os R$ 2.300")
    void tabletDeTresMil() throws Throwable {
        comAIaDeVerdade(contexto -> {
            DadosDaFrase dados = falarEEntender(contexto, "tablet", "E se eu comprar um tablet de três mil reais?");

            assertThat(dados.descricao()).containsIgnoringCase("tablet");
            assertThat(precoDe(dados)).isEqualTo(Dinheiro.emReais("3000.00"));

            String resposta = falarEOuvir(contexto, "resposta", "Resultado: cabe usando a reserva. "
                    + "Em janeiro de 2027, saem R$ 2.300,00 da reserva e restam R$ 300,00.");
            assertThat(resposta).as("transcrição da resposta falada").containsPattern(DOIS_MIL_E_TREZENTOS);
        });
    }

    @Test
    @DisplayName("CA15 e R16: dez mil novecentos e noventa é R$ 10.990, e não R$ 10,99")
    void dezMilNovecentosENoventa() throws Throwable {
        comAIaDeVerdade(contexto -> {
            DadosDaFrase dados = falarEEntender(contexto, "computador",
                    "Um computador de dez mil novecentos e noventa");

            assertThat(dados.descricao()).containsIgnoringCase("computador");
            assertThat(precoDe(dados)).isEqualTo(Dinheiro.emReais("10990.00"));
        });
    }

    @Test
    @DisplayName("CA1 e R1: transcreve e entende um WebM com som Opus, gravado pelo Chrome")
    void webmDoNavegador() throws Throwable {
        // A mesma frase do tablet, falada pela IA e regravada pelo navegador: não é a voz de ninguém
        byte[] webm = new ClassPathResource("voz/tablet.webm").getContentAsByteArray();
        comAIaDeVerdade(contexto -> {
            String transcrita = contexto.getBean(Transcricao.class).transcrever(webm, TipoDeAudio.WEBM);
            System.out.printf("%nTranscrito do WebM: %s%n", transcrita);
            DadosDaFrase dados = entender(contexto, transcrita);

            assertThat(dados.descricao()).containsIgnoringCase("tablet");
            assertThat(precoDe(dados)).isEqualTo(Dinheiro.emReais("3000.00"));
        });
    }

    /** Os beans e adaptadores da aplicação, com os modelos e os tempos do application.yml. */
    private static void comAIaDeVerdade(ContextConsumer<AssertableApplicationContext> teste) throws Throwable {
        String chave = System.getenv("GEMINI_API_KEY");
        assertThat(chave != null && !chave.isBlank()).as("GEMINI_API_KEY no ambiente").isTrue();
        GeminiConfigTest.adaptadorDaIa().run(teste);
    }

    private static DadosDaFrase falarEEntender(AssertableApplicationContext contexto, String nome, String frase)
            throws IOException {
        return entender(contexto, falarEOuvir(contexto, nome, frase));
    }

    private static DadosDaFrase entender(AssertableApplicationContext contexto, String transcrita) {
        FerramentasDeMentira ferramentas = new FerramentasDeMentira();
        contexto.getBean(AssistenteComIa.class).atender(transcrita, ferramentas);
        assertThat(ferramentas.simuladas).as("simulação pedida a partir de: %s", transcrita).hasSize(1);
        System.out.printf("Dados: %s%n", ferramentas.simuladas.getFirst());
        return ferramentas.simuladas.getFirst();
    }

    /** A IA fala o texto, e o áudio é conferido e transcrito de volta. */
    private static String falarEOuvir(AssertableApplicationContext contexto, String nome, String texto)
            throws IOException {
        byte[] audio = contexto.getBean(Voz.class).falar(texto);
        // Salva antes de conferir, para dar para ouvir mesmo se a conferência falhar
        Path arquivo = Files.write(Files.createDirectories(PASTA).resolve(nome + ".wav"), audio);
        WavDeFala wav = WavDeFala.ler(audio);
        System.out.printf("%nÁudio: %s (%s)%n", arquivo.toAbsolutePath(), wav);

        // Transcreve antes de conferir o som, para um problema não esconder o outro
        String transcrita = contexto.getBean(Transcricao.class).transcrever(audio, TipoDeAudio.WAV);
        System.out.printf("Falado: %s%nTranscrito: %s%n", texto, transcrita);
        wav.conferir();
        assertThat(transcrita).as("transcrição").isNotBlank();
        return transcrita;
    }

    private static Dinheiro precoDe(DadosDaFrase dados) {
        assertThat(dados.oQueFalta()).isEmpty();
        return dados.paraPedido(YearMonth.of(2027, 1)).preco();
    }
}
