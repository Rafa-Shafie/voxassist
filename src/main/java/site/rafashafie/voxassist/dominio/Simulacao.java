package site.rafashafie.voxassist.dominio;

import java.time.YearMonth;
import java.util.List;
import java.util.Optional;

/**
 * O efeito de uma compra nos próximos meses.
 *
 * @param mesesApertadosSemACompra meses em que o saldo livre já não bastaria, mesmo sem comprar (R12)
 * @param primeiroMesSemReserva    quando a compra à vista não tiraria da reserva nada além do que já sairia sem ela (R11)
 * @param dependeDeAportesFuturos  usa mais do que a reserva de hoje; pede atenção, não proíbe (R22)
 * @param corteMensalNecessario    quanto cortar por mês, até a última parcela, para não usar a reserva (R23)
 */
public record Simulacao(
        Compra compra,
        Resultado resultado,
        List<MesProjetado> meses,
        List<YearMonth> mesesApertadosSemACompra,
        Optional<YearMonth> primeiroMesSemReserva,
        boolean dependeDeAportesFuturos,
        Optional<Dinheiro> corteMensalNecessario) {

    public Simulacao {
        meses = List.copyOf(meses);
        mesesApertadosSemACompra = List.copyOf(mesesApertadosSemACompra);
    }

    public List<MesProjetado> mesesUsandoReserva() {
        return meses.stream().filter(MesProjetado::usouReserva).toList();
    }

    public Dinheiro totalQueSaiDaReserva() {
        return MesProjetado.totalQueSaiDaReserva(meses);
    }

    public Dinheiro totalQueFalta() {
        return meses.stream().map(MesProjetado::faltou).reduce(Dinheiro.ZERO, Dinheiro::mais);
    }
}
