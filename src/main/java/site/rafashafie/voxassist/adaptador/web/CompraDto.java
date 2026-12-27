package site.rafashafie.voxassist.adaptador.web;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.YearMonth;
import site.rafashafie.voxassist.dominio.Compra;
import site.rafashafie.voxassist.dominio.CustoDoParcelamento;
import site.rafashafie.voxassist.dominio.Dinheiro;
import site.rafashafie.voxassist.dominio.RegraVioladaException;

/**
 * A compra a simular ou a confirmar.
 *
 * @param preco       total a pagar na forma escolhida
 * @param mes         mês da compra; ao simular, vale o atual se não for informado
 * @param parcelas    sem este campo, a compra é à vista
 * @param precoAVista só para comparar com o total parcelado
 */
record CompraDto(
        @NotBlank @Size(max = 200) String descricao,
        @NotNull @Positive @Digits(integer = 12, fraction = 2) BigDecimal preco,
        YearMonth mes,
        @Min(1) @Max(420) Integer parcelas,
        @Positive @Digits(integer = 12, fraction = 2) BigDecimal precoAVista) {

    CompraDto comMesPreenchido(YearMonth mesAtual) {
        return mes != null ? this : new CompraDto(descricao, preco, mesAtual, parcelas, precoAVista);
    }

    /** Exige o mês, para que repetir a confirmação depois da virada do mês dê a mesma compra. */
    Compra paraConfirmar() {
        if (mes == null) {
            throw new RegraVioladaException("mes", "Para confirmar, informe o mês que a simulação devolveu");
        }
        return paraDominio();
    }

    Compra paraDominio() {
        return parcelas == null
                ? Compra.aVista(descricao, Dinheiro.emReais(preco), mes)
                : Compra.parcelada(descricao, Dinheiro.emReais(preco), mes, parcelas);
    }

    CustoDoParcelamento custoDoParcelamento() {
        return parcelas == null || precoAVista == null
                ? null
                : new CustoDoParcelamento(Dinheiro.emReais(precoAVista), Dinheiro.emReais(preco));
    }
}
