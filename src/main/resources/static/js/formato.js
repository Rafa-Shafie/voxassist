/** Escreve no formato brasileiro o que a API devolveu. Não faz contas (spec 006, R6). */

const MESES = ["janeiro", "fevereiro", "março", "abril", "maio", "junho",
  "julho", "agosto", "setembro", "outubro", "novembro", "dezembro"];

/** 2300 vira "R$ 2.300", e 359.1, "R$ 359,10". Com simbolo falso, "2.300". */
export function reais(valor, { simbolo = true } = {}) {
  const casas = Number.isInteger(valor) ? 0 : 2;
  const numero = new Intl.NumberFormat("pt-BR", { minimumFractionDigits: casas, maximumFractionDigits: casas })
    .format(valor);
  // Espaço que não quebra: o "R$" nunca fica sozinho no fim da linha
  return simbolo ? `R$\u00a0${numero}` : numero;
}

/** 9.2 vira "9,2%". */
export function porcento(valor) {
  return `${new Intl.NumberFormat("pt-BR").format(valor)}%`;
}

/** "2027-01" vira "janeiro de 2027". */
export function mesPorExtenso(mes) {
  return `${nomeDoMes(mes)} de ${mes.slice(0, 4)}`;
}

/** "2027-03" e "2027-11" viram "de março a novembro de 2027"; o mesmo mês, "em março de 2027". */
export function periodo(primeiro, ultimo) {
  if (primeiro === ultimo) {
    return `em ${mesPorExtenso(primeiro)}`;
  }
  const mesmoAno = primeiro.slice(0, 4) === ultimo.slice(0, 4);
  return `de ${mesmoAno ? nomeDoMes(primeiro) : mesPorExtenso(primeiro)} a ${mesPorExtenso(ultimo)}`;
}

/** "2027-01" vira "jan". */
export function mesCurto(mes) {
  return nomeDoMes(mes).slice(0, 3);
}

// Sem new Date: o fuso horário pode cair no mês anterior.
function nomeDoMes(mes) {
  return MESES[Number(mes.slice(5)) - 1];
}
