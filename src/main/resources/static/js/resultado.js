/**
 * Escreve na página o que a API devolveu, sempre como texto comum (spec 006, R21).
 * Não sabe de microfone, de rede nem de etapas: quem chama é o pagina.js.
 */

import { mesCurto, mesPorExtenso, periodo, porcento, reais } from "./formato.js";

const TITULOS = {
  CABE: "Cabe no seu saldo livre",
  CABE_USANDO_A_RESERVA: "Cabe, mas usando a reserva",
  NAO_CABE: "Não cabe",
};

const $ = (id) => document.getElementById(id);

const TEXTO_DO_BOTAO = $("confirmar").textContent;
const TEXTO_DA_NOTA = $("confirmar-nota").textContent;

/** Esconde o início, o "pensando" e o último resultado. As compras confirmadas continuam. */
export function limpar() {
  for (const id of ["inicio", "pensando", "cabecalho", "frase-entendida", "aviso-voz", "mensagem", "simulacao"]) {
    mostrar(id, false);
  }
  mostrarConfirmacao("livre");
}

export function mostrarPensando() {
  limpar();
  mostrar("pensando");
}

/**
 * Uma resposta que deu certo: simulação, pergunta ou consulta de compras.
 *
 * @param resposta o JSON de /comandos ou de /comandos/audio
 * @param vozPedida verdadeiro se a pessoa falou e pediu para ouvir: sem áudio, aparece o aviso (CA15)
 */
export function mostrarResposta(resposta, vozPedida) {
  limpar();
  mostrarFrase(resposta.frase);
  mostrar("aviso-voz", Boolean(vozPedida && resposta.frase && !resposta.audio));
  if (resposta.simulacao) {
    mostrarSimulacao(resposta.simulacao, resposta.texto);
  } else {
    mostrarMensagem({ texto: resposta.texto });
  }
}

/** @param erro um ErroDaApi */
export function mostrarErro(erro) {
  limpar();
  mostrarFrase(erro.frase);
  // A lista já diz o que falta: repetir a explicação da API só atrapalha.
  const texto = erro.falta.length > 0 ? "Para simular, falta cadastrar estes dados:" : erro.message;
  mostrarMensagem({ titulo: erro.titulo, texto, tentar: true, falta: erro.falta });
}

/** @param compras o JSON de GET /compras, ou nulo se não deu para carregar */
export function mostrarCompras(compras) {
  const temCompras = compras?.length > 0;
  escrever("compras-aviso", compras ? "Nenhuma por enquanto." : "Não consegui carregar a lista agora.");
  mostrar("compras-aviso", !temCompras);
  $("compras-lista").replaceChildren(...(compras ?? []).map(itemDeCompra));
  mostrar("compras-lista", temCompras);
}

/** @param situacao "livre", "salvando" ou "confirmada" */
export function mostrarConfirmacao(situacao, erro = null) {
  const confirmada = situacao === "confirmada";
  const botao = $("confirmar");
  botao.textContent = confirmada ? "Compra confirmada" : TEXTO_DO_BOTAO;
  // aria-disabled em vez de disabled: o botão não perde o foco do teclado.
  if (situacao === "livre") {
    botao.removeAttribute("aria-disabled");
  } else {
    botao.setAttribute("aria-disabled", "true");
  }
  botao.toggleAttribute("data-confirmada", confirmada);
  escrever("confirmar-nota", confirmada ? "Pronto. Ela já conta nas próximas simulações." : TEXTO_DA_NOTA);
  escrever("confirmar-erro", erro?.message ?? "");
  mostrar("confirmar-erro", Boolean(erro));
}

function mostrarFrase(frase) {
  if (frase) {
    escrever("frase-dita", frase);
    mostrar("frase-entendida");
    mostrar("cabecalho");
  }
}

/** Pergunta da API, consulta de compras ou erro, no lugar do resultado. */
function mostrarMensagem({ titulo = "", texto, tentar = false, falta = [] }) {
  escrever("mensagem-titulo", titulo);
  mostrar("mensagem-titulo", titulo !== "");
  escrever("mensagem-texto", texto);
  $("mensagem-falta").replaceChildren(...falta.map((item) => criar("li", item)));
  mostrar("mensagem-falta", falta.length > 0);
  mostrar("mensagem-cadastro", falta.length > 0);
  mostrar("tentar", tentar);
  mostrar("mensagem");
}

function mostrarSimulacao(simulacao, textoCompleto) {
  escrever("titulo", TITULOS[simulacao.resultado]);
  $("resumo").replaceChildren(...resumo(simulacao));
  escrever("compra-entendida", compraEntendida(simulacao.compra));
  mostrarMesesJaApertados(simulacao.mesesApertadosSemACompra);
  mostrarGrafico(simulacao);
  mostrarNumeros(simulacao);
  // Em "Não cabe" o aviso diria que a conta fecha, e ela não fecha (R10).
  mostrar("atencao", simulacao.dependeDeAportesFuturos && simulacao.resultado === "CABE_USANDO_A_RESERVA");
  escrever("texto-completo", textoCompleto);
  $("simulacao").querySelector("details").open = false;
  mostrar("simulacao");
}

/** Os pedaços da frase de resumo, com o valor em destaque. */
function resumo({ resultado, usoDaReserva, totalQueSaiDaReserva, totalQueFalta, mesesApertadosSemACompra }) {
  if (resultado === "CABE") {
    return ["Nada sai da sua reserva."];
  }
  // Os totais da API são da conta inteira: se já havia aperto antes, não são só desta compra.
  const jaApertado = mesesApertadosSemACompra.length > 0;
  const inicio = jaApertado ? "Somando esta compra ao que já estava previsto, " : "";
  if (resultado === "NAO_CABE") {
    return [`${inicio}${jaApertado ? "faltam" : "Faltam"} `, criar("strong", reais(totalQueFalta)),
      ", mesmo usando a reserva."];
  }
  const quando = periodo(usoDaReserva[0].mes, usoDaReserva.at(-1).mes);
  return [`${inicio}${jaApertado ? "saem" : "Saem"} `, criar("strong", reais(totalQueSaiDaReserva)),
    ` da sua reserva, ${quando}.`];
}

function compraEntendida({ descricao, preco, parcelas, mes }) {
  const inicio = `${descricao}, por ${reais(preco)}`;
  if (parcelas == null) {
    return `${inicio} à vista, em ${mesPorExtenso(mes)}.`;
  }
  return `${inicio} em ${parcelas} ${parcelas === 1 ? "vez" : "vezes"}, com compra em ${mesPorExtenso(mes)}.`;
}

function mostrarMesesJaApertados(meses) {
  mostrar("ja-apertado", meses.length > 0);
  const quando = new Intl.ListFormat("pt-BR").format(
    mesesSeguidos(meses).map((seguidos) => periodo(seguidos[0], seguidos.at(-1))));
  escrever("ja-apertado", `Mesmo sem esta compra, o saldo livre não bastaria ${quando}.`);
}

function mostrarGrafico({ compra, usoDaReserva }) {
  mostrar("grafico", usoDaReserva.length > 0);
  if (usoDaReserva.length === 0) {
    return;
  }
  const saidas = new Map(usoDaReserva.map((uso) => [uso.mes, uso.sai]));
  const primeiroUso = usoDaReserva[0].mes;
  const meses = mesesEntre(compra.mes < primeiroUso ? compra.mes : primeiroUso, usoDaReserva.at(-1).mes);
  const maior = Math.max(...saidas.values());
  const ano = meses[0].slice(0, 4);
  const variosAnos = !meses.at(-1).startsWith(ano);

  escrever("grafico-titulo", `Quanto sai da reserva em cada mês${variosAnos ? "" : ` de ${ano}`}, em reais`);
  $("grafico-meses").replaceChildren(...meses.map((mes, posicao) =>
    itemDoGrafico(mes, saidas.get(mes), maior, variosAnos && (posicao === 0 || mes.endsWith("-01")))));
  // Com muitos meses, ou com valores longos em vários, as colunas ficariam estreitas demais para os números
  const varios = meses.length > 6;
  const valoresLongos = Math.max(...[...saidas.values()].map((sai) => reais(sai, { simbolo: false }).length)) > 5;
  $("grafico").classList.toggle("varios", varios);
  $("grafico").classList.toggle("muitos", meses.length > 12 || varios && valoresLongos);
}

/** @param sai indefinido no mês em que nada sai da reserva */
function itemDoGrafico(mes, sai, maior, comAno) {
  const vazio = sai === undefined;
  const nome = criar("span", comAno ? `${mesCurto(mes)}/${mes.slice(2, 4)}` : mesCurto(mes), "mes");
  const barra = criar("span", "", "barra");
  // Só o tamanho do desenho: nenhum número calculado aparece na tela.
  barra.style.setProperty("--altura", vazio ? 0 : sai / maior);
  const valor = criar("span", vazio ? "–" : reais(sai, { simbolo: false }), "valor");
  for (const parte of [nome, barra, valor]) {
    parte.setAttribute("aria-hidden", "true");
  }
  const lido = criar("span", `${mesPorExtenso(mes)}: ${vazio ? "nada sai" : reais(sai)}`, "so-leitor");

  const item = criar("li", "", vazio ? "vazio" : "");
  item.append(nome, barra, valor, lido);
  return item;
}

/** A API só lista os meses em que sai algo; o gráfico mostra também os do meio. */
function mesesEntre(primeiro, ultimo) {
  const meses = [primeiro];
  while (meses.at(-1) < ultimo) {
    meses.push(mesSeguinte(meses.at(-1)));
  }
  return meses;
}

/** De janeiro, março e abril, faz dois grupos: [janeiro] e [março, abril]. */
function mesesSeguidos(meses) {
  const grupos = [];
  for (const mes of meses) {
    const ultimo = grupos.at(-1);
    if (ultimo && mesSeguinte(ultimo.at(-1)) === mes) {
      ultimo.push(mes);
    } else {
      grupos.push([mes]);
    }
  }
  return grupos;
}

function mesSeguinte(mes) {
  const [ano, numero] = mes.split("-").map(Number);
  return numero === 12 ? `${ano + 1}-01` : `${ano}-${String(numero + 1).padStart(2, "0")}`;
}

function mostrarNumeros({ compra, resultado, corteMensalNecessario, custoDeParcelar, primeiroMesSemReserva }) {
  const temCorte = corteMensalNecessario > 0;
  mostrar("corte", temCorte);
  if (temCorte) {
    escrever("corte-valor", `${reais(corteMensalNecessario)} por mês`);
  }

  const temDiferenca = custoDeParcelar != null;
  mostrar("diferenca", temDiferenca);
  if (temDiferenca) {
    const { diferenca, percentual } = custoDeParcelar;
    const sentido = diferenca > 0 ? "a mais" : "a menos";
    escrever("diferenca-valor", diferenca === 0 ? "Mesmo preço" : `${reais(Math.abs(diferenca))} ${sentido}`);
    escrever("diferenca-texto", diferenca === 0
      ? "parcelado ou à vista"
      : `por parcelar em vez de pagar à vista, ${porcento(Math.abs(percentual))}`);
  }

  const temMes = primeiroMesSemReserva != null && resultado !== "CABE";
  mostrar("primeiro-mes", temMes);
  if (temMes) {
    const extenso = mesPorExtenso(primeiroMesSemReserva);
    escrever("primeiro-mes-valor", extenso[0].toUpperCase() + extenso.slice(1));
    // A API procura o mês com o preço da compra, e não com o preço à vista informado.
    escrever("primeiro-mes-texto",
      `é o primeiro mês em que ${reais(compra.preco)} caberiam à vista sem tirar mais nada da reserva`);
  }

  mostrar("numeros", temCorte || temDiferenca || temMes);
}

function itemDeCompra({ descricao, total, pagamentos, primeiroPagamento, ultimoPagamento }) {
  const quantos = `${pagamentos} ${pagamentos === 1 ? "pagamento" : "pagamentos"}`;
  const item = criar("li");
  item.append(
    criar("strong", descricao, "compra-nome"),
    " ",
    criar("span", `${reais(total)} em ${quantos}, ${periodo(primeiroPagamento, ultimoPagamento)}`));
  return item;
}

function mostrar(id, visivel = true) {
  $(id).hidden = !visivel;
}

function escrever(id, texto) {
  $(id).textContent = texto;
}

function criar(tag, texto = "", classe = "") {
  const elemento = document.createElement(tag);
  elemento.textContent = texto;
  if (classe) {
    elemento.className = classe;
  }
  return elemento;
}
