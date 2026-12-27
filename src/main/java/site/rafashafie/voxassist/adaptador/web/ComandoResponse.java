package site.rafashafie.voxassist.adaptador.web;

import java.util.List;
import java.util.UUID;
import site.rafashafie.voxassist.aplicacao.RespostaDoComando;

/**
 * @param texto     a resposta em português, escrita pelo código
 * @param simulacao nulo se nada foi simulado; o "id" e a "compra" servem para confirmar
 * @param compras   nulo se a pessoa não consultou as compras confirmadas
 */
record ComandoResponse(String texto, SimulacaoResponse simulacao, List<CompraResponse> compras) {

    static ComandoResponse de(RespostaDoComando resposta) {
        return new ComandoResponse(
                resposta.texto(),
                resposta.simulacao()
                        .map(feita -> SimulacaoResponse.de(
                                UUID.randomUUID(), CompraDto.de(feita.pedido()), feita.resposta()))
                        .orElse(null),
                resposta.compras()
                        .map(compras -> compras.stream().map(CompraResponse::de).toList())
                        .orElse(null));
    }
}
