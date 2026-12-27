package site.rafashafie.voxassist.aplicacao;

import site.rafashafie.voxassist.dominio.DadosDaFrase;

/** O que a IA pode pedir ao código. Nenhuma ferramenta salva nada (spec 004, R11). */
public interface Ferramentas {

    RespostaDoComando simularCompra(DadosDaFrase dados);

    RespostaDoComando consultarCompras();
}
