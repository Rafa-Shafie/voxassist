package site.rafashafie.voxassist.aplicacao;

import java.util.UUID;

/** O número já foi usado para confirmar uma compra diferente (spec 002, R24). */
public class ConfirmacaoDivergenteException extends RuntimeException {

    public ConfirmacaoDivergenteException(UUID id) {
        super("A simulação " + id + " já foi confirmada com outros dados. Faça uma nova simulação");
    }
}
