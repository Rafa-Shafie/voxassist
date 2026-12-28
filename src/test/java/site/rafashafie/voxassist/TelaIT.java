package site.rafashafie.voxassist;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.entry;
import static org.assertj.core.api.Assertions.within;

import com.microsoft.playwright.APIResponse;
import com.microsoft.playwright.Browser;
import com.microsoft.playwright.BrowserContext;
import com.microsoft.playwright.BrowserType;
import com.microsoft.playwright.Clock;
import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.Playwright;
import com.microsoft.playwright.Request;
import com.microsoft.playwright.Route;
import com.microsoft.playwright.assertions.LocatorAssertions;
import com.microsoft.playwright.assertions.PlaywrightAssertions;
import com.microsoft.playwright.options.BoundingBox;
import com.microsoft.playwright.options.LoadState;
import com.microsoft.playwright.options.ReducedMotion;
import com.microsoft.playwright.options.ViewportSize;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.web.client.RestClient;
import site.rafashafie.voxassist.aplicacao.IaIndisponivelException;
import site.rafashafie.voxassist.aplicacao.TipoDeAudio;
import site.rafashafie.voxassist.aplicacao.Transcricao;
import site.rafashafie.voxassist.aplicacao.Voz;

/**
 * Critérios da spec 006, no Chrome já instalado, com o microfone falso dele e a IA falsa nas três etapas.
 * Com -Dtela.capturas=true, também salva imagens da tela em target/tela.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = "voxassist.ia.chave=")
@Import({BancoDeTeste.class, TelaIT.Falsos.class})
class TelaIT {

    private static final String FRASE_DO_TABLET = "E se eu comprar um tablet de 3 mil reais?";
    private static final String TABLET_DE_3_MIL = "simularCompra {'descricao': 'Tablet', 'preco': 3000}";
    private static final String FRASE_DO_COMPUTADOR = "Computador de 12 mil em 10 vezes, ou 10.990 à vista";
    private static final String COMPUTADOR =
            "simularCompra {'descricao': 'Computador', 'preco': 12000, 'parcelas': 10, 'precoAVista': 10990}";
    private static final String TABLET_EM_6_VEZES =
            "simularCompra {'descricao': 'Tablet', 'preco': 3600, 'parcelas': 6}";

    private static final String USA_A_RESERVA = "Cabe, mas usando a reserva";
    private static final Pattern MES_CURTO =
            Pattern.compile("jan|fev|mar|abr|mai|jun|jul|ago|set|out|nov|dez", Pattern.CASE_INSENSITIVE);
    private static final Pattern VALOR = Pattern.compile("\\d+(?:[.,]\\d+)*");

    static class TranscricaoFalsa implements Transcricao {
        final List<byte[]> recebidos = new CopyOnWriteArrayList<>();
        final List<TipoDeAudio> tipos = new CopyOnWriteArrayList<>();
        volatile String frase;

        @Override
        public String transcrever(byte[] audio, TipoDeAudio tipo) {
            recebidos.add(audio);
            tipos.add(tipo);
            if (frase == null) {
                throw new IaIndisponivelException("A IA está indisponível agora");
            }
            return frase;
        }
    }

    static class VozFalsa implements Voz {
        final List<String> recebidos = new CopyOnWriteArrayList<>();
        volatile boolean foraDoAr;

        @Override
        public byte[] falar(String texto) {
            recebidos.add(texto);
            if (foraDoAr) {
                throw new IaIndisponivelException("A IA está indisponível agora");
            }
            return silencio();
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

    private static Playwright playwright;
    private static Browser navegador;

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

    private BrowserContext contexto;
    private Page pagina;

    @BeforeAll
    static void abrirONavegador() {
        playwright = Playwright.create(
                new Playwright.CreateOptions().setEnv(Map.of("PLAYWRIGHT_SKIP_BROWSER_DOWNLOAD", "1")));
        navegador = playwright.chromium().launch(new BrowserType.LaunchOptions()
                .setChannel("chrome")
                .setHeadless(true)
                .setArgs(List.of("--use-fake-device-for-media-stream")));
        PlaywrightAssertions.setDefaultAssertionTimeout(10_000);
    }

    @AfterAll
    static void fecharONavegador() {
        if (playwright != null) {
            playwright.close();
        }
    }

    @BeforeEach
    void comecaDoZeroEmJaneiro() {
        limparOBanco();
        relogio.irPara(YearMonth.of(2027, 1));
        ia.vaiFalhar();
        transcricao.recebidos.clear();
        transcricao.tipos.clear();
        transcricao.frase = null;
        voz.recebidos.clear();
        voz.foraDoAr = false;
    }

    @AfterEach
    void fecharOContexto() {
        if (contexto != null) {
            contexto.close();
            contexto = null;
        }
    }

    // Critérios de aceite

    @Test
    @DisplayName("CA1, R1 e R7: a frase falada vira o resultado, com o áudio em WebM e o botão de ouvir")
    void falaAFraseDoTablet() {
        cadastrarCenario();
        abrir();

        falar(FRASE_DO_TABLET, TABLET_DE_3_MIL);

        verOTabletDe3Mil();
        assertThat(elemento("#frase-entendida")).isVisible();
        assertThat(elemento("#frase-dita")).hasText(FRASE_DO_TABLET);
        assertThat(elemento("#ouvir")).isVisible();
        conferirOAudioEnviado();
        assertThat(voz.recebidos).hasSize(1);
    }

    @Test
    @DisplayName("CA2 e R4: a frase escrita, com Enter, dá o mesmo resultado, sem botão de ouvir")
    void escreveAFraseDoTablet() {
        cadastrarCenario();
        abrir();

        simular(FRASE_DO_TABLET, TABLET_DE_3_MIL);

        verOTabletDe3Mil();
        assertThat(elemento("#ouvir")).isHidden();
        assertThat(voz.recebidos).isEmpty();
        assertThat(transcricao.recebidos).isEmpty();
    }

    @Test
    @DisplayName("CA3, R6, R9 e R10: o computador mostra a reserva mês a mês, o corte, a diferença e a atenção")
    void simulaOComputador() {
        cadastrarCenario();
        abrir();

        simular(FRASE_DO_COMPUTADOR, COMPUTADOR);

        verTitulo(USA_A_RESERVA);
        assertThat(elemento("#resumo")).containsText("R$ 3.950");
        assertThat(elemento("#grafico")).isVisible();
        conferirOGraficoDoComputador();
        assertThat(elemento("#corte-valor")).isVisible();
        assertThat(elemento("#corte-valor")).containsText("R$ 359,10");
        assertThat(elemento("#diferenca")).isVisible();
        assertThat(elemento("#diferenca")).containsText("R$ 1.010");
        assertThat(elemento("#diferenca")).containsText("a mais");
        // O mês vale para o preço parcelado, e não para os R$ 10.990 à vista
        assertThat(elemento("#primeiro-mes")).containsText("R$ 12.000 caberiam à vista");
        assertThat(elemento("#atencao")).isVisible();
        assertThat(textoDaPaginaSemARespostaCompleta()).doesNotContain("1.200", "R$ 2.000");
    }

    @Test
    @DisplayName("CA4 e R8: o que não cabe mostra quanto falta, sem ponto de atenção")
    void simulaOQueNaoCabe() {
        cadastrarCenario();
        abrir();

        simular("Um notebook de 5 mil reais", "simularCompra {'descricao': 'Notebook', 'preco': 5000}");

        verTitulo("Não cabe");
        assertThat(elemento("#resumo")).containsText("R$ 1.700");
        assertThat(elemento("#atencao")).isHidden();
    }

    @Test
    @DisplayName("CA5 e R10: o que cabe no saldo livre não tem gráfico, atenção nem primeiro mês")
    void simulaOQueCabe() {
        cadastrarCenario();
        abrir();

        simular("Um tablet de 3.600 em 6 vezes", TABLET_EM_6_VEZES);

        verTitulo("Cabe no seu saldo livre");
        assertThat(elemento("#grafico")).isHidden();
        assertThat(elemento("#atencao")).isHidden();
        assertThat(elemento("#primeiro-mes")).isHidden();
        assertThat(elemento("#numeros")).isHidden();
    }

    @Test
    @DisplayName("CA17, R6, R8, R10 e R23: o que já sairia da reserva por outra compra não é atribuído à compra nova")
    void naoCulpaACompraNova() {
        cadastrarCenario();
        abrir();
        simular(FRASE_DO_TABLET, TABLET_DE_3_MIL);
        verTitulo(USA_A_RESERVA);
        assertThat(elemento("#ja-apertado")).isHidden();
        elemento("#confirmar").click();
        assertThat(elemento("#confirmar")).hasText("Compra confirmada");

        // A parcela de R$ 600 cabe na folga: os R$ 2.300 são todos do tablet já confirmado
        simular("Uma TV de 3.600 em 6 vezes", "simularCompra {'descricao': 'TV', 'preco': 3600, 'parcelas': 6}");

        assertThat(elemento("#compra-entendida")).containsText("TV");
        assertThat(elemento("#resumo")).hasText("Somando esta compra ao que já estava previsto, "
                + "saem R$ 2.300 da sua reserva, em janeiro de 2027.");
        assertThat(elemento("#ja-apertado"))
                .hasText("Mesmo sem esta compra, o saldo livre não bastaria em janeiro de 2027.");
        assertThat(elemento("#atencao")).isVisible();
        assertThat(elemento("#atencao")).containsText("a conta usa mais do que a sua reserva de hoje");
        assertThat(elemento("#atencao")).not().containsText("esta compra");
    }

    @Test
    @DisplayName("R23: os meses já apertados que são seguidos aparecem juntos")
    void juntaOsMesesApertadosSeguidos() {
        cadastrarCenario();
        abrir();
        simular(FRASE_DO_COMPUTADOR, COMPUTADOR);
        verTitulo(USA_A_RESERVA);
        elemento("#confirmar").click();
        assertThat(elemento("#confirmar")).hasText("Compra confirmada");

        simular("Um fone de 100 reais", "simularCompra {'descricao': 'Fone', 'preco': 100}");

        assertThat(elemento("#compra-entendida")).containsText("Fone");
        assertThat(elemento("#ja-apertado")).hasText(
                "Mesmo sem esta compra, o saldo livre não bastaria de março a novembro de 2027.");
    }

    @Test
    @DisplayName("R23: os meses já apertados que são separados não viram um período só")
    void separaOsMesesApertadosDistantes() {
        cadastrarCenario();
        abrir();
        simular(FRASE_DO_TABLET, TABLET_DE_3_MIL);
        assertThat(elemento("#compra-entendida")).containsText("Tablet");
        elemento("#confirmar").click();
        assertThat(elemento("#confirmar")).hasText("Compra confirmada");
        simular("Um sofá de 4 mil em junho",
                "simularCompra {'descricao': 'Sofá', 'preco': 4000, 'mes': 6, 'ano': 2027}");
        assertThat(elemento("#compra-entendida")).containsText("Sofá");
        elemento("#confirmar").click();
        assertThat(elemento("#confirmar")).hasText("Compra confirmada");

        simular("Um fone de 100 reais", "simularCompra {'descricao': 'Fone', 'preco': 100}");

        assertThat(elemento("#compra-entendida")).containsText("Fone");
        assertThat(elemento("#ja-apertado")).hasText("Mesmo sem esta compra, o saldo livre não bastaria "
                + "em janeiro de 2027 e em junho de 2027.");
    }

    @Test
    @DisplayName("R10: parcelar pelo mesmo preço ou por menos aparece sem sinal trocado")
    void mostraADiferencaZeroOuNegativa() {
        cadastrarCenario();
        abrir();

        simular("Uma TV de 3.600 em 6 vezes, ou 3.600 à vista",
                "simularCompra {'descricao': 'TV', 'preco': 3600, 'parcelas': 6, 'precoAVista': 3600}");
        assertThat(elemento("#diferenca-valor")).hasText("Mesmo preço");

        simular("Uma TV de 3.600 em 6 vezes, ou 4.000 à vista",
                "simularCompra {'descricao': 'TV', 'preco': 3600, 'parcelas': 6, 'precoAVista': 4000}");
        assertThat(elemento("#diferenca-valor")).hasText("R$ 400 a menos");
        assertThat(elemento("#diferenca-texto")).containsText("10%");
        assertThat(elemento("#corte")).isHidden();
    }

    @Test
    @DisplayName("CA6 e R11: sem o preço, mostra a pergunta, sem botão de confirmar")
    void perguntaOPreco() {
        cadastrarCenario();
        abrir();

        simular("Quero comprar uma bicicleta", "simularCompra {'descricao': 'bicicleta', 'parcelas': 1}");

        assertThat(elemento("#mensagem")).isVisible();
        assertThat(elemento("#mensagem")).containsText("o preço");
        assertThat(elemento("#confirmar")).isHidden();
    }

    @Test
    @DisplayName("CA7 e R3: com o microfone negado, explica, e escrever continua funcionando")
    void negaOMicrofone() {
        cadastrarCenario();
        // Uma lista vazia de permissões nega o microfone, em vez de deixar a pergunta sem resposta
        abrir(opcoes().setPermissions(List.of()));

        elemento("#microfone").click();

        assertThat(elemento("#aviso-microfone")).isVisible();
        assertThat(elemento("#aviso-microfone")).not().isEmpty();
        simular(FRASE_DO_TABLET, TABLET_DE_3_MIL);
        verTitulo(USA_A_RESERVA);
    }

    @Test
    @DisplayName("CA8 e R1: aos 29 segundos ainda ouve, e aos 30 para e envia sozinha, uma vez só")
    void paraDeGravarAos30Segundos() {
        cadastrarCenario();
        transcricao.frase = FRASE_DO_TABLET;
        ia.vaiChamar(TABLET_DE_3_MIL);
        novaPagina(opcoes());
        pagina.clock().install(new Clock.InstallOptions().setTime("2027-01-10T10:00:00"));
        pagina.navigate(endereco());
        // Com o relógio parado, só o runFor faz o tempo da página passar
        pagina.clock().pauseAt("2027-01-10T11:00:00");

        comecarAOuvir();
        gravarUmPouco();
        pagina.clock().runFor(29_000);
        // Dá tempo para uma parada antes da hora aparecer
        gravarUmPouco();
        esperarEtapa("ouvindo");
        assertThat(transcricao.recebidos).isEmpty();

        pagina.clock().runFor(1_000);
        pagina.clock().resume();

        verTitulo(USA_A_RESERVA);
        pagina.clock().runFor(60_000);
        // Dá tempo para um segundo envio chegar ao servidor, se houvesse
        gravarUmPouco();
        conferirOAudioEnviado();
    }

    @Test
    @DisplayName("CA9, R13 e R14: nada é salvo sem confirmar, e tocar várias vezes salva uma compra só")
    void confirmaUmaVezSo() {
        cadastrarCenario();
        abrir();
        simular(FRASE_DO_TABLET, TABLET_DE_3_MIL);
        verTitulo(USA_A_RESERVA);
        assertThat(comprasNoBanco()).isZero();

        elemento("#confirmar").dblclick();
        assertThat(elemento("#confirmar")).hasText("Compra confirmada");
        // Forçado, porque o botão pode estar desativado depois de confirmar
        elemento("#confirmar").click(new Locator.ClickOptions().setForce(true));

        assertThat(elemento("#compras-lista li")).hasCount(1);
        assertThat(elemento("#compras-lista li")).containsText("Tablet");
        assertThat(comprasNoBanco()).isEqualTo(1);

        pagina.reload();
        assertThat(elemento("#compras-lista li")).hasCount(1);
        assertThat(elemento("#compras-lista li")).containsText("Tablet");
        assertThat(comprasNoBanco()).isEqualTo(1);
    }

    @Test
    @DisplayName("CA10 e R12: com a IA fora do ar, explica, e tentar de novo traz o resultado")
    void tentaDeNovoQuandoAIaVolta() {
        cadastrarCenario();
        abrir();

        escrever(FRASE_DO_TABLET);

        verErro();
        assertThat(elemento("#mensagem")).containsText("indisponível");

        ia.vaiChamar(TABLET_DE_3_MIL);
        elemento("#tentar").click();

        verTitulo(USA_A_RESERVA);
    }

    @Test
    @DisplayName("CA10 e R12: com o servidor fora do ar, explica e deixa tentar de novo")
    void explicaOServidorForaDoAr() {
        cadastrarCenario();
        abrir();
        pagina.route("**/comandos", Route::abort);

        simular(FRASE_DO_TABLET, TABLET_DE_3_MIL);

        verErro();
        assertThat(elemento("#mensagem-titulo")).not().isEmpty();
        assertThat(elemento("#mensagem-texto")).not().isEmpty();

        pagina.unroute("**/comandos");
        elemento("#tentar").click();
        verTitulo(USA_A_RESERVA);
    }

    @Test
    @DisplayName("CA11 e R7: sem cadastro, mostra a frase, o que falta e o link para o Swagger")
    void mostraOQueFaltaCadastrar() {
        abrir();

        falar(FRASE_DO_TABLET, TABLET_DE_3_MIL);

        verErro();
        assertThat(elemento("#mensagem-falta li")).hasText(
                new String[] {"renda", "gasto variável", "saldos"},
                new LocatorAssertions.HasTextOptions().setIgnoreCase(true));
        assertThat(elemento("#mensagem-cadastro a")).isVisible();
        assertThat(elemento("#mensagem-cadastro a")).hasAttribute("href", "swagger-ui.html");
        assertThat(elemento("#frase-entendida")).isVisible();
        assertThat(elemento("#frase-dita")).hasText(FRASE_DO_TABLET);
        assertThat(elemento("#confirmar")).isHidden();
    }

    @Test
    @DisplayName("CA12 e R21: a descrição com marcação aparece escrita, no resultado e na lista")
    void mostraAMarcacaoComoTexto() {
        cadastrarCenario();
        abrir();

        simular("Um teste de 3 mil reais", "simularCompra {'descricao': '<b>teste</b>', 'preco': 3000}");

        verTitulo(USA_A_RESERVA);
        assertThat(elemento("#compra-entendida")).containsText("<b>teste</b>");
        assertThat(elemento("#painel b")).hasCount(0);

        elemento("#confirmar").click();

        assertThat(elemento("#compras-lista li")).containsText("<b>teste</b>");
        assertThat(elemento("#painel b")).hasCount(0);
    }

    @Test
    @DisplayName("CA13 e R16: em 390 pixels, nada é cortado nem rola para os lados")
    void cabeNoCelular() {
        abrir(opcoes().setViewportSize(390, 844));
        conferirALargura();

        simular(FRASE_DO_TABLET, TABLET_DE_3_MIL);
        verErro();
        conferirALargura();

        cadastrarCenario();
        simular(FRASE_DO_COMPUTADOR, COMPUTADOR);
        verTitulo(USA_A_RESERVA);
        assertThat(elemento("#grafico")).isVisible();
        conferirALargura();
    }

    @Test
    @DisplayName("CA13 e R16: em 390 pixels, um gráfico de mais de 12 meses também cabe")
    void cabeNoCelularComGraficoLongo() {
        cadastrarCenario();
        pelaApi(HttpMethod.PUT, "/situacao-financeira/saldos", "{'livre': 0, 'reserva': 50000}");
        abrir(opcoes().setViewportSize(390, 844));

        // Parcelas de R$ 1.200, acima de qualquer folga: a reserva é usada de março de 2027 a janeiro de 2029
        simular("Uma reforma de 28.800 em 24 vezes",
                "simularCompra {'descricao': 'Reforma', 'preco': 28800, 'parcelas': 24}");

        verTitulo(USA_A_RESERVA);
        assertThat(elemento("#grafico")).isVisible();
        conferirALargura();
    }

    @Test
    @DisplayName("CA14 e R17: só com o teclado, escreve, simula e confirma")
    void usaSoOTeclado() {
        cadastrarCenario();
        ia.vaiChamar(TABLET_DE_3_MIL);
        abrir();

        irComTabAte("frase");
        pagina.keyboard().type(FRASE_DO_TABLET);
        pagina.keyboard().press("Enter");
        verTitulo(USA_A_RESERVA);
        irComTabAte("confirmar");
        pagina.keyboard().press("Enter");

        assertThat(elemento("#confirmar")).hasText("Compra confirmada");
        assertThat(comprasNoBanco()).isEqualTo(1);
    }

    @Test
    @DisplayName("CA15: com a voz fora do ar, mostra o resultado e o aviso, sem botão de ouvir")
    void avisaQueAVozFalhou() {
        cadastrarCenario();
        voz.foraDoAr = true;
        abrir();

        falar(FRASE_DO_TABLET, TABLET_DE_3_MIL);

        verTitulo(USA_A_RESERVA);
        assertThat(elemento("#aviso-voz")).isVisible();
        assertThat(elemento("#ouvir")).isHidden();
        assertThat(voz.recebidos).hasSize(1);
    }

    @Test
    @DisplayName("CA16 e R22: abrir e usar a página não faz pedido a outro site nem gera erro no console")
    void naoSaiDoProprioEndereco() {
        cadastrarCenario();
        novaPagina(opcoes());
        List<String> pedidos = new ArrayList<>();
        List<String> erros = new ArrayList<>();
        pagina.onRequest(pedido -> pedidos.add(pedido.url()));
        pagina.onPageError(erros::add);
        pagina.onConsoleMessage(mensagem -> {
            if ("error".equals(mensagem.type())) {
                erros.add(mensagem.text());
            }
        });

        pagina.navigate(endereco());
        pagina.waitForLoadState(LoadState.NETWORKIDLE);
        assertThat(erros).isEmpty();
        falar(FRASE_DO_TABLET, TABLET_DE_3_MIL);
        verTitulo(USA_A_RESERVA);
        pagina.waitForLoadState(LoadState.NETWORKIDLE);
        assertThat(erros).isEmpty();

        assertThat(pedidos)
                .contains(endereco() + "/", endereco() + "/compras")
                .allMatch(url -> url.startsWith(endereco() + "/") || url.startsWith("blob:"));
    }

    // Regras que os critérios não cobrem

    @Test
    @DisplayName("R2: enquanto pensa, um segundo envio não chega ao servidor")
    void naoAceitaOutroPedidoEnquantoPensa() {
        cadastrarCenario();
        abrir();
        List<Route> seguros = new ArrayList<>();
        pagina.route("**/comandos", seguros::add);

        simular(FRASE_DO_TABLET, TABLET_DE_3_MIL);
        pagina.waitForCondition(() -> !seguros.isEmpty());
        esperarEtapa("pensando");
        assertThat(elemento("#pensando")).isVisible();

        pagina.keyboard().press("Enter");
        // O envio direto do formulário não depende de o campo ou o botão estarem desativados
        pagina.evaluate("""
                () => {
                    document.querySelector('#frase').value = 'Outro pedido';
                    document.querySelector('#formulario').requestSubmit();
                }""");
        elemento("#microfone").click(new Locator.ClickOptions().setForce(true));
        esperarEtapa("pensando");
        seguros.getFirst().resume();

        verTitulo(USA_A_RESERVA);
        esperarEtapa("resultado");
        assertThat(seguros).hasSize(1);
        assertThat(ia.recebidos()).hasSize(1);
        assertThat(transcricao.recebidos).isEmpty();
    }

    @Test
    @DisplayName("R2 e R3: enquanto o navegador pede o microfone, avisa e não aceita outro pedido")
    void esperaAPermissaoDoMicrofone() {
        cadastrarCenario();
        novaPagina(opcoes());
        pagina.addInitScript("""
                const pedir = navigator.mediaDevices.getUserMedia.bind(navigator.mediaDevices);
                window.pedidosDeMicrofone = 0;
                navigator.mediaDevices.getUserMedia = async opcoes => {
                    window.pedidosDeMicrofone++;
                    await new Promise(liberar => window.permitir = liberar);
                    return pedir(opcoes);
                };""");
        pagina.navigate(endereco());

        elemento("#microfone").click();
        elemento("#microfone").click(new Locator.ClickOptions().setForce(true));

        assertThat(elemento("#etapa")).hasText("Abrindo o microfone…");
        assertThat(elemento("#simular")).hasAttribute("aria-disabled", "true");
        assertThat(pagina.evaluate("window.pedidosDeMicrofone")).isEqualTo(1);
        pagina.evaluate("window.permitir()");
        esperarEtapa("ouvindo");
        assertThat(elemento("#etapa")).hasText("Ouvindo. Toque para parar");
    }

    @Test
    @DisplayName("R12 e R13: se a resposta da confirmação se perde depois de outro pedido, avisa e atualiza a lista")
    void avisaQueAConfirmacaoAntigaSePerdeu() {
        cadastrarCenario();
        abrir();
        simular(FRASE_DO_TABLET, TABLET_DE_3_MIL);
        verTitulo(USA_A_RESERVA);
        List<Route> seguros = new ArrayList<>();
        pagina.route("**/compras/*", seguros::add);
        elemento("#confirmar").click();
        pagina.waitForCondition(() -> !seguros.isEmpty());

        simular("Uma TV de 3.600 em 6 vezes", "simularCompra {'descricao': 'TV', 'preco': 3600, 'parcelas': 6}");
        assertThat(elemento("#compra-entendida")).containsText("TV");
        // O servidor salva, mas a resposta não chega à página
        seguros.getFirst().fetch();
        seguros.getFirst().abort();

        assertThat(elemento("#aviso-microfone")).hasText(
                "Não consegui saber se a compra foi confirmada: Tablet. Confira na lista de compras confirmadas.");
        assertThat(elemento("#compras-lista li")).containsText("Tablet");
        assertThat(elemento("#confirmar")).hasText("Confirmar esta compra");
        assertThat(elemento("#confirmar-erro")).isHidden();
        assertThat(comprasNoBanco()).isEqualTo(1);
    }

    @Test
    @DisplayName("R4: a frase escrita para em 500 caracteres")
    void limitaAFraseA500Caracteres() {
        abrir();
        assertThat(elemento("#frase")).hasAttribute("maxlength", "500");

        elemento("#frase").pressSequentially("a".repeat(501));

        assertThat(elemento("#frase")).hasValue("a".repeat(500));
        Request pedido = pagina.waitForRequest("**/comandos", () -> elemento("#frase").press("Enter"));
        assertThat(pedido.postData()).contains("\"" + "a".repeat(500) + "\"");
    }

    @Test
    @DisplayName("R5: a opção começa ligada e, desmarcada, a voz não é chamada")
    void naoPedeAVozComAOpcaoDesligada() {
        cadastrarCenario();
        abrir();
        assertThat(elemento("#ouvir-resposta")).isChecked();

        elemento("#ouvir-resposta").uncheck();
        falar(FRASE_DO_TABLET, TABLET_DE_3_MIL);

        verTitulo(USA_A_RESERVA);
        assertThat(elemento("#ouvir")).isHidden();
        assertThat(elemento("#aviso-voz")).isHidden();
        assertThat(voz.recebidos).isEmpty();
    }

    @Test
    @DisplayName("R5: a resposta toca sozinha, e o botão para e toca de novo")
    void tocaEParaAResposta() {
        cadastrarCenario();
        abrir();

        falar(FRASE_DO_TABLET, TABLET_DE_3_MIL);
        assertThat(elemento("#ouvir")).hasText("Parar");

        elemento("#ouvir").click();
        assertThat(elemento("#ouvir")).hasText("Ouvir a resposta");
        elemento("#ouvir").click();
        assertThat(elemento("#ouvir")).hasText("Parar");
    }

    @Test
    @DisplayName("R5: se o navegador bloqueia o som automático, a pessoa ouve pelo botão")
    void ouvePeloBotaoSeOSomForBloqueado() {
        cadastrarCenario();
        novaPagina(opcoes());
        // Recusa só a primeira vez, como o navegador faz sem um toque da pessoa
        pagina.addInitScript("""
                const tocar = HTMLMediaElement.prototype.play;
                HTMLMediaElement.prototype.play = function () {
                    HTMLMediaElement.prototype.play = tocar;
                    return Promise.reject(new DOMException('bloqueado', 'NotAllowedError'));
                };""");
        pagina.navigate(endereco());

        falar(FRASE_DO_TABLET, TABLET_DE_3_MIL);

        verTitulo(USA_A_RESERVA);
        esperarEtapa("resultado");
        assertThat(elemento("#ouvir")).hasText("Ouvir a resposta");
        elemento("#ouvir").click();
        assertThat(elemento("#ouvir")).hasText("Parar");
    }

    @Test
    @DisplayName("R3: num navegador que não grava, explica, e escrever continua funcionando")
    void explicaQueONavegadorNaoGrava() {
        cadastrarCenario();
        novaPagina(opcoes());
        pagina.addInitScript("delete window.MediaRecorder");
        pagina.navigate(endereco());

        elemento("#microfone").click();

        assertThat(elemento("#aviso-microfone")).containsText("não consegue gravar");
        simular(FRASE_DO_TABLET, TABLET_DE_3_MIL);
        verTitulo(USA_A_RESERVA);
    }

    @Test
    @DisplayName("R12: um pedido recusado mostra o motivo e deixa tentar de novo")
    void explicaOPedidoRecusado() {
        cadastrarCenario();
        abrir();

        simular("Um tablet de 3 mil em março de 2040",
                "simularCompra {'descricao': 'Tablet', 'preco': 3000, 'mes': 3, 'ano': 2040}");

        verErro();
        assertThat(elemento("#mensagem-titulo")).hasText("Não deu para simular");
        assertThat(elemento("#mensagem-texto")).containsText("5 anos");
        assertThat(elemento("#confirmar")).isHidden();
    }

    @Test
    @DisplayName("R12 e R14: se a confirmação falha, explica, e confirmar de novo salva uma compra só")
    void confirmaDeNovoDepoisDeUmaFalha() {
        cadastrarCenario();
        abrir();
        simular(FRASE_DO_TABLET, TABLET_DE_3_MIL);
        verTitulo(USA_A_RESERVA);
        pagina.route("**/compras/*", Route::abort);

        elemento("#confirmar").click();
        assertThat(elemento("#confirmar-erro")).isVisible();
        assertThat(elemento("#confirmar")).hasText("Confirmar esta compra");
        assertThat(comprasNoBanco()).isZero();

        pagina.unroute("**/compras/*");
        elemento("#confirmar").click();
        assertThat(elemento("#confirmar")).hasText("Compra confirmada");
        assertThat(elemento("#confirmar-erro")).isHidden();
        assertThat(comprasNoBanco()).isEqualTo(1);
    }

    @Test
    @DisplayName("R19: a página avisa que o áudio e a frase vão para o Google e pede valores de teste")
    void avisaSobreOGoogle() {
        abrir();

        assertThat(elemento(".privacidade")).isVisible();
        assertThat(elemento(".privacidade")).containsText("O áudio e a frase vão para o Google");
        assertThat(elemento(".privacidade")).containsText("Use só valores de teste");
    }

    @Test
    @DisplayName("R17: os textos têm contraste de pelo menos 4,5 para 1")
    void temContraste() {
        abrir(opcoes().setReducedMotion(ReducedMotion.REDUCE));
        conferirOContraste();

        simular(FRASE_DO_TABLET, TABLET_DE_3_MIL);
        verErro();
        conferirOContraste();

        cadastrarCenario();
        simular("Um tablet de 3.600 em 6 vezes", TABLET_EM_6_VEZES);
        verTitulo("Cabe no seu saldo livre");
        conferirOContraste();

        simular(FRASE_DO_COMPUTADOR, COMPUTADOR);
        verTitulo(USA_A_RESERVA);
        assertThat(elemento("#atencao")).isVisible();
        conferirOContraste();
    }

    @Test
    @DisplayName("R17: quem pediu menos movimento não vê animação")
    void paraAsAnimacoes() {
        cadastrarCenario();
        transcricao.frase = FRASE_DO_TABLET;
        ia.vaiChamar(TABLET_DE_3_MIL);
        abrir(opcoes().setReducedMotion(ReducedMotion.REDUCE));
        List<Route> seguros = new ArrayList<>();
        pagina.route(Pattern.compile(".*/comandos/audio.*"), seguros::add);

        comecarAOuvir();
        gravarUmPouco();
        conferirQueNadaSeMexe();

        elemento("#microfone").click();
        pagina.waitForCondition(() -> !seguros.isEmpty());
        esperarEtapa("pensando");
        conferirQueNadaSeMexe();

        seguros.getFirst().resume();
        verTitulo(USA_A_RESERVA);
    }

    @Test
    @DisplayName("R18: depois de um pedido por voz, nada fica guardado no navegador")
    void naoGuardaNadaNoNavegador() {
        cadastrarCenario();
        abrir();

        falar(FRASE_DO_TABLET, TABLET_DE_3_MIL);
        verTitulo(USA_A_RESERVA);

        Object guardados = pagina.evaluate("""
                async () => localStorage.length + sessionStorage.length
                    + (await indexedDB.databases()).length + (await caches.keys()).length""");
        assertThat(guardados).isEqualTo(0);
        assertThat(contexto.cookies()).isEmpty();
    }

    @Test
    @DisplayName("R18: depois de gravar, o microfone é desligado")
    void desligaOMicrofone() {
        cadastrarCenario();
        novaPagina(opcoes());
        pagina.addInitScript("""
                const pedir = navigator.mediaDevices.getUserMedia.bind(navigator.mediaDevices);
                navigator.mediaDevices.getUserMedia = async opcoes => window.fluxo = await pedir(opcoes);""");
        pagina.navigate(endereco());

        falar(FRASE_DO_TABLET, TABLET_DE_3_MIL);
        verTitulo(USA_A_RESERVA);

        assertThat(pagina.evaluate("window.fluxo.getTracks().map(trilha => trilha.readyState)"))
                .isEqualTo(List.of("ended"));
    }

    @Test
    @DisplayName("R1, R3 e R18: se as ondas falham, a gravação segue sem elas, e o microfone é desligado no fim")
    void gravaMesmoSemAsOndas() {
        cadastrarCenario();
        novaPagina(opcoes());
        pagina.addInitScript("""
                const pedir = navigator.mediaDevices.getUserMedia.bind(navigator.mediaDevices);
                navigator.mediaDevices.getUserMedia = async opcoes => window.fluxo = await pedir(opcoes);
                AudioContext.prototype.createMediaStreamSource = () => {
                    throw new DOMException('falhou', 'NotSupportedError');
                };""");
        pagina.navigate(endereco());

        falar(FRASE_DO_TABLET, TABLET_DE_3_MIL);

        verTitulo(USA_A_RESERVA);
        conferirOAudioEnviado();
        assertThat(pagina.evaluate("window.fluxo.getTracks().map(trilha => trilha.readyState)"))
                .isEqualTo(List.of("ended"));
    }

    @Test
    @DisplayName("R14: a lista pedida ao abrir a página, se atrasar, não apaga a compra recém-confirmada")
    void ignoraAListaAtrasada() {
        cadastrarCenario();
        novaPagina(opcoes());
        List<Route> atrasados = new ArrayList<>();
        List<APIResponse> antigas = new ArrayList<>();
        pagina.route("**/compras", rota -> {
            if (atrasados.isEmpty()) {
                atrasados.add(rota);
                antigas.add(rota.fetch());
            } else {
                rota.resume();
            }
        });
        pagina.navigate(endereco());
        pagina.waitForCondition(() -> !antigas.isEmpty());

        simular(FRASE_DO_TABLET, TABLET_DE_3_MIL);
        verTitulo(USA_A_RESERVA);
        elemento("#confirmar").click();
        assertThat(elemento("#compras-lista li")).containsText("Tablet");
        atrasados.getFirst().fulfill(new Route.FulfillOptions().setResponse(antigas.getFirst()));

        conferirQueAListaTem("Tablet");
    }

    @Test
    @DisplayName("R14: a lista que vem com a consulta, se atrasar, não apaga a compra recém-confirmada")
    void ignoraAConsultaAtrasada() {
        cadastrarCenario();
        abrir();
        simular(FRASE_DO_TABLET, TABLET_DE_3_MIL);
        verTitulo(USA_A_RESERVA);
        List<Route> confirmacoes = new ArrayList<>();
        pagina.route("**/compras/*", confirmacoes::add);
        elemento("#confirmar").click();
        pagina.waitForCondition(() -> !confirmacoes.isEmpty());

        // A consulta é respondida antes de a compra ser salva, mas só chega à página depois
        List<Route> consultas = new ArrayList<>();
        List<APIResponse> antigas = new ArrayList<>();
        pagina.route("**/comandos", rota -> {
            consultas.add(rota);
            antigas.add(rota.fetch());
        });
        simular("Quais compras já confirmei?", "consultarComprasConfirmadas {}");
        pagina.waitForCondition(() -> !antigas.isEmpty());
        confirmacoes.getFirst().resume();
        assertThat(elemento("#compras-lista li")).containsText("Tablet");
        consultas.getFirst().fulfill(new Route.FulfillOptions().setResponse(antigas.getFirst()));

        esperarEtapa("resultado");
        conferirQueAListaTem("Tablet");
    }

    @Test
    @DisplayName("R21 e R22: a página recusa código escrito dentro dela e pedido a outro site")
    void bloqueiaCodigoEOutrosSites() {
        abrir();

        Object bloqueios = pagina.evaluate("""
                async () => {
                    const bloqueios = [];
                    document.addEventListener('securitypolicyviolation', e => bloqueios.push(e.effectiveDirective));
                    const codigo = document.createElement('script');
                    codigo.textContent = 'window.invadiu = true';
                    document.body.append(codigo);
                    await fetch('https://outro-site.invalid/').catch(() => {});
                    await new Promise(proximo => setTimeout(proximo, 100));
                    return [...bloqueios, String(window.invadiu)];
                }""");

        assertThat(bloqueios).isEqualTo(List.of("script-src-elem", "connect-src", "undefined"));
    }

    @Test
    @DisplayName("R15: os botões têm pelo menos 44 pixels de altura, e o microfone, 168")
    void temBotoesGrandes() {
        abrir();
        conferirOsBotoes();
        BoundingBox microfone = elemento("#microfone").boundingBox();
        assertThat(microfone.width).isCloseTo(168, within(1.0));
        assertThat(microfone.height).isCloseTo(168, within(1.0));

        falar(FRASE_DO_TABLET, TABLET_DE_3_MIL);
        verErro();
        conferirOsBotoes();

        cadastrarCenario();
        falar(FRASE_DO_TABLET, TABLET_DE_3_MIL);
        verTitulo(USA_A_RESERVA);
        assertThat(elemento("#ouvir")).isVisible();
        conferirOsBotoes();
    }

    @Test
    @EnabledIfSystemProperty(named = "tela.capturas", matches = "true")
    @DisplayName("R15: imagens de cada etapa, no computador e no celular")
    void capturaAsEtapas() {
        capturarNoTamanho("computador", 1280, 976);
        fecharOContexto();
        capturarNoTamanho("celular", 390, 844);
    }

    // Passos na página

    private Browser.NewContextOptions opcoes() {
        return new Browser.NewContextOptions()
                .setLocale("pt-BR")
                .setViewportSize(1280, 976)
                .setPermissions(List.of("microphone"));
    }

    private void novaPagina(Browser.NewContextOptions opcoes) {
        contexto = navegador.newContext(opcoes);
        pagina = contexto.newPage();
    }

    private void abrir() {
        abrir(opcoes());
    }

    private void abrir(Browser.NewContextOptions opcoes) {
        novaPagina(opcoes);
        pagina.navigate(endereco());
    }

    private String endereco() {
        return "http://localhost:" + porta;
    }

    private Locator elemento(String seletor) {
        return pagina.locator(seletor);
    }

    private void escrever(String frase) {
        elemento("#frase").fill(frase);
        elemento("#frase").press("Enter");
    }

    /** Acerta o que a IA falsa vai escolher e envia a frase por escrito. */
    private void simular(String frase, String chamada) {
        ia.vaiChamar(chamada);
        escrever(frase);
    }

    /** Acerta as respostas falsas, grava um pouco pelo microfone falso e envia. */
    private void falar(String frase, String chamada) {
        transcricao.frase = frase;
        ia.vaiChamar(chamada);
        comecarAOuvir();
        gravarUmPouco();
        elemento("#microfone").click();
    }

    private void comecarAOuvir() {
        elemento("#microfone").click();
        esperarEtapa("ouvindo");
    }

    /** Não espera um estado da página: é tempo de verdade, para a gravação ter conteúdo. */
    private void gravarUmPouco() {
        pagina.waitForTimeout(700);
    }

    private void irComTabAte(String id) {
        for (int i = 0; i < 40; i++) {
            pagina.keyboard().press("Tab");
            if (id.equals(pagina.evaluate("document.activeElement.id"))) {
                return;
            }
        }
        throw new AssertionError("O Tab não chegou em #" + id);
    }

    // Conferências

    private void esperarEtapa(String etapa) {
        assertThat(elemento("body")).hasAttribute("data-etapa", etapa);
    }

    private void verTitulo(String titulo) {
        assertThat(elemento("#titulo")).hasText(titulo);
        assertThat(elemento("#titulo")).isVisible();
    }

    private void verErro() {
        esperarEtapa("erro");
        // É o que o leitor de tela anuncia, e o foco vai para o painel
        assertThat(elemento("#etapa")).hasText("Não deu certo. Toque para falar");
        assertThat(elemento("#painel")).isFocused();
        assertThat(elemento("#mensagem")).isVisible();
        assertThat(elemento("#tentar")).isVisible();
    }

    private void verOTabletDe3Mil() {
        verTitulo(USA_A_RESERVA);
        assertThat(elemento("#resumo")).hasText("Saem R$ 2.300 da sua reserva, em janeiro de 2027.");
        assertThat(elemento("#primeiro-mes-valor")).isVisible();
        assertThat(elemento("#primeiro-mes-valor"))
                .containsText("Maio de 2027", new LocatorAssertions.ContainsTextOptions().setIgnoreCase(true));
        assertThat(elemento("#primeiro-mes")).containsText("R$ 3.000 caberiam à vista");
    }

    private void conferirOAudioEnviado() {
        assertThat(transcricao.tipos).containsExactly(TipoDeAudio.WEBM);
        assertThat(transcricao.recebidos).singleElement().satisfies(audio -> assertThat(audio).isNotEmpty());
    }

    /** Cada coluna do gráfico é um mês, com o valor escrito se houver. */
    private void conferirOGraficoDoComputador() {
        Map<String, String> meses = new LinkedHashMap<>();
        for (String coluna : elemento("#grafico-meses li").allTextContents()) {
            Matcher mes = MES_CURTO.matcher(coluna);
            assertThat(mes.find()).as("mês da coluna \"%s\"", coluna).isTrue();
            Matcher valor = VALOR.matcher(coluna.replaceAll("20\\d\\d", ""));
            meses.put(mes.group().toLowerCase(), valor.find() ? valor.group() : "");
        }
        assertThat(meses).containsEntry("jan", "").containsEntry("fev", "");
        assertThat(meses.entrySet().stream().filter(mes -> !mes.getValue().isEmpty()).toList())
                .containsExactly(
                        entry("mar", "300"), entry("abr", "500"), entry("mai", "500"), entry("jun", "500"),
                        entry("jul", "350"), entry("ago", "350"), entry("set", "350"), entry("out", "350"),
                        entry("nov", "750"));
    }

    private String textoDaPaginaSemARespostaCompleta() {
        return (String) pagina.evaluate("""
                () => {
                    const copia = document.body.cloneNode(true);
                    copia.querySelector('#texto-completo').remove();
                    return copia.textContent.replace(/\\s+/g, ' ');
                }""");
    }

    private void conferirALargura() {
        assertThat((Integer) pagina.evaluate("document.documentElement.scrollWidth")).isLessThanOrEqualTo(390);
        Object passaram = pagina.evaluate("""
                () => [...document.querySelectorAll('body *')]
                    .filter(e => e.checkVisibility({ visibilityProperty: true, opacityProperty: true }))
                    .filter(e => e.getBoundingClientRect().width > 0 && e.getBoundingClientRect().right > 390.5)
                    .map(e => e.tagName + '#' + e.id + '.' + e.getAttribute('class'))""");
        assertThat((List<?>) passaram).isEmpty();
    }

    /**
     * Contraste da WCAG de cada elemento com texto próprio. O canvas mistura as cores transparentes, do
     * fundo da página até o elemento. Botão desativado fica de fora, como na WCAG.
     */
    private void conferirOContraste() {
        Object fracos = pagina.evaluate("""
                () => {
                    const tela = document.createElement('canvas');
                    tela.width = tela.height = 1;
                    const pincel = tela.getContext('2d', { willReadFrequently: true });
                    const pintar = (cor, opacidade = 1) => {
                        pincel.globalAlpha = opacidade;
                        pincel.fillStyle = cor;
                        pincel.fillRect(0, 0, 1, 1);
                    };
                    const luz = () => {
                        const [r, g, b] = [...pincel.getImageData(0, 0, 1, 1).data].slice(0, 3)
                            .map(v => v / 255)
                            .map(v => v <= 0.04045 ? v / 12.92 : ((v + 0.055) / 1.055) ** 2.4);
                        return 0.2126 * r + 0.7152 * g + 0.0722 * b;
                    };
                    const contraste = e => {
                        const caminho = [];
                        for (let no = e; no; no = no.parentElement) caminho.unshift(getComputedStyle(no));
                        pintar('#ffffff');
                        caminho.forEach(estilo => pintar(estilo.backgroundColor));
                        const fundo = luz();
                        pintar(getComputedStyle(e).color,
                            caminho.reduce((total, estilo) => total * Number(estilo.opacity), 1));
                        const texto = luz();
                        return (Math.max(fundo, texto) + 0.05) / (Math.min(fundo, texto) + 0.05);
                    };
                    return [...document.querySelectorAll('body *')]
                        .filter(e => [...e.childNodes].some(n => n.nodeType === 3 && n.textContent.trim()))
                        .filter(e => e.checkVisibility({ visibilityProperty: true, opacityProperty: true }))
                        .filter(e => e.getBoundingClientRect().width > 1 && !e.closest(':disabled'))
                        .map(e => ({ e, razao: contraste(e) }))
                        .filter(({ razao }) => razao < 4.5)
                        .map(({ e, razao }) => e.tagName + '#' + e.id + ' "' + e.textContent.trim().slice(0, 40)
                            + '" ' + razao.toFixed(2));
                }""");
        assertThat((List<?>) fracos).isEmpty();
    }

    /** Dá tempo para a lista atrasada chegar e, se houvesse erro, apagar a compra. */
    private void conferirQueAListaTem(String compra) {
        pagina.waitForTimeout(500);
        assertThat(elemento("#compras-lista li")).hasCount(1);
        assertThat(elemento("#compras-lista li")).containsText(compra);
    }

    private void conferirQueNadaSeMexe() {
        assertThat(pagina.evaluate("document.getAnimations().length")).isEqualTo(0);
    }

    private void conferirOsBotoes() {
        List<Locator> botoes = elemento("button:visible").all();
        assertThat(botoes).isNotEmpty();
        for (Locator botao : botoes) {
            assertThat(botao.boundingBox().height)
                    .as("altura de %s", botao.evaluate("e => e.id"))
                    .isGreaterThanOrEqualTo(44);
        }
    }

    // Capturas

    private void capturarNoTamanho(String nome, int largura, int altura) {
        transcricao.frase = FRASE_DO_COMPUTADOR;
        abrir(opcoes().setViewportSize(largura, altura));
        List<Route> seguros = new ArrayList<>();
        pagina.route(Pattern.compile(".*/comandos/audio.*"), seguros::add);
        cadastrarCenario();
        capturar(nome + "-1-pronto.png");

        ia.vaiChamar(COMPUTADOR);
        comecarAOuvir();
        gravarUmPouco();
        capturar(nome + "-2-ouvindo.png");

        elemento("#microfone").click();
        pagina.waitForCondition(() -> !seguros.isEmpty());
        esperarEtapa("pensando");
        capturar(nome + "-3-pensando.png");

        seguros.getFirst().resume();
        verTitulo(USA_A_RESERVA);
        assertThat(elemento("#ouvir")).hasText("Ouvir a resposta");
        capturar(nome + "-4-resultado.png");

        limparOBanco();
        simular(FRASE_DO_TABLET, TABLET_DE_3_MIL);
        verErro();
        capturar(nome + "-5-erro.png");
    }

    private void capturar(String nome) {
        // A janela cresce até caber tudo: na foto de página inteira do Chrome, a animação das barras recomeça
        ViewportSize janela = pagina.viewportSize();
        pagina.setViewportSize(janela.width, (Integer) pagina.evaluate("document.documentElement.scrollHeight"));
        // Espera os efeitos de entrada acabarem. O anel e o esboço não acabam nunca
        pagina.waitForFunction("""
                () => document.getAnimations()
                    .every(a => a.playState === 'finished' || a.effect.getComputedTiming().endTime === Infinity
                        || a.effect.target.closest('#ondas'))""");
        pagina.screenshot(new Page.ScreenshotOptions().setPath(Path.of("target", "tela", nome)));
        pagina.setViewportSize(janela.width, janela.height);
    }

    // Banco e API

    private void limparOBanco() {
        banco.sql("truncate situacao_financeira, compromisso, compra_confirmada cascade").update();
    }

    private long comprasNoBanco() {
        return banco.sql("select count(*) from compra_confirmada").query(Long.class).single();
    }

    /** O cenário fictício da spec 002. */
    private void cadastrarCenario() {
        pelaApi(HttpMethod.PUT, "/situacao-financeira/renda", "{'valor': 3000, 'aporteFixo': 600}");
        pelaApi(HttpMethod.PUT, "/situacao-financeira/gasto-variavel",
                "{'padrao': 500, 'mesesDiferentes': {'11': 900, '12': 1100}}");
        pelaApi(HttpMethod.PUT, "/situacao-financeira/saldos", "{'livre': 0, 'reserva': 2000}");
        for (String compromisso : new String[] {
            "{'descricao': 'Contas', 'valor': 900, 'inicio': '2027-01'}",
            "{'descricao': 'Consultoria', 'valor': 300, 'inicio': '2027-01', 'fimPrevisto': '2027-06'}",
            "{'descricao': 'Academia', 'valor': 150, 'inicio': '2027-07'}"}) {
            pelaApi(HttpMethod.POST, "/compromissos", compromisso);
        }
    }

    private void pelaApi(HttpMethod metodo, String caminho, String json) {
        RestClient.create("http://127.0.0.1:" + porta)
                .method(metodo)
                .uri(caminho)
                .contentType(MediaType.APPLICATION_JSON)
                .body(json.replace('\'', '"').getBytes(StandardCharsets.UTF_8))
                .retrieve()
                .toBodilessEntity();
    }

    /** Três segundos de silêncio, num WAV de verdade, para o Chrome conseguir tocar. */
    private static byte[] silencio() {
        int taxa = 8000;
        int bytesDeSom = 3 * taxa * 2; // com 2 bytes por amostra
        ByteBuffer wav = ByteBuffer.allocate(44 + bytesDeSom).order(ByteOrder.LITTLE_ENDIAN);
        wav.put("RIFF".getBytes(StandardCharsets.US_ASCII)).putInt(36 + bytesDeSom);
        wav.put("WAVEfmt ".getBytes(StandardCharsets.US_ASCII)).putInt(16);
        wav.putShort((short) 1).putShort((short) 1); // PCM, um canal
        wav.putInt(taxa).putInt(taxa * 2).putShort((short) 2).putShort((short) 16);
        wav.put("data".getBytes(StandardCharsets.US_ASCII)).putInt(bytesDeSom);
        return wav.array();
    }
}
