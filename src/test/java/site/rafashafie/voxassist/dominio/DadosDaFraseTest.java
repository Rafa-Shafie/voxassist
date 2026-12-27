package site.rafashafie.voxassist.dominio;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** O que o código faz com o que a IA separou da frase (spec 004). Valores fictícios. */
class DadosDaFraseTest {

    private static final YearMonth JANEIRO = YearMonth.of(2027, 1);
    private static final YearMonth MAIO = YearMonth.of(2027, 5);

    @Test
    @DisplayName("CA3: 12 vezes de R$ 300 viram R$ 3.600, calculados pelo código")
    void calculaOTotalDasParcelas() {
        DadosDaFrase dados = frase("TV", null, "300", 12);

        assertThat(dados.oQueFalta()).isEmpty();
        PedidoDeCompra pedido = dados.paraPedido(JANEIRO);
        assertThat(pedido.preco()).isEqualTo(Dinheiro.emReais("3600.00"));
        assertThat(pedido.parcelas()).contains(12);
        assertThat(pedido.mes()).isEqualTo(JANEIRO);
    }

    @Test
    @DisplayName("CA4: um relógio de R$ 1.200 em março é março de 2027, à vista")
    void marcoEODesteAno() {
        DadosDaFrase dados = quando(3, null, null, null);

        assertThat(dados.oQueFalta()).isEmpty();
        PedidoDeCompra pedido = dados.paraPedido(JANEIRO);
        assertThat(pedido.mes()).isEqualTo(YearMonth.of(2027, 3));
        assertThat(pedido.preco()).isEqualTo(Dinheiro.emReais("1200.00"));
        assertThat(pedido.parcelas()).isEmpty();
    }

    @Test
    @DisplayName("CA5: bicicleta sem preço pede o preço")
    void pedeOPreco() {
        assertThat(frase("Bicicleta", null, null, null).oQueFalta()).containsExactly("o preço");
    }

    @Test
    @DisplayName("CA16: iPhone 17 sem preço pede o preço, e o 17 não vira valor")
    void numeroDoNomeNaoEPreco() {
        DadosDaFrase dados = frase("iPhone 17", null, null, null);

        assertThat(dados.oQueFalta()).containsExactly("o preço");
    }

    @ParameterizedTest
    @CsvSource({"0", "-5"})
    @DisplayName("CA9: um fone de zero reais é recusado, e o erro aponta o preço")
    void recusaPrecoZero(String preco) {
        DadosDaFrase dados = frase("Fone", preco, null, null);

        assertThat(dados.oQueFalta()).isEmpty();
        recusa(() -> dados.paraPedido(JANEIRO).paraCompra(), "preco");
    }

    @ParameterizedTest
    @CsvSource({"10.999", "1E+30", "1000000000000"})
    @DisplayName("CA9 e R5: preço com casas demais ou grande demais aponta o preço")
    void recusaPrecoForaDosLimites(String preco) {
        recusa(() -> frase("Fone", preco, null, null).paraPedido(JANEIRO), "preco");
        recusa(() -> frase("Fone", null, preco, 2).paraPedido(JANEIRO), "preco");
    }

    @Test
    @DisplayName("R5: o total das parcelas tem o mesmo limite de um preço")
    void recusaTotalGrandeDemais() {
        recusa(() -> frase("Casa", null, "999999999999", 2).paraPedido(JANEIRO), "preco");
    }

    @ParameterizedTest
    @CsvSource({"0", "-1", "421", "2147483647"})
    @DisplayName("R5: parcelas fora de 1 a 420 são recusadas antes da multiplicação")
    void recusaParcelasForaDosLimites(int parcelas) {
        recusa(() -> frase("TV", null, "999999999999", parcelas).paraPedido(JANEIRO), "parcelas");
    }

    @Test
    @DisplayName("Diz tudo o que falta, na ordem: preço, parcelas e mês")
    void dizTudoOQueFalta() {
        DadosDaFrase dados = new DadosDaFrase(
                "TV", null, null, 3, new BigDecimal("900"), null, 2028, null, null, null, null, null, null);
        DadosDaFrase semParcelas =
                new DadosDaFrase(
                        "TV", null, new BigDecimal("300"), null, null, null, null, null, 1, null, null, null, null);

        assertThat(dados.oQueFalta()).containsExactly("o preço", "o mês");
        assertThat(semParcelas.oQueFalta()).containsExactly("o número de parcelas", "o mês");
    }

    @Test
    @DisplayName("Só o preço à vista, sem parcelas, é o próprio preço")
    void precoAVistaSozinhoEOPreco() {
        DadosDaFrase dados = comPrecoAVista(null, null, "900");

        assertThat(dados.oQueFalta()).isEmpty();
        PedidoDeCompra pedido = dados.paraPedido(JANEIRO);
        assertThat(pedido.preco()).isEqualTo(Dinheiro.emReais("900.00"));
        assertThat(pedido.precoAVista()).isEmpty();
    }

    @Test
    @DisplayName("O preço à vista segue no pedido só quando há parcelas e outro preço")
    void precoAVistaParaComparar() {
        assertThat(comPrecoAVista("12000", 10, "10990").paraPedido(JANEIRO).precoAVista())
                .contains(Dinheiro.emReais("10990.00"));
        recusa(() -> comPrecoAVista("12000", 10, "0").paraPedido(JANEIRO), "preco");
    }

    @Test
    @DisplayName("R3: parcelado sem dizer em quantas vezes pergunta o número de parcelas, e não vira à vista")
    void parceladoSemDizerEmQuantasVezes() {
        assertThat(frase("TV", "3000", null, 0).oQueFalta()).containsExactly("o número de parcelas");
        assertThat(comPrecoAVista("12000", null, "10990").oQueFalta()).containsExactly("o número de parcelas");
        assertThat(comPrecoAVista(null, 0, "10990").oQueFalta())
                .containsExactly("o preço", "o número de parcelas");
    }

    @Test
    @DisplayName("R3: o mesmo preço informado duas vezes é uma compra à vista")
    void mesmoPrecoDuasVezes() {
        DadosDaFrase dados = comPrecoAVista("900", null, "900.00");

        assertThat(dados.oQueFalta()).isEmpty();
        assertThat(dados.paraPedido(JANEIRO).parcelas()).isEmpty();
    }

    @Test
    @DisplayName("Uma parcela informada continua sendo compra parcelada, como no pedido comum")
    void umaParcelaEParcelada() {
        Compra compra = frase("TV", "300", null, 1).paraPedido(JANEIRO).paraCompra();

        assertThat(compra.primeiroPagamento()).isEqualTo(YearMonth.of(2027, 2));
    }

    @Test
    @DisplayName("R2: se o preço e as parcelas não batem, nenhum dos dois é escolhido")
    void recusaValoresQueNaoBatem() {
        assertThat(frase("TV", "3600.00", "300", 12).paraPedido(JANEIRO).preco())
                .isEqualTo(Dinheiro.emReais("3600.00"));
        assertThatThrownBy(() -> frase("TV", "4000", "300", 12).paraPedido(JANEIRO))
                .hasMessageContaining("não batem")
                .isInstanceOfSatisfying(RegraVioladaException.class,
                        erro -> assertThat(erro.campo()).isEqualTo("preco"));
    }

    @ParameterizedTest
    @CsvSource({"333.33, true", "333.34, true", "333.32, false", "333.35, false", "334, false"})
    @DisplayName("CA20: com o preço, o valor dito tem de ser o de uma das parcelas da divisão")
    void comparaComAsParcelasDaDivisao(String valorDaParcela, boolean bate) {
        DadosDaFrase dados = frase("TV", "1000", valorDaParcela, 3);

        if (bate) {
            assertThat(dados.paraPedido(JANEIRO).paraCompra().pagamentos()).containsExactly(
                    Dinheiro.emReais("333.34"), Dinheiro.emReais("333.33"), Dinheiro.emReais("333.33"));
        } else {
            recusa(() -> dados.paraPedido(JANEIRO), "preco");
        }
    }

    @ParameterizedTest
    @CsvSource(nullValues = "-", value = {
            "2, 200, -, -, -, -, 400.00",
            "3, 33.33, -, -, -, -, 99.99",
            "1, 200, -, -, -, -, 200.00",
            "1, -, 200, -, -, -, 200.00",
            "2, 200, 400, -, -, -, 400.00",
            "2, 200, 400, -, -, true, 400.00",
            "2, 200, -, 4, 100, -, 400.00",
            "2, 200, -, 4, -, -, 400.00",
            "2, -, 400, 4, 100, true, 400.00",
            "2, -, 400, -, -, true, 400.00",
            "2, 200, -, 4, 50, -, 400.00",
            "2, -, 1000, 10, 50, true, 1000.00",
    })
    @DisplayName("CA21, CA22 e CA26: quem multiplica a quantidade é o código")
    void calculaOTotalDasUnidades(
            Integer quantidade, String cadaUm, String preco, Integer parcelas, String parcela, Boolean precoEhTotal,
            String total) {
        DadosDaFrase dados = unidades(quantidade, cadaUm, preco, parcelas, parcela, null, precoEhTotal, null);

        assertThat(dados.oQueFalta()).isEmpty();
        assertThat(dados.paraPedido(JANEIRO).preco()).isEqualTo(Dinheiro.emReais(total));
        assertThat(dados.paraPedido(JANEIRO).parcelas()).isEqualTo(Optional.ofNullable(parcelas));
    }

    @Test
    @DisplayName("CA23, CA25, CA27 e R17: sem saber se o valor é de cada um ou de todos, pede o total")
    void pedeOTotalSeForAmbiguo() {
        assertThat(unidades(2, null, null, 10, "50", null).oQueFalta()).containsExactly("o valor total");
        assertThat(unidades(2, "200", null, 4, "70", null).oQueFalta()).containsExactly("o valor total");
        assertThat(unidades(2, null, null, null, null, "180").oQueFalta()).containsExactly("o valor total");
        assertThat(unidades(2, null, "200", null, null, null).oQueFalta()).containsExactly("o valor total");
        assertThat(unidades(2, null, "200", 4, "50", null).oQueFalta()).containsExactly("o valor total");
        assertThat(unidades(2, null, "200", null, null, null, false, null).oQueFalta())
                .containsExactly("o valor total");
        assertThat(comTotalDito(2, null, null, 10, "50", null).oQueFalta()).containsExactly("o valor total");
    }

    @Test
    @DisplayName("CA28 e R17: sabendo o parcelado, mas não o preço à vista de todas, pede o preço à vista total")
    void pedeOPrecoAVistaTotal() {
        String falta = "o preço à vista total";
        assertThat(comTotalDito(2, null, "400", 4, null, "180").oQueFalta()).containsExactly(falta);
        assertThat(unidades(2, "200", null, 4, null, "180").oQueFalta()).containsExactly(falta);
        assertThat(unidades(2, "200", "400", 4, null, "180").oQueFalta()).containsExactly(falta);
        assertThat(comTotalDito(2, "200", "400", 4, null, "180").oQueFalta()).containsExactly(falta);
        assertThat(unidades(2, "200", null, null, null, "180").oQueFalta())
                .containsExactly("o número de parcelas", falta);
        assertThat(comTotalDito(2, null, "400", null, null, "180").oQueFalta())
                .containsExactly("o número de parcelas", falta);
    }

    @Test
    @DisplayName("R17: o \"no total\" do preço à vista não vale para o parcelado")
    void cadaPrecoTemOSeuTotal() {
        assertThat(unidades(2, null, "200", 4, null, "360", null, true).oQueFalta()).containsExactly("o valor total");
        assertThat(unidades(2, null, "200", 4, null, "180").oQueFalta())
                .containsExactly("o valor total", "o preço à vista total");
        assertThat(unidades(2, null, null, 4, "50", "360", null, true).oQueFalta())
                .containsExactly("o valor total");
    }

    @Test
    @DisplayName("R17: quem responde com o total consegue simular")
    void aceitaARespostaComOTotal() {
        for (DadosDaFrase soAVista : List.of(
                comTotalDito(2, null, null, null, null, "360"),
                unidades(2, null, null, null, null, "360", null, true),
                comTotalDito(2, null, "360", null, null, "360"),
                unidades(2, null, "360", null, null, "360", null, true),
                unidades(2, null, "360", null, null, null, null, true))) {
            assertThat(soAVista.oQueFalta()).isEmpty();
            assertThat(soAVista.paraPedido(JANEIRO).preco()).isEqualTo(Dinheiro.emReais("360.00"));
        }
        for (DadosDaFrase comparando : List.of(
                unidades(2, "200", null, 4, null, "360", null, true),
                unidades(2, null, "400", 4, null, "360", true, true),
                unidades(2, "200", "400", 4, null, "360", true, true))) {
            assertThat(comparando.oQueFalta()).isEmpty();
            assertThat(comparando.paraPedido(JANEIRO).preco()).isEqualTo(Dinheiro.emReais("400.00"));
            assertThat(comparando.paraPedido(JANEIRO).precoAVista()).contains(Dinheiro.emReais("360.00"));
        }
    }

    @Test
    @DisplayName("CA21, CA31 e R17: a quantidade vai na descrição só com mais de uma unidade")
    void escreveAQuantidadeNaDescricao() {
        assertThat(unidades(2, "200", null, null, null, null).paraPedido(JANEIRO).descricao())
                .isEqualTo("2 × cadeiras");
        assertThat(unidades(1, "200", null, null, null, null).paraPedido(JANEIRO).descricao()).isEqualTo("cadeiras");
        assertThat(unidades(null, null, "200", null, null, null).paraPedido(JANEIRO).descricao())
                .isEqualTo("cadeiras");
    }

    @Test
    @DisplayName("R5: com mais de uma unidade, descrição ausente continua sendo recusada")
    void descricaoAusenteComQuantidade() {
        for (String descricao : new String[] {null, " "}) {
            DadosDaFrase dados = new DadosDaFrase(descricao, null, null, null, null, null, null, null, null,
                    2, numero("200"), null, null);
            recusa(() -> dados.paraPedido(JANEIRO).paraCompra(), "descricao");
        }
    }

    @Test
    @DisplayName("CA32 e R17: com os dois totais ditos, compara o parcelado com o preço à vista de todas")
    void comOsDoisTotaisCompara() {
        DadosDaFrase dados = unidades(2, null, "400", 4, null, "360", true, true);

        assertThat(dados.oQueFalta()).isEmpty();
        assertThat(dados.paraPedido(JANEIRO).precoAVista()).contains(Dinheiro.emReais("360.00"));
    }

    @Test
    @DisplayName("R17: valor de cada um sem a quantidade pergunta quantos são")
    void pedeAQuantidade() {
        assertThat(unidades(null, "200", null, null, null, null).oQueFalta()).containsExactly("a quantidade");
    }

    @Test
    @DisplayName("R5 e R17: quantidade ou total sem sentido é recusado, sem estourar a conta")
    void recusaQuantidadeInvalida() {
        recusa(() -> unidades(0, "200", null, null, null, null).paraPedido(JANEIRO), "quantidade");
        recusa(() -> unidades(-1, "200", null, null, null, null).paraPedido(JANEIRO), "quantidade");
        recusa(() -> unidades(Integer.MAX_VALUE, "999999999999", null, null, null, null).paraPedido(JANEIRO), "preco");
        recusa(() -> unidades(2, "10.999", null, null, null, null).paraPedido(JANEIRO), "preco");
        recusa(() -> unidades(2, "0", null, null, null, null).paraPedido(JANEIRO).paraCompra(), "preco");
        recusa(() -> unidades(2, "200", "500", null, null, null).paraPedido(JANEIRO), "preco");
        recusa(() -> comTotalDito(2, null, "1000", 10, "70", null).paraPedido(JANEIRO), "preco");
        recusa(() -> comTotalDito(Integer.MAX_VALUE, null, "1000", 10, "999999999999", null).paraPedido(JANEIRO), "preco");
    }

    @ParameterizedTest
    @CsvSource(nullValues = "-", value = {
            "-, -, -, -, 2027-05",
            "-, -, 0, -, 2027-05",
            "-, -, 1, -, 2027-06",
            "5, -, -, -, 2027-05",
            "12, -, -, -, 2027-12",
            "3, -, -, -, 2028-03",
            "3, 2029, -, -, 2029-03",
            "3, -, -, 1, 2028-03",
            "8, -, 1, -, 2027-08",
            "-, -, 2, 1, 2028-07",
            "-, -, 0, 1, 2028-05",
    })
    @DisplayName("R3 e R4: quem resolve o mês é o código")
    void resolveOMes(Integer mes, Integer ano, Integer meses, Integer anos, YearMonth esperado) {
        assertThat(quando(mes, ano, meses, anos).paraPedido(MAIO).mes()).isEqualTo(esperado);
    }

    @ParameterizedTest
    @CsvSource(nullValues = "-", value = {
            "0, -, -, -",
            "13, -, -, -",
            "-, -, -1, -",
            "3, -, -, -1",
            "3, 10000, -, -",
            "3, -2147483648, -, -",
            "3, -, -, 2147483647",
            "-, -, 2147483647, -",
            "-, -, 1, 2147483647",
    })
    @DisplayName("R5: mês ou ano sem sentido é recusado, sem estourar a conta")
    void recusaMesInvalido(Integer mes, Integer ano, Integer meses, Integer anos) {
        recusa(() -> quando(mes, ano, meses, anos).paraPedido(MAIO), "mes");
    }

    private static void recusa(Runnable acao, String campo) {
        assertThatThrownBy(acao::run)
                .isInstanceOfSatisfying(RegraVioladaException.class,
                        erro -> assertThat(erro.campo()).isEqualTo(campo));
    }

    private static DadosDaFrase frase(String descricao, String preco, String valorDaParcela, Integer parcelas) {
        return new DadosDaFrase(
                descricao, numero(preco), numero(valorDaParcela), parcelas,
                null, null, null, null, null, null, null, null, null);
    }

    private static DadosDaFrase comPrecoAVista(String preco, Integer parcelas, String precoAVista) {
        return new DadosDaFrase(
                "Computador", numero(preco), null, parcelas, numero(precoAVista),
                null, null, null, null, null, null, null, null);
    }

    private static DadosDaFrase unidades(
            Integer quantidade, String valorDeCadaUm, String preco, Integer parcelas, String valorDaParcela,
            String precoAVista) {
        return unidades(quantidade, valorDeCadaUm, preco, parcelas, valorDaParcela, precoAVista, null, null);
    }

    /** Como em "400 no total": a pessoa disse que o preço é de todas, mas não falou do preço à vista. */
    private static DadosDaFrase comTotalDito(
            Integer quantidade, String valorDeCadaUm, String preco, Integer parcelas, String valorDaParcela,
            String precoAVista) {
        return unidades(quantidade, valorDeCadaUm, preco, parcelas, valorDaParcela, precoAVista, true, null);
    }

    private static DadosDaFrase unidades(
            Integer quantidade, String valorDeCadaUm, String preco, Integer parcelas, String valorDaParcela,
            String precoAVista, Boolean precoEhTotal, Boolean precoAVistaEhTotal) {
        return new DadosDaFrase("cadeiras", numero(preco), numero(valorDaParcela), parcelas, numero(precoAVista),
                null, null, null, null, quantidade, numero(valorDeCadaUm), precoEhTotal, precoAVistaEhTotal);
    }

    private static DadosDaFrase quando(Integer mes, Integer ano, Integer meses, Integer anos) {
        return new DadosDaFrase("Relógio", numero("1200"), null, null, null, mes, ano, meses, anos,
                null, null, null, null);
    }

    private static BigDecimal numero(String valor) {
        return Optional.ofNullable(valor).map(BigDecimal::new).orElse(null);
    }
}
