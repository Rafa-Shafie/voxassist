package site.rafashafie.voxassist.dominio;

import java.math.BigDecimal;
import java.time.Month;
import java.util.Objects;

/** Aumento que se repete todo ano no mesmo mês, como o da mensalidade da faculdade. */
public record ReajusteAnual(BigDecimal percentual, Month mes) {

    public ReajusteAnual {
        Objects.requireNonNull(percentual, "percentual");
        Objects.requireNonNull(mes, "mes");
    }

    Dinheiro aplicarEm(Dinheiro valor) {
        return valor.mais(valor.porcentagem(percentual));
    }
}
