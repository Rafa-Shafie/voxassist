package site.rafashafie.voxassist.adaptador.web;

import jakarta.validation.Valid;
import java.time.Clock;
import java.time.YearMonth;
import java.util.UUID;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import site.rafashafie.voxassist.aplicacao.SimulacaoService;

@RestController
@RequestMapping("/simulacoes")
class SimulacaoController {

    private final SimulacaoService service;
    private final Clock relogio;

    SimulacaoController(SimulacaoService service, Clock relogio) {
        this.service = service;
        this.relogio = relogio;
    }

    /** Calcula e responde, sem salvar nada. O "id" serve para confirmar a compra depois. */
    @PostMapping
    SimulacaoResponse simular(@Valid @RequestBody CompraDto pedido) {
        YearMonth mesAtual = YearMonth.now(relogio);
        CompraDto compra = pedido.comMesPreenchido(mesAtual);
        return SimulacaoResponse.de(UUID.randomUUID(), compra, service.simular(compra.paraSimular(mesAtual)));
    }
}
