/** Liga os botões às etapas da página: pronto, ouvindo, pensando, resultado e erro (spec 006, R2). */
import { confirmarCompra, enviarAudio, enviarFrase, listarCompras } from "./api.js";
import { gravar, MicrofoneIndisponivel } from "./gravador.js";
import * as resultado from "./resultado.js";

const elemento = (id) => document.getElementById(id);

const microfone = elemento("microfone");
const etapa = elemento("etapa");
const pontos = [...elemento("ondas").children];
const aviso = elemento("aviso-microfone");
const formulario = elemento("formulario");
const campo = elemento("frase");
const simular = elemento("simular");
const ouvirResposta = elemento("ouvir-resposta");
const painel = elemento("painel");
const ouvir = elemento("ouvir");
const tentar = elemento("tentar");

// Esperando a permissão do microfone ou a resposta: nenhum outro pedido entra (R2).
let ocupado = false;
let gravacao = null;
let avisouDoFim = false;
let niveis = pontos.map(() => 0);
// A frase escrita que falhou. Nulo se o pedido foi por voz, porque o áudio não é guardado (R18).
let fraseParaRepetir = null;
let simulacao = null;
// A simulação que está sendo salva ou já foi, para o segundo toque não fazer nada.
let simulacaoConfirmada = null;
let som = null;
// Os pedidos que podem trazer a lista de compras são numerados, para um atrasado não apagar o mais novo.
let pedidosDeLista = 0;
let listaMostrada = 0;

microfone.addEventListener("click", () => {
  if (ocupado) {
    return;
  }
  if (gravacao) {
    gravacao.parar();
  } else {
    comecarAOuvir();
  }
});

formulario.addEventListener("submit", (evento) => {
  evento.preventDefault();
  if (ocupado || gravacao) {
    return;
  }
  const frase = campo.value.trim();
  if (!frase) {
    campo.focus();
    return;
  }
  enviarEscrita(frase);
});

tentar.addEventListener("click", () => {
  if (ocupado || gravacao) {
    return;
  }
  if (fraseParaRepetir === null) {
    // No celular, o botão de parar fica lá em cima: o foco leva a pessoa até ele.
    microfone.focus();
    comecarAOuvir();
  } else {
    enviarEscrita(fraseParaRepetir);
  }
});

ouvir.addEventListener("click", () => {
  if (som.paused) {
    tocar();
  } else {
    som.pause();
    som.currentTime = 0;
  }
});

elemento("confirmar").addEventListener("click", async () => {
  const desta = simulacao;
  if (!desta || desta === simulacaoConfirmada) {
    return;
  }
  simulacaoConfirmada = desta;
  resultado.mostrarConfirmacao("salvando");
  try {
    await confirmarCompra(desta);
  } catch (erro) {
    if (desta === simulacao) {
      simulacaoConfirmada = null;
      resultado.mostrarConfirmacao("livre", erro);
    } else {
      // Já veio outro pedido, e o botão não é mais desta compra. A resposta pode ter se perdido
      // depois de salvar: a lista mostra o que vale, para ninguém confirmar a mesma compra de novo.
      aviso.textContent = `Não consegui saber se a compra foi confirmada: ${desta.compra.descricao}. `
        + "Confira na lista de compras confirmadas.";
      aviso.hidden = false;
      carregarCompras();
    }
    return;
  }
  if (desta === simulacao) {
    resultado.mostrarConfirmacao("confirmada");
  }
  carregarCompras();
});

carregarCompras();

async function carregarCompras() {
  const numero = ++pedidosDeLista;
  mostrarLista(numero, await listarCompras().catch(() => null));
}

function mostrarLista(numero, compras) {
  if (numero > listaMostrada) {
    listaMostrada = numero;
    resultado.mostrarCompras(compras);
  }
}

async function comecarAOuvir() {
  aviso.hidden = true;
  // Antes de gravar, para o microfone não pegar a resposta anterior.
  descartarSom();
  travar(true);
  etapa.textContent = "Abrindo o microfone…";
  try {
    gravacao = await gravar({ aoMedir: ondular, aoPassarTempo: avisarDoFim, aoTerminar: enviarGravacao });
  } catch (erro) {
    if (!(erro instanceof MicrofoneIndisponivel)) {
      throw erro;
    }
    aviso.textContent = erro.message;
    aviso.hidden = false;
    irPara("pronto", "Toque e fale");
    return;
  } finally {
    travar(false);
  }
  avisouDoFim = false;
  irPara("ouvindo", "Ouvindo. Toque para parar");
}

function enviarGravacao(audio) {
  gravacao = null;
  niveis.fill(0);
  pontos.forEach((ponto) => ponto.style.removeProperty("--nivel"));
  const comVoz = ouvirResposta.checked;
  enviar(() => enviarAudio(audio, comVoz), { comVoz });
}

function enviarEscrita(frase) {
  enviar(() => enviarFrase(frase), { frase });
}

async function enviar(pedir, { frase = null, comVoz = false }) {
  travar(true);
  aviso.hidden = true;
  descartarSom();
  simulacao = null;
  irPara("pensando", "Pensando…");
  resultado.limpar();
  resultado.mostrarPensando();
  const numero = ++pedidosDeLista;
  try {
    mostrar(await pedir(), comVoz, numero);
  } catch (erro) {
    fraseParaRepetir = frase;
    resultado.mostrarErro(erro);
    tentar.textContent = frase === null ? "Falar de novo" : "Tentar de novo";
    irPara("erro", "Não deu certo. Toque para falar");
  }
  travar(false);
  irAoPainel();
}

function mostrar(resposta, comVoz, numero) {
  resultado.mostrarResposta(resposta, comVoz);
  simulacao = resposta.simulacao;
  if (simulacao) {
    resultado.mostrarConfirmacao("livre");
  }
  if (resposta.compras) {
    mostrarLista(numero, resposta.compras);
  }
  irPara("resultado", "Pronto. Toque para falar de novo");
  if (resposta.audio) {
    guardarSom(resposta.audio);
  }
}

function irPara(nome, texto) {
  document.body.dataset.etapa = nome;
  etapa.textContent = texto;
  microfone.setAttribute("aria-label", nome === "ouvindo" ? "Parar de gravar" : "Falar");
}

/** Com aria-disabled, e não disabled, o botão não perde o foco do teclado. */
function travar(sim) {
  ocupado = sim;
  microfone.setAttribute("aria-disabled", sim);
  simular.setAttribute("aria-disabled", sim || gravacao !== null);
}

/** O leitor de tela lê #etapa: o texto muda uma vez só, e não a cada segundo. */
function avisarDoFim(restam) {
  if (restam <= 10 && !avisouDoFim) {
    avisouDoFim = true;
    etapa.textContent = `Ouvindo. Para sozinho em ${restam} s. Toque para parar`;
  }
}

/** O volume novo entra de um lado, e os antigos andam para o outro. */
function ondular(nivel) {
  niveis = [...niveis.slice(1), nivel];
  pontos.forEach((ponto, i) => ponto.style.setProperty("--nivel", niveis[i]));
}

/** Leva o foco, e a tela se preciso, até o que chegou. No celular, o painel fica abaixo do pedido. */
function irAoPainel() {
  painel.focus({ preventScroll: true });
  const { top } = painel.getBoundingClientRect();
  if (top < 0 || top > window.innerHeight / 2) {
    const semAnimacao = window.matchMedia("(prefers-reduced-motion: reduce)").matches;
    painel.scrollIntoView({ behavior: semAnimacao ? "instant" : "smooth" });
  }
}

/** Recebe o WAV em Base64 e tenta tocar. */
function guardarSom(base64) {
  const bytes = Uint8Array.from(atob(base64), (letra) => letra.charCodeAt(0));
  som = new Audio(URL.createObjectURL(new Blob([bytes], { type: "audio/wav" })));
  som.addEventListener("play", () => marcarTocando(true));
  som.addEventListener("pause", () => marcarTocando(false));
  ouvir.hidden = false;
  tocar();
}

function tocar() {
  // Se o navegador recusar o som automático, a pessoa usa o botão (R5).
  som.play().catch(() => {});
}

function descartarSom() {
  if (som) {
    som.pause();
    URL.revokeObjectURL(som.src);
    som = null;
  }
  marcarTocando(false);
  ouvir.hidden = true;
}

function marcarTocando(sim) {
  ouvir.toggleAttribute("data-tocando", sim);
  elemento("ouvir-texto").textContent = sim ? "Parar" : "Ouvir a resposta";
}
