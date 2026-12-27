package site.rafashafie.voxassist.adaptador.web;

import jakarta.validation.Valid;
import java.time.Clock;
import java.time.YearMonth;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import site.rafashafie.voxassist.aplicacao.CompraService;

@RestController
@RequestMapping("/compras")
class CompraController {

    private final CompraService service;
    private final Clock relogio;

    CompraController(CompraService service, Clock relogio) {
        this.service = service;
        this.relogio = relogio;
    }

    @GetMapping
    List<CompraResponse> listar() {
        return service.listar().stream().map(CompraResponse::de).toList();
    }

    /**
     * Confirma uma simulação: use o "id" e a "compra" que ela devolveu.
     * Responde 201 na primeira vez e 200 se já estava confirmada.
     */
    @PutMapping("/{simulacaoId}")
    ResponseEntity<CompraResponse> confirmar(
            @PathVariable UUID simulacaoId, @Valid @RequestBody CompraDto compra) {
        var confirmacao = service.confirmar(simulacaoId, compra.paraConfirmar(YearMonth.now(relogio)));
        return ResponseEntity.status(confirmacao.nova() ? HttpStatus.CREATED : HttpStatus.OK)
                .body(CompraResponse.de(confirmacao.compra()));
    }
}
