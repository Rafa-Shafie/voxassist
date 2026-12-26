package site.rafashafie.voxassist.dominio;

import java.time.Month;
import java.time.YearMonth;
import java.util.List;
import java.util.Map;

/** O cenário fictício dos exemplos da spec 002, usado por mais de um teste. */
final class CenarioDaSpec {

    static final YearMonth JANEIRO = YearMonth.of(2027, 1);

    private CenarioDaSpec() {
    }

    static Dinheiro reais(String valor) {
        return Dinheiro.emReais(valor);
    }

    static Orcamento orcamentoCom(Aporte aporte) {
        return orcamentoCom(aporte, Dinheiro.ZERO);
    }

    /** O corte reduz o gasto variável de todos os meses. */
    static Orcamento orcamentoCom(Aporte aporte, Dinheiro corte) {
        return new Orcamento(
                reais("3000.00"),
                aporte,
                List.of(
                        Compromisso.mensal("Contas", reais("900.00"), JANEIRO),
                        Compromisso.mensal("Consultoria", reais("300.00"), JANEIRO).ate(YearMonth.of(2027, 6)),
                        Compromisso.mensal("Academia", reais("150.00"), YearMonth.of(2027, 7))),
                new GastoVariavel(reais("500.00").menos(corte), Map.of(
                        Month.NOVEMBER, reais("900.00").menos(corte),
                        Month.DECEMBER, reais("1100.00").menos(corte))));
    }

    static Planejamento planejamentoCom(Saldos saldos) {
        return new Planejamento(JANEIRO, orcamentoCom(new Aporte.Fixo(reais("600.00"))), saldos, List.of());
    }
}
