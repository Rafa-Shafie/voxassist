/** Escreve no formato brasileiro o que a API devolveu. Não faz contas (spec 006, R6). */

/** 2300 vira "R$ 2.300", e 359.1, "R$ 359,10". Com simbolo falso, "2.300". */
export function reais(valor, { simbolo = true } = {}) {
  throw new Error("a construir");
}

/** 9.2 vira "9,2%". */
export function porcento(valor) {
  throw new Error("a construir");
}

/** "2027-01" vira "janeiro de 2027". */
export function mesPorExtenso(mes) {
  throw new Error("a construir");
}

/** "2027-03" e "2027-11" viram "de março a novembro de 2027"; o mesmo mês, "em março de 2027". */
export function periodo(primeiro, ultimo) {
  throw new Error("a construir");
}

/** "2027-01" vira "jan". */
export function mesCurto(mes) {
  throw new Error("a construir");
}
