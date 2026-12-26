package site.rafashafie.voxassist.adaptador.banco;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

interface CompromissoJpa extends JpaRepository<CompromissoEntidade, UUID> {

    List<CompromissoEntidade> findAllByOrderByInicioAscDescricaoAsc();
}
