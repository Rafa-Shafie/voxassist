/** Conversa com a API que já existe. A página só usa quatro endereços. */

/** Um pedido que não deu certo, já com uma explicação para a pessoa (spec 006, R12). */
export class ErroDaApi extends Error {
  /**
   * @param titulo uma frase curta, como "A IA está indisponível"
   * @param message o que aconteceu e o que fazer
   * @param frase a frase transcrita, se a API a devolveu (R7)
   * @param falta o que falta cadastrar, como ["renda"]; vazio nos outros erros
   */
  constructor(titulo, message, { frase = "", falta = [] } = {}) {
    super(message);
    this.titulo = titulo;
    this.frase = frase;
    this.falta = falta;
  }
}

/** POST /comandos */
export async function enviarFrase(frase) {
  throw new Error("a construir");
}

/** POST /comandos/audio?voz=... */
export async function enviarAudio(gravacao, comVoz) {
  throw new Error("a construir");
}

/** PUT /compras/{id da simulação} */
export async function confirmarCompra(simulacao) {
  throw new Error("a construir");
}

/** GET /compras */
export async function listarCompras() {
  throw new Error("a construir");
}
