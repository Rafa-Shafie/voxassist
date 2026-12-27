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
                    O que a pessoa quer comprar, com o nome que ela usou e sem a quantidade: em "duas cadeiras", \
                    é "cadeiras". Número que faz parte do nome, como o 17 de "iPhone 17", fica aqui e não é preço.""")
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
                    Preço à vista, só quando a pessoa deu também o preço parcelado. Se ela deu só o preço \
                    à vista, use preco.""")
            BigDecimal precoAVista,
            @ToolParam(required = false, description = "Mês da compra, de 1 a 12, só se a pessoa disse qual.")
            Integer mes,
            @ToolParam(required = false, description = "Ano da compra, só se a pessoa disse o ano em número.")
            Integer ano,
            @ToolParam(required = false, description = """
                    Só quando a pessoa conta a partir de agora: "mês que vem" é 1. Em "daqui a um ano", é 0.""")
            Integer mesesAPartirDeAgora,
            @ToolParam(required = false, description = """
                    Só quando a pessoa conta a partir de agora: "ano que vem" é 1, sem inventar o mês. \
                    "Daqui a um ano" é 1, com mesesAPartirDeAgora 0.""")
            Integer anosAPartirDeAgora,
            @ToolParam(required = false, description = """
                    Quantas unidades, só se a pessoa disse. Em "duas cadeiras de 200 reais cada", é 2.""")
            Integer quantidade,
            @ToolParam(required = false, description = """
                    Preço de cada unidade, em reais, só se a pessoa disse "cada" ou "por unidade". Em "duas \
                    cadeiras de 200 reais cada", é 200, e preco fica vazio: não multiplique. Em "duas cadeiras de \
                    200 reais", sem "cada", use preco.""")
            BigDecimal valorDeCadaUm,
            @ToolParam(required = false, description = """
                    Só para várias unidades, sobre o campo preco: true se a pessoa disse que ele é de todas \
                    juntas, como em "400 no total" ou "tudo por 400". Em "duas cadeiras de 200 reais", omita.""")
            Boolean precoEhTotal,
            @ToolParam(required = false, description = """
                    Só para várias unidades, sobre o campo precoAVista: true se a pessoa disse que ele é de todas \
                    juntas, como em "ou 360 no total à vista". Em "ou 180 à vista" e "ou 180 à vista cada", omita.""")
            Boolean precoAVistaEhTotal) {
        comecou = true;
        resposta = ferramentas.simularCompra(new DadosDaFrase(descricao, preco, valorDaParcela, parcelas,
                precoAVista, mes, ano, mesesAPartirDeAgora, anosAPartirDeAgora,
                quantidade, valorDeCadaUm, precoEhTotal, precoAVistaEhTotal));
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
