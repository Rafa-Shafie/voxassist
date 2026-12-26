package site.rafashafie.voxassist.adaptador.banco;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Repository;
import site.rafashafie.voxassist.aplicacao.CompromissoCadastrado;
import site.rafashafie.voxassist.aplicacao.CompromissoRepositorio;

@Repository
class CompromissosNoBanco implements CompromissoRepositorio {

    private final CompromissoJpa jpa;

    CompromissosNoBanco(CompromissoJpa jpa) {
        this.jpa = jpa;
    }

    @Override
    public List<CompromissoCadastrado> listar() {
        return jpa.findAllByOrderByInicioAscDescricaoAsc().stream()
                .map(CompromissoEntidade::paraDominio)
                .toList();
    }

    @Override
    public Optional<CompromissoCadastrado> buscar(UUID id) {
        return jpa.findById(id).map(CompromissoEntidade::paraDominio);
    }

    @Override
    public void salvar(CompromissoCadastrado compromisso) {
        jpa.save(CompromissoEntidade.de(compromisso));
    }

    @Override
    public void apagar(UUID id) {
        jpa.deleteById(id);
    }
}
