package site.rafashafie.voxassist.aplicacao;

/** O que a IA pode pedir ao código. Nenhuma ferramenta salva nada (spec 004, R11). */
public interface Ferramentas {

    RespostaDoComando simularCompra(DadosDaFrase dados);

    RespostaDoComando consultarCompras();
}
