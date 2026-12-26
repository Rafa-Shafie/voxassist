package site.rafashafie.voxassist;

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

/** Percorre a API inteira, do JSON ao banco, no cenário fictício das specs. */
@SpringBootTest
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
        banco.sql("truncate situacao_financeira, compromisso cascade").update();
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

    /** Aspas simples deixam o JSON legível dentro do Java. */
    private ResultActions enviar(MockHttpServletRequestBuilder pedido, String json) throws Exception {
        return mvc.perform(pedido.contentType(MediaType.APPLICATION_JSON).content(json.replace('\'', '"')));
    }
}
