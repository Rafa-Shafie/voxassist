package site.rafashafie.voxassist.adaptador.ia;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static site.rafashafie.voxassist.adaptador.ia.IaDeMentira.chamada;

import com.google.genai.errors.ClientException;
import java.io.IOException;
import java.math.BigDecimal;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.ai.chat.messages.AssistantMessage.ToolCall;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.MessageType;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.model.tool.ToolCallingChatOptions;
import org.springframework.ai.support.ToolCallbacks;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.beans.factory.support.StaticListableBeanFactory;
import org.springframework.boot.env.YamlPropertySourceLoader;
import org.springframework.boot.logging.LogLevel;
import org.springframework.boot.logging.LoggingSystem;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.core.env.EnumerablePropertySource;
import org.springframework.core.env.PropertySource;
import org.springframework.core.io.ClassPathResource;
import site.rafashafie.voxassist.aplicacao.IaIndisponivelException;
import site.rafashafie.voxassist.aplicacao.MaisDeUmPedidoException;
import site.rafashafie.voxassist.aplicacao.RespostaDoComando;
import site.rafashafie.voxassist.aplicacao.SituacaoIncompletaException;
import site.rafashafie.voxassist.dominio.DadosDaFrase;
import site.rafashafie.voxassist.dominio.RegraVioladaException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

@ExtendWith(OutputCaptureExtension.class)
class AssistenteComIaTest {

    private static final String FRASE = "E se eu comprar um {tablet} de 3 mil reais?";
    private static final ToolCall TABLET = chamada("simularCompra", "{'descricao': 'Tablet', 'preco': 3000}");
    private static final ToolCall TV = chamada("simularCompra", "{'descricao': 'TV', 'preco': 2000}");
    private static final ToolCall CONSULTA = chamada("consultarComprasConfirmadas", "{}");

    private final FerramentasDeMentira ferramentas = new FerramentasDeMentira();

    @Test
    @DisplayName("CA13 e CA19: com mais de uma chamada, iguais ou diferentes, nenhuma ferramenta roda")
    void umPedidoPorVez() {
        List<IaDeMentira> ias = List.of(
                IaDeMentira.chama(TABLET, TABLET),
                IaDeMentira.chama(TABLET, TV),
                IaDeMentira.chama(CONSULTA, TABLET),
                IaDeMentira.chamaEmRespostasSeparadas(TABLET, TV));

        for (IaDeMentira ia : ias) {
            assertThatThrownBy(() -> atender(ia)).isInstanceOf(MaisDeUmPedidoException.class);
            assertThat(ia.recebidos).hasSize(1);
        }
        assertThat(ferramentas.simuladas).isEmpty();
        assertThat(ferramentas.consultas).isZero();
    }

    @Test
    @DisplayName("CA14 e CA17: a IA é chamada uma única vez e não recebe o resultado da ferramenta")
    void oResultadoNaoVoltaAIa() {
        IaDeMentira simular = IaDeMentira.chama(TABLET);
        IaDeMentira consultar = IaDeMentira.chama(CONSULTA);

        assertThat(atender(simular)).map(RespostaDoComando::texto).contains(FerramentasDeMentira.SIMULADO);
        assertThat(atender(consultar)).map(RespostaDoComando::texto).contains(FerramentasDeMentira.CONSULTADO);

        assertThat(ferramentas.simuladas).hasSize(1);
        assertThat(ferramentas.consultas).isEqualTo(1);
        for (IaDeMentira ia : List.of(simular, consultar)) {
            assertThat(ia.recebidos).singleElement().satisfies(prompt -> assertThat(prompt.toString())
                    .doesNotContain(FerramentasDeMentira.SIMULADO, FerramentasDeMentira.CONSULTADO));
        }
    }

    @Test
    @DisplayName("R12: a IA recebe só a instrução, as duas ferramentas e a frase")
    void enviaSoAFrase() {
        IaDeMentira ia = IaDeMentira.escreve("oi");

        atender(ia);

        assertThat(ia.recebidos).singleElement().satisfies(prompt -> {
            assertThat(prompt.getInstructions())
                    .extracting(Message::getMessageType)
                    .containsExactly(MessageType.SYSTEM, MessageType.USER);
            assertThat(prompt.getInstructions().get(1).getText()).isEqualTo(FRASE);
            assertThat(((ToolCallingChatOptions) prompt.getOptions()).getToolCallbacks())
                    .extracting(ferramenta -> ferramenta.getToolDefinition().name())
                    .containsExactlyInAnyOrder("simularCompra", "consultarComprasConfirmadas");
        });
    }

    @Test
    @DisplayName("CA15: sem ferramenta, o texto da IA é descartado")
    void descartaOTexto() {
        assertThat(atender(IaDeMentira.escreve("cabe, pode comprar"))).isEmpty();
    }

    @Test
    @DisplayName("CA12: IA com erro, argumento impossível ou ferramenta que não existe: IA indisponível")
    void falhaDaIa() {
        List<IaDeMentira> ias = List.of(
                IaDeMentira.falha(new IllegalStateException("limite de uso atingido")),
                IaDeMentira.chama(chamada("simularCompra", "{'preco': 'tres mil'}")),
                IaDeMentira.chama(chamada("simularCompra", "isto nao e JSON")),
                IaDeMentira.chama(chamada("salvarCompra", "{}")));

        for (IaDeMentira ia : ias) {
            assertThatThrownBy(() -> atender(ia))
                    .isInstanceOf(IaIndisponivelException.class)
                    .hasMessageContaining("indisponível");
        }
        assertThat(ferramentas.simuladas).isEmpty();
    }

    @Test
    @DisplayName("CA12: sem chave, não há IA e a mensagem diz isso")
    void semIaConfigurada() {
        AssistenteComIa assistente = assistente(null);

        assertThatThrownBy(() -> assistente.atender(FRASE, ferramentas))
                .isInstanceOf(IaIndisponivelException.class)
                .hasMessageContaining("chave");
    }

    @Test
    @DisplayName("R5 e R14: o erro de dentro da ferramenta chega sem mudança, e não parece falha da IA")
    void erroDaFerramenta() {
        for (RuntimeException erro : List.of(
                new RegraVioladaException("preco", "O preço deve ser maior que zero"),
                new SituacaoIncompletaException(List.of("renda")),
                new IllegalStateException("banco fora do ar"))) {
            for (ToolCall chamada : List.of(TABLET, CONSULTA)) {
                assertThatThrownBy(() -> assistente(IaDeMentira.chama(chamada))
                        .atender(FRASE, new FerramentasDeMentira(erro)))
                        .isSameAs(erro);
            }
        }
    }

    @Test
    @DisplayName("R1 e R2: os argumentos viram os dados da frase, e o que falta fica nulo")
    void separaOsDados() {
        atender(IaDeMentira.chama(chamada("simularCompra", """
                {'descricao': 'Computador', 'preco': 10990.99, 'valorDaParcela': 32.5, 'parcelas': 10,
                 'precoAVista': 0.1, 'mes': 3, 'ano': 2027, 'mesesAPartirDeAgora': 1, 'anosAPartirDeAgora': 2,
                 'quantidade': 4, 'totalDito': 7.5}""")));
        atender(IaDeMentira.chama(chamada("simularCompra", "{'descricao': 'iPhone 17'}")));

        assertThat(ferramentas.simuladas).containsExactly(
                new DadosDaFrase("Computador", new BigDecimal("10990.99"), new BigDecimal("32.5"), 10,
                        new BigDecimal("0.1"), 3, 2027, 1, 2, 4, new BigDecimal("7.5")),
                new DadosDaFrase("iPhone 17", null, null, null, null, null, null, null, null, null, null));
    }

    @Test
    @DisplayName("R1 e R3: a descrição e as parcelas são os únicos campos obrigatórios para a IA")
    void camposObrigatorios() {
        String formulario = Arrays.stream(ToolCallbacks.from(new FerramentasDaIa(ferramentas)))
                .map(ferramenta -> ferramenta.getToolDefinition())
                .filter(ferramenta -> ferramenta.name().equals("simularCompra"))
                .findFirst().orElseThrow().inputSchema();

        assertThat(new JsonMapper().readTree(formulario).get("required").valueStream().map(JsonNode::asString))
                .containsExactlyInAnyOrder("descricao", "parcelas");
    }

    @Test
    @DisplayName("R8: o resultado das duas ferramentas vai direto para a pessoa")
    void respondeDireto() {
        assertThat(ToolCallbacks.from(new FerramentasDaIa(ferramentas)))
                .hasSize(2)
                .extracting(ToolCallback::getToolMetadata)
                .allMatch(dados -> dados.returnDirect());
    }

    @Test
    @DisplayName("R13: quando a IA falha, a frase, os argumentos e a mensagem do erro não vão para o log")
    void naoRegistraAFrase(CapturedOutput log) throws IOException {
        // Aplica os níveis de log do application.yml, que o teste sem Spring Boot não lê
        LoggingSystem registro = LoggingSystem.get(getClass().getClassLoader());
        Map<String, LogLevel> niveis = niveisDeLogDaAplicacao();
        niveis.forEach(registro::setLogLevel);
        try {
            assertThatThrownBy(() -> atender(IaDeMentira.falha(new IllegalStateException("erro em " + FRASE))))
                    .isInstanceOf(IaIndisponivelException.class)
                    .hasNoCause();
            assertThatThrownBy(() -> atender(IaDeMentira.chama(
                    chamada("simularCompra", "{'preco': 'segredo da frase'}"))))
                    .isInstanceOf(IaIndisponivelException.class);
        } finally {
            niveis.keySet().forEach(nome -> registro.setLogLevel(nome, null));
        }

        assertThat(log.getAll())
                .contains(IllegalStateException.class.getName())
                .doesNotContain("tablet", "segredo da frase");
    }

    @Test
    @DisplayName("CA30: o log mostra o código do erro do provedor, sem a frase, a mensagem nem a chave")
    void registraOCodigoDoErro(CapturedOutput log) {
        ClientException recusa =
                new ClientException(429, "RESOURCE_EXHAUSTED", "limite da chave-ficticia em " + FRASE);

        for (RuntimeException erro : List.of(recusa, new RuntimeException("Failed to generate content", recusa))) {
            assertThatThrownBy(() -> atender(IaDeMentira.falha(erro))).isInstanceOf(IaIndisponivelException.class);
        }

        assertThat(log.getAll().lines().filter(linha -> linha.contains("A IA falhou")))
                .hasSize(2)
                .allMatch(linha -> linha.contains("429"));
        assertThat(log.getAll()).doesNotContain("chave-ficticia", "tablet", "RESOURCE_EXHAUSTED", "Failed to");
    }

    private static Map<String, LogLevel> niveisDeLogDaAplicacao() throws IOException {
        String prefixo = "logging.level.";
        PropertySource<?> yml = new YamlPropertySourceLoader()
                .load("yml", new ClassPathResource("application.yml"))
                .getFirst();
        return Arrays.stream(((EnumerablePropertySource<?>) yml).getPropertyNames())
                .filter(nome -> nome.startsWith(prefixo))
                .collect(Collectors.toMap(
                        nome -> nome.substring(prefixo.length()),
                        nome -> LogLevel.valueOf(yml.getProperty(nome).toString().toUpperCase())));
    }

    private Optional<RespostaDoComando> atender(ChatModel ia) {
        return assistente(ia).atender(FRASE, ferramentas);
    }

    private static AssistenteComIa assistente(ChatModel ia) {
        Map<String, Object> beans = ia == null ? Map.of() : Map.of("ia", ia);
        return new AssistenteComIa(new StaticListableBeanFactory(beans).getBeanProvider(ChatModel.class));
    }
}
