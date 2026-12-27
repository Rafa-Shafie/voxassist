package site.rafashafie.voxassist.adaptador.banco;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.UUID;
import site.rafashafie.voxassist.aplicacao.CompraConfirmada;
import site.rafashafie.voxassist.dominio.Compra;
import site.rafashafie.voxassist.dominio.Dinheiro;

/** Guarda o total e o número de pagamentos. O valor de cada um é recalculado pelo domínio. */
@Entity
@Table(name = "compra_confirmada")
class CompraConfirmadaEntidade {

    @Id
    private UUID id;

    private String descricao;
    private long totalCentavos;
    private LocalDate primeiroPagamento;
    private int pagamentos;
    private Instant confirmadaEm;

    protected CompraConfirmadaEntidade() {
        // exigido pelo JPA
    }

    CompraConfirmada paraDominio() {
        Compra compra = new Compra(
                descricao, YearMonth.from(primeiroPagamento), new Dinheiro(totalCentavos).dividirEm(pagamentos));
        return new CompraConfirmada(id, compra, confirmadaEm);
    }
}
