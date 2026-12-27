# VoxAssist

API de orçamento por voz que responde: **"o que acontece com o meu dinheiro se eu comprar isto?"**

Você descreve uma compra, e o assistente simula os próximos meses e diz se ela cabe, se cabe usando a reserva ou se não cabe. Todo número é calculado pelo código. A IA só entende o pedido; quem calcula e responde é o código.

> **Em construção.** Já dá para cadastrar os dados, simular e confirmar compras pela API, e simular ou consultar compras escrevendo uma frase comum, com IA. O áudio ainda não está pronto.

## Como executar

Você precisa do Java 21 e do Docker aberto. O Maven é baixado pelo próprio projeto, e o PostgreSQL sobe sozinho em um container.

| | Windows | Linux e macOS |
|---|---|---|
| Testes rápidos, sem Docker | `.\mvnw.cmd test` | `./mvnw test` |
| Todos os testes | `.\mvnw.cmd verify` | `./mvnw verify` |
| Subir a aplicação | `.\mvnw.cmd spring-boot:run` | `./mvnw spring-boot:run` |

Com a aplicação no ar, abra <http://localhost:8080/swagger-ui.html> para ver e testar a API pelo navegador.

### Teste rápido

1. `PUT /situacao-financeira/renda`: `{"valor": 3000, "aporteFixo": 600}`
2. `PUT /situacao-financeira/gasto-variavel`: `{"padrao": 500, "mesesDiferentes": {"11": 900, "12": 1100}}`
3. `PUT /situacao-financeira/saldos`: `{"livre": 0, "reserva": 2000}`
4. `POST /compromissos`: `{"descricao": "Contas", "valor": 900, "inicio": "2027-01"}`
5. `POST /simulacoes`: `{"descricao": "Computador", "preco": 12000, "parcelas": 10, "precoAVista": 10990}`
6. `PUT /compras/{simulacaoId}`: use o `id` e a `compra` que a simulação devolveu. Repetir o pedido não cria outra compra.
7. `POST /comandos`: `{"frase": "E se eu comprar um tablet de 3 mil reais?"}`. Precisa da chave da IA, explicada na seção nova.

### Comando por texto com IA

O `POST /comandos` recebe uma frase comum e responde com a simulação ou a consulta de compras confirmadas. A IA é o Google Gemini.

1. Crie a chave no [Google AI Studio](https://aistudio.google.com).
2. Coloque a chave na variável de ambiente `GEMINI_API_KEY` antes de subir a aplicação, no mesmo terminal:
   - PowerShell: `$env:GEMINI_API_KEY = "sua-chave"`
   - Linux e macOS: `export GEMINI_API_KEY="sua-chave"`

Nunca coloque a chave em um arquivo do projeto.

- Sem a chave, tudo continua funcionando, menos o `/comandos`, que avisa que a IA está indisponível.
- Variável opcional: `GEMINI_MODELO` troca o modelo. O padrão é `gemini-3.5-flash-lite`.
- **Atenção:** no uso gratuito, o Google pode usar o que é enviado, e pessoas podem ler. Use só dados fictícios. O Gemini recebe só a frase e as instruções, nunca renda, saldos ou compras.

Os testes automáticos usam uma IA falsa. Para testar as frases com a IA de verdade, com a chave configurada:

```
./mvnw test -Dtest=FrasesComIaDeVerdadeTest -Dia.real=true
```

No Windows:

```
.\mvnw.cmd test "-Dtest=FrasesComIaDeVerdadeTest" "-Dia.real=true"
```

Esse teste gasta do limite de uso.

Não há login nesta versão. Por isso, a aplicação só aceita acesso do próprio computador.

## Como o projeto é feito

Cada funcionalidade começa por uma spec, que descreve o comportamento e os critérios de aceite. Os critérios viram testes.

- [Spec 004: comando por texto com IA](docs/specs/004-comando-por-texto.md)
- [Spec 003: cadastrar a situação financeira](docs/specs/003-cadastrar-situacao-financeira.md)
- [Spec 002: simular uma compra](docs/specs/002-simular-compra.md)
- [Spec 001: registrar gasto](docs/specs/001-registrar-gasto.md) (pausada)

A arquitetura é hexagonal, e testes falham se uma parte passar a depender de outra que não deveria:

| Pacote | Papel |
|---|---|
| `dominio` | As regras e os cálculos, em Java puro |
| `aplicacao` | Os casos de uso e as portas, que dizem o que eles precisam do mundo de fora |
| `adaptador.web` | Recebe e responde JSON |
| `adaptador.banco` | Guarda os dados no PostgreSQL |
| `adaptador.ia` | Entrega a frase à IA e executa a ferramenta que ela escolher. |

## Tecnologias

Java 21, Spring Boot 4.2, Spring Data JPA, PostgreSQL, Flyway, springdoc-openapi, Spring AI, Google Gemini, Docker Compose, Maven, JUnit, Testcontainers e ArchUnit.

## Origem

Projeto do desafio "Desenvolvendo sua API Inteligente com Reconhecimento de Fala e Spring Boot", do bootcamp Itaú - Java com Inteligência Artificial, da DIO. A referência é o módulo [05-spring-ai](https://github.com/digitalinnovationone/dio-spring-boot-learning-track/tree/main/05-spring-ai), apresentado pelo expert Thiago Poiani.
