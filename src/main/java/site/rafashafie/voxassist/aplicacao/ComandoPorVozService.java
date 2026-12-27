package site.rafashafie.voxassist.aplicacao;

import org.springframework.stereotype.Service;

/** Atende um áudio: confere o arquivo, transcreve, segue o caminho do comando por texto e, se pedido, fala. */
@Service
public class ComandoPorVozService {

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
        throw new UnsupportedOperationException("ainda não construído");
    }
}
