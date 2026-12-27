package site.rafashafie.voxassist.adaptador.web;

import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.List;
import java.util.UUID;
import site.rafashafie.voxassist.aplicacao.SimulacaoService;
import site.rafashafie.voxassist.dominio.CustoDoParcelamento;
import site.rafashafie.voxassist.dominio.Dinheiro;
import site.rafashafie.voxassist.dominio.MesProjetado;
import site.rafashafie.voxassist.dominio.Resultado;
import site.rafashafie.voxassist.dominio.Simulacao;

/**
 * Campos nulos não se aplicam a esta simulação.
 *
 * @param id     número único desta simulação, usado para confirmar a compra
 * @param compra o que foi simulado, pronto para ser enviado na confirmação
 */
record SimulacaoResponse(
        UUID id,
        CompraDto compra,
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

    static SimulacaoResponse de(UUID id, CompraDto compra, SimulacaoService.Resposta resposta) {
        CustoDoParcelamento custo = compra.custoDoParcelamento();
        Simulacao simulacao = resposta.simulacao();
        return new SimulacaoResponse(
                id,
                compra,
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
