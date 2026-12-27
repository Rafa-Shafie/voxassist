package site.rafashafie.voxassist.aplicacao;

import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.List;

/**
 * O que a IA separou da frase, sem fazer contas. Nulo quer dizer que a pessoa não disse (spec 004, R1 e R2).
 *
 * @param preco                total a pagar na forma escolhida
 * @param valorDaParcela       em "12 vezes de 300 reais", é 300
 * @param precoAVista          só para comparar com o parcelado
 * @param mes                  de 1 a 12
 * @param ano                  só se a pessoa disse o ano em número
 * @param mesesAPartirDeAgora  em "mês que vem", é 1
 * @param anosAPartirDeAgora   em "março do ano que vem", é 1
 */
public record DadosDaFrase(
        String descricao,
        BigDecimal preco,
        BigDecimal valorDaParcela,
        Integer parcelas,
        BigDecimal precoAVista,
        Integer mes,
        Integer ano,
        Integer mesesAPartirDeAgora,
        Integer anosAPartirDeAgora) {

    /** O que perguntar antes de simular, como "o preço". Vazio se já dá para simular. */
    public List<String> oQueFalta() {
        throw new UnsupportedOperationException("a construir");
    }

    /** Só deve ser chamado se não faltar nada. */
    public PedidoDeCompra paraPedido(YearMonth mesAtual) {
        throw new UnsupportedOperationException("a construir");
    }
}
