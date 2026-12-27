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
    @DisplayName("R1: sem a descrição, pergunta o que a pessoa quer comprar")
    void pedeADescricao() {
        for (String descricao : new String[] {null, "", " "}) {
            assertThat(frase(descricao, "3000", null, 1).oQueFalta()).containsExactly("o que você quer comprar");
        }
        assertThat(frase("", null, null, 0).oQueFalta())
                .containsExactly("o que você quer comprar", "o preço", "o número de parcelas");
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
                "TV", null, null, 3, new BigDecimal("900"), null, 2028, null, null, null, null);
        DadosDaFrase semParcelas =
                new DadosDaFrase(
                        "TV", null, new BigDecimal("300"), null, null, null, null, null, 1, null, null);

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
        for (Integer semNumero : new Integer[] {null, 0, 1}) {
            assertThat(comPrecoAVista("12000", semNumero, "10990").oQueFalta())
                    .containsExactly("o número de parcelas");
        }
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
    @DisplayName("R3: 1 parcela é à vista, com o preço, a parcela ou só o preço à vista")
    void umaParcelaEAVista() {
        for (DadosDaFrase dados : List.of(
                frase("TV", "300", null, 1),
                frase("TV", null, "300", 1),
                comPrecoAVista(null, 1, "300"),
                comPrecoAVista("300", 1, "300"))) {
            assertThat(dados.oQueFalta()).isEmpty();
            PedidoDeCompra pedido = dados.paraPedido(JANEIRO);
            assertThat(pedido.preco()).isEqualTo(Dinheiro.emReais("300.00"));
            assertThat(pedido.parcelas()).isEmpty();
            assertThat(pedido.precoAVista()).isEmpty();
            assertThat(pedido.paraCompra().primeiroPagamento()).isEqualTo(JANEIRO);
        }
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
            "2, 200, -, -, -, 400.00, 200.00",
            "3, 33.33, -, -, -, 99.99, 33.33",
            "2, 200, 4, 100, -, 400.00, 200.00",
            "2, 200, 4, -, -, 400.00, 200.00",
            "2, 200, -, -, 400, 400.00, 200.00",
            "2, -, 10, 50, -, 500.00, -",
            "2, -, 10, 50, 500, 500.00, -",
            "2, -, -, -, 400, 400.00, -",
            "2, 400, -, -, 400, 400.00, -",
            "1, 200, -, -, -, 200.00, -",
            "-, 200, -, -, -, 200.00, -",
            "-, -, 10, -, 12000, 12000.00, -",
    })
    @DisplayName("CA21 a CA23, CA27, CA31, CA32 e R17: o preço é de cada unidade, a parcela é da compra inteira")
    void calculaOTotalDasUnidades(
            Integer quantidade, String preco, Integer parcelas, String parcela, String totalDito, String total,
            String cada) {
        DadosDaFrase dados = unidades(quantidade, preco, parcelas, parcela, null, totalDito);

        assertThat(dados.oQueFalta()).isEmpty();
        assertThat(dados.paraPedido(JANEIRO).preco()).isEqualTo(Dinheiro.emReais(total));
        assertThat(dados.paraPedido(JANEIRO).parcelas()).isEqualTo(Optional.ofNullable(parcelas));
        assertThat(dados.precoDeCadaUnidade()).isEqualTo(Optional.ofNullable(cada).map(Dinheiro::emReais));
    }

    @ParameterizedTest
    @CsvSource(nullValues = "-", value = {
            "2, -, 10, 50, 1000",
            "2, 200, 4, 50, -",
            "2, 200, 4, 70, -",
            "2, 200, -, -, 500",
            "2, 200, 4, 100, 500",
            "-, 200, -, -, 500",
    })
    @DisplayName("CA26 e R17: se os valores ditos não batem, é recusado, sem escolher um deles")
    void recusaUnidadesQueNaoBatem(
            Integer quantidade, String preco, Integer parcelas, String parcela, String totalDito) {
        DadosDaFrase dados = unidades(quantidade, preco, parcelas, parcela, null, totalDito);

        assertThatThrownBy(() -> dados.paraPedido(JANEIRO))
                .hasMessageContaining("não batem")
                .isInstanceOfSatisfying(RegraVioladaException.class,
                        erro -> assertThat(erro.campo()).isEqualTo("preco"));
    }

    @Test
    @DisplayName("CA25: só o preço à vista de várias unidades é o preço de cada uma")
    void precoAVistaDeVariasUnidades() {
        for (Integer aVista : new Integer[] {null, 1}) {
            DadosDaFrase dados = unidades(2, null, aVista, null, "180", null);

            assertThat(dados.oQueFalta()).isEmpty();
            assertThat(dados.paraPedido(JANEIRO).preco()).isEqualTo(Dinheiro.emReais("360.00"));
            assertThat(dados.precoDeCadaUnidade()).contains(Dinheiro.emReais("180.00"));
            assertThat(dados.ignoraOPrecoAVista()).isFalse();
        }
    }

    @Test
    @DisplayName("CA28 e R17: com várias unidades, o preço à vista não é comparado; com uma, é")
    void naoComparaVariasUnidades() {
        DadosDaFrase varias = unidades(2, null, 4, null, "180", "400");
        DadosDaFrase uma = unidades(1, "400", 4, null, "360", null);

        assertThat(varias.oQueFalta()).isEmpty();
        assertThat(varias.ignoraOPrecoAVista()).isTrue();
        assertThat(varias.paraPedido(JANEIRO).preco()).isEqualTo(Dinheiro.emReais("400.00"));
        assertThat(varias.paraPedido(JANEIRO).precoAVista()).isEmpty();
        assertThat(uma.ignoraOPrecoAVista()).isFalse();
        assertThat(uma.paraPedido(JANEIRO).precoAVista()).contains(Dinheiro.emReais("360.00"));
    }

    @Test
    @DisplayName("CA33 e R17: o \"no total\" do preço à vista não é o total da compra parcelada")
    void totalDoPrecoAVista() {
        DadosDaFrase uma = unidades(null, "12000", 10, null, "10990", "10990");
        assertThat(uma.oQueFalta()).isEmpty();
        assertThat(uma.paraPedido(JANEIRO).preco()).isEqualTo(Dinheiro.emReais("12000.00"));
        assertThat(uma.paraPedido(JANEIRO).precoAVista()).contains(Dinheiro.emReais("10990.00"));

        for (DadosDaFrase varias : List.of(
                unidades(2, "200", 4, null, "360", "360"),
                unidades(2, null, 4, "100", "360", "360"),
                unidades(2, null, 4, null, "360", "400"))) {
            assertThat(varias.oQueFalta()).isEmpty();
            assertThat(varias.ignoraOPrecoAVista()).isTrue();
            assertThat(varias.paraPedido(JANEIRO).preco()).isEqualTo(Dinheiro.emReais("400.00"));
        }
    }

    @Test
    @DisplayName("R17: com o mesmo preço parcelado e à vista, o total dito continua valendo")
    void mesmoTotalParceladoEAVista() {
        for (String preco : new String[] {null, "400", "200"}) {
            DadosDaFrase dados = unidades(2, preco, 4, null, "400", "400");

            assertThat(dados.oQueFalta()).isEmpty();
            assertThat(dados.paraPedido(JANEIRO).preco()).isEqualTo(Dinheiro.emReais("400.00"));
            assertThat(dados.paraPedido(JANEIRO).parcelas()).contains(4);
        }
    }

    @Test
    @DisplayName("R17: preço de cada unidade e total à vista, sem parcelas, não pergunta em quantas vezes")
    void precoDeCadaETotalAVista() {
        for (DadosDaFrase dados : List.of(
                unidades(2, "200", 1, null, "400", "400"),
                unidades(2, "200", null, null, "400", "400"),
                unidades(2, "200", null, null, "400", null),
                unidades(2, null, null, null, "200", "400"),
                unidades(2, null, null, null, "400", "400"),
                unidades(2, null, 1, null, "400", "400"))) {
            assertThat(dados.oQueFalta()).isEmpty();
            assertThat(dados.paraPedido(JANEIRO).preco()).isEqualTo(Dinheiro.emReais("400.00"));
            assertThat(dados.paraPedido(JANEIRO).parcelas()).isEmpty();
        }
        for (DadosDaFrase outroPreco : List.of(
                unidades(2, "200", null, null, "360", "360"),
                unidades(2, "360", null, null, "180", null))) {
            assertThat(outroPreco.oQueFalta()).containsExactly("o número de parcelas");
        }
    }

    @Test
    @DisplayName("R3: total parcelado sem dizer em quantas vezes, com outro preço à vista, pergunta as parcelas")
    void totalParceladoSemDizerEmQuantasVezes() {
        assertThat(unidades(2, null, null, null, "180", "400").oQueFalta())
                .containsExactly("o número de parcelas");
    }

    @Test
    @DisplayName("CA21, CA31 e R17: a quantidade vai na descrição só com mais de uma unidade")
    void escreveAQuantidadeNaDescricao() {
        assertThat(unidades(2, "200", null, null, null, null).paraPedido(JANEIRO).descricao())
                .isEqualTo("2 × cadeiras");
        assertThat(unidades(1, "200", null, null, null, null).paraPedido(JANEIRO).descricao()).isEqualTo("cadeiras");
        assertThat(unidades(null, "200", null, null, null, null).paraPedido(JANEIRO).descricao())
                .isEqualTo("cadeiras");
    }

    @Test
    @DisplayName("R1: com mais de uma unidade, a descrição ausente também é perguntada")
    void descricaoAusenteComQuantidade() {
        for (String descricao : new String[] {null, " "}) {
            DadosDaFrase dados = new DadosDaFrase(
                    descricao, numero("200"), null, null, null, null, null, null, null, 2, null);
            assertThat(dados.oQueFalta()).containsExactly("o que você quer comprar");
        }
    }

    @Test
    @DisplayName("R5 e R17: quantidade ou total sem sentido é recusado, sem estourar a conta")
    void recusaQuantidadeInvalida() {
        recusa(() -> unidades(0, "200", null, null, null, null).paraPedido(JANEIRO), "quantidade");
        recusa(() -> unidades(-1, "200", null, null, null, null).paraPedido(JANEIRO), "quantidade");
        recusa(() -> unidades(Integer.MAX_VALUE, "999999999999", null, null, null, null).paraPedido(JANEIRO), "preco");
        recusa(() -> unidades(2, "10.999", null, null, null, null).paraPedido(JANEIRO), "preco");
        recusa(() -> unidades(2, "0", null, null, null, null).paraPedido(JANEIRO).paraCompra(), "preco");
        recusa(() -> unidades(2, null, null, null, null, "0").paraPedido(JANEIRO).paraCompra(), "preco");
        recusa(() -> unidades(2, null, null, null, null, "10.999").paraPedido(JANEIRO), "preco");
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
                descricao, numero(preco), numero(valorDaParcela), parcelas, null, null, null, null, null, null, null);
    }

    private static DadosDaFrase comPrecoAVista(String preco, Integer parcelas, String precoAVista) {
        return new DadosDaFrase("Computador", numero(preco), null, parcelas, numero(precoAVista),
                null, null, null, null, null, null);
    }

    private static DadosDaFrase unidades(
            Integer quantidade, String preco, Integer parcelas, String valorDaParcela, String precoAVista,
            String totalDito) {
        return new DadosDaFrase("cadeiras", numero(preco), numero(valorDaParcela), parcelas, numero(precoAVista),
                null, null, null, null, quantidade, numero(totalDito));
    }

    private static DadosDaFrase quando(Integer mes, Integer ano, Integer meses, Integer anos) {
        return new DadosDaFrase("Relógio", numero("1200"), null, null, null, mes, ano, meses, anos, null, null);
    }

    private static BigDecimal numero(String valor) {
        return Optional.ofNullable(valor).map(BigDecimal::new).orElse(null);
    }
}
