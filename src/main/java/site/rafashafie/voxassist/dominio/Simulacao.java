package site.rafashafie.voxassist.dominio;

import java.time.YearMonth;
import java.util.List;
import java.util.Optional;

/**
 * O efeito de uma compra nos próximos meses.
 *
 * @param mesesApertadosSemACompra meses em que o saldo livre já não bastaria, mesmo sem comprar (R12)
 * @param primeiroMesSemReserva    quando a compra à vista caberia só com o saldo livre (R11)
 */
public record Simulacao(
        Compra compra,
        Resultado resultado,
        List<MesProjetado> meses,
        List<YearMonth> mesesApertadosSemACompra,
        Optional<YearMonth> primeiroMesSemReserva) {

    public Simulacao {
        meses = List.copyOf(meses);
        mesesApertadosSemACompra = List.copyOf(mesesApertadosSemACompra);
    }

    public List<MesProjetado> mesesUsandoReserva() {
        return meses.stream().filter(MesProjetado::usouReserva).toList();
    }

    public Dinheiro totalQueSaiDaReserva() {
        return meses.stream().map(MesProjetado::saiuDaReserva).reduce(Dinheiro.ZERO, Dinheiro::mais);
    }
}
