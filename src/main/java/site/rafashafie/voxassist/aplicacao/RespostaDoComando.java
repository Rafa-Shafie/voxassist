package site.rafashafie.voxassist.aplicacao;

import java.util.List;
import java.util.Optional;
import site.rafashafie.voxassist.dominio.PedidoDeCompra;

/**
 * O que a pessoa recebe. Todo o texto é escrito pelo código (spec 004, R8).
 *
 * @param fala      o que a voz lê (spec 005, R5). Só difere do texto na R6 e na R7
 * @param simulacao preenchido só se houve simulação (R7)
 * @param compras   preenchido só na consulta de compras confirmadas (R16)
 */
public record RespostaDoComando(
        String texto,
        String fala,
        Optional<SimulacaoFeita> simulacao,
        Optional<List<CompraConfirmada>> compras) {

    /** @param pedido a compra que foi entendida, para a pessoa conferir */
    public record SimulacaoFeita(PedidoDeCompra pedido, SimulacaoService.Resposta resposta) {
    }

    public static RespostaDoComando soTexto(String texto) {
        return new RespostaDoComando(texto, texto, Optional.empty(), Optional.empty());
    }

    public static RespostaDoComando comSimulacao(
            String texto, PedidoDeCompra pedido, SimulacaoService.Resposta resposta) {
        return new RespostaDoComando(
                texto, texto, Optional.of(new SimulacaoFeita(pedido, resposta)), Optional.empty());
    }

    public static RespostaDoComando comCompras(String texto, List<CompraConfirmada> compras) {
        return new RespostaDoComando(texto, texto, Optional.empty(), Optional.of(List.copyOf(compras)));
    }

    /** A mesma resposta, com outra leitura em voz alta. */
    public RespostaDoComando comFala(String outra) {
        return new RespostaDoComando(texto, outra, simulacao, compras);
    }

    /** A mesma resposta, com um aviso no fim do texto (spec 005, R8). */
    public RespostaDoComando comAviso(String aviso) {
        return new RespostaDoComando(texto + " " + aviso, fala, simulacao, compras);
    }
}
