package site.rafashafie.voxassist.adaptador.web;

import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import site.rafashafie.voxassist.adaptador.web.SituacaoFinanceiraDto.GastoVariavelDto;
import site.rafashafie.voxassist.adaptador.web.SituacaoFinanceiraDto.RendaDto;
import site.rafashafie.voxassist.adaptador.web.SituacaoFinanceiraDto.SaldosDto;
import site.rafashafie.voxassist.aplicacao.SituacaoFinanceiraService;

/** PUT, porque informar de novo substitui o que havia. */
@RestController
@RequestMapping("/situacao-financeira")
class SituacaoFinanceiraController {

    private final SituacaoFinanceiraService service;

    SituacaoFinanceiraController(SituacaoFinanceiraService service) {
        this.service = service;
    }

    @GetMapping
    SituacaoFinanceiraDto consultar() {
        return SituacaoFinanceiraDto.de(service.consultar());
    }

    @PutMapping("/renda")
    SituacaoFinanceiraDto informarRenda(@Valid @RequestBody RendaDto renda) {
        return SituacaoFinanceiraDto.de(service.informarRenda(renda.paraDominio()));
    }

    @PutMapping("/gasto-variavel")
    SituacaoFinanceiraDto informarGastoVariavel(@Valid @RequestBody GastoVariavelDto gastoVariavel) {
        return SituacaoFinanceiraDto.de(service.informarGastoVariavel(gastoVariavel.paraDominio()));
    }

    @PutMapping("/saldos")
    SituacaoFinanceiraDto informarSaldos(@Valid @RequestBody SaldosDto saldos) {
        return SituacaoFinanceiraDto.de(service.informarSaldos(saldos.paraDominio()));
    }
}
