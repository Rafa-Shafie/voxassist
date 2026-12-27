package site.rafashafie.voxassist.aplicacao;

import java.time.Clock;
import org.springframework.stereotype.Service;

/** Atende uma frase: confere o tamanho, deixa a IA escolher a ferramenta e devolve a resposta dela. */
@Service
public class ComandoService {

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
        throw new UnsupportedOperationException("a construir");
    }
}
