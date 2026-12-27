package site.rafashafie.voxassist.aplicacao;

import java.time.Clock;
import java.time.YearMonth;
import java.util.List;
import org.springframework.stereotype.Service;
import site.rafashafie.voxassist.dominio.DadosDaFrase;
import site.rafashafie.voxassist.dominio.PedidoDeCompra;
import site.rafashafie.voxassist.dominio.RegraVioladaException;

/** Atende uma frase: confere o tamanho, deixa a IA escolher a ferramenta e devolve a resposta dela. */
@Service
public class ComandoService {

    private static final int TAMANHO_DA_FRASE = 500;

    private final Assistente assistente;
    private final SimulacaoService simulacoes;
    private final CompraService compras;
    private final Clock relogio;

    public ComandoService(
            Assistente assistente, SimulacaoService simulacoes, CompraService compras, Clock relogio) {
        this.assistente = assistente;
        this.simulacoes = simulacoes;
        this.compras = compras;
        this.relogio = relogio;
    }

    public RespostaDoComando executar(String frase) {
        if (frase == null || frase.isBlank() || frase.length() > TAMANHO_DA_FRASE) {
            throw new RegraVioladaException(
                    "frase", "A frase deve ter de 1 a " + TAMANHO_DA_FRASE + " caracteres");
        }
        try {
            return assistente.atender(frase, new FerramentasDoComando())
                    .orElseGet(() -> RespostaDoComando.soTexto(TextosDoComando.doQueSeiFazer())
                            .comFala(TextosDoComando.doQueSeiFazerFalado()));
        } catch (MaisDeUmPedidoException erro) {
            return RespostaDoComando.soTexto(TextosDoComando.deUmPedidoPorVez());
        }
    }

    /** Só leem e calculam (R11). */
    private final class FerramentasDoComando implements Ferramentas {

        @Override
        public RespostaDoComando simularCompra(DadosDaFrase dados) {
            List<String> falta = dados.oQueFalta();
            if (!falta.isEmpty()) {
                return RespostaDoComando.soTexto(TextosDoComando.doQueFalta(falta));
            }
            YearMonth mesAtual = YearMonth.now(relogio);
            PedidoDeCompra pedido = dados.paraPedido(mesAtual);
            SimulacaoService.Resposta resposta = simulacoes.simular(pedido.paraSimular(mesAtual));
            return RespostaDoComando.comSimulacao(
                            TextosDoComando.daSimulacao(dados, pedido, resposta), pedido, resposta)
                    .comFala(TextosDoComando.daSimulacaoFalada(dados, pedido, resposta));
        }

        @Override
        public RespostaDoComando consultarCompras() {
            List<CompraConfirmada> confirmadas = compras.listar();
            return RespostaDoComando.comCompras(TextosDoComando.dasCompras(confirmadas), confirmadas);
        }
    }
}
