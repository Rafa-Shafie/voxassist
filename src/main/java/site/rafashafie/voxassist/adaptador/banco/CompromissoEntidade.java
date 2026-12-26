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
import java.util.UUID;
import java.util.stream.Collectors;
import site.rafashafie.voxassist.aplicacao.CompromissoCadastrado;
import site.rafashafie.voxassist.dominio.Compromisso;
import site.rafashafie.voxassist.dominio.Dinheiro;
import site.rafashafie.voxassist.dominio.ReajusteAnual;

/** Como um compromisso é guardado na tabela. Meses viram o dia 1º, e dinheiro vira centavos. */
@Entity
@Table(name = "compromisso")
class CompromissoEntidade {

    @Id
    private UUID id;

    private String descricao;
    private long valorCentavos;
    private LocalDate valorDesde;
    private LocalDate inicio;
    private LocalDate fimPrevisto;
    private LocalDate fimReal;
    private BigDecimal reajustePercentual;
    private Integer reajusteMes;

    @ElementCollection
    @CollectionTable(name = "compromisso_novo_valor", joinColumns = @JoinColumn(name = "compromisso_id"))
    @MapKeyColumn(name = "a_partir_de")
    @Column(name = "valor_centavos")
    private Map<LocalDate, Long> novosValores = new HashMap<>();

    protected CompromissoEntidade() {
        // exigido pelo JPA
    }

    static CompromissoEntidade de(CompromissoCadastrado cadastrado) {
        Compromisso compromisso = cadastrado.compromisso();
        CompromissoEntidade entidade = new CompromissoEntidade();
        entidade.id = cadastrado.id();
        entidade.descricao = compromisso.descricao();
        entidade.valorCentavos = compromisso.valor().centavos();
        entidade.valorDesde = paraData(compromisso.valorDesde());
        entidade.inicio = paraData(compromisso.inicio());
        entidade.fimPrevisto = paraData(compromisso.fimPrevisto());
        entidade.fimReal = paraData(compromisso.fimReal());
        if (compromisso.reajuste() != null) {
            entidade.reajustePercentual = compromisso.reajuste().percentual();
            entidade.reajusteMes = compromisso.reajuste().mes().getValue();
        }
        compromisso.novosValores()
                .forEach((mes, valor) -> entidade.novosValores.put(paraData(mes), valor.centavos()));
        return entidade;
    }

    CompromissoCadastrado paraDominio() {
        ReajusteAnual reajuste = reajustePercentual == null
                ? null
                : new ReajusteAnual(reajustePercentual, Month.of(reajusteMes));
        Map<YearMonth, Dinheiro> valores = novosValores.entrySet().stream()
                .collect(Collectors.toMap(e -> paraMes(e.getKey()), e -> new Dinheiro(e.getValue())));
        return new CompromissoCadastrado(id, new Compromisso(
                descricao, new Dinheiro(valorCentavos), paraMes(valorDesde), paraMes(inicio),
                paraMes(fimPrevisto), paraMes(fimReal), reajuste, valores));
    }

    private static LocalDate paraData(YearMonth mes) {
        return mes == null ? null : mes.atDay(1);
    }

    private static YearMonth paraMes(LocalDate data) {
        return data == null ? null : YearMonth.from(data);
    }
}
