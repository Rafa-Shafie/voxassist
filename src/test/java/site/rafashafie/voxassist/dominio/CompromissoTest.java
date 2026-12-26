package site.rafashafie.voxassist.dominio;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.time.Month;
import java.time.YearMonth;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class CompromissoTest {

    private static final YearMonth JUNHO = YearMonth.of(2027, 6);
    private static final YearMonth JULHO = YearMonth.of(2027, 7);
    private static final YearMonth AGOSTO = YearMonth.of(2027, 8);

    @Test
    @DisplayName("R3: academia que começa em julho conta a partir de julho")
    void contaAPartirDoInicio() {
        Compromisso academia = Compromisso.mensal("Academia", reais("150.00"), JULHO);

        assertThat(academia.valorEm(JUNHO)).isEqualTo(Dinheiro.ZERO);
        assertThat(academia.valorEm(JULHO)).isEqualTo(reais("150.00"));
        assertThat(academia.valorEm(AGOSTO)).isEqualTo(reais("150.00"));
    }

    @Test
    @DisplayName("R3: consultoria que vai até junho conta em junho e não em julho")
    void contaAteOFim() {
        Compromisso consultoria = Compromisso
                .mensal("Consultoria", reais("300.00"), YearMonth.of(2026, 7)).ate(JUNHO);

        assertThat(consultoria.valorEm(JUNHO)).isEqualTo(reais("300.00"));
        assertThat(consultoria.valorEm(JULHO)).isEqualTo(Dinheiro.ZERO);
    }

    @Test
    @DisplayName("CA14: reajuste de 10% todo janeiro se acumula de um ano para o outro")
    void acumulaReajusteAnual() {
        Compromisso curso = Compromisso.mensal("Curso", reais("500.00"), YearMonth.of(2027, 1))
                .comReajuste(new ReajusteAnual(new BigDecimal("10"), Month.JANUARY));

        assertThat(curso.valorEm(YearMonth.of(2027, 12))).isEqualTo(reais("500.00"));
        assertThat(curso.valorEm(YearMonth.of(2028, 1))).isEqualTo(reais("550.00"));
        assertThat(curso.valorEm(YearMonth.of(2029, 1))).isEqualTo(reais("605.00"));
    }

    @Test
    @DisplayName("CA15: assinatura que sobe em maio custa o novo valor de maio em diante")
    void mudaDePrecoNoMesAnunciado() {
        Compromisso assinatura = Compromisso.mensal("Assinatura", reais("40.00"), YearMonth.of(2027, 1))
                .comNovoValor(YearMonth.of(2027, 5), reais("50.00"));

        assertThat(assinatura.valorEm(YearMonth.of(2027, 4))).isEqualTo(reais("40.00"));
        assertThat(assinatura.valorEm(YearMonth.of(2027, 5))).isEqualTo(reais("50.00"));
        assertThat(assinatura.valorEm(YearMonth.of(2028, 1))).isEqualTo(reais("50.00"));
    }

    @Test
    @DisplayName("R20: no mesmo mês, o novo valor vence o reajuste, que volta no ano seguinte")
    void novoValorVenceReajuste() {
        Compromisso curso = Compromisso.mensal("Curso", reais("500.00"), YearMonth.of(2027, 1))
                .comReajuste(new ReajusteAnual(new BigDecimal("10"), Month.JANUARY))
                .comNovoValor(YearMonth.of(2028, 1), reais("520.00"));

        assertThat(curso.valorEm(YearMonth.of(2028, 1))).isEqualTo(reais("520.00"));
        assertThat(curso.valorEm(YearMonth.of(2029, 1))).isEqualTo(reais("572.00"));
    }

    @Test
    @DisplayName("Recusa valor zero, descrição vazia e datas fora de ordem")
    void recusaDadosInvalidos() {
        assertThatThrownBy(() -> Compromisso.mensal("Academia", Dinheiro.ZERO, JULHO))
                .hasMessageContaining("maior que zero");
        assertThatThrownBy(() -> Compromisso.mensal("  ", reais("150.00"), JULHO))
                .hasMessageContaining("descrição");
        assertThatThrownBy(() -> Compromisso.mensal("Academia", reais("150.00"), JULHO).ate(JUNHO))
                .hasMessageContaining("antes do início");
        assertThatThrownBy(() -> Compromisso.mensal("Academia", reais("150.00"), JULHO)
                .comNovoValor(JUNHO, reais("160.00")))
                .hasMessageContaining("novo valor");
    }

    @Test
    @DisplayName("Spec 003, CA5 e CA6: encerrar antes libera os meses seguintes e guarda o fim previsto")
    void encerraAntesDoPrevisto() {
        Compromisso assinatura = Compromisso.mensal("Assinatura", reais("50.00"), YearMonth.of(2027, 1))
                .ate(YearMonth.of(2027, 12))
                .encerradoEm(YearMonth.of(2027, 4));

        assertThat(assinatura.valorEm(YearMonth.of(2027, 4))).isEqualTo(reais("50.00"));
        assertThat(assinatura.valorEm(YearMonth.of(2027, 5))).isEqualTo(Dinheiro.ZERO);
        assertThat(assinatura.fimPrevisto()).isEqualTo(YearMonth.of(2027, 12));
        assertThat(assinatura.fimReal()).isEqualTo(YearMonth.of(2027, 4));
    }

    @Test
    @DisplayName("Spec 003, CA8: encerrar depois do previsto continua contando até o fim real")
    void encerraDepoisDoPrevisto() {
        Compromisso curso = Compromisso.mensal("Curso", reais("500.00"), YearMonth.of(2027, 1))
                .ate(JUNHO)
                .encerradoEm(AGOSTO);

        assertThat(curso.valorEm(AGOSTO)).isEqualTo(reais("500.00"));
        assertThat(curso.valorEm(YearMonth.of(2027, 9))).isEqualTo(Dinheiro.ZERO);
    }

    @Test
    @DisplayName("Spec 003, CA10: reajustes antigos não são aplicados de novo")
    void naoReaplicaReajustesAntigos() {
        YearMonth janeiro = YearMonth.of(2027, 1);
        Compromisso curso = Compromisso.informadoEm(janeiro, "Curso", reais("500.00"), YearMonth.of(2025, 1))
                .comReajuste(new ReajusteAnual(new BigDecimal("10"), Month.JANUARY));

        assertThat(curso.valorEm(janeiro)).isEqualTo(reais("500.00"));
        assertThat(curso.valorEm(YearMonth.of(2028, 1))).isEqualTo(reais("550.00"));
    }

    private static Dinheiro reais(String valor) {
        return Dinheiro.emReais(valor);
    }
}
