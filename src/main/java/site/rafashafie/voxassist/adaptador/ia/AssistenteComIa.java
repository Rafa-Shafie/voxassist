package site.rafashafie.voxassist.adaptador.ia;

import java.util.Optional;
import org.springframework.stereotype.Component;
import site.rafashafie.voxassist.aplicacao.Assistente;
import site.rafashafie.voxassist.aplicacao.Ferramentas;
import site.rafashafie.voxassist.aplicacao.RespostaDoComando;

/** Conversa com a IA pelo Spring AI. */
@Component
class AssistenteComIa implements Assistente {

    @Override
    public Optional<RespostaDoComando> atender(String frase, Ferramentas ferramentas) {
        throw new UnsupportedOperationException("a construir");
    }
}
