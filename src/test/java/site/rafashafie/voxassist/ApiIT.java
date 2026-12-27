package site.rafashafie.voxassist;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import java.time.YearMonth;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import tools.jackson.databind.json.JsonMapper;

/** Percorre a API inteira, do JSON ao banco, no cenário fictício das specs e sem chave de IA. */
@SpringBootTest(properties = "voxassist.ia.chave=")
@AutoConfigureMockMvc
@Import({BancoDeTeste.class, ApiIT.RelogioFixo.class})
class ApiIT {

    @TestConfiguration(proxyBeanMethods = false)
    static class RelogioFixo {
        @Bean
        @Primary
        RelogioDeTeste relogioDeTeste() {
            return new RelogioDeTeste();
        }
    }

    @Autowired
    private MockMvc mvc;
    @Autowired
    private JdbcClient banco;
    @Autowired
    private RelogioDeTeste relogio;

    @BeforeEach
    void comecaDoZeroEmJaneiro() {
        banco.sql("truncate situacao_financeira, compromisso, compra_confirmada cascade").update();
        relogio.irPara(YearMonth.of(2027, 1));
    }

    @Test
    @DisplayName("Spec 003, CA1: sem dados, a simulação diz o que falta")
    void dizOQueFalta() throws Exception {
        simular("{'descricao': 'Tablet', 'preco': 3000}")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.falta", contains("renda", "gasto variável", "saldos")));
    }

    @Test
    @DisplayName("Spec 003, CA2: informar a renda de novo substitui a anterior")
    void substituiARenda() throws Exception {
        enviar(put("/situacao-financeira/renda"), "{'valor': 3000, 'aporteFixo': 600}").andExpect(status().isOk());
        enviar(put("/situacao-financeira/renda"), "{'valor': 3500, 'aportePercentual': 20}")
                .andExpect(status().isOk());

        mvc.perform(get("/situacao-financeira"))
                .andExpect(jsonPath("$.renda.valor").value(3500.0))
                .andExpect(jsonPath("$.renda.aportePercentual").value(20.0))
                .andExpect(jsonPath("$.renda.aporteFixo").isEmpty());
    }

    @Test
    @DisplayName("Spec 003, CA3: recusa aporte maior que a renda e aponta o campo")
    void recusaAporteMaiorQueARenda() throws Exception {
        enviar(put("/situacao-financeira/renda"), "{'valor': 3000, 'aporteFixo': 3200}")
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.erros[0].campo").value("aporte"))
                .andExpect(jsonPath("$.detail", containsString("maior que a renda")));
    }

    @Test
    @DisplayName("Spec 003, CA4: avisa quando os saldos são de um mês anterior")
    void avisaSaldosDesatualizados() throws Exception {
        cadastrarCenario();
        simular("{'descricao': 'Fone', 'preco': 100}")
                .andExpect(jsonPath("$.saldosDesatualizadosDesde").isEmpty());

        relogio.irPara(YearMonth.of(2027, 3));

        simular("{'descricao': 'Fone', 'preco': 100}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.saldosDesatualizadosDesde").value("2027-01"));
    }

    @Test
    @DisplayName("Spec 003, CA5 e CA6: encerrar guarda as duas datas e antecipa a compra")
    void encerraCompromisso() throws Exception {
        cadastrarCenario();
        String id = cadastrar(
                "{'descricao': 'Assinatura', 'valor': 50, 'inicio': '2027-01', 'fimPrevisto': '2027-12'}");
        // Com a assinatura, sobram R$ 650 por mês: R$ 3.900 acumulados até junho.
        simular("{'descricao': 'Tablet', 'preco': 4000}")
                .andExpect(jsonPath("$.primeiroMesSemReserva").value("2027-07"));

        enviar(put("/compromissos/" + id + "/encerramento"), "{'ultimoMesPago': '2027-04'}")
                .andExpect(status().isOk());

        mvc.perform(get("/compromissos/" + id))
                .andExpect(jsonPath("$.fimPrevisto").value("2027-12"))
                .andExpect(jsonPath("$.fimReal").value("2027-04"));
        // Maio e junho ganham R$ 50 cada: R$ 4.000 acumulados até junho.
        simular("{'descricao': 'Tablet', 'preco': 4000}")
                .andExpect(jsonPath("$.primeiroMesSemReserva").value("2027-06"));
    }

    @Test
    @DisplayName("Spec 003, CA9: recusa encerrar antes do início")
    void recusaEncerrarAntesDoInicio() throws Exception {
        String id = cadastrar("{'descricao': 'Curso', 'valor': 500, 'inicio': '2027-03'}");

        enviar(put("/compromissos/" + id + "/encerramento"), "{'ultimoMesPago': '2027-02'}")
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.erros[0].campo").value("fimReal"));
    }

    @Test
    @DisplayName("Spec 003, CA10: compromisso antigo guarda reajuste e novo preço sem reaplicar o passado")
    void guardaReajusteENovoValor() throws Exception {
        String id = cadastrar("""
                {'descricao': 'Curso', 'valor': 500, 'inicio': '2025-01',
                 'reajuste': {'percentual': 10, 'mes': 1}, 'novosValores': {'2027-05': 520.50}}""");

        mvc.perform(get("/compromissos/" + id)).andExpect(jsonPath("$.valorNesteMes").value(500.0));
        relogio.irPara(YearMonth.of(2027, 5));
        mvc.perform(get("/compromissos/" + id)).andExpect(jsonPath("$.valorNesteMes").value(520.5));
        relogio.irPara(YearMonth.of(2028, 1));
        mvc.perform(get("/compromissos/" + id)).andExpect(jsonPath("$.valorNesteMes").value(572.55));
    }

    @Test
    @DisplayName("Spec 003, R12: apagar remove de vez")
    void apagaCadastroErrado() throws Exception {
        String id = cadastrar("{'descricao': 'Engano', 'valor': 10, 'inicio': '2027-01'}");

        mvc.perform(delete("/compromissos/" + id)).andExpect(status().isNoContent());
        mvc.perform(get("/compromissos/" + id)).andExpect(status().isNotFound());
        mvc.perform(delete("/compromissos/" + id)).andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("Spec 002, CA2 e CA18: a simulação pela API usa a reserva e traz o ponto de atenção")
    void simulaAVista() throws Exception {
        cadastrarCenario();

        simular("{'descricao': 'Tablet', 'preco': 3000}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.resultado").value("CABE_USANDO_A_RESERVA"))
                .andExpect(jsonPath("$.usoDaReserva[0].mes").value("2027-01"))
                .andExpect(jsonPath("$.usoDaReserva[0].sai").value(2300.0))
                .andExpect(jsonPath("$.usoDaReserva[0].resta").value(300.0))
                .andExpect(jsonPath("$.primeiroMesSemReserva").value("2027-05"))
                .andExpect(jsonPath("$.dependeDeAportesFuturos").value(true));
    }

    @Test
    @DisplayName("Spec 002, CA6, CA7 e CA19: parcelado mostra corte mensal e custo de parcelar")
    void simulaParcelado() throws Exception {
        cadastrarCenario();

        simular("{'descricao': 'Computador', 'preco': 12000, 'parcelas': 10, 'precoAVista': 10990}")
                .andExpect(jsonPath("$.totalQueSaiDaReserva").value(3950.0))
                .andExpect(jsonPath("$.corteMensalNecessario").value(359.1))
                .andExpect(jsonPath("$.custoDeParcelar.diferenca").value(1010.0))
                .andExpect(jsonPath("$.custoDeParcelar.percentual").value(9.2));
    }

    @Test
    @DisplayName("Spec 002, CA13: recusa 10.990, que poderia ser dez reais ou dez mil")
    void recusaTresCasasDecimais() throws Exception {
        simular("{'descricao': 'Computador', 'preco': 10.990}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.erros[0].campo").value("preco"));
    }

    @Test
    @DisplayName("Spec 002, CA9 e CA10: só a compra confirmada pesa na próxima simulação")
    void compraConfirmadaPesaNaProxima() throws Exception {
        cadastrarCenario();
        String relogioDePulso = "{'descricao': 'Relógio', 'preco': 1200, 'mes': '2027-03'}";
        String tablet = simularELer("{'descricao': 'Tablet', 'preco': 3600, 'parcelas': 6}");
        simular(relogioDePulso).andExpect(jsonPath("$.resultado").value("CABE"));

        confirmar(tablet).andExpect(status().isCreated())
                .andExpect(jsonPath("$.primeiroPagamento").value("2027-02"))
                .andExpect(jsonPath("$.ultimoPagamento").value("2027-07"));

        simular(relogioDePulso)
                .andExpect(jsonPath("$.resultado").value("CABE_USANDO_A_RESERVA"))
                .andExpect(jsonPath("$.totalQueSaiDaReserva").value(300.0))
                .andExpect(jsonPath("$.primeiroMesSemReserva").value("2027-06"));
    }

    @Test
    @DisplayName("Spec 002, CA11: confirmar a mesma simulação duas vezes gera uma única compra")
    void confirmarDuasVezesGeraUmaCompra() throws Exception {
        cadastrarCenario();
        String tablet = simularELer("{'descricao': 'Tablet', 'preco': 3600, 'parcelas': 6}");

        confirmar(tablet).andExpect(status().isCreated());
        relogio.irPara(YearMonth.of(2027, 4));
        confirmar(tablet).andExpect(status().isOk());

        assertThat(comprasNoBanco()).isEqualTo(1);
    }

    @Test
    @DisplayName("Spec 002, CA11: nem dez confirmações ao mesmo tempo criam duas compras")
    void confirmacoesSimultaneas() throws Exception {
        cadastrarCenario();
        String tablet = simularELer("{'descricao': 'Tablet', 'preco': 3600, 'parcelas': 6}");
        Callable<Integer> clique = () -> confirmar(tablet).andReturn().getResponse().getStatus();

        List<Integer> respostas;
        try (var executor = Executors.newFixedThreadPool(10)) {
            List<Future<Integer>> cliques = executor.invokeAll(Collections.nCopies(10, clique));
            respostas = cliques.stream().map(Future::resultNow).toList();
        }

        assertThat(respostas).containsOnly(200, 201).containsOnlyOnce(201);
        assertThat(comprasNoBanco()).isEqualTo(1);
    }

    @Test
    @DisplayName("Spec 002, CA21: duas simulações iguais viram duas compras")
    void duasSimulacoesIguaisSaoDuasCompras() throws Exception {
        cadastrarCenario();
        String pedido = "{'descricao': 'Tablet', 'preco': 3600, 'parcelas': 6}";

        confirmar(simularELer(pedido)).andExpect(status().isCreated());
        confirmar(simularELer(pedido)).andExpect(status().isCreated());

        assertThat(comprasNoBanco()).isEqualTo(2);
    }

    @Test
    @DisplayName("Spec 002, CA22: recusa o mesmo número com outro preço")
    void recusaConfirmacaoDivergente() throws Exception {
        cadastrarCenario();
        String tablet = simularELer("{'descricao': 'Tablet', 'preco': 3600, 'parcelas': 6}");
        confirmar(tablet).andExpect(status().isCreated());

        String id = JsonPath.read(tablet, "$.id");
        enviar(put("/compras/" + id), "{'descricao': 'Tablet', 'preco': 10, 'parcelas': 6, 'mes': '2027-01'}")
                .andExpect(status().isConflict());

        mvc.perform(get("/compras")).andExpect(jsonPath("$[0].total").value(3600.0));
    }

    @Test
    @DisplayName("Confirmar exige o mês e recusa mês que já passou")
    void recusaMesInvalidoAoConfirmar() throws Exception {
        String caminho = "/compras/" + UUID.randomUUID();

        enviar(put(caminho), "{'descricao': 'Tablet', 'preco': 100}")
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.erros[0].campo").value("mes"));
        enviar(put(caminho), "{'descricao': 'Tablet', 'preco': 100, 'mes': '2026-12'}")
                .andExpect(status().isUnprocessableContent());
    }

    @Test
    @DisplayName("Spec 002, CA25 e CA26: não simula mês que já passou, mas confirma a parcelada simulada nele")
    void mesQueJaPassou() throws Exception {
        cadastrarCenario();
        String compra = "{'descricao': 'Tablet', 'preco': 3600, 'parcelas': 6, 'mes': '2027-01'}";
        simular(compra).andExpect(status().isOk());

        relogio.irPara(YearMonth.of(2027, 2));
        for (String passada : new String[] {compra, "{'descricao': 'Fone', 'preco': 200, 'mes': '2027-01'}"}) {
            simular(passada)
                    .andExpect(status().isUnprocessableContent())
                    .andExpect(jsonPath("$.erros[0].campo").value("mes"));
        }
        enviar(put("/compras/" + UUID.randomUUID()), compra).andExpect(status().isCreated());
    }

    @Test
    @DisplayName("Spec 002, CA28: a compra pode ser até 5 anos à frente, ao simular e ao confirmar")
    void limiteDeCincoAnos() throws Exception {
        cadastrarCenario();
        String noLimite = "{'descricao': 'Carro', 'preco': 100, 'parcelas': 12, 'mes': '2032-01'}";
        simular(noLimite).andExpect(status().isOk());
        enviar(put("/compras/" + UUID.randomUUID()), noLimite).andExpect(status().isCreated());

        for (String longe : new String[] {"{'descricao': 'Carro', 'preco': 100, 'mes': '2032-02'}",
            "{'descricao': 'Carro', 'preco': 100, 'parcelas': 12, 'mes': '9999-12'}"}) {
            simular(longe)
                    .andExpect(status().isUnprocessableContent())
                    .andExpect(jsonPath("$.erros[0].campo").value("mes"));
            enviar(put("/compras/" + UUID.randomUUID()), longe)
                    .andExpect(status().isUnprocessableContent())
                    .andExpect(jsonPath("$.erros[0].campo").value("mes"));
        }
    }

    @Test
    @DisplayName("Spec 004, CA12: sem chave de IA, o comando explica, e a simulação comum funciona")
    void comandoSemChaveDeIa() throws Exception {
        cadastrarCenario();

        enviar(post("/comandos"), "{'frase': 'E se eu comprar um tablet de 3 mil reais?'}")
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.title").value("IA indisponível"));

        simular("{'descricao': 'Tablet', 'preco': 3000}").andExpect(status().isOk());
    }

    @Test
    @DisplayName("JSON ilegível vira um erro claro, sem detalhes internos")
    void explicaJsonInvalido() throws Exception {
        enviar(post("/compromissos"), "{'descricao': 'Curso', 'valor': 500, 'inicio': 'março'}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail", containsString("2027-04")));
    }

    private void cadastrarCenario() throws Exception {
        enviar(put("/situacao-financeira/renda"), "{'valor': 3000, 'aporteFixo': 600}").andExpect(status().isOk());
        enviar(put("/situacao-financeira/gasto-variavel"),
                "{'padrao': 500, 'mesesDiferentes': {'11': 900, '12': 1100}}").andExpect(status().isOk());
        enviar(put("/situacao-financeira/saldos"), "{'livre': 0, 'reserva': 2000}").andExpect(status().isOk());
        cadastrar("{'descricao': 'Contas', 'valor': 900, 'inicio': '2027-01'}");
        cadastrar("{'descricao': 'Consultoria', 'valor': 300, 'inicio': '2027-01', 'fimPrevisto': '2027-06'}");
        cadastrar("{'descricao': 'Academia', 'valor': 150, 'inicio': '2027-07'}");
    }

    private String cadastrar(String json) throws Exception {
        String resposta = enviar(post("/compromissos"), json)
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(resposta, "$.id");
    }

    private ResultActions simular(String json) throws Exception {
        return enviar(post("/simulacoes"), json);
    }

    private String simularELer(String json) throws Exception {
        return simular(json).andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
    }

    /** Envia de volta o id e a compra que a simulação devolveu. */
    private ResultActions confirmar(String simulacao) throws Exception {
        String id = JsonPath.read(simulacao, "$.id");
        String compra = new JsonMapper().readTree(simulacao).get("compra").toString();
        return enviar(put("/compras/" + id), compra);
    }

    private long comprasNoBanco() {
        return banco.sql("select count(*) from compra_confirmada").query(Long.class).single();
    }

    /** Aspas simples deixam o JSON legível dentro do Java. */
    private ResultActions enviar(MockHttpServletRequestBuilder pedido, String json) throws Exception {
        return mvc.perform(pedido.contentType(MediaType.APPLICATION_JSON).content(json.replace('\'', '"')));
    }
}
