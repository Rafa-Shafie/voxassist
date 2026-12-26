package site.rafashafie.voxassist.adaptador.web;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.time.Month;
import java.time.YearMonth;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;
import site.rafashafie.voxassist.dominio.Aporte;
import site.rafashafie.voxassist.dominio.Dinheiro;
import site.rafashafie.voxassist.dominio.GastoVariavel;
import site.rafashafie.voxassist.dominio.RegraVioladaException;
import site.rafashafie.voxassist.dominio.Renda;
import site.rafashafie.voxassist.dominio.Saldos;
import site.rafashafie.voxassist.dominio.SituacaoFinanceira;

/** As partes ainda não informadas vêm nulas, e "falta" diz quais são. */
record SituacaoFinanceiraDto(
        RendaDto renda, GastoVariavelDto gastoVariavel, SaldosDto saldos, YearMonth saldosDe, List<String> falta) {

    static SituacaoFinanceiraDto de(SituacaoFinanceira situacao) {
        return new SituacaoFinanceiraDto(
                situacao.renda() == null ? null : RendaDto.de(situacao.renda()),
                situacao.gastoVariavel() == null ? null : GastoVariavelDto.de(situacao.gastoVariavel()),
                situacao.saldos() == null ? null : SaldosDto.de(situacao.saldos().valores()),
                situacao.saldos() == null ? null : situacao.saldos().mes(),
                situacao.oQueFalta());
    }

    /** Informe só um dos dois tipos de aporte. */
    record RendaDto(
            @NotNull @Digits(integer = 12, fraction = 2) BigDecimal valor,
            @Digits(integer = 12, fraction = 2) BigDecimal aporteFixo,
            @Digits(integer = 3, fraction = 2) BigDecimal aportePercentual) {

        static RendaDto de(Renda renda) {
            BigDecimal valor = renda.valor().paraReais();
            return switch (renda.aporte()) {
                case Aporte.Fixo fixo -> new RendaDto(valor, fixo.valor().paraReais(), null);
                case Aporte.Percentual percentual -> new RendaDto(valor, null, percentual.percentual());
            };
        }

        Renda paraDominio() {
            if ((aporteFixo == null) == (aportePercentual == null)) {
                throw new RegraVioladaException("aporte", "Informe o aporte fixo ou o percentual, e só um deles");
            }
            Aporte aporte = aporteFixo != null
                    ? new Aporte.Fixo(Dinheiro.emReais(aporteFixo))
                    : new Aporte.Percentual(aportePercentual);
            return new Renda(Dinheiro.emReais(valor), aporte);
        }
    }

    /** Em mesesDiferentes, a chave é o número do mês: 11 é novembro. */
    record GastoVariavelDto(
            @NotNull @Digits(integer = 12, fraction = 2) BigDecimal padrao,
            Map<@Min(1) @Max(12) Integer, @NotNull @Digits(integer = 12, fraction = 2) BigDecimal>
                    mesesDiferentes) {

        static GastoVariavelDto de(GastoVariavel gasto) {
            Map<Integer, BigDecimal> meses = new TreeMap<>();
            gasto.mesesDiferentes().forEach((mes, valor) -> meses.put(mes.getValue(), valor.paraReais()));
            return new GastoVariavelDto(gasto.padrao().paraReais(), meses);
        }

        GastoVariavel paraDominio() {
            Map<Integer, BigDecimal> meses = mesesDiferentes == null ? Map.of() : mesesDiferentes;
            return new GastoVariavel(Dinheiro.emReais(padrao), meses.entrySet().stream()
                    .collect(Collectors.toMap(e -> Month.of(e.getKey()), e -> Dinheiro.emReais(e.getValue()))));
        }
    }

    record SaldosDto(
            @NotNull @Digits(integer = 12, fraction = 2) BigDecimal livre,
            @NotNull @Digits(integer = 12, fraction = 2) BigDecimal reserva) {

        static SaldosDto de(Saldos saldos) {
            return new SaldosDto(saldos.livre().paraReais(), saldos.reserva().paraReais());
        }

        Saldos paraDominio() {
            return new Saldos(Dinheiro.emReais(livre), Dinheiro.emReais(reserva));
        }
    }
}
