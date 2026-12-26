# VoxAssist

API de orçamento por voz que responde: **"o que acontece com o meu dinheiro se eu comprar isto?"**

Você descreve uma compra, e o assistente simula os próximos meses e diz se ela cabe, se cabe usando a reserva ou se não cabe. Todo número é calculado pelo código. A IA entende o pedido e explica o resultado.

> **Em construção.** Já existem a base do projeto e a representação de dinheiro. A simulação, a API, a IA e o áudio ainda não.

## Como executar

Você só precisa do Java 21. O Maven é baixado pelo próprio projeto.

| | Windows | Linux e macOS |
|---|---|---|
| Rodar os testes | `.\mvnw.cmd test` | `./mvnw test` |
| Subir a aplicação | `.\mvnw.cmd spring-boot:run` | `./mvnw spring-boot:run` |

Com a aplicação no ar, abra <http://localhost:8080/actuator/health>. A resposta deve ter `"status":"UP"`.

## Como o projeto é feito

Cada funcionalidade começa por uma spec, que descreve o comportamento e os critérios de aceite. Os critérios viram testes.

- [Spec 002: simular uma compra](docs/specs/002-simular-compra.md)
- [Spec 001: registrar gasto](docs/specs/001-registrar-gasto.md) (pausada)

A arquitetura é hexagonal: as regras ficam em `dominio`, em Java puro, e um teste falha se elas passarem a depender do Spring ou de qualquer biblioteca.

## Tecnologias

Java 21, Spring Boot 4.2, Maven, JUnit, AssertJ e ArchUnit.

## Origem

Projeto do desafio "Desenvolvendo sua API Inteligente com Reconhecimento de Fala e Spring Boot", do bootcamp Itaú - Java com Inteligência Artificial, da DIO. A referência é o módulo [05-spring-ai](https://github.com/digitalinnovationone/dio-spring-boot-learning-track/tree/main/05-spring-ai), apresentado pelo expert Thiago Poiani.
