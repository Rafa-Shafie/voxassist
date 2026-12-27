package site.rafashafie.voxassist.adaptador.web;

import java.io.IOException;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import site.rafashafie.voxassist.aplicacao.ComandoPorVozService;
import site.rafashafie.voxassist.aplicacao.ComandoService;

@RestController
@RequestMapping("/comandos")
class ComandoController {

    private final ComandoService service;
    private final ComandoPorVozService porVoz;

    ComandoController(ComandoService service, ComandoPorVozService porVoz) {
        this.service = service;
        this.porVoz = porVoz;
    }

    record ComandoRequest(String frase) {
    }

    /** Simula uma compra ou mostra as já confirmadas, a partir de uma frase comum. Não salva nada. */
    @PostMapping
    ComandoResponse atender(@RequestBody ComandoRequest pedido) {
        return ComandoResponse.de(service.executar(pedido.frase()));
    }

    /** O mesmo, a partir de um áudio. Com voz=true, a resposta também vem falada. */
    @PostMapping(path = "/audio", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    ComandoPorVozResponse atenderAudio(
            @RequestParam(required = false) MultipartFile audio,
            @RequestParam(defaultValue = "false") boolean voz) throws IOException {
        // Só o conteúdo: o nome e o tipo declarados não contam (spec 005, R1)
        return ComandoPorVozResponse.de(porVoz.executar(audio == null ? null : audio.getBytes(), voz));
    }
}
