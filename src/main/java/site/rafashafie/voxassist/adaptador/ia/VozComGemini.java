package site.rafashafie.voxassist.adaptador.ia;

import org.springframework.ai.audio.tts.TextToSpeechModel;
import org.springframework.ai.audio.tts.TextToSpeechPrompt;
import org.springframework.ai.google.genai.tts.GoogleGenAiAudioSpeechOptions;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;
import site.rafashafie.voxassist.aplicacao.Voz;

/** Lê um texto em voz alta pelo Spring AI e devolve um WAV. */
@Component
class VozComGemini implements Voz {

    private final ObjectProvider<TextToSpeechModel> modelos;

    VozComGemini(ObjectProvider<TextToSpeechModel> modelos) {
        this.modelos = modelos;
    }

    @Override
    public byte[] falar(String texto) {
        TextToSpeechModel modelo = modelos.getIfAvailable();
        if (modelo == null) {
            throw FalhaDaIa.semChave();
        }
        // PCM faz o Spring AI devolver o que recebeu. Vai em cada pedido: só nas opções do modelo, ele ignora o PCM
        GoogleGenAiAudioSpeechOptions opcoes = GoogleGenAiAudioSpeechOptions.builder()
                .audioEncoding(GoogleGenAiAudioSpeechOptions.AudioEncoding.PCM)
                .build();
        byte[] audio;
        try {
            audio = modelo.call(new TextToSpeechPrompt(texto, opcoes)).getResult().getOutput();
        } catch (RuntimeException erro) {
            throw FalhaDaIa.comErro("na voz", erro);
        }
        // Sem esta conferência, um áudio vazio viraria um WAV só com o cabeçalho
        if (audio.length == 0) {
            throw FalhaDaIa.respostaQueNaoServe("A IA devolveu um áudio vazio na voz");
        }
        return CabecalhoWav.garantir(audio);
    }
}
