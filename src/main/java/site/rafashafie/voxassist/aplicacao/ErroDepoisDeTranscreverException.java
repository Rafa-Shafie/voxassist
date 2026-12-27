package site.rafashafie.voxassist.aplicacao;

/**
 * Um pedido recusado, dados faltando ou a IA fora do ar depois de transcrever. Leva a frase, para a pessoa notar
 * um erro na transcrição (spec 005, R18). A frase não entra na mensagem, que poderia ir para um log (R12).
 */
public class ErroDepoisDeTranscreverException extends RuntimeException {

    private final transient String frase;

    /** @param causa RegraVioladaException, SituacaoIncompletaException ou IaIndisponivelException */
    public ErroDepoisDeTranscreverException(String frase, RuntimeException causa) {
        super("O comando por voz falhou depois de transcrever", causa);
        this.frase = frase;
    }

    public String frase() {
        return frase;
    }
}
