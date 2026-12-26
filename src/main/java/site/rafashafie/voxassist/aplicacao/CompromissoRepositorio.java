package site.rafashafie.voxassist.aplicacao;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Porta de saída para os compromissos. */
public interface CompromissoRepositorio {

    List<CompromissoCadastrado> listar();

    Optional<CompromissoCadastrado> buscar(UUID id);

    void salvar(CompromissoCadastrado compromisso);

    void apagar(UUID id);
}
