package site.rafashafie.voxassist.adaptador.web;

import java.util.List;
import site.rafashafie.voxassist.aplicacao.RespostaPorVoz;

/**
 * O mesmo do comando por texto, com dois campos a mais (spec 005).
 *
 * @param frase a frase transcrita, para a pessoa notar um erro
 * @param audio a resposta falada, em WAV. No JSON, vira Base64. Nulo se a voz não foi pedida ou se ela falhar
 */
record ComandoPorVozResponse(
        String frase, String texto, SimulacaoResponse simulacao, List<CompraResponse> compras, byte[] audio) {

    static ComandoPorVozResponse de(RespostaPorVoz porVoz) {
        ComandoResponse comando = ComandoResponse.de(porVoz.resposta());
        return new ComandoPorVozResponse(porVoz.frase(), comando.texto(), comando.simulacao(), comando.compras(),
                porVoz.audio().orElse(null));
    }
}
