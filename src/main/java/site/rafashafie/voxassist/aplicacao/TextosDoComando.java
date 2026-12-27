package site.rafashafie.voxassist.aplicacao;

import java.math.BigDecimal;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import site.rafashafie.voxassist.dominio.Compra;
import site.rafashafie.voxassist.dominio.CustoDoParcelamento;
import site.rafashafie.voxassist.dominio.DadosDaFrase;
import site.rafashafie.voxassist.dominio.Dinheiro;
import site.rafashafie.voxassist.dominio.MesProjetado;
import site.rafashafie.voxassist.dominio.PedidoDeCompra;
import site.rafashafie.voxassist.dominio.Resultado;
import site.rafashafie.voxassist.dominio.Simulacao;

/** Escreve, em português simples, tudo o que a pessoa lê ou ouve (spec 004, R8 e R9; spec 005, R5). */
final class TextosDoComando {

    private static final Locale BRASIL = Locale.of("pt", "BR");
    private static final DateTimeFormatter MES_E_ANO = DateTimeFormatter.ofPattern("MMMM 'de' yyyy", BRASIL);
    /** Acima disso, a voz não lê a reserva mês a mês (spec 005, R6). */
    private static final int MESES_DE_RESERVA_LIDOS = 3;
    private static final String O_QUE_SEI_FAZER =
            "Eu sei simular uma compra. Por exemplo: e se eu comprar um tablet de 3 mil reais? "
                    + "Também sei mostrar as compras já confirmadas. Por exemplo: quais compras já confirmei? "
                    + "Nada foi salvo. ";

    private TextosDoComando() {
    }

    static String daSimulacao(DadosDaFrase dados, PedidoDeCompra pedido, SimulacaoService.Resposta resposta) {
        return daSimulacao(dados, pedido, resposta, usoDaReserva(resposta.simulacao()));
    }

    /** O mesmo texto, com o uso da reserva resumido se passar de três meses (spec 005, R6). */
    static String daSimulacaoFalada(
            DadosDaFrase dados, PedidoDeCompra pedido, SimulacaoService.Resposta resposta) {
        return daSimulacao(dados, pedido, resposta, usoDaReservaFalado(resposta.simulacao()));
    }

    private static String daSimulacao(
            DadosDaFrase dados,
            PedidoDeCompra pedido,
            SimulacaoService.Resposta resposta,
            List<String> usoDaReserva) {
        Simulacao simulacao = resposta.simulacao();
        List<String> frases = new ArrayList<>();

        frases.add(oQueFoiEntendido(dados, pedido, simulacao.compra()));
        frases.add(resultado(simulacao));
        frases.addAll(usoDaReserva);
        primeiroMesSemReserva(simulacao).ifPresent(frases::add);
        mesesApertados(simulacao).ifPresent(frases::add);
        if (simulacao.dependeDeAportesFuturos()) {
            frases.add("Atenção: a conta usa mais do que a reserva de hoje "
                    + "e depende de os próximos aportes acontecerem.");
        }
        corteNecessario(simulacao).ifPresent(frases::add);
        pedido.custoDoParcelamento().map(TextosDoComando::custoDeParcelar).ifPresent(frases::add);
        if (dados.ignoraOPrecoAVista()) {
            frases.add("Com mais de uma unidade, não comparo o parcelado com o preço à vista.");
        }
        resposta.saldosDesatualizadosDesde()
                .map(desde -> "Os saldos são de " + mes(desde) + " e podem estar desatualizados.")
                .ifPresent(frases::add);

        return String.join(" ", frases);
    }

    /** Na ordem recebida, que é a de confirmação. Sem compras, diz isso (R16). */
    static String dasCompras(List<CompraConfirmada> compras) {
        if (compras.isEmpty()) {
            return "Você ainda não tem compras confirmadas.";
        }
        return String.join(" ", compras.stream().map(confirmada -> umaCompra(confirmada.compra())).toList());
    }

    /** @param falta o que perguntar, como "o preço" */
    static String doQueFalta(List<String> falta) {
        return "Para simular, preciso saber " + enumerar(falta) + ". Envie a frase completa de novo. "
                + "Por exemplo: um tablet de 3 mil reais em 10 vezes, em março.";
    }

    static String deUmPedidoPorVez() {
        return "Nada foi executado. Envie um pedido por vez.";
    }

    /** A IA errava o valor quando os dois vinham juntos (spec 004, R18). */
    static String deTotalColadoEmAVista() {
        return "Nada foi simulado, porque a frase junta \"no total\" e \"à vista\". Diga só um dos dois. "
                + "Por exemplo: \"duas cadeiras por 360 reais no total\" "
                + "ou \"computador de 12 mil em 10 vezes, ou 10.990 à vista\".";
    }

    /** O que o assistente sabe fazer e como confirmar uma compra (R10 e CA7). */
    static String doQueSeiFazer() {
        return O_QUE_SEI_FAZER + "Para confirmar uma compra, use PUT /compras/{número da simulação} "
                + "e envie a compra que a simulação devolveu.";
    }

    /** A voz não lê o endereço da API (spec 005, R7). */
    static String doQueSeiFazerFalado() {
        return O_QUE_SEI_FAZER + "As instruções para confirmar uma compra estão no texto.";
    }

    static String deAudioSemFala() {
        return "Não ouvi nenhuma fala no áudio. Fale de novo e envie outro áudio.";
    }

    static String daVozIndisponivel() {
        return "Não consegui gerar o áudio desta resposta agora.";
    }

    private static String oQueFoiEntendido(DadosDaFrase dados, PedidoDeCompra pedido, Compra compra) {
        String cada = dados.precoDeCadaUnidade().map(preco -> ", de " + reais(preco) + " cada").orElse("");
        String inicio = "Entendi: " + pedido.descricao() + cada + ", por " + reais(compra.total());
        if (pedido.parcelas().isEmpty()) {
            return inicio + ", à vista em " + mes(pedido.mes()) + ".";
        }
        return inicio + ", " + parcelas(compra.pagamentos()) + ". A compra é em " + mes(pedido.mes())
                + " e a primeira parcela, em " + mes(compra.primeiroPagamento()) + ".";
    }

    /** Os centavos que sobram da divisão ficam na primeira parcela (spec 002, R7). */
    private static String parcelas(List<Dinheiro> pagamentos) {
        int quantas = pagamentos.size();
        String vezes = "em " + quantas + (quantas == 1 ? " vez" : " vezes");
        Dinheiro primeira = pagamentos.getFirst();
        Dinheiro ultima = pagamentos.getLast();
        if (primeira.equals(ultima)) {
            return vezes + " de " + reais(primeira);
        }
        String asOutras = quantas == 2 ? " e a outra de " : " e as outras de ";
        return vezes + ", com a primeira parcela de " + reais(primeira) + asOutras + reais(ultima);
    }

    private static String resultado(Simulacao simulacao) {
        return switch (simulacao.resultado()) {
            case CABE -> "Resultado: cabe no saldo livre, sem usar a reserva.";
            case CABE_USANDO_A_RESERVA -> "Resultado: cabe usando a reserva.";
            case NAO_CABE -> "Resultado: não cabe. Faltam " + reais(simulacao.totalQueFalta())
                    + ", mesmo usando a reserva.";
        };
    }

    private static List<String> usoDaReserva(Simulacao simulacao) {
        List<MesProjetado> usados = simulacao.mesesUsandoReserva();
        List<String> frases = new ArrayList<>();
        for (MesProjetado usado : usados) {
            frases.add("Em " + mes(usado.mes()) + ", saem " + reais(usado.saiuDaReserva())
                    + " da reserva e restam " + reais(usado.saldos().reserva()) + ".");
        }
        if (usados.size() > 1) {
            frases.add("No total, saem " + reais(simulacao.totalQueSaiDaReserva()) + " da reserva.");
        }
        return frases;
    }

    private static List<String> usoDaReservaFalado(Simulacao simulacao) {
        List<MesProjetado> usados = simulacao.mesesUsandoReserva();
        if (usados.size() <= MESES_DE_RESERVA_LIDOS) {
            return usoDaReserva(simulacao);
        }
        return List.of("No total, saem " + reais(simulacao.totalQueSaiDaReserva()) + " da reserva, de "
                + mes(usados.getFirst().mes()) + " a " + mes(usados.getLast().mes()) + ".");
    }

    /** Se a compra cabe no saldo livre, não há o que procurar (spec 002, R11). */
    private static Optional<String> primeiroMesSemReserva(Simulacao simulacao) {
        if (simulacao.resultado() == Resultado.CABE) {
            return Optional.empty();
        }
        String criterio = "a compra à vista não tiraria da reserva nada além do que já sairia sem ela";
        return Optional.of(simulacao.primeiroMesSemReserva()
                .map(achado -> "O primeiro mês em que " + criterio + " é " + mes(achado) + ".")
                .orElseGet(() -> "Não achei, nos próximos 24 meses, um mês em que " + criterio + "."));
    }

    private static Optional<String> mesesApertados(Simulacao simulacao) {
        List<String> meses = simulacao.mesesApertadosSemACompra().stream().map(TextosDoComando::mes).toList();
        return meses.isEmpty()
                ? Optional.empty()
                : Optional.of("Mesmo sem esta compra, o saldo livre não bastaria em " + enumerar(meses) + ".");
    }

    /** O corte pode ser zero quando o aperto só vem depois da última parcela: aí não há o que dizer. */
    private static Optional<String> corteNecessario(Simulacao simulacao) {
        return simulacao.corteMensalNecessario()
                .filter(Dinheiro::ehPositivo)
                .map(corte -> "Para não usar a reserva até a última parcela, em "
                        + mes(simulacao.compra().ultimoPagamento()) + ", seria preciso cortar "
                        + reais(corte) + " por mês a partir de agora.");
    }

    private static String custoDeParcelar(CustoDoParcelamento custo) {
        String aVista = "o preço à vista de " + reais(custo.aVista());
        Dinheiro diferenca = custo.diferenca();
        if (diferenca.equals(Dinheiro.ZERO)) {
            return "O parcelado custa o mesmo que " + aVista + ": a diferença é de "
                    + reais(diferenca) + ", ou " + porcento(custo.percentual()) + ".";
        }
        String sentido = diferenca.ehPositivo() ? " a mais" : " a menos";
        Dinheiro semSinal = diferenca.ehPositivo() ? diferenca : Dinheiro.ZERO.menos(diferenca);
        return "O parcelado custa " + reais(semSinal) + sentido + " que " + aVista + ", ou seja, "
                + porcento(custo.percentual().abs()) + sentido + ".";
    }

    private static String umaCompra(Compra compra) {
        int quantos = compra.pagamentos().size();
        String quando = quantos == 1
                ? "1 pagamento, em " + mes(compra.primeiroPagamento())
                : quantos + " pagamentos, de " + mes(compra.primeiroPagamento())
                        + " a " + mes(compra.ultimoPagamento());
        return "Compra confirmada: " + compra.descricao() + ". Total de " + reais(compra.total())
                + ", em " + quando + ".";
    }

    /** "a", "a e b" ou "a, b e c". */
    private static String enumerar(List<String> itens) {
        int ultimo = itens.size() - 1;
        if (ultimo == 0) {
            return itens.getFirst();
        }
        return String.join(", ", itens.subList(0, ultimo)) + " e " + itens.get(ultimo);
    }

    /** Com espaço comum: o formato de moeda do Java usa um espaço não separável. */
    private static String reais(Dinheiro valor) {
        DecimalFormat formato = new DecimalFormat("#,##0.00", DecimalFormatSymbols.getInstance(BRASIL));
        return "R$ " + formato.format(valor.paraReais());
    }

    private static String porcento(BigDecimal percentual) {
        return percentual.toPlainString().replace('.', ',') + "%";
    }

    private static String mes(YearMonth mes) {
        return mes.format(MES_E_ANO);
    }
}
