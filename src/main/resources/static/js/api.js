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
  return pedir("comandos", emJson("POST", { frase }));
}

/** POST /comandos/audio?voz=... */
export async function enviarAudio(gravacao, comVoz) {
  const formulario = new FormData();
  formulario.append("audio", gravacao);
  return pedir(`comandos/audio?voz=${comVoz}`, { method: "POST", body: formulario });
}

/** PUT /compras/{id da simulação} */
export async function confirmarCompra(simulacao) {
  return pedir(`compras/${simulacao.id}`, emJson("PUT", simulacao.compra));
}

/** GET /compras */
export async function listarCompras() {
  return pedir("compras");
}

function emJson(metodo, corpo) {
  return { method: metodo, headers: { "Content-Type": "application/json" }, body: JSON.stringify(corpo) };
}

async function pedir(endereco, opcoes) {
  let resposta;
  let corpo;
  try {
    resposta = await fetch(endereco, opcoes);
    corpo = await resposta.text();
  } catch {
    throw new ErroDaApi("Não consegui falar com o servidor", "Confira se a aplicação está no ar e tente de novo.");
  }
  const dados = lerJson(corpo);
  if (resposta.ok && dados) {
    return dados;
  }
  throw new ErroDaApi(
    tituloDe(resposta.status, dados),
    dados?.detail ?? "A aplicação não conseguiu atender e não explicou o motivo. Tente de novo.",
    { frase: dados?.frase, falta: dados?.falta },
  );
}

/** Nulo se o corpo não for JSON. */
function lerJson(corpo) {
  try {
    return JSON.parse(corpo);
  } catch {
    return null;
  }
}

function tituloDe(status, problema) {
  if (status === 409 && problema?.falta) {
    return "Falta cadastrar seus dados";
  }
  if (status === 503) {
    return "A IA está indisponível";
  }
  return [400, 413, 422].includes(status) ? "Não deu para simular" : "Algo deu errado";
}
