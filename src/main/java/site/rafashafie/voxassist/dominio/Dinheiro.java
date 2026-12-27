package site.rafashafie.voxassist.dominio;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;

/**
 * Valor em reais, guardado em centavos inteiros para que nenhuma conta perca precisão.
 * Pode ser negativo, porque um saldo pode faltar.
 */
public record Dinheiro(long centavos) {

    private static final int CASAS_DECIMAIS = 2;
    private static final int DIGITOS_INTEIROS = 12;

    public static final Dinheiro ZERO = new Dinheiro(0);

    public static Dinheiro emReais(String valor) {
        return emReais(new BigDecimal(valor));
    }

    /** Recusa mais de duas casas decimais em vez de arredondar (spec 002, R19) e mais de 12 dígitos inteiros. */
    public static Dinheiro emReais(BigDecimal reais) {
        if (reais.scale() > CASAS_DECIMAIS) {
            throw new RegraVioladaException("valor", "O valor deve ter no máximo duas casas decimais: " + reais);
        }
        // Em long, porque um número como 1E+2147483647 estouraria o int.
        if ((long) reais.precision() - reais.scale() > DIGITOS_INTEIROS) {
            throw new RegraVioladaException(
                    "valor", "O valor deve ter no máximo " + DIGITOS_INTEIROS + " dígitos antes da vírgula");
        }
        return new Dinheiro(reais.movePointRight(CASAS_DECIMAIS).longValueExact());
    }

    public Dinheiro mais(Dinheiro outro) {
        return new Dinheiro(Math.addExact(centavos, outro.centavos));
    }

    public Dinheiro menos(Dinheiro outro) {
        return new Dinheiro(Math.subtractExact(centavos, outro.centavos));
    }

    public Dinheiro vezes(int quantidade) {
        return new Dinheiro(Math.multiplyExact(centavos, quantidade));
    }

    /** Ex.: 20 por cento de R$ 3.000,00 são R$ 600,00. Meio centavo arredonda para cima. */
    public Dinheiro porcentagem(BigDecimal percentual) {
        BigDecimal resultado = BigDecimal.valueOf(centavos)
                .multiply(percentual)
                .movePointLeft(2)
                .setScale(0, RoundingMode.HALF_UP);
        return new Dinheiro(resultado.longValueExact());
    }

    /** Divide arredondando para cima, para que as partes nunca somem menos que o total. */
    Dinheiro divididoParaCima(long partes) {
        return new Dinheiro(Math.ceilDiv(centavos, partes));
    }

    Dinheiro maiorEntre(Dinheiro outro) {
        return centavos >= outro.centavos ? this : outro;
    }

    public boolean ehPositivo() {
        return centavos > 0;
    }

    public boolean ehNegativo() {
        return centavos < 0;
    }

    public Dinheiro menorEntre(Dinheiro outro) {
        return centavos <= outro.centavos ? this : outro;
    }

    /** Divide sem perder centavos: o que sobra vai para a primeira parcela (spec 002, R7). */
    public List<Dinheiro> dividirEm(int parcelas) {
        if (parcelas < 1) {
            throw new RegraVioladaException("parcelas", "O número de parcelas deve ser pelo menos 1: " + parcelas);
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
