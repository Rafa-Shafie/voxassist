package site.rafashafie.voxassist.dominio;

import java.time.Month;
import java.time.YearMonth;
import java.util.Map;
import java.util.Objects;

/** Média mensal esperada, com valor próprio para os meses que fogem dela (spec 002, R5). */
public record GastoVariavel(Dinheiro padrao, Map<Month, Dinheiro> mesesDiferentes) {

    public GastoVariavel {
        Objects.requireNonNull(padrao, "padrao");
        mesesDiferentes = Map.copyOf(mesesDiferentes);
    }

    public Dinheiro valorEm(YearMonth mes) {
        return mesesDiferentes.getOrDefault(mes.getMonth(), padrao);
    }
}
