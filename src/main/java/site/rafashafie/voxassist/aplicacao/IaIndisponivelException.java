package site.rafashafie.voxassist.aplicacao;

/** A IA falhou, demorou demais, atingiu o limite de uso ou está sem chave (spec 004, R14). */
public class IaIndisponivelException extends RuntimeException {

    /** @param motivo texto para a pessoa, sem detalhes internos nem a frase */
    public IaIndisponivelException(String motivo) {
        super(motivo);
    }

    public IaIndisponivelException(String motivo, Throwable causa) {
        super(motivo, causa);
    }
}
