package site.rafashafie.voxassist.aplicacao;

/** Porta de saída para a IA que transforma fala em texto (spec 005). */
public interface Transcricao {

    /**
     * Escreve, em português do Brasil, só o que foi dito (R2). Não repete o pedido sozinha (R15).
     *
     * @return vazio ou em branco se não houver fala (R3)
     * @throws IaIndisponivelException se a IA falhar, demorar demais, atingir o limite ou estiver sem chave (R14)
     */
    String transcrever(byte[] audio, TipoDeAudio tipo);
}
