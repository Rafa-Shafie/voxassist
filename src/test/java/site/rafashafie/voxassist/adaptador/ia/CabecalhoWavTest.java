package site.rafashafie.voxassist.adaptador.ia;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class CabecalhoWavTest {

    private static final byte[] SOM = {1, 0, 2, 0, 3, 0, 4, 0};

    @Test
    @DisplayName("Som sem cabeçalho vira um WAV de 24 kHz, 16 bits e um canal, com o mesmo som")
    void poeOCabecalhoQueFalta() throws Exception {
        byte[] wav = CabecalhoWav.garantir(SOM);

        try (AudioInputStream audio = AudioSystem.getAudioInputStream(new ByteArrayInputStream(wav))) {
            assertThat(audio.getFormat().getSampleRate()).isEqualTo(24_000f);
            assertThat(audio.getFormat().getSampleSizeInBits()).isEqualTo(16);
            assertThat(audio.getFormat().getChannels()).isEqualTo(1);
            assertThat(audio.readAllBytes()).isEqualTo(SOM);
        }
    }

    @Test
    @DisplayName("WAV pronto, com um bloco depois do som, volta inteiro e sem outro cabeçalho")
    void naoMexeNoWavPronto() {
        byte[] assinatura = "C2PA    assinatura".getBytes(StandardCharsets.US_ASCII);
        byte[] wav = CabecalhoWav.garantir(SOM);
        byte[] pronto = Arrays.copyOf(wav, wav.length + assinatura.length);
        System.arraycopy(assinatura, 0, pronto, wav.length, assinatura.length);
        byte[] original = pronto.clone();

        assertThat(CabecalhoWav.garantir(pronto)).isEqualTo(original);
    }
}
