package site.rafashafie.voxassist.dominio;

import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;

/** Os dados da pessoa. Cada parte é nula até ser informada. */
public record SituacaoFinanceira(Renda renda, GastoVariavel gastoVariavel, SaldosInformados saldos) {

    public static final SituacaoFinanceira VAZIA = new SituacaoFinanceira(null, null, null);

    /** Os saldos e o mês a que se referem (spec 003, R4). */
    public record SaldosInformados(Saldos valores, YearMonth mes) {

        public boolean desatualizadosEm(YearMonth mesAtual) {
            return mes.isBefore(mesAtual);
        }
    }

    public SituacaoFinanceira comRenda(Renda novaRenda) {
        return new SituacaoFinanceira(novaRenda, gastoVariavel, saldos);
    }

    public SituacaoFinanceira comGastoVariavel(GastoVariavel novoGasto) {
        return new SituacaoFinanceira(renda, novoGasto, saldos);
    }

    public SituacaoFinanceira comSaldos(SaldosInformados novosSaldos) {
        return new SituacaoFinanceira(renda, gastoVariavel, novosSaldos);
    }

    /** O que ainda impede uma simulação (spec 003, R5). */
    public List<String> oQueFalta() {
        List<String> falta = new ArrayList<>();
        if (renda == null) {
            falta.add("renda");
        }
        if (gastoVariavel == null) {
            falta.add("gasto variável");
        }
        if (saldos == null) {
            falta.add("saldos");
        }
        return List.copyOf(falta);
    }
}
