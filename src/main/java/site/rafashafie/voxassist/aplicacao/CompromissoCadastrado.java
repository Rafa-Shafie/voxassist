package site.rafashafie.voxassist.aplicacao;

import java.util.UUID;
import site.rafashafie.voxassist.dominio.Compromisso;

/** Um compromisso com a identidade que permite encontrá-lo depois. */
public record CompromissoCadastrado(UUID id, Compromisso compromisso) {
}
