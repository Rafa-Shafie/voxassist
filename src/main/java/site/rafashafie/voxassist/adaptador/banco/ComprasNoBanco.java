package site.rafashafie.voxassist.adaptador.banco;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Repository;
import site.rafashafie.voxassist.aplicacao.CompraConfirmada;
import site.rafashafie.voxassist.aplicacao.CompraRepositorio;
import site.rafashafie.voxassist.dominio.Compra;

@Repository
class ComprasNoBanco implements CompraRepositorio {

    private final CompraConfirmadaJpa jpa;

    ComprasNoBanco(CompraConfirmadaJpa jpa) {
        this.jpa = jpa;
    }

    @Override
    public List<CompraConfirmada> listar() {
        return jpa.findAllByOrderByConfirmadaEmAsc().stream()
                .map(CompraConfirmadaEntidade::paraDominio)
                .toList();
    }

    @Override
    public Optional<CompraConfirmada> buscar(UUID id) {
        return jpa.findById(id).map(CompraConfirmadaEntidade::paraDominio);
    }

    @Override
    public boolean salvarSeNova(CompraConfirmada confirmada) {
        Compra compra = confirmada.compra();
        int gravadas = jpa.inserirSeNova(
                confirmada.id(),
                compra.descricao(),
                compra.total().centavos(),
                compra.primeiroPagamento().atDay(1),
                compra.pagamentos().size(),
                confirmada.confirmadaEm());
        return gravadas == 1;
    }
}
