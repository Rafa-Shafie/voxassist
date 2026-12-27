package site.rafashafie.voxassist.adaptador.ia;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.Random;
import java.util.function.IntToDoubleFunction;
import javax.sound.sampled.AudioFileFormat;
import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Sem internet: garante que a conferência usada com a IA de verdade percebe mesmo um áudio estragado. */
class WavDeFalaTest {

    private static final int TAXA = 24_000;
    private static final Random SORTEIO = new Random(5);

    @Test
    @DisplayName("Som com pausas e sem chiado é aceito")
    void aceitaSomLimpo() throws IOException {
        byte[] limpo = wav(som(WavDeFalaTest::tomComPausas), TAXA);

        assertThatCode(() -> WavDeFala.ler(limpo).conferir()).doesNotThrowAnyException();
    }

    @Test
    @DisplayName("WAV dentro de WAV é recusado: é o que sai se o Gemini já mandar o cabeçalho")
    void recusaCabecalhoRepetido() throws IOException {
        byte[] repetido = wav(wav(som(WavDeFalaTest::tomComPausas), TAXA), TAXA);

        recusa(repetido, "segundo cabeçalho");
    }

    @Test
    @DisplayName("Bytes trocados ou comprimidos viram ruído e são recusados")
    void recusaRuido() throws IOException {
        byte[] trocado = som(WavDeFalaTest::tomComPausas);
        for (int i = 0; i < trocado.length; i += 2) {
            byte primeiro = trocado[i];
            trocado[i] = trocado[i + 1];
            trocado[i + 1] = primeiro;
        }
        byte[] comprimido = new byte[TAXA * 4];
        SORTEIO.nextBytes(comprimido);

        recusa(wav(trocado, TAXA), "aspereza");
        recusa(wav(comprimido, TAXA), "aspereza");
    }

    @Test
    @DisplayName("Chiado de fundo por trás de um som limpo é recusado")
    void recusaChiadoDeFundo() throws IOException {
        byte[] comChiado = wav(som(i -> tomComPausas(i) + SORTEIO.nextGaussian() * 800), TAXA);

        recusa(comChiado, "ruído de fundo");
    }

    @Test
    @DisplayName("Bloco que não é som, tocado no final, é recusado")
    void recusaRuidoNoFinal() throws IOException {
        int inicioDoRuido = TAXA * 2 - TAXA * 16 / 100;
        byte[] comRuido = wav(
                som(i -> i < inicioDoRuido ? tomComPausas(i) : SORTEIO.nextInt(-10_000, 10_000)), TAXA);

        recusa(comRuido, "pedaços de ruído no final");
    }

    @Test
    @DisplayName("Outra velocidade, silêncio ou arquivo que não é WAV é recusado")
    void recusaOutroFormato() throws IOException {
        recusa(wav(som(WavDeFalaTest::tomComPausas), 16_000), "amostras por segundo");
        recusa(wav(new byte[TAXA * 4], TAXA), "aspereza");
        assertThatThrownBy(() -> WavDeFala.ler(new byte[200])).hasMessageContaining("não é um WAV");
    }

    private static void recusa(byte[] arquivo, String motivo) {
        assertThatThrownBy(() -> WavDeFala.ler(arquivo).conferir())
                .isInstanceOf(AssertionError.class)
                .hasMessageContaining(motivo);
    }

    /** Dois segundos: 300 ms de som e 200 ms de silêncio, repetidos. */
    private static double tomComPausas(int amostra) {
        return amostra % (TAXA / 2) < TAXA * 3 / 10 ? 8_000 * Math.sin(2 * Math.PI * 220 * amostra / TAXA) : 0;
    }

    private static byte[] som(IntToDoubleFunction onda) {
        ByteBuffer dados = ByteBuffer.allocate(TAXA * 4).order(ByteOrder.LITTLE_ENDIAN);
        for (int i = 0; i < TAXA * 2; i++) {
            dados.putShort((short) onda.applyAsDouble(i));
        }
        return dados.array();
    }

    private static byte[] wav(byte[] som, int taxa) throws IOException {
        AudioFormat formato = new AudioFormat(taxa, 16, 1, true, false);
        ByteArrayOutputStream saida = new ByteArrayOutputStream();
        AudioSystem.write(new AudioInputStream(new ByteArrayInputStream(som), formato, som.length / 2),
                AudioFileFormat.Type.WAVE, saida);
        return saida.toByteArray();
    }
}
