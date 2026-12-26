package site.rafashafie.voxassist.dominio;

import java.time.YearMonth;
import java.util.List;
import java.util.Objects;

/** O que entra e o que sai em cada mês, antes das compras confirmadas. */
public record Orcamento(
        Dinheiro renda,
        Aporte aporte,
        List<Compromisso> compromissos,
        GastoVariavel gastoVariavel) {

    public Orcamento {
        Objects.requireNonNull(renda, "renda");
        Objects.requireNonNull(aporte, "aporte");
        Objects.requireNonNull(gastoVariavel, "gastoVariavel");
        compromissos = List.copyOf(compromissos);
    }

    public Dinheiro totalDeCompromissosEm(YearMonth mes) {
        return compromissos.stream()
                .map(compromisso -> compromisso.valorEm(mes))
                .reduce(Dinheiro.ZERO, Dinheiro::mais);
    }

    public Dinheiro aporteMensal() {
        return aporte.sobre(renda);
    }

    /** Pode ser negativa: significa que o mês gasta mais do que recebe. */
    public Dinheiro folgaEm(YearMonth mes) {
        return renda
                .menos(aporteMensal())
                .menos(totalDeCompromissosEm(mes))
                .menos(gastoVariavel.valorEm(mes));
    }
}
