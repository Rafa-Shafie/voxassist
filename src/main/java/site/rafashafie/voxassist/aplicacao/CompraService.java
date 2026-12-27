package site.rafashafie.voxassist.aplicacao;

import java.time.Clock;
import java.time.Instant;
import java.time.YearMonth;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import site.rafashafie.voxassist.dominio.Compra;
import site.rafashafie.voxassist.dominio.RegraVioladaException;

@Service
@Transactional
public class CompraService {

    private final CompraRepositorio repositorio;
    private final Clock relogio;

    public CompraService(CompraRepositorio repositorio, Clock relogio) {
        this.repositorio = repositorio;
        this.relogio = relogio;
    }

    /** @param nova falso se a compra já tinha sido confirmada antes */
    public record Confirmacao(CompraConfirmada compra, boolean nova) {
    }

    @Transactional(readOnly = true)
    public List<CompraConfirmada> listar() {
        return repositorio.listar();
    }

    /** Repetir a mesma confirmação devolve a compra já salva, sem criar outra (spec 002, R18). */
    public Confirmacao confirmar(UUID simulacao, Compra compra) {
        Optional<CompraConfirmada> anterior = repositorio.buscar(simulacao);
        if (anterior.isPresent()) {
            return repetida(anterior.get(), compra);
        }
        if (compra.primeiroPagamento().isBefore(YearMonth.now(relogio))) {
            throw new RegraVioladaException("mes", "A compra não pode ser em um mês que já passou");
        }
        // O PostgreSQL guarda até microssegundos; assim, as duas respostas saem iguais.
        Instant agora = Instant.now(relogio).truncatedTo(ChronoUnit.MICROS);
        CompraConfirmada nova = new CompraConfirmada(simulacao, compra, agora);
        if (repositorio.salvarSeNova(nova)) {
            return new Confirmacao(nova, true);
        }
        // Outro pedido igual chegou no mesmo instante e gravou primeiro.
        return repetida(repositorio.buscar(simulacao).orElseThrow(), compra);
    }

    private static Confirmacao repetida(CompraConfirmada anterior, Compra compra) {
        if (!anterior.compra().equals(compra)) {
            throw new ConfirmacaoDivergenteException(anterior.id());
        }
        return new Confirmacao(anterior, false);
    }
}
