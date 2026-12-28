/** Grava pelo microfone, só na memória (spec 006, R1, R3 e R18). */

/** A gravação para sozinha depois disso. */
export const LIMITE_EM_SEGUNDOS = 30;

/** O navegador não grava, ou a pessoa negou o microfone. A mensagem já serve para mostrar. */
export class MicrofoneIndisponivel extends Error {
}

const TIPO_PREFERIDO = "audio/webm;codecs=opus";
const INTERVALO_EM_MS = 80;
// A fala fica bem abaixo de 1: sem este ganho, as ondas quase não se mexem.
const GANHO_DO_VOLUME = 4;
const PODE_ESCREVER = " Você pode escrever a frase.";
const MOTIVOS = {
  NotAllowedError: "Você não permitiu o microfone. Dá para liberar no cadeado ao lado do endereço.",
  NotFoundError: "Nenhum microfone foi encontrado.",
};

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
  if (!navigator.mediaDevices || !window.MediaRecorder) {
    throw new MicrofoneIndisponivel("Este navegador não consegue gravar áudio." + PODE_ESCREVER);
  }
  let fluxo;
  let gravador;
  try {
    fluxo = await navigator.mediaDevices.getUserMedia({ audio: true });
    const opcoes = MediaRecorder.isTypeSupported(TIPO_PREFERIDO) ? { mimeType: TIPO_PREFERIDO } : {};
    gravador = new MediaRecorder(fluxo, opcoes);
    gravador.start();
  } catch (erro) {
    soltar(fluxo);
    throw new MicrofoneIndisponivel((MOTIVOS[erro.name] ?? "Não consegui usar o microfone.") + PODE_ESCREVER);
  }

  const medidor = criarMedidor(fluxo);

  const parar = () => {
    if (gravador.state === "recording") {
      gravador.stop();
    }
  };

  // Vale o tempo decorrido, e não a contagem de batidas: o navegador as atrasa numa aba escondida.
  const inicio = performance.now();
  const relogio = setInterval(() => {
    const restam = LIMITE_EM_SEGUNDOS - (performance.now() - inicio) / 1000;
    if (restam <= 0) {
      parar();
      return;
    }
    aoMedir(medidor.volume());
    aoPassarTempo(Math.ceil(restam));
  }, INTERVALO_EM_MS);

  const partes = [];
  gravador.ondataavailable = (evento) => partes.push(evento.data);
  gravador.onstop = () => {
    clearInterval(relogio);
    soltar(fluxo);
    medidor.fechar();
    // O splice esvazia a lista: o áudio não fica guardado aqui (R18).
    aoTerminar(new Blob(partes.splice(0), { type: gravador.mimeType }));
  };

  return { parar };
}

/** Desliga o microfone, para a luz dele apagar. */
function soltar(fluxo) {
  fluxo?.getTracks().forEach((trilha) => trilha.stop());
}

/** As ondas são só enfeite: se o navegador não conseguir medir, a gravação segue sem elas. */
function criarMedidor(fluxo) {
  let contexto;
  try {
    contexto = new AudioContext();
    const analisador = contexto.createAnalyser();
    contexto.createMediaStreamSource(fluxo).connect(analisador);
    const amostras = new Uint8Array(analisador.fftSize);
    return {
      volume() {
        analisador.getByteTimeDomainData(amostras);
        return volume(amostras);
      },
      fechar: () => contexto.close(),
    };
  } catch {
    contexto?.close();
    return { volume: () => 0, fechar() {} };
  }
}

/** A média quadrática (RMS) das amostras, em que 128 é o silêncio. */
function volume(amostras) {
  let soma = 0;
  for (const amostra of amostras) {
    soma += ((amostra - 128) / 128) ** 2;
  }
  return Math.min(1, Math.sqrt(soma / amostras.length) * GANHO_DO_VOLUME);
}
