package site.rafashafie.voxassist.aplicacao;

import java.util.List;

/** Ainda não há dados suficientes para simular (spec 003, R5). */
public class SituacaoIncompletaException extends RuntimeException {

    private final List<String> falta;

    public SituacaoIncompletaException(List<String> falta) {
        super("Para simular, falta informar: " + String.join(", ", falta));
        this.falta = List.copyOf(falta);
    }

    public List<String> falta() {
        return falta;
    }
}
