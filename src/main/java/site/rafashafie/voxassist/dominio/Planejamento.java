package site.rafashafie.voxassist.dominio;

import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/** A situação financeira de hoje e as compras já confirmadas. Simular não altera nada (R16). */
public record Planejamento(
        YearMonth mesAtual, Orcamento orcamento, Saldos saldosDeHoje, List<Compra> comprasConfirmadas) {

    private static final int MESES_DA_PROJECAO = 12;
    private static final int MESES_DE_BUSCA = 24;

    public Planejamento {
        Objects.requireNonNull(mesAtual, "mesAtual");
        Objects.requireNonNull(orcamento, "orcamento");
        Objects.requireNonNull(saldosDeHoje, "saldosDeHoje");
        comprasConfirmadas = List.copyOf(comprasConfirmadas);
    }

    /** Devolve um novo planejamento em que a compra já conta (R17). */
    public Planejamento confirmando(Compra compra) {
        return new Planejamento(mesAtual, orcamento, saldosDeHoje, comprasMais(compra));
    }

    public Simulacao simular(Compra compra) {
        if (compra.primeiroPagamento().isBefore(mesAtual)) {
            throw new RegraVioladaException("mes", "A compra não pode ser em um mês que já passou");
        }
        List<Compra> comACompra = comprasMais(compra);
        YearMonth fim = fimDaProjecao(mesAtual, comACompra);
        List<MesProjetado> meses = projetar(comACompra, fim);
        Resultado resultado = Resultado.de(meses);

        List<YearMonth> jaApertados = projetar(comprasConfirmadas, fim).stream()
                .filter(mes -> !mes.coubeNoSaldoLivre())
                .map(MesProjetado::mes)
                .toList();
        Optional<YearMonth> primeiroMes =
                resultado == Resultado.CABE ? Optional.empty() : primeiroMesSemReserva(compra);

        boolean dependeDeAportes = MesProjetado.totalQueSaiDaReserva(meses)
                .menos(saldosDeHoje.reserva()).ehPositivo();
        Optional<Dinheiro> corte = resultado != Resultado.CABE && compra.ehParcelada()
                ? Optional.of(corteMensalAte(compra.ultimoPagamento(), comACompra))
                : Optional.empty();

        return new Simulacao(
                compra, resultado, meses, jaApertados, primeiroMes, dependeDeAportes, corte);
    }

    /** Cada mês começa com os saldos com que o anterior terminou. */
    private List<MesProjetado> projetar(List<Compra> compras, YearMonth fim) {
        Dinheiro aporte = orcamento.aporteMensal();
        List<MesProjetado> meses = new ArrayList<>();
        Saldos saldos = saldosDeHoje;

        for (YearMonth mes = mesAtual; !mes.isAfter(fim); mes = mes.plusMonths(1)) {
            MesProjetado fechado = MesProjetado.fechar(
                    mes, saldos, aporte, orcamento.folgaEm(mes), pagamentosEm(mes, compras));
            meses.add(fechado);
            saldos = fechado.saldos();
        }
        return meses;
    }

    /**
     * O buraco acumulado até cada mês precisa caber no que foi cortado até ali.
     * O mês mais exigente define o corte.
     */
    private Dinheiro corteMensalAte(YearMonth ultimaParcela, List<Compra> compras) {
        Dinheiro acumulado = saldosDeHoje.livre();
        Dinheiro corte = Dinheiro.ZERO;
        long mesesPassados = 0;

        for (YearMonth mes = mesAtual; !mes.isAfter(ultimaParcela); mes = mes.plusMonths(1)) {
            mesesPassados++;
            acumulado = acumulado.mais(orcamento.folgaEm(mes)).menos(pagamentosEm(mes, compras));
            Dinheiro buraco = Dinheiro.ZERO.menos(acumulado);
            corte = corte.maiorEntre(buraco.divididoParaCima(mesesPassados));
        }
        return corte;
    }

    private Optional<YearMonth> primeiroMesSemReserva(Compra compra) {
        YearMonth limite = mesAtual.plusMonths(MESES_DE_BUSCA);
        for (YearMonth mes = compra.primeiroPagamento(); !mes.isAfter(limite); mes = mes.plusMonths(1)) {
            List<Compra> compras = comprasMais(Compra.aVista(compra.descricao(), compra.total(), mes));
            if (Resultado.de(projetar(compras, fimDaProjecao(mes, compras))) == Resultado.CABE) {
                return Optional.of(mes);
            }
        }
        return Optional.empty();
    }

    /** Doze meses a partir do início, ou até o último pagamento, se vier depois (R2). */
    private static YearMonth fimDaProjecao(YearMonth inicio, List<Compra> compras) {
        YearMonth fim = inicio.plusMonths(MESES_DA_PROJECAO - 1L);
        for (Compra compra : compras) {
            if (compra.ultimoPagamento().isAfter(fim)) {
                fim = compra.ultimoPagamento();
            }
        }
        return fim;
    }

    private static Dinheiro pagamentosEm(YearMonth mes, List<Compra> compras) {
        return compras.stream().map(compra -> compra.pagamentoEm(mes)).reduce(Dinheiro.ZERO, Dinheiro::mais);
    }

    private List<Compra> comprasMais(Compra compra) {
        List<Compra> compras = new ArrayList<>(comprasConfirmadas);
        compras.add(compra);
        return compras;
    }
}
