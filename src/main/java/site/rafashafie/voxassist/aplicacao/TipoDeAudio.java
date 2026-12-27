package site.rafashafie.voxassist.aplicacao;

import java.util.Optional;

/** Os tipos de áudio aceitos (spec 005, R1). */
public enum TipoDeAudio {
    WAV, MP3, M4A, OGG, WEBM, FLAC;

    /** Confere o começo do arquivo, e não o nome nem o tipo declarado. Vazio se não for um dos aceitos. */
    static Optional<TipoDeAudio> de(byte[] audio) {
        throw new UnsupportedOperationException("ainda não construído");
    }
}
