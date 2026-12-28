/**
 * Escreve na página o que a API devolveu, sempre como texto comum (spec 006, R21).
 * Não sabe de microfone, de rede nem de etapas: quem chama é o pagina.js.
 */

/** Esconde o início, o "pensando" e o último resultado. As compras confirmadas continuam. */
export function limpar() {
  throw new Error("a construir");
}

export function mostrarPensando() {
  throw new Error("a construir");
}

/**
 * Uma resposta que deu certo: simulação, pergunta ou consulta de compras.
 *
 * @param resposta o JSON de /comandos ou de /comandos/audio
 * @param vozPedida verdadeiro se a pessoa falou e pediu para ouvir: sem áudio, aparece o aviso (CA15)
 */
export function mostrarResposta(resposta, vozPedida) {
  throw new Error("a construir");
}

/** @param erro um ErroDaApi */
export function mostrarErro(erro) {
  throw new Error("a construir");
}

/** @param compras o JSON de GET /compras, ou nulo se não deu para carregar */
export function mostrarCompras(compras) {
  throw new Error("a construir");
}

/** @param situacao "livre", "salvando" ou "confirmada" */
export function mostrarConfirmacao(situacao, erro = null) {
  throw new Error("a construir");
}
