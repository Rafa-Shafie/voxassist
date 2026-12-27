package site.rafashafie.voxassist.adaptador.ia;

import java.util.Locale;
import java.util.Objects;
import org.springframework.ai.audio.transcription.AudioTranscriptionPrompt;
import org.springframework.ai.audio.transcription.TranscriptionModel;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Component;
import site.rafashafie.voxassist.aplicacao.TipoDeAudio;
import site.rafashafie.voxassist.aplicacao.Transcricao;

/** Transforma fala em texto pelo Spring AI. O idioma fica nas opções do modelo, no GeminiConfig. */
@Component
class TranscricaoComGemini implements Transcricao {

    private final ObjectProvider<TranscriptionModel> modelos;

    TranscricaoComGemini(ObjectProvider<TranscriptionModel> modelos) {
        this.modelos = modelos;
    }

    @Override
    public String transcrever(byte[] audio, TipoDeAudio tipo) {
        TranscriptionModel modelo = modelos.getIfAvailable();
        if (modelo == null) {
            throw FalhaDaIa.semChave();
        }
        try {
            String transcrita = modelo.call(new AudioTranscriptionPrompt(arquivo(audio, tipo)))
                    .getResult()
                    .getOutput();
            return Objects.requireNonNullElse(transcrita, "");
        } catch (RuntimeException erro) {
            throw FalhaDaIa.comErro("na transcrição", erro);
        }
    }

    /**
     * O Spring AI informa o tipo como "audio/" mais a extensão do nome. O nome sai do tipo conferido pelo conteúdo,
     * e nunca de quem enviou (spec 005, R1).
     */
    private static Resource arquivo(byte[] audio, TipoDeAudio tipo) {
        return new ByteArrayResource(audio) {
            @Override
            public String getFilename() {
                return "audio." + tipo.name().toLowerCase(Locale.ROOT);
            }
        };
    }
}
