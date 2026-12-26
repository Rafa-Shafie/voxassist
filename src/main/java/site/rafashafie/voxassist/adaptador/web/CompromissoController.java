package site.rafashafie.voxassist.adaptador.web;

import jakarta.validation.Valid;
import java.net.URI;
import java.time.Clock;
import java.time.YearMonth;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import site.rafashafie.voxassist.aplicacao.CompromissoService;

@RestController
@RequestMapping("/compromissos")
class CompromissoController {

    private final CompromissoService service;
    private final Clock relogio;

    CompromissoController(CompromissoService service, Clock relogio) {
        this.service = service;
        this.relogio = relogio;
    }

    @GetMapping
    List<CompromissoResponse> listar() {
        return service.listar().stream()
                .map(cadastrado -> CompromissoResponse.de(cadastrado, mesAtual()))
                .toList();
    }

    @GetMapping("/{id}")
    CompromissoResponse buscar(@PathVariable UUID id) {
        return CompromissoResponse.de(service.buscar(id), mesAtual());
    }

    @PostMapping
    ResponseEntity<CompromissoResponse> cadastrar(@Valid @RequestBody CompromissoRequest request) {
        var cadastrado = service.cadastrar(request.paraDominio(mesAtual()));
        return ResponseEntity.created(URI.create("/compromissos/" + cadastrado.id()))
                .body(CompromissoResponse.de(cadastrado, mesAtual()));
    }

    /** Encerra sem apagar. Repetir o pedido com o mesmo mês dá o mesmo resultado. */
    @PutMapping("/{id}/encerramento")
    CompromissoResponse encerrar(@PathVariable UUID id, @Valid @RequestBody EncerramentoRequest request) {
        return CompromissoResponse.de(service.encerrar(id, request.ultimoMesPago()), mesAtual());
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void apagar(@PathVariable UUID id) {
        service.apagar(id);
    }

    private YearMonth mesAtual() {
        return YearMonth.now(relogio);
    }
}
