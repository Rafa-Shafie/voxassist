package site.rafashafie.voxassist.adaptador.banco;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.MapKeyColumn;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.Month;
import java.time.YearMonth;
import java.util.HashMap;
import java.util.Map;
import java.util.stream.Collectors;
import site.rafashafie.voxassist.dominio.Aporte;
import site.rafashafie.voxassist.dominio.Dinheiro;
import site.rafashafie.voxassist.dominio.GastoVariavel;
import site.rafashafie.voxassist.dominio.Renda;
import site.rafashafie.voxassist.dominio.Saldos;
import site.rafashafie.voxassist.dominio.SituacaoFinanceira;
import site.rafashafie.voxassist.dominio.SituacaoFinanceira.SaldosInformados;

/** A tabela tem uma única linha, porque a aplicação guarda os dados de uma só pessoa. */
@Entity
@Table(name = "situacao_financeira")
class SituacaoFinanceiraEntidade {

    static final short ID_UNICO = 1;

    @Id
    private short id = ID_UNICO;

    private Long rendaCentavos;
    private Long aporteFixoCentavos;
    private BigDecimal aportePercentual;
    private Long gastoVariavelPadraoCentavos;
    private Long saldoLivreCentavos;
    private Long reservaCentavos;
    private LocalDate saldosInformadosEm;

    @ElementCollection
    @CollectionTable(name = "gasto_variavel_mes", joinColumns = @JoinColumn(name = "situacao_id"))
    @MapKeyColumn(name = "mes")
    @Column(name = "valor_centavos")
    private Map<Integer, Long> gastoVariavelPorMes = new HashMap<>();

    void atualizarCom(SituacaoFinanceira situacao) {
        if (situacao.renda() != null) {
            rendaCentavos = situacao.renda().valor().centavos();
            aporteFixoCentavos = null;
            aportePercentual = null;
            switch (situacao.renda().aporte()) {
                case Aporte.Fixo fixo -> aporteFixoCentavos = fixo.valor().centavos();
                case Aporte.Percentual percentual -> aportePercentual = percentual.percentual();
            }
        }
        if (situacao.gastoVariavel() != null) {
            gastoVariavelPadraoCentavos = situacao.gastoVariavel().padrao().centavos();
            gastoVariavelPorMes.clear();
            situacao.gastoVariavel().mesesDiferentes()
                    .forEach((mes, valor) -> gastoVariavelPorMes.put(mes.getValue(), valor.centavos()));
        }
        if (situacao.saldos() != null) {
            saldoLivreCentavos = situacao.saldos().valores().livre().centavos();
            reservaCentavos = situacao.saldos().valores().reserva().centavos();
            saldosInformadosEm = situacao.saldos().mes().atDay(1);
        }
    }

    SituacaoFinanceira paraDominio() {
        return new SituacaoFinanceira(renda(), gastoVariavel(), saldos());
    }

    private Renda renda() {
        if (rendaCentavos == null) {
            return null;
        }
        Aporte aporte = aportePercentual != null
                ? new Aporte.Percentual(aportePercentual)
                : new Aporte.Fixo(new Dinheiro(aporteFixoCentavos));
        return new Renda(new Dinheiro(rendaCentavos), aporte);
    }

    private GastoVariavel gastoVariavel() {
        if (gastoVariavelPadraoCentavos == null) {
            return null;
        }
        Map<Month, Dinheiro> meses = gastoVariavelPorMes.entrySet().stream()
                .collect(Collectors.toMap(e -> Month.of(e.getKey()), e -> new Dinheiro(e.getValue())));
        return new GastoVariavel(new Dinheiro(gastoVariavelPadraoCentavos), meses);
    }

    private SaldosInformados saldos() {
        if (saldosInformadosEm == null) {
            return null;
        }
        Saldos valores = new Saldos(new Dinheiro(saldoLivreCentavos), new Dinheiro(reservaCentavos));
        return new SaldosInformados(valores, YearMonth.from(saldosInformadosEm));
    }
}
