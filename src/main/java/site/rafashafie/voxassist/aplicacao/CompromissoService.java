package site.rafashafie.voxassist.aplicacao;

import java.time.YearMonth;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import site.rafashafie.voxassist.dominio.Compromisso;

@Service
@Transactional
public class CompromissoService {

    private final CompromissoRepositorio repositorio;

    public CompromissoService(CompromissoRepositorio repositorio) {
        this.repositorio = repositorio;
    }

    @Transactional(readOnly = true)
    public List<CompromissoCadastrado> listar() {
        return repositorio.listar();
    }

    @Transactional(readOnly = true)
    public CompromissoCadastrado buscar(UUID id) {
        return repositorio.buscar(id).orElseThrow(() -> new CompromissoNaoEncontradoException(id));
    }

    public CompromissoCadastrado cadastrar(Compromisso compromisso) {
        return salvar(new CompromissoCadastrado(UUID.randomUUID(), compromisso));
    }

    public CompromissoCadastrado encerrar(UUID id, YearMonth ultimoMesPago) {
        return salvar(new CompromissoCadastrado(id, buscar(id).compromisso().encerradoEm(ultimoMesPago)));
    }

    /** Só para corrigir um cadastro feito por engano (spec 003, R12). */
    public void apagar(UUID id) {
        buscar(id);
        repositorio.apagar(id);
    }

    private CompromissoCadastrado salvar(CompromissoCadastrado cadastrado) {
        repositorio.salvar(cadastrado);
        return cadastrado;
    }
}
