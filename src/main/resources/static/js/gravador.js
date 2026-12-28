/** Grava pelo microfone, só na memória (spec 006, R1, R3 e R18). */

/** A gravação para sozinha depois disso. */
export const LIMITE_EM_SEGUNDOS = 30;

/** O navegador não grava, ou a pessoa negou o microfone. A mensagem já serve para mostrar. */
export class MicrofoneIndisponivel extends Error {
}

/**
 * Começa a gravar.
 *
 * @param aoMedir recebe o volume, de 0 a 1, várias vezes por segundo
 * @param aoPassarTempo recebe os segundos que restam
 * @param aoTerminar recebe o Blob, uma vez só, no toque ou no limite de tempo
 * @returns um objeto com parar()
 * @throws MicrofoneIndisponivel
 */
export async function gravar({ aoMedir, aoPassarTempo, aoTerminar }) {
  throw new Error("a construir");
}
