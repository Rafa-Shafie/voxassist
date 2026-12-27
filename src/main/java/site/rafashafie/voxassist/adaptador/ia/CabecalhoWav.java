package site.rafashafie.voxassist.adaptador.ia;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import javax.sound.sampled.AudioFileFormat;
import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;

/**
 * A voz 3.8 do Gemini já devolve um WAV, com um bloco depois do som que assina o áudio como feito por IA (C2PA).
 * Outras vozes devolvem só o som. Com um segundo cabeçalho, esse bloco tocaria como ruído no final (spec 005).
 */
final class CabecalhoWav {

    /** O som sem cabeçalho do Gemini: 24 kHz, 16 bits e um canal. */
    private static final AudioFormat SOM_DO_GEMINI = new AudioFormat(24_000, 16, 1, true, false);

    private CabecalhoWav() {
    }

    /** Se já for um WAV, devolve o arquivo inteiro, sem mexer. */
    static byte[] garantir(byte[] audio) {
        if (comeca(audio, 0, "RIFF") && comeca(audio, 8, "WAVE")) {
            return audio;
        }
        ByteArrayOutputStream wav = new ByteArrayOutputStream();
        try {
            AudioSystem.write(
                    new AudioInputStream(new ByteArrayInputStream(audio), SOM_DO_GEMINI, audio.length / 2),
                    AudioFileFormat.Type.WAVE, wav);
        } catch (IOException erro) {
            throw new UncheckedIOException(erro);
        }
        return wav.toByteArray();
    }

    private static boolean comeca(byte[] audio, int posicao, String marca) {
        byte[] esperado = marca.getBytes(StandardCharsets.US_ASCII);
        int fim = posicao + esperado.length;
        return audio.length >= fim && Arrays.equals(audio, posicao, fim, esperado, 0, esperado.length);
    }
}
