package site.rafashafie.voxassist.dominio;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/**
 * Valor em reais, guardado em centavos inteiros para que nenhuma conta perca precisão.
 * Pode ser negativo, porque um saldo pode faltar.
 */
public record Dinheiro(long centavos) {

    private static final int CASAS_DECIMAIS = 2;

    public static final Dinheiro ZERO = new Dinheiro(0);

    /** Recusa mais de duas casas decimais em vez de arredondar (spec 002, R19). */
    public static Dinheiro emReais(String valor) {
        BigDecimal reais = new BigDecimal(valor);
        if (reais.scale() > CASAS_DECIMAIS) {
            throw new IllegalArgumentException("O valor deve ter no máximo duas casas decimais: " + valor);
        }
        return new Dinheiro(reais.movePointRight(CASAS_DECIMAIS).longValueExact());
    }

    public Dinheiro mais(Dinheiro outro) {
        return new Dinheiro(Math.addExact(centavos, outro.centavos));
    }

    public Dinheiro menos(Dinheiro outro) {
        return new Dinheiro(Math.subtractExact(centavos, outro.centavos));
    }

    /** Divide sem perder centavos: o que sobra vai para a primeira parcela (spec 002, R7). */
    public List<Dinheiro> dividirEm(int parcelas) {
        if (parcelas < 1) {
            throw new IllegalArgumentException("O número de parcelas deve ser pelo menos 1: " + parcelas);
        }
        long valorDaParcela = centavos / parcelas;
        long sobra = centavos % parcelas;

        List<Dinheiro> resultado = new ArrayList<>();
        resultado.add(new Dinheiro(valorDaParcela + sobra));
        for (int i = 1; i < parcelas; i++) {
            resultado.add(new Dinheiro(valorDaParcela));
        }
        return List.copyOf(resultado);
    }

    public BigDecimal paraReais() {
        return BigDecimal.valueOf(centavos, CASAS_DECIMAIS);
    }
}
