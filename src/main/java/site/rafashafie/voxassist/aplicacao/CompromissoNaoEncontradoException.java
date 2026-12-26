package site.rafashafie.voxassist.aplicacao;

import java.util.UUID;

public class CompromissoNaoEncontradoException extends RuntimeException {

    public CompromissoNaoEncontradoException(UUID id) {
        super("Não existe compromisso com o id " + id);
    }
}
