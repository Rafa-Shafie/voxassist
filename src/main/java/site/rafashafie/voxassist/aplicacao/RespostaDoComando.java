package site.rafashafie.voxassist.aplicacao;

import java.util.List;
import java.util.Optional;
import site.rafashafie.voxassist.dominio.PedidoDeCompra;

/**
 * O que a pessoa recebe. Todo o texto é escrito pelo código (spec 004, R8).
 *
 * @param simulacao preenchido só se houve simulação (R7)
 * @param compras   preenchido só na consulta de compras confirmadas (R16)
 */
public record RespostaDoComando(
        String texto, Optional<SimulacaoFeita> simulacao, Optional<List<CompraConfirmada>> compras) {

    /** @param pedido a compra que foi entendida, para a pessoa conferir */
    public record SimulacaoFeita(PedidoDeCompra pedido, SimulacaoService.Resposta resposta) {
    }

    public static RespostaDoComando soTexto(String texto) {
        return new RespostaDoComando(texto, Optional.empty(), Optional.empty());
    }

    public static RespostaDoComando comSimulacao(
            String texto, PedidoDeCompra pedido, SimulacaoService.Resposta resposta) {
        return new RespostaDoComando(texto, Optional.of(new SimulacaoFeita(pedido, resposta)), Optional.empty());
    }

    public static RespostaDoComando comCompras(String texto, List<CompraConfirmada> compras) {
        return new RespostaDoComando(texto, Optional.empty(), Optional.of(List.copyOf(compras)));
    }
}
