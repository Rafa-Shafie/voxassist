package site.rafashafie.voxassist.adaptador.ia;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.UnsupportedAudioFileException;

/** Confere se um WAV é fala limpa. O Spring AI põe o cabeçalho sem olhar o que o Gemini devolveu (spec 005). */
final class WavDeFala {

    /** Na fala, uma amostra é parecida com a anterior. Em ruído, a medida chega perto de 2. */
    private static final double ASPEREZA_MAXIMA = 0.6;
    /** O trecho mais quieto da gravação, comparado com o mais alto. Chiado de fundo aparece aqui. */
    private static final double FUNDO_MAXIMO = 0.05;
    private static final int JANELAS_POR_SEGUNDO = 50;

    private final AudioFormat formato;
    private final short[] amostras;
    private final byte[] som;

    private WavDeFala(AudioFormat formato, byte[] som) {
        this.formato = formato;
        this.som = som;
        this.amostras = new short[som.length / 2];
        ByteBuffer.wrap(som).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer().get(amostras);
    }

    static WavDeFala ler(byte[] arquivo) {
        try (AudioInputStream audio = AudioSystem.getAudioInputStream(new ByteArrayInputStream(arquivo))) {
            return new WavDeFala(audio.getFormat(), audio.readAllBytes());
        } catch (UnsupportedAudioFileException | IOException erro) {
            throw new AssertionError("O arquivo não é um WAV válido", erro);
        }
    }

    void conferir() {
        assertThat(formato.getEncoding()).as("tipo do som").isEqualTo(AudioFormat.Encoding.PCM_SIGNED);
        assertThat(formato.getSampleRate()).as("amostras por segundo").isEqualTo(24_000f);
        assertThat(formato.getSampleSizeInBits()).as("bits por amostra").isEqualTo(16);
        assertThat(formato.getChannels()).as("canais").isEqualTo(1);
        assertThat(new String(som, 0, Math.min(4, som.length), StandardCharsets.US_ASCII))
                .as("começo do som: um segundo cabeçalho viraria chiado").isNotEqualTo("RIFF");
        assertThat(segundos()).as("duração: %s", this).isBetween(1.0, 20.0);
        assertThat(aspereza()).as("aspereza: %s", this).isLessThan(ASPEREZA_MAXIMA);
        assertThat(fundo()).as("ruído de fundo: %s", this).isLessThan(FUNDO_MAXIMO);
    }

    private double segundos() {
        return amostras.length / (double) formato.getSampleRate();
    }

    private double aspereza() {
        double diferencas = 0;
        double energia = 0;
        for (int i = 1; i < amostras.length; i++) {
            double diferenca = amostras[i] - amostras[i - 1];
            diferencas += diferenca * diferenca;
            energia += (double) amostras[i] * amostras[i];
        }
        return energia == 0 ? Double.POSITIVE_INFINITY : diferencas / energia;
    }

    private double fundo() {
        int tamanho = (int) formato.getSampleRate() / JANELAS_POR_SEGUNDO;
        double[] volumes = new double[amostras.length / tamanho];
        for (int janela = 0; janela < volumes.length; janela++) {
            double energia = 0;
            for (int i = janela * tamanho; i < (janela + 1) * tamanho; i++) {
                energia += (double) amostras[i] * amostras[i];
            }
            volumes[janela] = Math.sqrt(energia / tamanho);
        }
        Arrays.sort(volumes);
        return volumes[volumes.length / 20] / volumes[volumes.length - 1];
    }

    @Override
    public String toString() {
        return "%.1f s, aspereza %.3f, fundo %.4f, primeiros bytes %s".formatted(
                segundos(), aspereza(), fundo(), Arrays.toString(Arrays.copyOf(som, Math.min(8, som.length))));
    }
}
