package site.rafashafie.voxassist.adaptador.ia;

import java.util.ArrayList;
import java.util.List;
import site.rafashafie.voxassist.aplicacao.DadosDaFrase;
import site.rafashafie.voxassist.aplicacao.Ferramentas;
import site.rafashafie.voxassist.aplicacao.RespostaDoComando;

/** Não simula nada: só guarda o que a IA separou. */
class FerramentasDeMentira implements Ferramentas {

    static final String SIMULADO = "resultado da simulacao";
    static final String CONSULTADO = "lista de compras confirmadas";

    final List<DadosDaFrase> simuladas = new ArrayList<>();
    int consultas;
    private final RuntimeException erro;

    FerramentasDeMentira() {
        this(null);
    }

    /** As duas ferramentas lançam o erro. */
    FerramentasDeMentira(RuntimeException erro) {
        this.erro = erro;
    }

    @Override
    public RespostaDoComando simularCompra(DadosDaFrase dados) {
        simuladas.add(dados);
        return responder(SIMULADO);
    }

    @Override
    public RespostaDoComando consultarCompras() {
        consultas++;
        return responder(CONSULTADO);
    }

    private RespostaDoComando responder(String texto) {
        if (erro != null) {
            throw erro;
        }
        return RespostaDoComando.soTexto(texto);
    }
}
