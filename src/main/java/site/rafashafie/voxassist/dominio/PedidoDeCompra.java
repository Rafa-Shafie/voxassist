package site.rafashafie.voxassist.dominio;

import java.time.YearMonth;
import java.util.Optional;

/**
 * Uma compra como a pessoa descreve, com o mês já resolvido.
 *
 * @param preco       total a pagar na forma escolhida
 * @param parcelas    vazio se a compra é à vista
 * @param precoAVista só para comparar com o total parcelado
 */
public record PedidoDeCompra(
        String descricao,
        Dinheiro preco,
        YearMonth mes,
        Optional<Integer> parcelas,
        Optional<Dinheiro> precoAVista) {

    /** Não simula mês que já passou, mesmo que a primeira parcela ainda não tenha vencido (spec 002, R25). */
    public Compra paraSimular(YearMonth mesAtual) {
        if (mes.isBefore(mesAtual)) {
            throw new RegraVioladaException("mes", "A compra não pode ser em um mês que já passou");
        }
        return paraCompra();
    }

    public Compra paraCompra() {
        return parcelas
                .map(vezes -> Compra.parcelada(descricao, preco, mes, vezes))
                .orElseGet(() -> Compra.aVista(descricao, preco, mes));
    }

    /** Vazio se a compra é à vista ou se não há preço à vista para comparar. */
    public Optional<CustoDoParcelamento> custoDoParcelamento() {
        return parcelas.flatMap(vezes -> precoAVista).map(aVista -> new CustoDoParcelamento(aVista, preco));
    }
}
