package site.rafashafie.voxassist.aplicacao;

import java.util.List;

/** Escreve, em português simples, tudo o que a pessoa lê (spec 004, R8 e R9). */
final class TextosDoComando {

    private TextosDoComando() {
    }

    static String daSimulacao(PedidoDeCompra pedido, SimulacaoService.Resposta resposta) {
        throw new UnsupportedOperationException("a construir");
    }

    /** Na ordem recebida, que é a de confirmação. Sem compras, diz isso (R16). */
    static String dasCompras(List<CompraConfirmada> compras) {
        throw new UnsupportedOperationException("a construir");
    }

    /** @param falta o que perguntar, como "o preço" */
    static String doQueFalta(List<String> falta) {
        throw new UnsupportedOperationException("a construir");
    }

    static String deUmPedidoPorVez() {
        throw new UnsupportedOperationException("a construir");
    }

    /** O que o assistente sabe fazer e como confirmar uma compra (R10 e CA7). */
    static String doQueSeiFazer() {
        throw new UnsupportedOperationException("a construir");
    }
}
