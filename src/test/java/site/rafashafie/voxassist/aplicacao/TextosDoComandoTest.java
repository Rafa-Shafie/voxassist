package site.rafashafie.voxassist.aplicacao;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.time.Month;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import site.rafashafie.voxassist.dominio.Aporte;
import site.rafashafie.voxassist.dominio.Compra;
import site.rafashafie.voxassist.dominio.Compromisso;
import site.rafashafie.voxassist.dominio.DadosDaFrase;
import site.rafashafie.voxassist.dominio.Dinheiro;
import site.rafashafie.voxassist.dominio.GastoVariavel;
import site.rafashafie.voxassist.dominio.Orcamento;
import site.rafashafie.voxassist.dominio.PedidoDeCompra;
import site.rafashafie.voxassist.dominio.Planejamento;
import site.rafashafie.voxassist.dominio.Renda;
import site.rafashafie.voxassist.dominio.Saldos;

/** Textos do comando (spec 004), no cenário fictício da spec 002. */
class TextosDoComandoTest {

    /** Sem quantidade, só o pedido importa para o texto. */
    private static final DadosDaFrase UMA_UNIDADE =
            new DadosDaFrase(null, null, null, null, null, null, null, null, null, null, null);

    private static final YearMonth JANEIRO = YearMonth.of(2027, 1);

    @Test
    @DisplayName("CA1: tablet de 3 mil usa a reserva, com o texto na ordem")
    void tabletAVista() {
        assertThat(texto(aVista("tablet", "3000.00"))).isEqualTo(
                "Entendi: tablet, por R$ 3.000,00, à vista em janeiro de 2027. "
                        + "Resultado: cabe usando a reserva. "
                        + "Em janeiro de 2027, saem R$ 2.300,00 da reserva e restam R$ 300,00. "
                        + "O primeiro mês em que a compra à vista não tiraria da reserva nada além "
                        + "do que já sairia sem ela é maio de 2027. "
                        + "Atenção: a conta usa mais do que a reserva de hoje "
                        + "e depende de os próximos aportes acontecerem.");
    }

    @Test
    @DisplayName("CA2: o parcelado mostra meses, total da reserva, corte e R$ 1.010 a mais")
    void computadorParcelado() {
        String texto = texto(parcelado("computador", "12000.00", 10, "10990.00"));

        assertThat(texto)
                .startsWith("Entendi: computador, por R$ 12.000,00, em 10 vezes de R$ 1.200,00. "
                        + "A compra é em janeiro de 2027 e a primeira parcela, em fevereiro de 2027. "
                        + "Resultado: cabe usando a reserva. "
                        + "Em março de 2027, saem R$ 300,00 da reserva e restam R$ 3.500,00.")
                .contains("Em novembro de 2027, saem R$ 750,00 da reserva e restam R$ 4.650,00. "
                        + "No total, saem R$ 3.950,00 da reserva.")
                .contains("Atenção:")
                .contains("Para não usar a reserva até a última parcela, em novembro de 2027, "
                        + "seria preciso cortar R$ 359,10 por mês a partir de agora.")
                .endsWith("O parcelado custa R$ 1.010,00 a mais que o preço à vista de R$ 10.990,00, "
                        + "ou seja, 9,2% a mais.");
    }

    @Test
    @DisplayName("Spec 002, CA27: não promete que o corte evita a reserva depois da última parcela")
    void corteSoAteAUltimaParcela() {
        assertThat(texto(parcelado("TV", "3000.00", 3, null),
                Compra.aVista("viagem", reais("4000.00"), YearMonth.of(2027, 6))))
                .contains("Em junho de 2027, saem R$ 2.600,00 da reserva")
                .contains("Para não usar a reserva até a última parcela, em abril de 2027, "
                        + "seria preciso cortar R$ 50,00 por mês a partir de agora.");
    }

    @Test
    @DisplayName("CA8: tablet de 5 mil não cabe, saem R$ 2.600 e faltam R$ 1.700")
    void naoCabe() {
        assertThat(texto(aVista("tablet", "5000.00")))
                .contains("Resultado: não cabe. Faltam R$ 1.700,00, mesmo usando a reserva.")
                .contains("Em janeiro de 2027, saem R$ 2.600,00 da reserva e restam R$ 0,00.")
                .contains("sairia sem ela é julho de 2027.")
                .doesNotContain("No total", "cortar", "parcelado");
    }

    @Test
    @DisplayName("Compra que cabe no saldo livre não fala de reserva extra, corte nem mês futuro")
    void cabeSemRodeios() {
        assertThat(texto(aVista("fone", "700.00"))).isEqualTo(
                "Entendi: fone, por R$ 700,00, à vista em janeiro de 2027. "
                        + "Resultado: cabe no saldo livre, sem usar a reserva.");
    }

    @Test
    @DisplayName("R$ 100 em 3 vezes diz o valor da primeira parcela e o das outras")
    void parcelaComCentavos() {
        assertThat(texto(parcelado("fone", "100.00", 3, null))).isEqualTo(
                "Entendi: fone, por R$ 100,00, em 3 vezes, com a primeira parcela de R$ 33,34 "
                        + "e as outras de R$ 33,33. "
                        + "A compra é em janeiro de 2027 e a primeira parcela, em fevereiro de 2027. "
                        + "Resultado: cabe no saldo livre, sem usar a reserva.");
    }

    @Test
    @DisplayName("Parcelado que custa o mesmo ou menos que à vista continua correto")
    void custoZeroOuNegativo() {
        assertThat(texto(parcelado("fone", "900.00", 3, "900.00")))
                .contains("O parcelado custa o mesmo que o preço à vista de R$ 900,00: "
                        + "a diferença é de R$ 0,00, ou 0,0%.");
        assertThat(texto(parcelado("fone", "900.00", 3, "1000.00")))
                .contains("O parcelado custa R$ 100,00 a menos que o preço à vista de R$ 1.000,00, "
                        + "ou seja, 10,0% a menos.");
    }

    @Test
    @DisplayName("Avisa os meses que já ficariam sem saldo livre sem a compra")
    void mesesApertadosSemACompra() {
        String texto = texto(aVista("fone", "700.00"),
                Compra.aVista("viagem", reais("5000.00"), YearMonth.of(2027, 4)),
                Compra.aVista("curso", reais("1000.00"), YearMonth.of(2027, 5)));

        assertThat(texto)
                .contains("Mesmo sem esta compra, o saldo livre não bastaria em abril de 2027 e maio de 2027.");
    }

    @Test
    @DisplayName("Diz quando não achou mês sem usar mais a reserva nos próximos 24 meses")
    void primeiroMesNaoEncontrado() {
        assertThat(texto(aVista("barco", "100000.00")))
                .contains("Não achei, nos próximos 24 meses, um mês em que a compra à vista "
                        + "não tiraria da reserva nada além do que já sairia sem ela.");
    }

    @Test
    @DisplayName("Avisa que os saldos são de um mês anterior (spec 003, R4)")
    void saldosDesatualizados() {
        PedidoDeCompra pedido = aVista("fone", "700.00");
        SimulacaoService.Resposta resposta = new SimulacaoService.Resposta(
                planejamento().simular(pedido.paraCompra()), Optional.of(YearMonth.of(2026, 12)));

        assertThat(TextosDoComando.daSimulacao(UMA_UNIDADE, pedido, resposta))
                .endsWith("Os saldos são de dezembro de 2026 e podem estar desatualizados.");
    }

    @Test
    @DisplayName("CA17: mostra o tablet confirmado, com 6 pagamentos de fevereiro a julho")
    void comprasConfirmadas() {
        assertThat(TextosDoComando.dasCompras(List.of(tabletConfirmado()))).isEqualTo(
                "Compra confirmada: tablet. Total de R$ 3.600,00, "
                        + "em 6 pagamentos, de fevereiro de 2027 a julho de 2027.");
    }

    @Test
    @DisplayName("CA17: várias compras saem na ordem recebida, e um pagamento diz o mês uma vez")
    void comprasNaOrdemRecebida() {
        CompraConfirmada fone = confirmada(Compra.aVista("fone", reais("200.00"), JANEIRO));

        assertThat(TextosDoComando.dasCompras(List.of(tabletConfirmado(), fone)))
                .startsWith("Compra confirmada: tablet.")
                .endsWith("julho de 2027. Compra confirmada: fone. "
                        + "Total de R$ 200,00, em 1 pagamento, em janeiro de 2027.");
    }

    @Test
    @DisplayName("CA18: sem compras, diz que ainda não há compras confirmadas")
    void semCompras() {
        assertThat(TextosDoComando.dasCompras(List.of())).isEqualTo("Você ainda não tem compras confirmadas.");
    }

    @Test
    @DisplayName("CA5 e CA16: pede o que falta e a frase completa de novo")
    void oQueFalta() {
        assertThat(TextosDoComando.doQueFalta(List.of("o preço")))
                .startsWith("Para simular, preciso saber o preço. Envie a frase completa de novo.")
                .contains("Por exemplo:");
        assertThat(TextosDoComando.doQueFalta(List.of("o preço", "o número de parcelas", "o mês")))
                .startsWith("Para simular, preciso saber o preço, o número de parcelas e o mês.");
    }

    @Test
    @DisplayName("CA13 e CA19: nada é executado, e pede um pedido por vez")
    void umPedidoPorVez() {
        assertThat(TextosDoComando.deUmPedidoPorVez())
                .isEqualTo("Nada foi executado. Envie um pedido por vez.");
    }

    @Test
    @DisplayName("CA6 e CA7: diz o que sabe fazer, que nada foi salvo e como confirmar")
    void oQueSeiFazer() {
        assertThat(TextosDoComando.doQueSeiFazer())
                .contains("simular uma compra")
                .contains("compras já confirmadas")
                .contains("Nada foi salvo.")
                .contains("PUT /compras/{número da simulação}", "envie a compra que a simulação devolveu");
        // A mesma frase sai no comando por texto e na voz
        assertThat(TextosDoComando.doQueSeiFazerFalado()).contains("Nada foi salvo.").doesNotContain("Por texto");
    }

    @Test
    @DisplayName("CA8 e CA15: nenhum texto recomenda nem usa espaço especial ou markdown")
    void semRecomendacaoNemEspacoEspecial() {
        List<String> textos = new ArrayList<>(List.of(
                texto(aVista("tablet", "3000.00")),
                texto(aVista("tablet", "5000.00")),
                texto(aVista("fone", "700.00")),
                texto(aVista("barco", "100000.00")),
                texto(parcelado("computador", "12000.00", 10, "10990.00")),
                TextosDoComando.dasCompras(List.of(tabletConfirmado())),
                TextosDoComando.dasCompras(List.of()),
                TextosDoComando.doQueFalta(List.of("o preço")),
                TextosDoComando.deUmPedidoPorVez(),
                TextosDoComando.deTotalColadoEmAVista(),
                TextosDoComando.doQueSeiFazer(),
                TextosDoComando.doQueSeiFazerFalado(),
                TextosDoComando.deAudioSemFala(),
                TextosDoComando.daVozIndisponivel()));

        assertThat(textos).allSatisfy(texto -> {
            assertThat(texto.toLowerCase())
                    .doesNotContainPattern("\\bcompre\\b")
                    .doesNotContain("pode comprar", "melhor esperar", "vale a pena",
                            "recomendo", "sugiro", "deveria", "evite");
            assertThat(texto).doesNotContain("\u00a0", "\u202f", "*", "#", "`", "\n");
        });
    }

    private static String texto(PedidoDeCompra pedido, Compra... confirmadas) {
        Planejamento planejamento = planejamento();
        for (Compra compra : confirmadas) {
            planejamento = planejamento.confirmando(compra);
        }
        return TextosDoComando.daSimulacao(UMA_UNIDADE, pedido,
                new SimulacaoService.Resposta(planejamento.simular(pedido.paraCompra()), Optional.empty()));
    }

    private static PedidoDeCompra aVista(String descricao, String preco) {
        return new PedidoDeCompra(descricao, reais(preco), JANEIRO, Optional.empty(), Optional.empty());
    }

    private static PedidoDeCompra parcelado(String descricao, String total, int parcelas, String aVista) {
        return new PedidoDeCompra(descricao, reais(total), JANEIRO, Optional.of(parcelas),
                Optional.ofNullable(aVista).map(Dinheiro::emReais));
    }

    private static CompraConfirmada tabletConfirmado() {
        return confirmada(Compra.parcelada("tablet", reais("3600.00"), JANEIRO, 6));
    }

    private static CompraConfirmada confirmada(Compra compra) {
        return new CompraConfirmada(UUID.randomUUID(), compra, Instant.parse("2027-01-10T12:00:00Z"));
    }

    private static Planejamento planejamento() {
        Orcamento orcamento = new Orcamento(
                new Renda(reais("3000.00"), new Aporte.Fixo(reais("600.00"))),
                List.of(
                        Compromisso.mensal("Contas", reais("900.00"), JANEIRO),
                        Compromisso.mensal("Consultoria", reais("300.00"), JANEIRO).ate(YearMonth.of(2027, 6)),
                        Compromisso.mensal("Academia", reais("150.00"), YearMonth.of(2027, 7))),
                new GastoVariavel(reais("500.00"), Map.of(
                        Month.NOVEMBER, reais("900.00"),
                        Month.DECEMBER, reais("1100.00"))));
        return new Planejamento(JANEIRO, orcamento, new Saldos(Dinheiro.ZERO, reais("2000.00")), List.of());
    }

    private static Dinheiro reais(String valor) {
        return Dinheiro.emReais(valor);
    }
}
