package site.rafashafie.voxassist.dominio;

import java.time.YearMonth;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

/**
 * Gasto fixo mensal, com início e, se houver, fim (spec 002, R3, R4 e R20; spec 003, R6 a R11).
 *
 * @param valor        quanto custa no mês {@code valorDesde}
 * @param valorDesde   mês em que o valor foi informado; reajustes anteriores a ele já estão embutidos
 * @param fimPrevisto  último mês esperado; nulo se não houver previsão
 * @param fimReal      último mês pago de fato; nulo enquanto não for encerrado
 * @param reajuste     aumento anual; nulo se não houver
 * @param novosValores valores já anunciados e o mês em que cada um passa a valer
 */
public record Compromisso(
        String descricao,
        Dinheiro valor,
        YearMonth valorDesde,
        YearMonth inicio,
        YearMonth fimPrevisto,
        YearMonth fimReal,
        ReajusteAnual reajuste,
        Map<YearMonth, Dinheiro> novosValores) {

    public Compromisso {
        Objects.requireNonNull(inicio, "inicio");
        Objects.requireNonNull(valorDesde, "valorDesde");
        if (descricao == null || descricao.isBlank()) {
            throw new RegraVioladaException("descricao", "A descrição do compromisso é obrigatória");
        }
        exigirPositivo("valor", valor);
        exigirDepoisDoInicio("fimPrevisto", fimPrevisto, inicio);
        exigirDepoisDoInicio("fimReal", fimReal, inicio);
        novosValores = Map.copyOf(novosValores);
        novosValores.forEach((mes, novoValor) -> exigirPositivo("novosValores", novoValor));
        if (novosValores.keySet().stream().anyMatch(mes -> !mes.isAfter(valorDesde))) {
            throw new RegraVioladaException(
                    "novosValores", "Um novo valor só pode valer depois do mês do valor atual (" + valorDesde + ")");
        }
    }

    /** O valor vale desde o início. */
    public static Compromisso mensal(String descricao, Dinheiro valor, YearMonth inicio) {
        return new Compromisso(descricao, valor, inicio, inicio, null, null, null, Map.of());
    }

    /** Se já está em andamento, o valor informado é o de hoje (spec 003, R7). */
    public static Compromisso informadoEm(
            YearMonth mesAtual, String descricao, Dinheiro valor, YearMonth inicio) {
        YearMonth valorDesde = inicio.isBefore(mesAtual) ? mesAtual : inicio;
        return new Compromisso(descricao, valor, valorDesde, inicio, null, null, null, Map.of());
    }

    public Compromisso ate(YearMonth ultimoMesPrevisto) {
        return new Compromisso(
                descricao, valor, valorDesde, inicio, ultimoMesPrevisto, fimReal, reajuste, novosValores);
    }

    /** Guarda o fim real sem apagar o previsto (spec 003, R8 e R9). */
    public Compromisso encerradoEm(YearMonth ultimoMesPago) {
        return new Compromisso(
                descricao, valor, valorDesde, inicio, fimPrevisto, ultimoMesPago, reajuste, novosValores);
    }

    public Compromisso comReajuste(ReajusteAnual novoReajuste) {
        return new Compromisso(
                descricao, valor, valorDesde, inicio, fimPrevisto, fimReal, novoReajuste, novosValores);
    }

    public Compromisso comNovoValor(YearMonth aPartirDe, Dinheiro novoValor) {
        Map<YearMonth, Dinheiro> valores = new HashMap<>(novosValores);
        valores.put(aPartirDe, novoValor);
        return new Compromisso(
                descricao, valor, valorDesde, inicio, fimPrevisto, fimReal, reajuste, valores);
    }

    /** Já começou e ainda não acabou. O mês de início e o de fim contam. */
    public boolean valeEm(YearMonth mes) {
        YearMonth fim = fimReal != null ? fimReal : fimPrevisto;
        boolean jaComecou = !inicio.isAfter(mes);
        boolean aindaNaoAcabou = fim == null || !fim.isBefore(mes);
        return jaComecou && aindaNaoAcabou;
    }

    /** Percorre os meses desde que o valor foi informado, aplicando cada mudança de preço no caminho. */
    public Dinheiro valorEm(YearMonth mes) {
        if (!valeEm(mes)) {
            return Dinheiro.ZERO;
        }
        Dinheiro atual = valor;
        for (YearMonth m = valorDesde.plusMonths(1); !m.isAfter(mes); m = m.plusMonths(1)) {
            if (novosValores.containsKey(m)) {
                atual = novosValores.get(m);
            } else if (reajuste != null && m.getMonth() == reajuste.mes()) {
                atual = reajuste.aplicarEm(atual);
            }
        }
        return atual;
    }

    private static void exigirPositivo(String campo, Dinheiro valor) {
        if (valor == null || !valor.ehPositivo()) {
            throw new RegraVioladaException(campo, "O valor do compromisso deve ser maior que zero");
        }
    }

    private static void exigirDepoisDoInicio(String campo, YearMonth fim, YearMonth inicio) {
        if (fim != null && fim.isBefore(inicio)) {
            throw new RegraVioladaException(campo, "O fim do compromisso não pode ser antes do início");
        }
    }
}
