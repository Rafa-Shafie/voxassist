package site.rafashafie.voxassist.aplicacao;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.YearMonth;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import site.rafashafie.voxassist.dominio.Compra;
import site.rafashafie.voxassist.dominio.DadosDaFrase;
import site.rafashafie.voxassist.dominio.Dinheiro;
import site.rafashafie.voxassist.dominio.RegraVioladaException;

/** O caso de uso com uma IA falsa. Os caminhos que escrevem texto são testados com a resposta pronta. */
class ComandoServiceTest {

    private static final YearMonth JANEIRO = YearMonth.of(2027, 1);

    private final Assistente assistente = mock(Assistente.class);
    private final SimulacaoService simulacoes = mock(SimulacaoService.class);
    private final CompraService compras = mock(CompraService.class);
    private final ComandoService comandos = new ComandoService(
            assistente, simulacoes, compras, Clock.fixed(Instant.parse("2027-01-10T12:00:00Z"), ZoneOffset.UTC));

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"   "})
    @DisplayName("CA10: frase nula, vazia ou só com espaços é recusada sem chamar a IA")
    void recusaFraseVazia(String frase) {
        recusaSemChamarAIa(frase);
    }

    @Test
    @DisplayName("CA10: frase com 501 caracteres é recusada sem chamar a IA")
    void recusaFraseLonga() {
        recusaSemChamarAIa("a".repeat(501));
    }

    @Test
    @DisplayName("CA10: com 500 caracteres a frase vai para a IA, e a resposta da ferramenta volta sem mudança")
    void aceitaFraseNoLimite() {
        String frase = "a".repeat(500);
        RespostaDoComando resposta = RespostaDoComando.soTexto("resposta da ferramenta");
        when(assistente.atender(any(), any())).thenReturn(Optional.of(resposta));

        assertThat(comandos.executar(frase)).isSameAs(resposta);
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "Computador de 12 mil em 10 vezes, ou 10.990 no total à vista",
        "Duas cadeiras, 360 reais no total à vista",
        "Duas cadeiras por 400 reais no total em 4 vezes, ou 360 no total à vista",
        "Duas cadeiras, 360 reais à vista no total",
        "Duas cadeiras, 360 reais no total, à vista",
        "Duas cadeiras, 360 reais à vista, no total",
        "Duas cadeiras, 360 reais à vista , no total",
        "duas cadeiras 360 reais no total a vista",
        "DUAS CADEIRAS, 360 REAIS NO TOTAL À VISTA",
        "Duas cadeiras, 360 reais No Total  À Vista.",
        "Duas cadeiras, 360 reais no\u00a0total a\u0300 vista"})
    @DisplayName("CA33 e R18: \"no total\" colado em \"à vista\" pede para dizer só um, sem chamar a IA")
    void totalColadoEmAVista(String frase) {
        RespostaDoComando resposta = comandos.executar(frase);

        assertThat(resposta.texto())
                .contains("Nada foi simulado", "Diga só um dos dois")
                .contains("duas cadeiras por 360 reais no total")
                .contains("computador de 12 mil em 10 vezes, ou 10.990 à vista");
        assertThat(resposta.simulacao()).isEmpty();
        verifyNoInteractions(assistente, simulacoes, compras);
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "Duas cadeiras por 400 reais no total em 4 vezes, ou 180 à vista cada",
        "Duas cadeiras por 400 reais no total",
        "Duas cadeiras por 360 reais no total",
        "Computador de 12 mil em 10 vezes, ou 10.990 à vista",
        "Duas cadeiras à vista por 400 reais no total"})
    @DisplayName("CA28 e R18: separados, ou só um dos dois, a frase vai para a IA")
    void totalLongeDeAVista(String frase) {
        RespostaDoComando resposta = RespostaDoComando.soTexto("resposta da ferramenta");
        when(assistente.atender(eq(frase), any())).thenReturn(Optional.of(resposta));

        assertThat(comandos.executar(frase)).isSameAs(resposta);
    }

    @Test
    @DisplayName("R14: a IA indisponível chega a quem chamou")
    void iaIndisponivelSobe() {
        IaIndisponivelException erro = new IaIndisponivelException("A IA está indisponível");
        when(assistente.atender(any(), any())).thenThrow(erro);

        assertThatThrownBy(() -> comandos.executar("um tablet de 3 mil")).isSameAs(erro);
    }

    @Test
    @DisplayName("CA9: um fone de zero reais é recusado apontando o preço, sem simular")
    void recusaPrecoZero() {
        aIaPedeSimulacao(new DadosDaFrase(
                "Fone", BigDecimal.ZERO, null, null, null, null, null, null, null, null, null));

        assertThatThrownBy(() -> comandos.executar("Um fone de zero reais"))
                .isInstanceOfSatisfying(RegraVioladaException.class,
                        erro -> assertThat(erro.campo()).isEqualTo("preco"));
        verifyNoInteractions(simulacoes);
    }

    @Test
    @DisplayName("CA3: a simulação recebe R$ 3.600 em 12 vezes")
    void simulaOTotalCalculado() {
        conferirCompraSimulada(
                new DadosDaFrase("TV", null, new BigDecimal("300"), 12, null, null, null, null, null, null, null),
                Compra.parcelada("TV", Dinheiro.emReais("3600.00"), JANEIRO, 12));
    }

    @Test
    @DisplayName("CA4: a simulação recebe o relógio em março de 2027")
    void simulaNoMesPedido() {
        conferirCompraSimulada(
                new DadosDaFrase(
                        "Relógio", new BigDecimal("1200"), null, null, null, 3, null, null, null, null, null),
                Compra.aVista("Relógio", Dinheiro.emReais("1200.00"), YearMonth.of(2027, 3)));
    }

    /** A simulação falha de propósito, para o teste parar antes do texto. O erro dela sobe sem mudança. */
    private void conferirCompraSimulada(DadosDaFrase dados, Compra esperada) {
        SituacaoIncompletaException erro = new SituacaoIncompletaException(List.of("renda"));
        when(simulacoes.simular(any())).thenThrow(erro);
        aIaPedeSimulacao(dados);

        assertThatThrownBy(() -> comandos.executar("frase de teste")).isSameAs(erro);
        verify(simulacoes).simular(esperada);
    }

    private void aIaPedeSimulacao(DadosDaFrase dados) {
        when(assistente.atender(any(), any())).thenAnswer(chamada ->
                Optional.of(chamada.<Ferramentas>getArgument(1).simularCompra(dados)));
    }

    private void recusaSemChamarAIa(String frase) {
        assertThatThrownBy(() -> comandos.executar(frase))
                .isInstanceOfSatisfying(RegraVioladaException.class,
                        erro -> assertThat(erro.campo()).isEqualTo("frase"));
        verifyNoInteractions(assistente);
    }
}
