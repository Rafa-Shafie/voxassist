package site.rafashafie.voxassist.adaptador.web;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.Month;
import java.time.YearMonth;
import java.util.Map;
import site.rafashafie.voxassist.dominio.Compromisso;
import site.rafashafie.voxassist.dominio.Dinheiro;
import site.rafashafie.voxassist.dominio.ReajusteAnual;

/** Se o compromisso já começou, "valor" é o preço de hoje. Meses vão no formato 2027-04. */
record CompromissoRequest(
        @NotBlank @Size(max = 200) String descricao,
        @NotNull @Positive @Digits(integer = 12, fraction = 2) BigDecimal valor,
        @NotNull YearMonth inicio,
        YearMonth fimPrevisto,
        @Valid ReajusteDto reajuste,
        Map<YearMonth, @NotNull @Positive @Digits(integer = 12, fraction = 2) BigDecimal> novosValores) {

    record ReajusteDto(
            @NotNull @Digits(integer = 3, fraction = 2) BigDecimal percentual,
            @NotNull @Min(1) @Max(12) Integer mes) {
    }

    Compromisso paraDominio(YearMonth mesAtual) {
        Compromisso compromisso =
                Compromisso.informadoEm(mesAtual, descricao.strip(), Dinheiro.emReais(valor), inicio);
        if (fimPrevisto != null) {
            compromisso = compromisso.ate(fimPrevisto);
        }
        if (reajuste != null) {
            compromisso = compromisso.comReajuste(
                    new ReajusteAnual(reajuste.percentual(), Month.of(reajuste.mes())));
        }
        if (novosValores != null) {
            for (var novo : novosValores.entrySet()) {
                compromisso = compromisso.comNovoValor(novo.getKey(), Dinheiro.emReais(novo.getValue()));
            }
        }
        return compromisso;
    }
}
