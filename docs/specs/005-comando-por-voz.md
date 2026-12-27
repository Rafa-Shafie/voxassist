# Spec 005: Comando por voz

- **Status:** proposta, aguardando aprovação do Rafael
- **Data:** 27/12/2026

## Objetivo

Falar uma frase, como "e se eu comprar um tablet de 3 mil reais?", e ouvir a resposta. O que a spec 004 faz com texto continua igual: esta spec só acrescenta o áudio na entrada e na saída.

> Todos os valores deste documento são fictícios.

## Como funciona

1. A pessoa envia um arquivo de áudio.
2. A IA transcreve: transforma a fala em texto.
3. O texto segue o mesmo caminho do comando por texto (spec 004): a IA escolhe a ferramenta, e o código calcula e escreve a resposta.
4. A IA lê a resposta em voz alta, e o áudio volta junto com o texto e os números.

São três pedidos à IA: transcrever, escolher a ferramenta e falar. Em nenhum deles ela calcula ou salva algo.

## O pedido e a resposta

`POST /comandos/audio` recebe o arquivo e devolve o mesmo JSON do `/comandos`, com dois campos a mais:

| Campo | O que traz |
|---|---|
| `frase` | o que a IA ouviu, para a pessoa notar um erro |
| `texto`, `simulacao`, `compras` | iguais aos do `/comandos` |
| `audio` | a resposta falada, em WAV, codificada em Base64 (um jeito de levar um arquivo dentro do JSON). Vazio se a voz falhar |

## Regras

### Entrada

- **R1.** O áudio pode ser WAV, MP3, M4A, OGG, WebM ou FLAC, com até 10 MB. Arquivo vazio, maior ou de outro formato é recusado sem chamar a IA.
- **R2.** A transcrição é pedida em português do Brasil e só escreve o que foi dito. Ela não responde, não resume e não corrige valores.
- **R3.** Se não houver fala, nada é simulado, e a resposta pede para gravar de novo.
- **R4.** A frase transcrita passa por todas as regras da spec 004, inclusive o limite de 500 caracteres.

### Saída

- **R5.** O que a voz lê é escrito pelo código. A IA só transforma esse texto em som.
- **R6.** Se a compra usar a reserva em mais de três meses, a voz diz o total, o primeiro e o último mês, em vez de ler mês por mês. O `texto` continua completo.
- **R7.** A voz não lê endereços da API, como `PUT /compras`. Para explicar como confirmar, ela diz que as instruções estão no texto.
- **R8.** Se só a voz falhar, a resposta chega com o texto e a simulação, sem o áudio e com um aviso. A pessoa não perde o resultado.
- **R9.** Pedido recusado ou com dados faltando no cadastro responde como no `/comandos`, sem voz.

### Segurança

- **R10.** O provedor recebe o áudio, a frase, as instruções e o texto que a voz vai ler. **Isso muda a privacidade em relação à spec 004:** o texto lido traz valores da simulação, quanto resta da reserva e, na consulta, as compras confirmadas. Renda, compromissos e o resto do cadastro continuam sem ser enviados.
- **R11.** O comando por texto continua sem enviar esses valores. Só o comando por voz envia.
- **R12.** O áudio, a frase e a resposta não são gravados em disco nem no banco, e não vão para os logs.
- **R13.** O comando por voz nunca salva nada, como na spec 004.
- **R14.** Se a transcrição ou a escolha da ferramenta falhar, demorar demais, atingir o limite ou estiver sem chave, a resposta explica que a IA está indisponível. O resto da API continua funcionando.
- **R15.** Nenhum pedido à IA é repetido sozinho, para não gastar o limite.

## Critérios de aceite

Usam o cenário da spec 002, em janeiro de 2027. Cada critério vira pelo menos um teste.

| Nº | Quando a pessoa envia | Então |
|---|---|---|
| CA1 | um áudio com "E se eu comprar um tablet de 3 mil reais?" | a mesma simulação do CA1 da spec 004, com a frase ouvida e um áudio WAV |
| CA2 | um áudio com "Quero comprar uma bicicleta" | pergunta o preço, em texto e em voz, e não simula |
| CA3 | um áudio sem fala | nada é simulado, e a resposta pede para gravar de novo |
| CA4 | um arquivo vazio, de 11 MB ou em PDF | é recusado sem chamar a IA |
| CA5 | um áudio cuja transcrição tem 501 caracteres | é recusado, como no CA10 da spec 004 |
| CA6 | o mesmo do CA1, com a transcrição fora do ar ou sem chave | explica que a IA está indisponível, e a simulação comum continua funcionando |
| CA7 | o mesmo do CA1, com só a voz fora do ar | o texto e a simulação chegam, sem áudio e com um aviso |
| CA8 | o mesmo do CA1 | cada etapa chama a IA uma única vez. A transcrição recebe só o áudio e a instrução, e a voz, só o texto a ler |
| CA9 | um áudio com "Computador de 12 mil em 10 vezes" | o `texto` traz a reserva mês a mês. A voz diz que saem R$ 3.950 no total, de março a novembro |
| CA10 | um áudio com "Pode confirmar a compra do tablet" | nada é salvo, e a voz não lê o endereço da API |
| CA11 | um áudio com "Quais compras já confirmei?" | mostra e lê as compras confirmadas |
| CA12 | o mesmo do CA1, sem dados cadastrados | lista o que falta informar, sem voz |
| CA13 | o mesmo do CA1 | a frase e a resposta não aparecem nos logs, e nenhum arquivo de áudio fica no disco |

Os testes automáticos usam uma IA falsa. Um teste à parte, só quando pedido, usa a IA de verdade e precisa passar antes da entrega:

1. A própria IA fala a frase do CA1, então ninguém precisa gravar a voz.
2. Esse áudio é enviado, e a frase transcrita tem de gerar uma compra de R$ 3.000.
3. A resposta falada é transcrita de volta e tem de conter os R$ 2.300 da reserva.
4. O arquivo de áudio tem de ser um WAV válido.

## Escolha dos modelos

O provedor continua o Google Gemini, com a mesma chave. Consulta feita em 27/12/2026.

| Etapa | Modelo | Por quê |
|---|---|---|
| Transcrever | `gemini-3.5-transcribe` | é o padrão do Spring AI 2.1.1, tem uso gratuito e não tem data de desligamento anunciada |
| Falar | `gemini-3.8-flash-lite-tts` | tem uso gratuito e português. As versões de teste das vozes 2.5 Flash e 3.1 Flash serão desligadas em 30/01/2027, dias depois da entrega |

- **Transcrição mais nova:** o Google indica o `gemini-transcribe-1` como substituto. A documentação dele só mostra um tipo de acesso que o Spring AI 2.1.1 não usa. Dá para trocar depois.
- **Troca fácil:** os dois nomes ficam em variáveis de ambiente, e o áudio fica atrás de portas da arquitetura, como na spec 004.
- **Custo no plano pago, se um dia for usado:** cerca de US$ 13 por 1.000 comandos, quase tudo na voz. A conta supõe 10 segundos de pergunta, 40 de resposta e 25 tokens por segundo de áudio, com os preços de 2027. Não inclui a etapa de texto. Os preços precisam ser conferidos antes de contratar.

### Cuidado com a sua voz

No uso gratuito, o Google pode usar o que é enviado, pessoas podem revisar, e os termos pedem para não enviar dados pessoais. Uma gravação da sua voz é um dado pessoal. Para testar e demonstrar, sugiro usar uma voz gerada por computador e só valores fictícios.

### O que só dá para saber com a chave

- **Limite diário da voz:** as páginas não informam; aparece no painel do Google AI Studio. Cada comando por voz gasta um pedido de cada etapa.
- **Voz nova no Spring AI:** a documentação do Spring AI 2.1.1 ainda não cita as vozes 3.8. Ele também acrescenta sozinho o cabeçalho do WAV, e, se o Gemini já mandar um, o arquivo sai com chiado. O teste com a IA de verdade confere isso.
- **Tempo de resposta:** proponho até 20 segundos para transcrever, 20 para escolher a ferramenta e 40 para falar, com ajuste depois de medir.

Fontes: [preços](https://aistudio.google.com/docs/pricing), [limites](https://aistudio.google.com/docs/rate-limits), [voz](https://aistudio.google.com/docs/speech-generation), [transcrição](https://aistudio.google.com/docs/transcribe), [desligamentos](https://aistudio.google.com/docs/deprecations) e [termos](https://aistudio.google.com/docs/terms) do Gemini; [voz](https://docs.spring.io/spring-ai/reference/integrations/models/google-genai/speech.html) e [transcrição](https://docs.spring.io/spring-ai/reference/integrations/models/google-genai/transcription.html) no Spring AI.

## Decisões para aprovar

| Nº | Pergunta | Proposta desta spec | Alternativa |
|---|---|---|---|
| D1 | Como a resposta volta? | um JSON com texto, números e áudio juntos. Para ouvir, o README traz um comando que salva e abre o arquivo | devolver só o arquivo de áudio: toca direto no Swagger, mas sem o texto, a simulação e o número para confirmar |
| D2 | A voz lê tudo? | não: resume o uso da reserva quando passa de três meses (R6) | ler tudo, com respostas bem longas em compras parceladas |
| D3 | Os valores da resposta podem ir para o Google (R10)? | sim, só no comando por voz e só com dados fictícios | sem voz na saída, o que não atende à entrega |

## O que muda na spec 004

A R12 diz que compras confirmadas e saldos não são enviados ao provedor. Com a aprovação desta spec, ela passa a valer só para o comando por texto, e o comando por voz segue a R10 daqui.

## Fora desta spec

- Página ou aplicativo para gravar e ouvir.
- Conversa contínua e áudio em tempo real (streaming).
- Confirmar compra ou cadastrar dados por voz.
- Escolher a voz, o idioma ou a velocidade.
- JWT e RAG.
