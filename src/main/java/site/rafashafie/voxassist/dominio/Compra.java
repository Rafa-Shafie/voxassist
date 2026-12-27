package site.rafashafie.voxassist.dominio;

import java.time.YearMonth;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Objects;

/** Uma compra e os pagamentos que ela gera, um por mês (spec 002, R6 e R7). */
public record Compra(String descricao, YearMonth primeiroPagamento, List<Dinheiro> pagamentos) {

    public static final int MAXIMO_DE_PARCELAS = 420;
    private static final int TAMANHO_DA_DESCRICAO = 200;

    public Compra {
        Objects.requireNonNull(primeiroPagamento, "primeiroPagamento");
        if (descricao == null || descricao.isBlank()) {
            throw new RegraVioladaException("descricao", "A descrição da compra é obrigatória");
        }
        if (descricao.length() > TAMANHO_DA_DESCRICAO) {
            throw new RegraVioladaException(
                    "descricao", "A descrição deve ter no máximo " + TAMANHO_DA_DESCRICAO + " caracteres");
        }
        pagamentos = List.copyOf(pagamentos);
        if (pagamentos.isEmpty()) {
            throw new RegraVioladaException("parcelas", "A compra precisa de pelo menos um pagamento");
        }
        exigirAteOMaximo(pagamentos.size());
    }

    /** Pesa no próprio mês da compra. */
    public static Compra aVista(String descricao, Dinheiro preco, YearMonth mes) {
        return new Compra(descricao, mes, List.of(exigirPositivo(preco)));
    }

    /** A primeira parcela cai no mês seguinte ao da compra. */
    public static Compra parcelada(String descricao, Dinheiro total, YearMonth mes, int parcelas) {
        exigirAteOMaximo(parcelas);
        return new Compra(descricao, mes.plusMonths(1), exigirPositivo(total).dividirEm(parcelas));
    }

    public Dinheiro pagamentoEm(YearMonth mes) {
        long posicao = primeiroPagamento.until(mes, ChronoUnit.MONTHS);
        boolean temPagamento = posicao >= 0 && posicao < pagamentos.size();
        return temPagamento ? pagamentos.get((int) posicao) : Dinheiro.ZERO;
    }

    public YearMonth ultimoPagamento() {
        return primeiroPagamento.plusMonths(pagamentos.size() - 1L);
    }

    public boolean ehParcelada() {
        return pagamentos.size() > 1;
    }

    public Dinheiro total() {
        return pagamentos.stream().reduce(Dinheiro.ZERO, Dinheiro::mais);
    }

    private static void exigirAteOMaximo(int parcelas) {
        if (parcelas > MAXIMO_DE_PARCELAS) {
            throw new RegraVioladaException(
                    "parcelas", "A compra pode ter no máximo " + MAXIMO_DE_PARCELAS + " parcelas");
        }
    }

    private static Dinheiro exigirPositivo(Dinheiro preco) {
        if (preco == null || !preco.ehPositivo()) {
            throw new RegraVioladaException("preco", "O preço da compra deve ser maior que zero");
        }
        return preco;
    }
}
