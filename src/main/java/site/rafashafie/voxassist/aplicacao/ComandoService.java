package site.rafashafie.voxassist.aplicacao;

import java.text.Normalizer;
import java.time.Clock;
import java.time.YearMonth;
import java.util.List;
import java.util.regex.Pattern;
import org.springframework.stereotype.Service;
import site.rafashafie.voxassist.dominio.DadosDaFrase;
import site.rafashafie.voxassist.dominio.PedidoDeCompra;
import site.rafashafie.voxassist.dominio.RegraVioladaException;

/** Atende uma frase: confere o tamanho, deixa a IA escolher a ferramenta e devolve a resposta dela. */
@Service
public class ComandoService {

    private static final int TAMANHO_DA_FRASE = 500;
    /** Com só espaço ou vírgula entre os dois. É conferido sem os acentos (spec 004, R18). */
    private static final Pattern TOTAL_COLADO_EM_A_VISTA = Pattern.compile(
            "\\bno\\s+total(\\s*,\\s*|\\s+)a\\s+vista\\b|\\ba\\s+vista(\\s*,\\s*|\\s+)no\\s+total\\b",
            Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CHARACTER_CLASS);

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
        if (temTotalColadoEmAVista(frase)) {
            return RespostaDoComando.soTexto(TextosDoComando.deTotalColadoEmAVista());
        }
        try {
            return assistente.atender(frase, new FerramentasDoComando())
                    .orElseGet(() -> RespostaDoComando.soTexto(TextosDoComando.doQueSeiFazer())
                            .comFala(TextosDoComando.doQueSeiFazerFalado()));
        } catch (MaisDeUmPedidoException erro) {
            return RespostaDoComando.soTexto(TextosDoComando.deUmPedidoPorVez());
        }
    }

    private static boolean temTotalColadoEmAVista(String frase) {
        String semAcentos = Normalizer.normalize(frase, Normalizer.Form.NFD).replaceAll("\\p{M}", "");
        return TOTAL_COLADO_EM_A_VISTA.matcher(semAcentos).find();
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
