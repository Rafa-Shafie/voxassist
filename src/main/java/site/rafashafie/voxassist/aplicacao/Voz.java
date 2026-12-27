package site.rafashafie.voxassist.aplicacao;

/** Porta de saída para a IA que lê um texto em voz alta (spec 005). */
public interface Voz {

    /**
     * Lê o texto, sem mudar nada (R5). Não repete o pedido sozinha (R15).
     *
     * @return um arquivo WAV
     * @throws IaIndisponivelException se a IA falhar, demorar demais, atingir o limite ou estiver sem chave (R8)
     */
    byte[] falar(String texto);
}
