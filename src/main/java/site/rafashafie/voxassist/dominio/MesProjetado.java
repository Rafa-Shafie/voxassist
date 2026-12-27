package site.rafashafie.voxassist.dominio;

import java.time.YearMonth;
import java.util.List;

/**
 * Como um mês termina.
 *
 * @param saiuDaReserva quanto a reserva cobriu, porque o saldo livre não bastou
 * @param faltou        quanto nem a reserva cobriu
 */
public record MesProjetado(YearMonth mes, Saldos saldos, Dinheiro saiuDaReserva, Dinheiro faltou) {

    /** Fecha o mês: entra o aporte, entra a folga, saem os pagamentos (spec 002, R8). */
    static MesProjetado fechar(
            YearMonth mes, Saldos anteriores, Dinheiro aporte, Dinheiro folga, Dinheiro pagamentos) {
        Dinheiro reserva = anteriores.reserva().mais(aporte);
        Dinheiro livre = anteriores.livre().mais(folga).menos(pagamentos);

        if (!livre.ehNegativo()) {
            return new MesProjetado(mes, new Saldos(livre, reserva), Dinheiro.ZERO, Dinheiro.ZERO);
        }
        Dinheiro precisa = Dinheiro.ZERO.menos(livre);
        Dinheiro saiu = precisa.menorEntre(reserva);
        return new MesProjetado(
                mes, new Saldos(Dinheiro.ZERO, reserva.menos(saiu)), saiu, precisa.menos(saiu));
    }

    static Dinheiro totalQueSaiDaReserva(List<MesProjetado> meses) {
        return meses.stream().map(MesProjetado::saiuDaReserva).reduce(Dinheiro.ZERO, Dinheiro::mais);
    }

    /** Inclui o que faltou: com a reserva esgotada, gastar mais só aumenta a falta. */
    static Dinheiro totalAlemDoSaldoLivre(List<MesProjetado> meses) {
        return meses.stream()
                .map(mes -> mes.saiuDaReserva().mais(mes.faltou()))
                .reduce(Dinheiro.ZERO, Dinheiro::mais);
    }

    public boolean usouReserva() {
        return saiuDaReserva.ehPositivo();
    }

    public boolean faltouDinheiro() {
        return faltou.ehPositivo();
    }

    public boolean coubeNoSaldoLivre() {
        return !usouReserva() && !faltouDinheiro();
    }
}
