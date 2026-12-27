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
            Preencha só o que a pessoa disse, sem inventar nem fazer contas. Valores em reais: "12 mil" é 12000 e \
            "10.990" é 10990.""")
    String simularCompra(
            @ToolParam(required = false, description = """
                    Nome do produto, sem a quantidade. O 17 de "iPhone 17" faz parte do nome.""")
            String descricao,
            @ToolParam(required = false, description = "Preço. Com várias unidades, o de cada uma.")
            BigDecimal preco,
            @ToolParam(required = false, description = "Valor de cada parcela, e não o preço: em \"12 vezes de 300\", é 300.")
            BigDecimal valorDaParcela,
            @ToolParam(required = false, description = "Número de parcelas, só se parcelou. É 0 se não disse em quantas.")
            Integer parcelas,
            @ToolParam(required = false, description = """
                    Só para comparar com o parcelado: em "mil em 5 vezes, ou 900 à vista", é 900, e preco é 1000.""")
            BigDecimal precoAVista,
            @ToolParam(required = false, description = "Mês da compra, de 1 a 12.")
            Integer mes,
            @ToolParam(required = false, description = "Ano da compra, se dito em número.")
            Integer ano,
            @ToolParam(required = false, description = "\"Mês que vem\" é 1. \"Daqui a um ano\" é 0.")
            Integer mesesAPartirDeAgora,
            @ToolParam(required = false, description = "\"Ano que vem\" e \"daqui a um ano\" são 1.")
            Integer anosAPartirDeAgora,
            @ToolParam(required = false, description = "Quantas unidades.")
            Integer quantidade,
            @ToolParam(required = false, description = """
                    Só o valor dito "no total". Se for o do preço à vista, vai em precoAVista, e não aqui.""")
            BigDecimal totalDito) {
        comecou = true;
        resposta = ferramentas.simularCompra(new DadosDaFrase(descricao, preco, valorDaParcela, parcelas,
                precoAVista, mes, ano, mesesAPartirDeAgora, anosAPartirDeAgora,
                quantidade, totalDito));
        return resposta.texto();
    }

    @Tool(returnDirect = true, description = """
            Mostra as compras já confirmadas. Só quando a pessoa pergunta o que já confirmou, nunca quando pede para \
            confirmar.""")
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
