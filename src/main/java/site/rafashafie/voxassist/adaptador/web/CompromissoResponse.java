package site.rafashafie.voxassist.adaptador.web;

import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;
import site.rafashafie.voxassist.adaptador.web.CompromissoRequest.ReajusteDto;
import site.rafashafie.voxassist.aplicacao.CompromissoCadastrado;
import site.rafashafie.voxassist.dominio.Compromisso;

/** @param valorNesteMes zero se o compromisso não começou ou já acabou */
record CompromissoResponse(
        UUID id,
        String descricao,
        BigDecimal valorNesteMes,
        YearMonth inicio,
        YearMonth fimPrevisto,
        YearMonth fimReal,
        ReajusteDto reajuste,
        Map<YearMonth, BigDecimal> novosValores) {

    static CompromissoResponse de(CompromissoCadastrado cadastrado, YearMonth mesAtual) {
        Compromisso compromisso = cadastrado.compromisso();
        Map<YearMonth, BigDecimal> novosValores = new TreeMap<>();
        compromisso.novosValores().forEach((mes, valor) -> novosValores.put(mes, valor.paraReais()));
        return new CompromissoResponse(
                cadastrado.id(),
                compromisso.descricao(),
                compromisso.valorEm(mesAtual).paraReais(),
                compromisso.inicio(),
                compromisso.fimPrevisto(),
                compromisso.fimReal(),
                compromisso.reajuste() == null ? null : new ReajusteDto(
                        compromisso.reajuste().percentual(), compromisso.reajuste().mes().getValue()),
                novosValores);
    }
}
