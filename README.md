# VoxAssist

API de orçamento por voz que responde: **"o que acontece com o meu dinheiro se eu comprar isto?"**

Você descreve uma compra, e o assistente simula os próximos meses e diz se ela cabe, se cabe usando a reserva ou se não cabe. Todo número é calculado pelo código. A IA entende o pedido e explica o resultado.

> **Em construção.** Já dá para cadastrar os dados, simular e confirmar compras pela API. A IA e o áudio ainda não estão prontos.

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

Não há login nesta versão. Por isso, a aplicação só aceita acesso do próprio computador.

## Como o projeto é feito

Cada funcionalidade começa por uma spec, que descreve o comportamento e os critérios de aceite. Os critérios viram testes.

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

## Tecnologias

Java 21, Spring Boot 4.2, Spring Data JPA, PostgreSQL, Flyway, springdoc-openapi, Docker Compose, Maven, JUnit, Testcontainers e ArchUnit.

## Origem

Projeto do desafio "Desenvolvendo sua API Inteligente com Reconhecimento de Fala e Spring Boot", do bootcamp Itaú - Java com Inteligência Artificial, da DIO. A referência é o módulo [05-spring-ai](https://github.com/digitalinnovationone/dio-spring-boot-learning-track/tree/main/05-spring-ai), apresentado pelo expert Thiago Poiani.
