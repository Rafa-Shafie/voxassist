package site.rafashafie.voxassist.aplicacao;

import java.util.Optional;

/**
 * A resposta de um comando por voz (spec 005).
 *
 * @param frase    a frase transcrita, vazia se não houve fala (R18)
 * @param resposta a mesma do comando por texto. Se só a voz falhar, o texto termina com um aviso (R8)
 * @param audio    a resposta falada, em WAV. Vazio se a voz não foi pedida ou se ela falhar
 */
public record RespostaPorVoz(String frase, RespostaDoComando resposta, Optional<byte[]> audio) {
}
