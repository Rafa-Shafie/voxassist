package site.rafashafie.voxassist.adaptador.web;

import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import site.rafashafie.voxassist.aplicacao.ComandoService;

@RestController
@RequestMapping("/comandos")
class ComandoController {

    private final ComandoService service;

    ComandoController(ComandoService service) {
        this.service = service;
    }

    record ComandoRequest(String frase) {
    }

    /** Simula uma compra ou mostra as já confirmadas, a partir de uma frase comum. Não salva nada. */
    @PostMapping
    ComandoResponse atender(@RequestBody ComandoRequest pedido) {
        return ComandoResponse.de(service.executar(pedido.frase()));
    }
}
