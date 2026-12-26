package site.rafashafie.voxassist.dominio;

import java.util.Objects;

/** Quanto entra por mês e quanto disso é investido (spec 003, R1 e R3). */
public record Renda(Dinheiro valor, Aporte aporte) {

    public Renda {
        Objects.requireNonNull(valor, "valor");
        Objects.requireNonNull(aporte, "aporte");
        if (valor.ehNegativo()) {
            throw new RegraVioladaException("renda", "A renda não pode ser negativa");
        }
        Dinheiro aporteMensal = aporte.sobre(valor);
        if (aporteMensal.ehNegativo()) {
            throw new RegraVioladaException("aporte", "O aporte não pode ser negativo");
        }
        if (valor.menos(aporteMensal).ehNegativo()) {
            throw new RegraVioladaException("aporte", "O aporte não pode ser maior que a renda");
        }
    }

    public Dinheiro aporteMensal() {
        return aporte.sobre(valor);
    }
}
