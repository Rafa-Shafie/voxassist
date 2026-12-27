package site.rafashafie.voxassist.dominio;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static site.rafashafie.voxassist.dominio.CenarioDaSpec.JANEIRO;
import static site.rafashafie.voxassist.dominio.CenarioDaSpec.planejamentoCom;
import static site.rafashafie.voxassist.dominio.CenarioDaSpec.reais;
import static site.rafashafie.voxassist.dominio.Resultado.CABE;
import static site.rafashafie.voxassist.dominio.Resultado.CABE_USANDO_A_RESERVA;
import static site.rafashafie.voxassist.dominio.Resultado.NAO_CABE;

import java.time.YearMonth;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Critérios de aceite da spec 002, no cenário fictício dos exemplos. */
class PlanejamentoTest {

    private static final YearMonth FEVEREIRO = JANEIRO.plusMonths(1);
    private static final YearMonth MARCO = JANEIRO.plusMonths(2);

    private final Planejamento planejamento = planejamentoCom(new Saldos(Dinheiro.ZERO, reais("2000.00")));

    @Test
    @DisplayName("CA1: R$ 700 à vista cabe")
    void cabe() {
        Simulacao simulacao = planejamento.simular(aVista("700.00", JANEIRO));

        assertThat(simulacao.resultado()).isEqualTo(CABE);
        assertThat(simulacao.meses()).hasSize(12);
        assertThat(simulacao.totalQueSaiDaReserva()).isEqualTo(Dinheiro.ZERO);
    }

    @Test
    @DisplayName("CA2: R$ 3.000 à vista usa R$ 2.300 da reserva e deixa R$ 300")
    void cabeUsandoAReserva() {
        Simulacao simulacao = planejamento.simular(aVista("3000.00", JANEIRO));

        assertThat(simulacao.resultado()).isEqualTo(CABE_USANDO_A_RESERVA);
        assertThat(simulacao.mesesUsandoReserva()).singleElement().satisfies(janeiro -> {
            assertThat(janeiro.mes()).isEqualTo(JANEIRO);
            assertThat(janeiro.saiuDaReserva()).isEqualTo(reais("2300.00"));
            assertThat(janeiro.saldos()).isEqualTo(new Saldos(Dinheiro.ZERO, reais("300.00")));
        });
        assertThat(simulacao.primeiroMesSemReserva()).contains(YearMonth.of(2027, 5));
    }

    @Test
    @DisplayName("Depois do CA2, fevereiro recomeça com a folga e o aporte do mês")
    void mesSeguinteContinuaDeOndeParou() {
        Simulacao simulacao = planejamento.simular(aVista("3000.00", JANEIRO));

        assertThat(simulacao.meses().get(1).mes()).isEqualTo(FEVEREIRO);
        assertThat(simulacao.meses().get(1).saldos()).isEqualTo(new Saldos(reais("700.00"), reais("900.00")));
    }

    @Test
    @DisplayName("CA3: R$ 5.000 à vista não cabe, faltam R$ 1.700")
    void naoCabe() {
        Simulacao simulacao = planejamento.simular(aVista("5000.00", JANEIRO));

        assertThat(simulacao.resultado()).isEqualTo(NAO_CABE);
        assertThat(simulacao.meses().getFirst().faltou()).isEqualTo(reais("1700.00"));
        assertThat(simulacao.primeiroMesSemReserva()).contains(YearMonth.of(2027, 7));
    }

    @Test
    @DisplayName("CA4: na faixa de R$ 5.000 a R$ 7.000, o maior preço só cabe em outubro")
    void faixaDePreco() {
        assertThat(planejamento.simular(aVista("5000.00", JANEIRO)).primeiroMesSemReserva())
                .contains(YearMonth.of(2027, 7));
        assertThat(planejamento.simular(aVista("7000.00", JANEIRO)).primeiroMesSemReserva())
                .contains(YearMonth.of(2027, 10));
    }

    @Test
    @DisplayName("CA5: R$ 3.600 em 6 vezes cabe, com parcelas de fevereiro a julho")
    void parceladoCabe() {
        Compra tablet = tabletEmSeisVezes();

        assertThat(planejamento.simular(tablet).resultado()).isEqualTo(CABE);
        assertThat(tablet.pagamentoEm(JANEIRO)).isEqualTo(Dinheiro.ZERO);
        assertThat(tablet.pagamentoEm(FEVEREIRO)).isEqualTo(reais("600.00"));
        assertThat(tablet.ultimoPagamento()).isEqualTo(YearMonth.of(2027, 7));
        assertThat(tablet.pagamentoEm(YearMonth.of(2027, 8))).isEqualTo(Dinheiro.ZERO);
    }

    @Test
    @DisplayName("CA6: R$ 12.000 em 10 vezes usa R$ 3.950 da reserva, de março a novembro")
    void parceladoUsaAReservaPorVariosMeses() {
        Simulacao simulacao = planejamento.simular(computadorEmDezVezes());

        assertThat(simulacao.resultado()).isEqualTo(CABE_USANDO_A_RESERVA);
        assertThat(simulacao.totalQueSaiDaReserva()).isEqualTo(reais("3950.00"));
        assertThat(simulacao.mesesUsandoReserva()).hasSize(9);
        assertThat(simulacao.mesesUsandoReserva().getFirst().mes()).isEqualTo(MARCO);
        assertThat(simulacao.mesesUsandoReserva().getLast().mes()).isEqualTo(YearMonth.of(2027, 11));
    }

    @Test
    @DisplayName("CA8 e CA9: a compra confirmada pesa na simulação seguinte")
    void compraConfirmadaPesaNaProxima() {
        Compra relogio = aVista("1200.00", MARCO);
        assertThat(planejamento.simular(relogio).resultado()).isEqualTo(CABE);

        Simulacao depois = planejamento.confirmando(tabletEmSeisVezes()).simular(relogio);

        assertThat(depois.resultado()).isEqualTo(CABE_USANDO_A_RESERVA);
        assertThat(depois.totalQueSaiDaReserva()).isEqualTo(reais("300.00"));
        assertThat(depois.primeiroMesSemReserva()).contains(YearMonth.of(2027, 6));
    }

    @Test
    @DisplayName("CA10: simular sem confirmar não muda a próxima simulação")
    void simularNaoAlteraNada() {
        planejamento.simular(tabletEmSeisVezes());

        assertThat(planejamento.simular(aVista("1200.00", MARCO)).resultado()).isEqualTo(CABE);
    }

    @Test
    @DisplayName("CA16: um bônus de R$ 2.500 já recebido faz a compra do CA2 caber")
    void bonusRecebidoEntraNoSaldoLivre() {
        Planejamento comBonus = planejamentoCom(new Saldos(reais("2500.00"), reais("2000.00")));

        assertThat(comBonus.simular(aVista("3000.00", JANEIRO)).resultado()).isEqualTo(CABE);
    }

    @Test
    @DisplayName("CA17 e CA18: usar mais do que a reserva de hoje pede atenção, sem mudar o resultado")
    void avisaQueDependeDeAportesFuturos() {
        Simulacao computador = planejamento.simular(computadorEmDezVezes());
        Simulacao aVista = planejamento.simular(aVista("3000.00", JANEIRO));

        assertThat(computador.dependeDeAportesFuturos()).isTrue();
        assertThat(computador.resultado()).isEqualTo(CABE_USANDO_A_RESERVA);
        assertThat(aVista.dependeDeAportesFuturos()).isTrue();
        assertThat(planejamento.simular(aVista("2500.00", JANEIRO)).dependeDeAportesFuturos()).isFalse();
    }

    @Test
    @DisplayName("CA19: cortar R$ 359,10 por mês basta para não usar a reserva; um centavo a menos, não")
    void calculaOCorteMensal() {
        assertThat(planejamento.simular(computadorEmDezVezes()).corteMensalNecessario())
                .contains(reais("359.10"));

        assertThat(cortando("359.10").simular(computadorEmDezVezes()).resultado()).isEqualTo(CABE);
        assertThat(cortando("359.09").simular(computadorEmDezVezes()).resultado())
                .isEqualTo(CABE_USANDO_A_RESERVA);
    }

    @Test
    @DisplayName("CA27: o corte vai só até a última parcela, e outra compra ainda pode usar a reserva depois")
    void corteSoAteAUltimaParcela() {
        YearMonth junho = YearMonth.of(2027, 6);
        Simulacao simulacao = planejamento.confirmando(aVista("4000.00", junho))
                .simular(Compra.parcelada("TV", reais("3000.00"), JANEIRO, 3));

        assertThat(simulacao.corteMensalNecessario()).contains(reais("50.00"));
        assertThat(simulacao.mesesUsandoReserva()).last().satisfies(mes -> {
            assertThat(mes.mes()).isEqualTo(junho);
            assertThat(mes.saiuDaReserva()).isEqualTo(reais("2600.00"));
        });
    }

    @Test
    @DisplayName("CA20: R$ 12.000 em 24 vezes cabe, sem ponto de atenção")
    void parcelaMenorCabe() {
        Simulacao simulacao = planejamento.simular(
                Compra.parcelada("Computador", reais("12000.00"), JANEIRO, 24));

        assertThat(simulacao.compra().pagamentoEm(FEVEREIRO)).isEqualTo(reais("500.00"));
        assertThat(simulacao.resultado()).isEqualTo(CABE);
        assertThat(simulacao.dependeDeAportesFuturos()).isFalse();
        assertThat(simulacao.corteMensalNecessario()).isEmpty();
    }

    @Test
    @DisplayName("R2: a projeção vai até a última parcela quando ela passa de 12 meses")
    void projecaoAcompanhaAsParcelas() {
        Simulacao simulacao = planejamento.simular(
                Compra.parcelada("Notebook", reais("3600.00"), JANEIRO, 18));

        assertThat(simulacao.meses()).hasSize(19);
    }

    @Test
    @DisplayName("R12: avisa os meses que já ficariam apertados sem a compra")
    void avisaMesesJaApertados() {
        Planejamento apertado = planejamento.confirmando(aVista("1000.00", JANEIRO));

        assertThat(apertado.simular(aVista("100.00", MARCO)).mesesApertadosSemACompra())
                .containsExactly(JANEIRO);
    }

    @Test
    @DisplayName("CA23: com janeiro já apertado, diz quando a compra não tira mais nada da reserva")
    void primeiroMesQuandoJaHaviaMesApertado() {
        Planejamento apertado = planejamento.confirmando(aVista("1000.00", JANEIRO));

        assertThat(apertado.simular(aVista("3000.00", JANEIRO)).primeiroMesSemReserva())
                .contains(YearMonth.of(2027, 6));
        assertThat(apertado.simular(aVista("100.00", MARCO)).primeiroMesSemReserva()).contains(MARCO);
    }

    @Test
    @DisplayName("CA24: não indica um mês que gastaria o dinheiro de um aperto que ainda vem")
    void primeiroMesConsideraApertoFuturo() {
        Planejamento apertado = planejamento.confirmando(aVista("5000.00", YearMonth.of(2027, 4)));

        assertThat(apertado.simular(aVista("700.00", JANEIRO)).primeiroMesSemReserva())
                .contains(YearMonth.of(2027, 5));
    }

    @Test
    @DisplayName("R11: com a reserva já esgotada, aumentar o que falta também conta")
    void primeiroMesQuandoAReservaJaAcabou() {
        Planejamento semReserva = planejamento.confirmando(aVista("10000.00", JANEIRO));

        assertThat(semReserva.simular(aVista("700.00", JANEIRO)).primeiroMesSemReserva()).contains(FEVEREIRO);
    }

    @Test
    @DisplayName("CA13: recusa preço zero, negativo e compra em mês que já passou")
    void recusaCompraInvalida() {
        assertThatThrownBy(() -> aVista("0.00", JANEIRO)).hasMessageContaining("preço");
        assertThatThrownBy(() -> aVista("-10.00", JANEIRO)).hasMessageContaining("preço");
        assertThatThrownBy(() -> planejamento.simular(aVista("10.00", JANEIRO.minusMonths(1))))
                .hasMessageContaining("já passou");
    }

    @Test
    @DisplayName("CA7: parcelar R$ 10.990 por R$ 12.000 custa R$ 1.010 a mais, 9,2%")
    void custoDeParcelar() {
        CustoDoParcelamento custo = new CustoDoParcelamento(reais("10990.00"), reais("12000.00"));

        assertThat(custo.diferenca()).isEqualTo(reais("1010.00"));
        assertThat(custo.percentual()).isEqualByComparingTo("9.2");
    }

    private Planejamento cortando(String corte) {
        Orcamento comCorte = CenarioDaSpec.orcamentoCom(new Aporte.Fixo(reais("600.00")), reais(corte));
        return new Planejamento(JANEIRO, comCorte, planejamento.saldosDeHoje(), planejamento.comprasConfirmadas());
    }

    private static Compra computadorEmDezVezes() {
        return Compra.parcelada("Computador", reais("12000.00"), JANEIRO, 10);
    }

    private static Compra aVista(String preco, YearMonth mes) {
        return Compra.aVista("Compra", reais(preco), mes);
    }

    private static Compra tabletEmSeisVezes() {
        return Compra.parcelada("Tablet", reais("3600.00"), JANEIRO, 6);
    }
}
