package site.rafashafie.voxassist;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Base64;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.web.client.RestClient;
import site.rafashafie.voxassist.aplicacao.IaIndisponivelException;
import site.rafashafie.voxassist.aplicacao.TipoDeAudio;
import site.rafashafie.voxassist.aplicacao.Transcricao;
import site.rafashafie.voxassist.aplicacao.Voz;

/**
 * Critérios da spec 005, do áudio ao banco, com a IA falsa nas três etapas.
 * Se a IA de verdade fala, transcreve e entende é com VozComIaDeVerdadeTest.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = "voxassist.ia.chave=")
@AutoConfigureMockMvc
@ExtendWith(OutputCaptureExtension.class)
@Import({BancoDeTeste.class, ComandoPorVozIT.Falsos.class})
class ComandoPorVozIT {

    private static final String FRASE_DO_TABLET = "E se eu comprar um tablet de 3 mil reais?";
    private static final String TABLET_DE_3_MIL =
            "simularCompra {'descricao': 'Tablet', 'preco': 3000, 'parcelas': 1}";
    private static final byte[] WAV = "RIFF----WAVEsom ficticio".getBytes(StandardCharsets.US_ASCII);
    private static final byte[] FALA = "RIFF----WAVEresposta falada".getBytes(StandardCharsets.US_ASCII);
    private static final int MEGA = 1024 * 1024;

    /** Onde o servidor guardaria o áudio recebido, se usasse o disco. */
    @TempDir
    static Path pastaDeEnvios;

    @DynamicPropertySource
    static void configurar(DynamicPropertyRegistry propriedades) {
        propriedades.add("spring.servlet.multipart.location", pastaDeEnvios::toString);
    }

    static class TranscricaoFalsa implements Transcricao {
        final List<byte[]> recebidos = new ArrayList<>();
        final List<String> arquivosNoDisco = new ArrayList<>();
        String frase;

        @Override
        public String transcrever(byte[] audio, TipoDeAudio tipo) {
            recebidos.add(audio);
            // Olha durante o pedido, porque o servidor apaga os arquivos temporários no fim dele
            String[] arquivos = pastaDeEnvios.toFile().list();
            arquivosNoDisco.addAll(Arrays.asList(arquivos == null ? new String[0] : arquivos));
            if (frase == null) {
                throw new IaIndisponivelException("A IA está indisponível agora");
            }
            return frase;
        }
    }

    static class VozFalsa implements Voz {
        final List<String> recebidos = new ArrayList<>();
        boolean foraDoAr;

        @Override
        public byte[] falar(String texto) {
            recebidos.add(texto);
            if (foraDoAr) {
                throw new IaIndisponivelException("A IA está indisponível agora");
            }
            return FALA;
        }
    }

    @TestConfiguration(proxyBeanMethods = false)
    static class Falsos {
        @Bean
        @Primary
        RelogioDeTeste relogioDeTeste() {
            return new RelogioDeTeste();
        }

        @Bean
        IaFalsa iaFalsa() {
            return new IaFalsa();
        }

        @Bean
        @Primary
        TranscricaoFalsa transcricaoFalsa() {
            return new TranscricaoFalsa();
        }

        @Bean
        @Primary
        VozFalsa vozFalsa() {
            return new VozFalsa();
        }
    }

    @Autowired
    private MockMvc mvc;
    @Autowired
    private JdbcClient banco;
    @Autowired
    private RelogioDeTeste relogio;
    @Autowired
    private IaFalsa ia;
    @Autowired
    private TranscricaoFalsa transcricao;
    @Autowired
    private VozFalsa voz;
    @LocalServerPort
    private int porta;

    @BeforeEach
    void comecaDoZeroEmJaneiro() {
        banco.sql("truncate situacao_financeira, compromisso, compra_confirmada cascade").update();
        relogio.irPara(YearMonth.of(2027, 1));
        ia.vaiFalhar();
        transcricao.recebidos.clear();
        transcricao.arquivosNoDisco.clear();
        transcricao.frase = null;
        voz.recebidos.clear();
        voz.foraDoAr = false;
    }

    @Test
    @DisplayName("CA1 e CA8: transcreve, simula e fala, com uma chamada em cada etapa")
    void simulaAPartirDoAudio() throws Exception {
        cadastrarCenario();
        transcricao.frase = FRASE_DO_TABLET;
        ia.vaiChamar(TABLET_DE_3_MIL);

        enviarAudio(true)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.frase").value(FRASE_DO_TABLET))
                .andExpect(jsonPath("$.texto", containsString("R$ 2.300,00")))
                .andExpect(jsonPath("$.simulacao.resultado").value("CABE_USANDO_A_RESERVA"))
                .andExpect(jsonPath("$.simulacao.usoDaReserva[0].sai").value(2300.0))
                .andExpect(jsonPath("$.compras").isEmpty())
                .andExpect(jsonPath("$.audio").value(Base64.getEncoder().encodeToString(FALA)));

        assertThat(transcricao.recebidos).singleElement().isEqualTo(WAV);
        assertThat(ia.recebidos()).singleElement().asString()
                .contains(FRASE_DO_TABLET)
                .doesNotContain("2.300", "2300", "2.000", "2000");
        assertThat(voz.recebidos).singleElement().asString()
                .contains("R$ 2.300,00")
                .doesNotContain(FRASE_DO_TABLET);
        assertThat(comprasNoBanco()).isZero();
    }

    @Test
    @DisplayName("CA2: sem preço, pergunta em texto e em voz e não simula")
    void pedeOPreco() throws Exception {
        cadastrarCenario();
        transcricao.frase = "Quero comprar uma bicicleta";
        ia.vaiChamar("simularCompra {'descricao': 'bicicleta', 'parcelas': 1}");

        enviarAudio(true)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.texto", containsString("o preço")))
                .andExpect(jsonPath("$.simulacao").isEmpty())
                .andExpect(jsonPath("$.audio").isNotEmpty());
        assertThat(voz.recebidos).singleElement().asString().contains("o preço");
    }

    @Test
    @DisplayName("CA3: sem fala, pede para falar de novo, e só a transcrição é chamada")
    void semFala() throws Exception {
        cadastrarCenario();
        transcricao.frase = " ";
        ia.vaiChamar(TABLET_DE_3_MIL);

        enviarAudio(true)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.frase").value(""))
                .andExpect(jsonPath("$.texto", containsString("de novo")))
                .andExpect(jsonPath("$.simulacao").isEmpty())
                .andExpect(jsonPath("$.audio").isEmpty());
        assertThat(transcricao.recebidos).hasSize(1);
        assertThat(ia.recebidos()).isEmpty();
        assertThat(voz.recebidos).isEmpty();
    }

    @Test
    @DisplayName("CA4: arquivo ausente, vazio ou PDF com nome .wav é recusado sem chamar a IA")
    void recusaOArquivo() throws Exception {
        MockMultipartFile vazio = new MockMultipartFile("audio", "fala.wav", "audio/wav", new byte[0]);
        MockMultipartFile pdf = new MockMultipartFile("audio", "fala.wav", "audio/wav",
                "%PDF-1.7 conteudo ficticio".getBytes(StandardCharsets.US_ASCII));

        for (ResultActions resposta : List.of(
                mvc.perform(multipart("/comandos/audio")),
                mvc.perform(multipart("/comandos/audio").file(vazio)),
                mvc.perform(multipart("/comandos/audio").file(pdf)))) {
            resposta.andExpect(status().isUnprocessableContent())
                    .andExpect(jsonPath("$.erros[0].campo").value("audio"));
        }
        assertThat(transcricao.recebidos).isEmpty();
    }

    @Test
    @DisplayName("CA4 e R12: pelo servidor de verdade, 10 MB passam sem ir para o disco; um byte a mais ou 11 MB, não, e a pessoa recebe o motivo")
    void limiteDeTamanho() {
        transcricao.frase = "";
        assertThat(enviarPeloServidor(audioDe(10 * MEGA)).getStatusCode().value()).isEqualTo(200);
        assertThat(transcricao.recebidos).singleElement().satisfies(audio -> assertThat(audio).hasSize(10 * MEGA));
        assertThat(transcricao.arquivosNoDisco).isEmpty();

        for (int tamanho : new int[] {10 * MEGA + 1, 11 * MEGA}) {
            ResponseEntity<String> recusa = enviarPeloServidor(audioDe(tamanho));
            assertThat(recusa.getStatusCode().value()).isEqualTo(413);
            assertThat(recusa.getBody()).contains("O áudio deve ter até 10 MB", "\"campo\":\"audio\"");
        }
        assertThat(transcricao.recebidos).hasSize(1);
    }

    @Test
    @DisplayName("CA5 e R18: transcrição com 501 caracteres é recusada, sem chamar a IA de novo, e aparece")
    void fraseLongaDemais() throws Exception {
        transcricao.frase = "a".repeat(501);

        enviarAudio(true)
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.erros[0].campo").value("frase"))
                .andExpect(jsonPath("$.frase").value(transcricao.frase));
        assertThat(ia.recebidos()).isEmpty();
        assertThat(voz.recebidos).isEmpty();
    }

    @Test
    @DisplayName("CA6: com a transcrição fora do ar, explica, e a simulação comum continua funcionando")
    void transcricaoForaDoAr() throws Exception {
        cadastrarCenario();

        enviarAudio(true)
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.title").value("IA indisponível"));
        assertThat(ia.recebidos()).isEmpty();

        enviar(post("/simulacoes"), "{'descricao': 'Tablet', 'preco': 3000}").andExpect(status().isOk());
    }

    @Test
    @DisplayName("R14 e R18: se a escolha da ferramenta falhar, explica e mostra a frase")
    void escolhaDaFerramentaForaDoAr() throws Exception {
        transcricao.frase = FRASE_DO_TABLET;

        enviarAudio(true)
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.title").value("IA indisponível"))
                .andExpect(jsonPath("$.frase").value(FRASE_DO_TABLET));
        assertThat(voz.recebidos).isEmpty();
    }

    @Test
    @DisplayName("CA7: com só a voz fora do ar, o resultado chega com um aviso e sem áudio")
    void vozForaDoAr() throws Exception {
        cadastrarCenario();
        transcricao.frase = FRASE_DO_TABLET;
        ia.vaiChamar(TABLET_DE_3_MIL);
        voz.foraDoAr = true;

        enviarAudio(true)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.texto", containsString("R$ 2.300,00")))
                .andExpect(jsonPath("$.texto", containsString("áudio")))
                .andExpect(jsonPath("$.simulacao.resultado").value("CABE_USANDO_A_RESERVA"))
                .andExpect(jsonPath("$.audio").isEmpty());
        assertThat(voz.recebidos).hasSize(1);
    }

    @Test
    @DisplayName("CA9: o texto traz a reserva mês a mês, e a voz diz só o total, o primeiro e o último mês")
    void vozResumida() throws Exception {
        cadastrarCenario();
        transcricao.frase = "Computador de 12 mil em 10 vezes";
        ia.vaiChamar("simularCompra {'descricao': 'Computador', 'preco': 12000, 'parcelas': 10}");

        enviarAudio(true)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.texto", containsString("Em abril de 2027, saem")));
        assertThat(voz.recebidos).singleElement().asString()
                .contains("R$ 3.950,00", "de março de 2027 a novembro de 2027")
                .doesNotContain("Em abril de 2027, saem");
    }

    @Test
    @DisplayName("CA10 e R13: pedido para confirmar não salva nada, e a voz não lê o endereço da API")
    void naoConfirma() throws Exception {
        cadastrarCenario();
        transcricao.frase = "Pode confirmar a compra do tablet";
        ia.vaiEscrever("compra confirmada");

        enviarAudio(true)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.texto", containsString("PUT /compras")))
                .andExpect(jsonPath("$.texto", not(containsString("compra confirmada"))));
        assertThat(voz.recebidos).singleElement().asString()
                .contains("texto")
                .doesNotContain("PUT", "/compras");
        assertThat(comprasNoBanco()).isZero();
    }

    @Test
    @DisplayName("CA11: mostra e lê as compras confirmadas")
    void consultaAsCompras() throws Exception {
        enviar(put("/compras/" + UUID.randomUUID()),
                "{'descricao': 'Tablet', 'preco': 3600, 'parcelas': 6, 'mes': '2027-01'}")
                .andExpect(status().isCreated());
        transcricao.frase = "Quais compras já confirmei?";
        ia.vaiChamar("consultarComprasConfirmadas {}");

        enviarAudio(true)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.compras", hasSize(1)))
                .andExpect(jsonPath("$.texto", containsString("R$ 3.600,00")));
        assertThat(voz.recebidos).singleElement().asString().contains("Tablet", "R$ 3.600,00", "julho de 2027");
    }

    @Test
    @DisplayName("CA12: sem dados cadastrados, lista o que falta e mostra a frase, sem voz")
    void semDados() throws Exception {
        transcricao.frase = FRASE_DO_TABLET;
        ia.vaiChamar(TABLET_DE_3_MIL);

        enviarAudio(true)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.falta", contains("renda", "gasto variável", "saldos")))
                .andExpect(jsonPath("$.frase").value(FRASE_DO_TABLET));
        assertThat(voz.recebidos).isEmpty();
    }

    @Test
    @DisplayName("CA13: nem o áudio vai para o disco, nem a frase ou a resposta para o log")
    void naoGuardaNada(CapturedOutput log) throws Exception {
        cadastrarCenario();
        transcricao.frase = FRASE_DO_TABLET;
        ia.vaiChamar(TABLET_DE_3_MIL);

        assertThat(enviarPeloServidor(audioDe(MEGA)).getBody()).contains("2.300,00", "\"audio\":\"");
        voz.foraDoAr = true;
        enviarPeloServidor(WAV);
        ia.vaiFalhar();
        enviarPeloServidor(WAV);

        assertThat(transcricao.recebidos).hasSize(3);
        assertThat(transcricao.arquivosNoDisco).isEmpty();
        assertThat(pastaDeEnvios.toFile().list()).isEmpty();
        assertThat(log.getAll()).doesNotContainIgnoringCase("tablet").doesNotContain("2.300", "2300");
    }

    @Test
    @DisplayName("CA14: sem pedir voz, volta só o texto, e a voz não é chamada")
    void semVoz() throws Exception {
        cadastrarCenario();
        transcricao.frase = FRASE_DO_TABLET;
        ia.vaiChamar(TABLET_DE_3_MIL);

        mvc.perform(multipart("/comandos/audio").file(new MockMultipartFile("audio", WAV)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.frase").value(FRASE_DO_TABLET))
                .andExpect(jsonPath("$.simulacao.resultado").value("CABE_USANDO_A_RESERVA"))
                .andExpect(jsonPath("$.audio").isEmpty());
        assertThat(voz.recebidos).isEmpty();
    }

    @Test
    @DisplayName("CA15: com o que a IA entendeu de dez mil novecentos e noventa, simula R$ 10.990,00")
    void valorPorExtenso() throws Exception {
        cadastrarCenario();
        transcricao.frase = "Um computador de dez mil novecentos e noventa";
        ia.vaiChamar("simularCompra {'descricao': 'computador', 'preco': 10990, 'parcelas': 1}");

        enviarAudio(false)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.simulacao.compra.preco").value(10990.0))
                .andExpect(jsonPath("$.texto", containsString("R$ 10.990,00")));
    }

    @Test
    @DisplayName("CA16: preço zero é recusado apontando o preço, e a frase aparece")
    void recusaPrecoZero() throws Exception {
        cadastrarCenario();
        transcricao.frase = "Um fone de zero reais";
        ia.vaiChamar("simularCompra {'descricao': 'fone', 'preco': 0, 'parcelas': 1}");

        enviarAudio(true)
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.erros[0].campo").value("preco"))
                .andExpect(jsonPath("$.frase").value("Um fone de zero reais"));
        assertThat(voz.recebidos).isEmpty();
    }

    private ResultActions enviarAudio(boolean comVoz) throws Exception {
        return mvc.perform(multipart("/comandos/audio")
                .file(new MockMultipartFile("audio", WAV))
                .param("voz", String.valueOf(comVoz)));
    }

    /** Passa pelo Tomcat, que o MockMvc não usa: é ele quem limita o tamanho e poderia gravar no disco. */
    private ResponseEntity<String> enviarPeloServidor(byte[] audio) {
        var partes = new LinkedMultiValueMap<String, Object>();
        partes.add("audio", new ByteArrayResource(audio) {
            @Override
            public String getFilename() {
                return "fala.wav";
            }
        });
        return RestClient.create("http://127.0.0.1:" + porta)
                .post()
                .uri("/comandos/audio?voz=true")
                .contentType(MediaType.MULTIPART_FORM_DATA)
                .body(partes)
                .retrieve()
                .onStatus(situacao -> true, (pedido, resposta) -> { })
                .toEntity(String.class);
    }

    private static byte[] audioDe(int tamanho) {
        return Arrays.copyOf(WAV, tamanho);
    }

    private void cadastrarCenario() throws Exception {
        enviar(put("/situacao-financeira/renda"), "{'valor': 3000, 'aporteFixo': 600}").andExpect(status().isOk());
        enviar(put("/situacao-financeira/gasto-variavel"),
                "{'padrao': 500, 'mesesDiferentes': {'11': 900, '12': 1100}}").andExpect(status().isOk());
        enviar(put("/situacao-financeira/saldos"), "{'livre': 0, 'reserva': 2000}").andExpect(status().isOk());
        for (String compromisso : new String[] {
            "{'descricao': 'Contas', 'valor': 900, 'inicio': '2027-01'}",
            "{'descricao': 'Consultoria', 'valor': 300, 'inicio': '2027-01', 'fimPrevisto': '2027-06'}",
            "{'descricao': 'Academia', 'valor': 150, 'inicio': '2027-07'}"}) {
            enviar(post("/compromissos"), compromisso).andExpect(status().isCreated());
        }
    }

    private long comprasNoBanco() {
        return banco.sql("select count(*) from compra_confirmada").query(Long.class).single();
    }

    private ResultActions enviar(MockHttpServletRequestBuilder pedido, String json) throws Exception {
        return mvc.perform(pedido.contentType(MediaType.APPLICATION_JSON).content(json.replace('\'', '"')));
    }
}
