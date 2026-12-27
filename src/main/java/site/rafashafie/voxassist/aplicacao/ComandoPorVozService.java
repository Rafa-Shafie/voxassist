package site.rafashafie.voxassist.aplicacao;

import java.util.Optional;
import org.springframework.stereotype.Service;
import site.rafashafie.voxassist.dominio.RegraVioladaException;

/** Atende um áudio: confere o arquivo, transcreve, segue o caminho do comando por texto e, se pedido, fala. */
@Service
public class ComandoPorVozService {

    private static final int MEGAS_DO_AUDIO = 10;

    private final Transcricao transcricao;
    private final ComandoService comandos;
    private final Voz voz;

    public ComandoPorVozService(Transcricao transcricao, ComandoService comandos, Voz voz) {
        this.transcricao = transcricao;
        this.comandos = comandos;
        this.voz = voz;
    }

    /**
     * @param audio nulo conta como vazio
     * @throws ErroDepoisDeTranscreverException se o pedido for recusado, faltarem dados ou a IA falhar depois de
     *                                          transcrever. Antes disso, os erros chegam sem mudança
     */
    public RespostaPorVoz executar(byte[] audio, boolean comVoz) {
        TipoDeAudio tipo = conferir(audio);
        String frase = transcricao.transcrever(audio, tipo);
        if (frase.isBlank()) {
            // Sem fala não há o que ler de volta, e a voz gastaria mais um pedido.
            RespostaDoComando pedeDeNovo = RespostaDoComando.soTexto(TextosDoComando.deAudioSemFala());
            return new RespostaPorVoz("", pedeDeNovo, Optional.empty());
        }
        RespostaDoComando resposta = atender(frase);
        if (!comVoz) {
            return new RespostaPorVoz(frase, resposta, Optional.empty());
        }
        try {
            return new RespostaPorVoz(frase, resposta, Optional.of(voz.falar(resposta.fala())));
        } catch (IaIndisponivelException erro) {
            // A pessoa não perde o resultado só porque a voz falhou (R8).
            return new RespostaPorVoz(
                    frase, resposta.comAviso(TextosDoComando.daVozIndisponivel()), Optional.empty());
        }
    }

    /** Recusa antes de gastar um pedido à IA (R1). */
    private static TipoDeAudio conferir(byte[] audio) {
        if (audio == null || audio.length == 0) {
            throw new RegraVioladaException("audio", "O áudio está vazio");
        }
        if (audio.length > MEGAS_DO_AUDIO * 1024 * 1024) {
            throw new RegraVioladaException("audio", "O áudio deve ter até " + MEGAS_DO_AUDIO + " MB");
        }
        return TipoDeAudio.de(audio).orElseThrow(() -> new RegraVioladaException(
                "audio", "O áudio deve ser WAV, MP3, M4A, OGG, WebM ou FLAC"));
    }

    /** Daqui em diante, o erro leva a frase, para a pessoa conferir a transcrição (R18). */
    private RespostaDoComando atender(String frase) {
        try {
            return comandos.executar(frase);
        } catch (RegraVioladaException | SituacaoIncompletaException | IaIndisponivelException erro) {
            throw new ErroDepoisDeTranscreverException(frase, erro);
        }
    }
}
