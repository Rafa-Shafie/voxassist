package site.rafashafie.voxassist.adaptador.ia;

import java.math.BigDecimal;
import java.util.Optional;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import site.rafashafie.voxassist.aplicacao.Ferramentas;
import site.rafashafie.voxassist.aplicacao.RespostaDoComando;
import site.rafashafie.voxassist.dominio.DadosDaFrase;

/**
 * As ferramentas que a IA enxerga, criadas a cada frase. Repassam o pedido ao código e guardam a resposta,
 * que vai direto para a pessoa (returnDirect).
 */
class FerramentasDaIa {

    private final Ferramentas ferramentas;
    private boolean comecou;
    private RespostaDoComando resposta;

    FerramentasDaIa(Ferramentas ferramentas) {
        this.ferramentas = ferramentas;
    }

    @Tool(returnDirect = true, description = """
            Simula uma compra que a pessoa quer ou pensa em fazer, mesmo sem o preço. Não salva nem confirma nada.
            Preencha só o que a pessoa disse: não invente, não faça contas e omita o resto.""")
    String simularCompra(
            @ToolParam(required = false, description = """
                    O que a pessoa quer comprar, com o nome que ela usou e a quantidade, se ela disse, como \
                    "duas cadeiras". Número que faz parte do nome, \
                    como o 17 de "iPhone 17", fica aqui e não é preço.""")
            String descricao,
            @ToolParam(required = false, description = """
                    Total a pagar, em reais, na forma de pagamento escolhida. "10.990" e "10 mil 990" são \
                    10990. Em "12 vezes de 300", não preencha este campo.""")
            BigDecimal preco,
            @ToolParam(required = false, description = """
                    Valor de cada parcela, em reais. Em "12 vezes de 300 reais", é 300, e parcelas é 12.""")
            BigDecimal valorDaParcela,
            @ToolParam(required = false, description = """
                    Número de parcelas. Compra à vista não preenche. Se a pessoa disse que é parcelado, mas não \
                    em quantas vezes, informe 0.""")
            Integer parcelas,
            @ToolParam(required = false, description = """
                    Preço à vista, quando a pessoa deu também o preço parcelado. Use também para várias unidades \
                    à vista, se ela não disse se o valor é de cada uma ou do total: em "duas cadeiras, 180 reais \
                    à vista", é 180. Nos outros casos, use preco.""")
            BigDecimal precoAVista,
            @ToolParam(required = false, description = "Mês da compra, de 1 a 12, só se a pessoa disse qual.")
            Integer mes,
            @ToolParam(required = false, description = "Ano da compra, só se a pessoa disse o ano em número.")
            Integer ano,
            @ToolParam(required = false, description = """
                    Só quando a pessoa conta a partir de agora: "mês que vem" é 1.""")
            Integer mesesAPartirDeAgora,
            @ToolParam(required = false, description = """
                    Só quando a pessoa conta a partir de agora: "ano que vem" é 1.""")
            Integer anosAPartirDeAgora,
            @ToolParam(required = false, description = """
                    Quantas unidades, só se a pessoa disse. Em "duas cadeiras de 200 reais cada", é 2.""")
            Integer quantidade,
            @ToolParam(required = false, description = """
                    Preço de cada unidade, em reais. Em "duas cadeiras de 200 reais cada", é 200, e preco fica \
                    vazio: não multiplique.""")
            BigDecimal valorDeCadaUm) {
        comecou = true;
        resposta = ferramentas.simularCompra(new DadosDaFrase(descricao, preco, valorDaParcela, parcelas,
                precoAVista, mes, ano, mesesAPartirDeAgora, anosAPartirDeAgora,
                quantidade, valorDeCadaUm));
        return resposta.texto();
    }

    @Tool(returnDirect = true, description = "Mostra as compras que a pessoa já confirmou. Só lê.")
    String consultarComprasConfirmadas() {
        comecou = true;
        resposta = ferramentas.consultarCompras();
        return resposta.texto();
    }

    boolean comecou() {
        return comecou;
    }

    /** Vazio se a IA não escolheu nenhuma ferramenta. */
    Optional<RespostaDoComando> resposta() {
        return Optional.ofNullable(resposta);
    }
}
