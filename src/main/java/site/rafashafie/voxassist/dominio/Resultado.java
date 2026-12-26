package site.rafashafie.voxassist.dominio;

import java.util.List;

/** As três respostas possíveis de uma simulação (spec 002, R9). */
public enum Resultado {
    CABE,
    CABE_USANDO_A_RESERVA,
    NAO_CABE;

    static Resultado de(List<MesProjetado> meses) {
        if (meses.stream().anyMatch(MesProjetado::faltouDinheiro)) {
            return NAO_CABE;
        }
        return meses.stream().anyMatch(MesProjetado::usouReserva) ? CABE_USANDO_A_RESERVA : CABE;
    }
}
