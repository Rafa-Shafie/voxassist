package site.rafashafie.voxassist.adaptador.web;

import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.List;
import site.rafashafie.voxassist.aplicacao.SimulacaoService;
import site.rafashafie.voxassist.dominio.CustoDoParcelamento;
import site.rafashafie.voxassist.dominio.Dinheiro;
import site.rafashafie.voxassist.dominio.MesProjetado;
import site.rafashafie.voxassist.dominio.Resultado;
import site.rafashafie.voxassist.dominio.Simulacao;

/** Campos nulos não se aplicam a esta simulação. */
record SimulacaoResponse(
        String descricao,
        Resultado resultado,
        List<UsoDaReserva> usoDaReserva,
        BigDecimal totalQueSaiDaReserva,
        BigDecimal totalQueFalta,
        YearMonth primeiroMesSemReserva,
        boolean dependeDeAportesFuturos,
        BigDecimal corteMensalNecessario,
        List<YearMonth> mesesApertadosSemACompra,
        CustoDeParcelar custoDeParcelar,
        YearMonth saldosDesatualizadosDesde) {

    record UsoDaReserva(YearMonth mes, BigDecimal sai, BigDecimal resta) {
    }

    record CustoDeParcelar(BigDecimal diferenca, BigDecimal percentual) {
    }

    static SimulacaoResponse de(SimulacaoService.Resposta resposta, CustoDoParcelamento custo) {
        Simulacao simulacao = resposta.simulacao();
        return new SimulacaoResponse(
                simulacao.compra().descricao(),
                simulacao.resultado(),
                simulacao.mesesUsandoReserva().stream().map(SimulacaoResponse::usoDaReserva).toList(),
                simulacao.totalQueSaiDaReserva().paraReais(),
                simulacao.totalQueFalta().paraReais(),
                simulacao.primeiroMesSemReserva().orElse(null),
                simulacao.dependeDeAportesFuturos(),
                simulacao.corteMensalNecessario().map(Dinheiro::paraReais).orElse(null),
                simulacao.mesesApertadosSemACompra(),
                custo == null ? null : new CustoDeParcelar(custo.diferenca().paraReais(), custo.percentual()),
                resposta.saldosDesatualizadosDesde().orElse(null));
    }

    private static UsoDaReserva usoDaReserva(MesProjetado mes) {
        return new UsoDaReserva(
                mes.mes(), mes.saiuDaReserva().paraReais(), mes.saldos().reserva().paraReais());
    }
}
