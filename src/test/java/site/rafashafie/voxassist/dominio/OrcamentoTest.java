package site.rafashafie.voxassist.dominio;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.Month;
import java.time.YearMonth;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** Usa o cenário dos exemplos da spec 002. */
class OrcamentoTest {

    private static final YearMonth JANEIRO = YearMonth.of(2027, 1);

    private final Orcamento orcamento = orcamentoCom(new Aporte.Fixo(reais("600.00")));

    @Test
    @DisplayName("Em julho a consultoria já acabou e a academia começou")
    void somaSoOsCompromissosDoMes() {
        assertThat(orcamento.totalDeCompromissosEm(YearMonth.of(2027, 6))).isEqualTo(reais("1200.00"));
        assertThat(orcamento.totalDeCompromissosEm(YearMonth.of(2027, 7))).isEqualTo(reais("1050.00"));
    }

    @ParameterizedTest(name = "mês {0}: folga de R$ {1}")
    @CsvSource({"1, 700.00", "6, 700.00", "7, 850.00", "10, 850.00", "11, 450.00", "12, 250.00"})
    @DisplayName("A folga de cada mês bate com o cenário da spec")
    void calculaAFolga(int mes, String folga) {
        assertThat(orcamento.folgaEm(YearMonth.of(2027, mes))).isEqualTo(reais(folga));
    }

    @Test
    @DisplayName("Investir 20% de R$ 3.000 dá a mesma folga que investir R$ 600")
    void aceitaAportePercentual() {
        Orcamento comPercentual = orcamentoCom(new Aporte.Percentual(new BigDecimal("20")));

        assertThat(comPercentual.folgaEm(JANEIRO)).isEqualTo(orcamento.folgaEm(JANEIRO));
    }

    private static Orcamento orcamentoCom(Aporte aporte) {
        return new Orcamento(
                reais("3000.00"),
                aporte,
                List.of(
                        Compromisso.mensal("Contas", reais("900.00"), JANEIRO),
                        Compromisso.mensal("Consultoria", reais("300.00"), JANEIRO).ate(YearMonth.of(2027, 6)),
                        Compromisso.mensal("Academia", reais("150.00"), YearMonth.of(2027, 7))),
                new GastoVariavel(reais("500.00"), Map.of(
                        Month.NOVEMBER, reais("900.00"),
                        Month.DECEMBER, reais("1100.00"))));
    }

    private static Dinheiro reais(String valor) {
        return Dinheiro.emReais(valor);
    }
}
