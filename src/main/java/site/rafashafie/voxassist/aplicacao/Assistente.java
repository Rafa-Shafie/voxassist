package site.rafashafie.voxassist.aplicacao;

import java.util.Optional;

/** Porta de saída para a IA, que lê a frase e escolhe uma ferramenta (spec 004). */
public interface Assistente {

    /**
     * Executa a ferramenta que a IA escolher e devolve a resposta dela, sem passar pela IA de novo.
     * Erros da própria ferramenta, como um preço inválido, chegam sem mudança a quem chamou.
     *
     * @return vazio se a IA não escolheu nenhuma ferramenta; o que ela escreveu é descartado (R10)
     * @throws MaisDeUmPedidoException se a IA escolheu mais de uma; nesse caso, nenhuma é executada (R15)
     * @throws IaIndisponivelException se a IA falhar, demorar demais, atingir o limite ou estiver sem chave (R14)
     */
    Optional<RespostaDoComando> atender(String frase, Ferramentas ferramentas);
}
