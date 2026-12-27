package site.rafashafie.voxassist.aplicacao;

/** A IA escolheu mais de uma ferramenta para a mesma frase (spec 004, R15). */
public class MaisDeUmPedidoException extends RuntimeException {

    public MaisDeUmPedidoException() {
        super("A frase tem mais de um pedido");
    }
}
