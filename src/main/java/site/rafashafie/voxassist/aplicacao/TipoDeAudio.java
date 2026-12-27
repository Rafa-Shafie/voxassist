package site.rafashafie.voxassist.aplicacao;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Optional;

/** Os tipos de áudio aceitos (spec 005, R1). */
public enum TipoDeAudio {
    WAV, MP3, M4A, OGG, WEBM, FLAC;

    /** Os gravadores de celular usam mp42 e isom. A imagem HEIC tem outra marca e fica de fora. */
    private static final List<String> MARCAS_M4A = List.of("M4A ", "M4B ", "mp41", "mp42", "isom", "iso2");

    /** Confere o começo do arquivo, e não o nome nem o tipo declarado. Vazio se não for um dos aceitos. */
    static Optional<TipoDeAudio> de(byte[] audio) {
        // Um caractere por byte, para comparar as assinaturas sem estourar o índice num arquivo curto.
        String comeco = new String(audio, 0, Math.min(audio.length, 64), StandardCharsets.ISO_8859_1);
        if (comeco.startsWith("RIFF") && comeco.startsWith("WAVE", 8)) {
            return Optional.of(WAV);
        }
        if (comeco.startsWith("fLaC")) {
            return Optional.of(FLAC);
        }
        if (comeco.startsWith("OggS")) {
            return Optional.of(OGG);
        }
        // O Matroska começa igual ao WebM e só muda o nome do formato.
        if (comeco.startsWith("\u001A\u0045\u00DF\u00A3") && comeco.contains("webm")) {
            return Optional.of(WEBM);
        }
        if (comeco.startsWith("ID3") || ehQuadroMp3(comeco)) {
            return Optional.of(MP3);
        }
        if (comeco.startsWith("ftyp", 4) && MARCAS_M4A.stream().anyMatch(marca -> comeco.startsWith(marca, 8))) {
            return Optional.of(M4A);
        }
        return Optional.empty();
    }

    /** FF, mais 3 bits ligados e a camada 3, que é o "3" do MP3. Outra camada é AAC puro ou um texto UTF-16. */
    private static boolean ehQuadroMp3(String comeco) {
        return comeco.length() > 1 && comeco.charAt(0) == 0xFF
                && (comeco.charAt(1) & 0xE0) == 0xE0 && (comeco.charAt(1) & 0x06) == 0x02;
    }
}
