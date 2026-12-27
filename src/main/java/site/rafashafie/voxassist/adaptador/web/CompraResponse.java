package site.rafashafie.voxassist.adaptador.web;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.YearMonth;
import java.util.UUID;
import site.rafashafie.voxassist.aplicacao.CompraConfirmada;
import site.rafashafie.voxassist.dominio.Compra;

record CompraResponse(
        UUID id,
        String descricao,
        BigDecimal total,
        int pagamentos,
        YearMonth primeiroPagamento,
        YearMonth ultimoPagamento,
        Instant confirmadaEm) {

    static CompraResponse de(CompraConfirmada confirmada) {
        Compra compra = confirmada.compra();
        return new CompraResponse(
                confirmada.id(),
                compra.descricao(),
                compra.total().paraReais(),
                compra.pagamentos().size(),
                compra.primeiroPagamento(),
                compra.ultimoPagamento(),
                confirmada.confirmadaEm());
    }
}
