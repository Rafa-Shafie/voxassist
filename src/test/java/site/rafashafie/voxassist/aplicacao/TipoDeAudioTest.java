package site.rafashafie.voxassist.aplicacao;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.core.io.ClassPathResource;

/** O começo de cada arquivo, com um caractere por byte (spec 005, R1). */
class TipoDeAudioTest {

    @ParameterizedTest
    // Sem aparar: o JUnit cortaria os bytes zero e os espaços, que fazem parte do arquivo.
    @CsvSource(delimiter = '|', ignoreLeadingAndTrailingWhitespace = false, value = {
            "WAV|RIFF$\u0000\u0000\u0000WAVEfmt ",
            "FLAC|fLaC\u0000\u0000\u0000\"",
            "OGG|OggS\u0000\u0002",
            "WEBM|\u001AEß£B\u0082\u0084webm",
            "MP3|ID3\u0004\u0000",
            "MP3|ÿû\u0090d",
            "MP3|ÿó\u0084Ä",
            "M4A|\u0000\u0000\u0000 ftypM4A ",
            "M4A|\u0000\u0000\u0000 ftypM4B ",
            "M4A|\u0000\u0000\u0000\u0018ftypmp41",
            "M4A|\u0000\u0000\u0000\u0018ftypmp42",
            "M4A|\u0000\u0000\u0000\u001Cftypisom",
            "M4A|\u0000\u0000\u0000\u001Cftypiso2"
    })
    @DisplayName("CA4: reconhece os seis tipos pelo conteúdo")
    void reconheceOsAceitos(TipoDeAudio esperado, String comeco) {
        assertThat(TipoDeAudio.de(bytes(comeco))).contains(esperado);
    }

    @ParameterizedTest
    @ValueSource(strings = {
            // PDF, mesmo que se chame .wav
            "%PDF-1.7\n1 0 obj",
            // AAC puro, com e sem verificação de erro
            "ÿñP\u0080",
            "ÿùP\u0080",
            // Imagem HEIC
            "\u0000\u0000\u0000\u0018ftypheic",
            // Matroska, que não é WebM
            "\u001AEß£B\u0082\u0088matroska",
            // RIFF que não é WAV, como um vídeo AVI
            "RIFF$\u0000\u0000\u0000AVI LIST",
            // Imagem JPEG, que também começa com FF
            "ÿØÿà",
            // Texto UTF-16, que começa com FF FE
            "ÿþo\u0000i\u0000",
            // Só a palavra, sem a assinatura do formato
            "texto sobre webm"
    })
    @DisplayName("CA4: recusa o que não é um dos aceitos")
    void recusaOsOutros(String comeco) {
        assertThat(TipoDeAudio.de(bytes(comeco))).isEmpty();
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "", "R", "RIFF", "RIFF$\u0000\u0000\u0000WAV", "fLa", "Ogg", "\u001AEß", "\u001AEß£", "ID", "ÿ",
            "\u0000\u0000\u0000 ftyp", "\u0000\u0000\u0000 ftypM4A"
    })
    @DisplayName("CA4: arquivo curto demais é recusado, sem estourar o índice")
    void arquivoCurto(String comeco) {
        assertThat(TipoDeAudio.de(bytes(comeco))).isEmpty();
    }

    @Test
    @DisplayName("CA4: a palavra webm só vale se couber nos primeiros 64 bytes")
    void webmNoComeco() {
        String assinatura = "\u001AEß£";

        assertThat(TipoDeAudio.de(bytes(assinatura + "x".repeat(56) + "webm"))).contains(TipoDeAudio.WEBM);
        assertThat(TipoDeAudio.de(bytes(assinatura + "x".repeat(57) + "webm"))).isEmpty();
    }

    @Test
    @DisplayName("CA1 e R1: reconhece um WebM com som Opus, gravado pelo Chrome")
    void webmDoNavegador() throws IOException {
        byte[] webm = new ClassPathResource("voz/tablet.webm").getContentAsByteArray();

        assertThat(new String(webm, StandardCharsets.ISO_8859_1)).contains("A_OPUS").doesNotContain("V_VP");
        assertThat(TipoDeAudio.de(webm)).contains(TipoDeAudio.WEBM);
    }

    private static byte[] bytes(String comeco) {
        return comeco.getBytes(StandardCharsets.ISO_8859_1);
    }
}
