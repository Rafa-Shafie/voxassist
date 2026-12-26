package site.rafashafie.voxassist.dominio;

import java.math.BigDecimal;
import java.math.RoundingMode;

/** Quanto se paga a mais por parcelar (spec 002, R14). */
public record CustoDoParcelamento(Dinheiro aVista, Dinheiro parcelado) {

    public CustoDoParcelamento {
        if (!aVista.ehPositivo() || !parcelado.ehPositivo()) {
            throw new RegraVioladaException("preco", "Os preços devem ser maiores que zero");
        }
    }

    public Dinheiro diferenca() {
        return parcelado.menos(aVista);
    }

    /** Com uma casa decimal: 9.2 quer dizer 9,2% a mais. */
    public BigDecimal percentual() {
        return BigDecimal.valueOf(diferenca().centavos())
                .movePointRight(2)
                .divide(BigDecimal.valueOf(aVista.centavos()), 1, RoundingMode.HALF_UP);
    }
}
