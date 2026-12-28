# VoxAssist

API de orçamento por voz que responde: **"o que acontece com o meu dinheiro se eu comprar isto?"**

Você descreve uma compra, e o assistente simula os próximos meses e diz se ela cabe, se cabe usando a reserva ou se não cabe. Todo número é calculado pelo código. A IA só entende o pedido e, se você quiser, lê a resposta em voz alta.

Numa página com microfone, você fala ou escreve a frase, vê o resultado, ouve a resposta e confirma a compra. O cadastro dos dados é feito pela API.

![A página do VoxAssist](docs/pagina.png)

*Resultado de uma simulação, com valores fictícios.*

## O que este projeto acrescenta

A melhoria sobre o desafio é simular o efeito de uma compra nos próximos meses. Todos os números são calculados pelo código. A IA só transcreve o áudio, escolhe a ferramenta e lê a resposta em voz alta. Ela nunca calcula nem salva.

## Como executar

Você precisa do Java 21 e do Docker aberto. O Maven é baixado pelo próprio projeto, e o PostgreSQL sobe sozinho em um container.

| | Windows | Linux e macOS |
|---|---|---|
| Testes rápidos, sem Docker | `.\mvnw.cmd test` | `./mvnw test` |
| Todos os testes | `.\mvnw.cmd verify` | `./mvnw verify` |
| Testes rápidos e os da tela | `.\mvnw.cmd verify "-Dit.test=TelaIT"` | `./mvnw verify -Dit.test=TelaIT` |
| Subir a aplicação | `.\mvnw.cmd spring-boot:run` | `./mvnw spring-boot:run` |

Com a aplicação no ar, abra <http://localhost:8080> para usar a página, e <http://localhost:8080/swagger-ui.html> para ver e testar a API pelo navegador.

Os testes da tela usam o Google Chrome instalado no computador e um microfone falso. Eles não baixam outro navegador.

### Teste rápido

1. `PUT /situacao-financeira/renda`: `{"valor": 3000, "aporteFixo": 600}`
2. `PUT /situacao-financeira/gasto-variavel`: `{"padrao": 500, "mesesDiferentes": {"11": 900, "12": 1100}}`
3. `PUT /situacao-financeira/saldos`: `{"livre": 0, "reserva": 2000}`
4. `POST /compromissos`: `{"descricao": "Contas", "valor": 900, "inicio": "2027-01"}`
5. `POST /simulacoes`: `{"descricao": "Computador", "preco": 12000, "parcelas": 10, "precoAVista": 10990}`
6. `PUT /compras/{simulacaoId}`: use o `id` e a `compra` que a simulação devolveu. Repetir o pedido não cria outra compra.
7. `POST /comandos`: `{"frase": "E se eu comprar um tablet de 3 mil reais?"}`. Precisa da chave da IA, explicada abaixo.

### Configurar a IA

O `POST /comandos` recebe uma frase comum e responde com a simulação ou a consulta de compras confirmadas. A IA é o Google Gemini.

1. Crie a chave no [Google AI Studio](https://aistudio.google.com).
2. Coloque a chave na variável de ambiente `GEMINI_API_KEY` antes de subir a aplicação, no mesmo terminal:
   - PowerShell: `$env:GEMINI_API_KEY = "sua-chave"`
   - Linux e macOS: `export GEMINI_API_KEY="sua-chave"`

Nunca coloque a chave em um arquivo do projeto.

- Sem a chave, tudo continua funcionando, menos o `/comandos` e o `/comandos/audio`, que avisam que a IA está indisponível.
- Variáveis opcionais:
  - `GEMINI_MODELO` troca o modelo do comando por texto. O padrão é `gemini-3.5-flash-lite`.
  - `GEMINI_MODELO_TRANSCRICAO` troca o modelo que transcreve o áudio. O padrão é `gemini-3.5-transcribe`.
  - `GEMINI_MODELO_VOZ` troca o modelo que fala a resposta. O padrão é `gemini-3.8-flash-lite-tts`.
- **Atenção:** no uso gratuito, o Google pode usar o que é enviado, e pessoas podem ler. Use só dados fictícios.
  - No comando por texto, o Gemini recebe só a frase e as instruções.
  - No comando por voz, o Gemini recebe também o áudio e, se você pedir voz, o texto da resposta. Esse texto traz valores da simulação, quanto resta da reserva ou as compras confirmadas. Renda, compromissos e o resto do cadastro não são enviados.
- Uma gravação da sua voz é um dado pessoal. Para testar, prefira uma voz gerada por computador e valores fictícios.

### Testar o fluxo principal, pela página

1. Suba a aplicação com a chave da IA configurada.
2. Cadastre os dados do "Teste rápido" (passos 1 a 4) pelo Swagger.
3. Abra <http://localhost:8080> no Chrome, toque no microfone e permita o uso.
4. Diga "E se eu comprar um tablet de 3 mil reais?" e toque de novo para parar. A gravação também para sozinha aos 30 segundos.
5. Confira a frase entendida e o resultado, e ouça a resposta.
6. Toque em "Confirmar esta compra". Ela aparece na lista e passa a contar nas próximas simulações.

Sem microfone, escreva a frase e tecle Enter. Nada é salvo antes de você confirmar, e o áudio não fica guardado.

### Testar o mesmo fluxo pela API

1. Cadastre os dados do "Teste rápido" (passos 1 a 4).
2. Tenha um arquivo de áudio com a frase "E se eu comprar um tablet de 3 mil reais?". Aceita WAV, MP3, M4A, OGG, WebM ou FLAC, até 10 MB. O teste da voz com a IA de verdade (abaixo) cria um em `target/voz/tablet.wav`, com voz de computador.
3. Envie o áudio e peça a resposta falada, com a aplicação no ar.

   Windows (PowerShell):

   ```powershell
   curl.exe -s -F "audio=@target/voz/tablet.wav" "http://localhost:8080/comandos/audio?voz=true" -o target/resposta.json
   $resposta = Get-Content target/resposta.json -Raw -Encoding utf8 | ConvertFrom-Json
   $resposta.frase
   $resposta.texto
   [IO.File]::WriteAllBytes("$PWD/target/resposta.wav", [Convert]::FromBase64String($resposta.audio))
   Invoke-Item target/resposta.wav
   ```

   Linux e macOS (precisa do jq):

   ```bash
   curl -s -F "audio=@target/voz/tablet.wav" "http://localhost:8080/comandos/audio?voz=true" -o target/resposta.json
   jq -r '.frase, .texto' target/resposta.json
   jq -r .audio target/resposta.json | base64 --decode > target/resposta.wav
   ```

4. Veja os campos da resposta:

   | Campo | O que traz |
   |---|---|
   | `frase` | A frase transcrita, para você notar um erro. |
   | `texto` | A resposta em texto. Se só a voz falhar, termina com um aviso. |
   | `simulacao` | A simulação, igual à do `/comandos`. |
   | `compras` | As compras confirmadas, igual ao `/comandos`. |
   | `audio` | A resposta falada, em WAV, codificada em Base64. Vazio se a voz não foi pedida ou se ela falhar. |

Notas:

- Sem `voz=true`, volta só o texto, e nada é falado.
- Se só a voz falhar, o texto chega com um aviso.
- Nenhum áudio é guardado.
- Cada comando por voz gasta de dois a três pedidos do limite gratuito.
- Nada é salvo por voz.

### Testar com a IA de verdade

Os testes automáticos usam uma IA falsa. Para testar as frases com a IA de verdade, com a chave configurada:

```
./mvnw test -Dtest=FrasesComIaDeVerdadeTest -Dia.real=true
```

No Windows:

```
.\mvnw.cmd test "-Dtest=FrasesComIaDeVerdadeTest" "-Dia.real=true"
```

Para testar a voz e a transcrição:

```
./mvnw test -Dtest=VozComIaDeVerdadeTest -Dia.real=true
```

No Windows:

```
.\mvnw.cmd test "-Dtest=VozComIaDeVerdadeTest" "-Dia.real=true"
```

Este salva os áudios em `target/voz`. Os dois gastam do limite de uso.

Não há login nesta versão. Por isso, a aplicação só aceita acesso do próprio computador.

## Como o projeto é feito

Cada funcionalidade começa por uma spec, que descreve o comportamento e os critérios de aceite. Os critérios viram testes.

- [Spec 006: página com microfone](docs/specs/006-pagina-com-microfone.md)
- [Spec 005: comando por voz](docs/specs/005-comando-por-voz.md)
- [Spec 004: comando por texto com IA](docs/specs/004-comando-por-texto.md)
- [Spec 003: cadastrar a situação financeira](docs/specs/003-cadastrar-situacao-financeira.md)
- [Spec 002: simular uma compra](docs/specs/002-simular-compra.md)
- [Spec 001: registrar gasto](docs/specs/001-registrar-gasto.md) (pausada)

A arquitetura é hexagonal, e testes falham se uma parte passar a depender de outra que não deveria:

| Pacote | Papel |
|---|---|
| `dominio` | As regras e os cálculos, em Java puro |
| `aplicacao` | Os casos de uso e as portas, que dizem o que eles precisam do mundo de fora |
| `adaptador.web` | Recebe os pedidos e o áudio e responde JSON |
| `adaptador.banco` | Guarda os dados no PostgreSQL |
| `adaptador.ia` | Entrega o áudio, a frase e o texto a falar à IA e executa a ferramenta que ela escolher |

A página fica em `src/main/resources/static`. Ela só mostra o que a API devolve: não calcula valores nem carrega nada de outros sites.

## Tecnologias

Java 21, Spring Boot 4.2, Spring Data JPA, PostgreSQL, Flyway, springdoc-openapi, Spring AI, Google Gemini, Docker Compose, Maven, JUnit, Testcontainers, ArchUnit e Playwright. A página usa HTML, CSS e JavaScript puros e a fonte [Figtree](https://github.com/erikdkennedy/figtree), com [licença OFL](src/main/resources/static/fonte/OFL.txt).

## O que aprendi

**O que eu sei explicar agora e não sabia antes.** Aprendi a escrever uma spec antes do código: decidir as regras, dar exemplos com números e transformar cada exemplo em teste. Usei agentes de IA para escrever o código. O meu papel foi definir as regras, aprovar as specs e testar o resultado. Também entendi a arquitetura hexagonal: os cálculos ficam separados da web, do banco e da IA, por isso deu para criar a página sem levar nenhuma conta para ela. E entendi o Tool Calling: a IA não faz a simulação, ela só escolhe uma função do código e preenche os dados que entendeu da frase.

**O que deu errado e como descobri.** No primeiro teste de voz, ouvi um barulhinho no fim do áudio. O Gemini já mandava um WAV pronto, e o programa colocava um segundo cabeçalho nele. Em outro teste com a IA de verdade, "duas cadeiras, 360 reais no total à vista" virou R$ 360 por cadeira, o que daria R$ 720. Ajustar as instruções da IA não resolveu. Agora, com "no total à vista", o código pede para reformular a frase, sem chamar a IA.

Já com a página pronta, um tablet que devia caber apareceu como "Não cabe". A conta estava certa, e o cadastro, errado: eu tinha enviado o mesmo compromisso três vezes. As revisões também acharam o que os testes não mostravam. Em uma falha rara, por exemplo, o microfone podia ficar ligado. Para corrigir, o primeiro passo foi escrever um teste que falhava.

**Por que a IA não faz as contas.** Ela pode entender a mesma frase de formas diferentes, e com dinheiro isso não serve. A IA entende o pedido, e o código calcula em centavos inteiros. Assim, os mesmos dados dão sempre o mesmo resultado, e dá para testar. A resposta mostra o que foi entendido, e nada é salvo sem confirmação.

**O que eu faria diferente.** Pensaria melhor no problema antes da primeira spec. Comecei por um registro de gastos, percebi que ele seria pouco útil para mim e mudei para a simulação de compras. Também testaria com a IA de verdade mais cedo, porque os testes com a IA falsa passavam e não mostravam esses erros. E faria o cadastro avisar quando um compromisso parece repetido.

## Origem

Projeto do desafio "Desenvolvendo sua API Inteligente com Reconhecimento de Fala e Spring Boot", do bootcamp Itaú - Java com Inteligência Artificial, da DIO. A referência é o módulo [05-spring-ai](https://github.com/digitalinnovationone/dio-spring-boot-learning-track/tree/main/05-spring-ai), apresentado pelo expert Thiago Poiani.
