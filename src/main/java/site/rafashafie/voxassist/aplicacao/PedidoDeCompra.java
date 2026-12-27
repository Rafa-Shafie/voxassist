package site.rafashafie.voxassist.aplicacao;

import java.time.YearMonth;
import java.util.Optional;
import site.rafashafie.voxassist.dominio.Compra;
import site.rafashafie.voxassist.dominio.CustoDoParcelamento;
import site.rafashafie.voxassist.dominio.Dinheiro;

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

    public Compra paraDominio() {
        return parcelas
                .map(vezes -> Compra.parcelada(descricao, preco, mes, vezes))
                .orElseGet(() -> Compra.aVista(descricao, preco, mes));
    }

    /** Vazio se a compra é à vista ou se não há preço à vista para comparar. */
    public Optional<CustoDoParcelamento> custoDoParcelamento() {
        return parcelas.flatMap(vezes -> precoAVista).map(aVista -> new CustoDoParcelamento(aVista, preco));
    }
}
