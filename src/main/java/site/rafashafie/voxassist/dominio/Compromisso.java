package site.rafashafie.voxassist.dominio;

import java.time.YearMonth;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

/**
 * Gasto fixo mensal, com início e, se houver, fim (spec 002, R3, R4 e R20).
 *
 * @param valor        quanto custa no mês de início
 * @param fim          último mês em que é pago; nulo se não houver previsão de fim
 * @param reajuste     aumento anual; nulo se não houver
 * @param novosValores valores já anunciados e o mês em que cada um passa a valer
 */
public record Compromisso(
        String descricao,
        Dinheiro valor,
        YearMonth inicio,
        YearMonth fim,
        ReajusteAnual reajuste,
        Map<YearMonth, Dinheiro> novosValores) {

    public Compromisso {
        Objects.requireNonNull(inicio, "inicio");
        if (descricao == null || descricao.isBlank()) {
            throw new IllegalArgumentException("A descrição do compromisso é obrigatória");
        }
        exigirPositivo(valor);
        if (fim != null && fim.isBefore(inicio)) {
            throw new IllegalArgumentException("O fim do compromisso não pode ser antes do início");
        }
        novosValores = Map.copyOf(novosValores);
        novosValores.values().forEach(Compromisso::exigirPositivo);
        if (novosValores.keySet().stream().anyMatch(mes -> !mes.isAfter(inicio))) {
            throw new IllegalArgumentException("Um novo valor só pode valer depois do início do compromisso");
        }
    }

    public static Compromisso mensal(String descricao, Dinheiro valor, YearMonth inicio) {
        return new Compromisso(descricao, valor, inicio, null, null, Map.of());
    }

    public Compromisso ate(YearMonth ultimoMes) {
        return new Compromisso(descricao, valor, inicio, ultimoMes, reajuste, novosValores);
    }

    public Compromisso comReajuste(ReajusteAnual novoReajuste) {
        return new Compromisso(descricao, valor, inicio, fim, novoReajuste, novosValores);
    }

    public Compromisso comNovoValor(YearMonth aPartirDe, Dinheiro novoValor) {
        Map<YearMonth, Dinheiro> valores = new HashMap<>(novosValores);
        valores.put(aPartirDe, novoValor);
        return new Compromisso(descricao, valor, inicio, fim, reajuste, valores);
    }

    /** Já começou e ainda não acabou. O mês de início e o de fim contam. */
    public boolean valeEm(YearMonth mes) {
        boolean jaComecou = !inicio.isAfter(mes);
        boolean aindaNaoAcabou = fim == null || !fim.isBefore(mes);
        return jaComecou && aindaNaoAcabou;
    }

    /** Percorre os meses desde o início, aplicando cada mudança de preço no caminho. */
    public Dinheiro valorEm(YearMonth mes) {
        if (!valeEm(mes)) {
            return Dinheiro.ZERO;
        }
        Dinheiro atual = valor;
        for (YearMonth m = inicio.plusMonths(1); !m.isAfter(mes); m = m.plusMonths(1)) {
            if (novosValores.containsKey(m)) {
                atual = novosValores.get(m);
            } else if (reajuste != null && m.getMonth() == reajuste.mes()) {
                atual = reajuste.aplicarEm(atual);
            }
        }
        return atual;
    }

    private static void exigirPositivo(Dinheiro valor) {
        if (valor == null || !valor.ehPositivo()) {
            throw new IllegalArgumentException("O valor do compromisso deve ser maior que zero");
        }
    }
}
