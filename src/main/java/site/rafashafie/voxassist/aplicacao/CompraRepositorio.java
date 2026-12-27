package site.rafashafie.voxassist.aplicacao;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Porta de saída para as compras confirmadas. */
public interface CompraRepositorio {

    List<CompraConfirmada> listar();

    Optional<CompraConfirmada> buscar(UUID id);

    /** Devolve falso, sem gravar, se já existe uma compra com o mesmo id. */
    boolean salvarSeNova(CompraConfirmada compra);
}
