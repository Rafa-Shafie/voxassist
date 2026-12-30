# VoxAssist

API de orçamento que simula o efeito de uma compra nos próximos meses. Java 21, Spring Boot 4.2 e PostgreSQL. As specs ficam em `docs/specs`.

## Papéis

| Papel | Quem | O que faz |
|---|---|---|
| Dono da spec | o dono do projeto | diz os comportamentos que quer, completa o que faltou, aprova ou desaprova antes do código e dá o ok final |
| Orquestrador | a sessão principal | escreve a spec a partir disso, aponta o que não foi dito e sugere melhorias com o motivo; depois do ok, escreve o contrato (interfaces e tipos comuns), divide, integra na `main`, roda todos os testes e pede o ok |
| Testador | `testador` | escreve os testes de cada critério antes do código, depois do contrato em commit |
| Desenvolvedor | `desenvolvedor` | constrói um pacote até os testes passarem, sem alterá-los |
| Ajudante | `ajudante` | tarefas simples, sem regra de negócio |
| Revisor | `revisor` | confere a entrega integrada contra a spec, só lendo; recebe a spec, um arquivo com o diff e a saída dos testes |
| Segundo revisor | Codex, fora desta sessão | confere a mesma entrega depois do `revisor` e antes do ok final |

## Delegar para agentes

- Antes de delegar, mostre a divisão numa tabela: tarefa, agente, arquivos e motivo.
- Dois agentes nunca alteram o mesmo arquivo ao mesmo tempo.
- Se a tarefa for pequena demais para dividir, o orquestrador faz e diz por quê.

## Como codar

- **Pense antes:** diga o que está supondo. Se o pedido tiver duas leituras, mostre as duas e pergunte. Um subagente para e avisa o orquestrador.
- **O mínimo que resolve:** nada além da spec. Sem abstração para um uso só, sem opção que ninguém pediu e sem tratar erro que não pode acontecer. Se houver um jeito mais simples, diga.
- **Mexa só no necessário:** cada linha alterada vem do pedido. Não reformate nem melhore o código vizinho. Se achar outro problema, avise sem corrigir. Remova só o que a sua mudança deixou sem uso.
- **Objetivo que dá para conferir:** antes de começar, diga qual teste prova que terminou. Para corrigir um erro, primeiro escreva o teste que falha.

## Arquitetura

Hexagonal, conferida pelo `ArquiteturaTest`:

- `dominio`: regras e cálculos, em Java puro.
- `aplicacao`: casos de uso e portas. Não conhece os adaptadores.
- `adaptador.*`: web e banco. Um não conhece o outro.

## Testes

| | Windows | Git Bash, Linux e macOS |
|---|---|---|
| Rápidos, sem Docker | `.\mvnw.cmd test` | `./mvnw test` |
| Uma classe | `.\mvnw.cmd test -Dtest=PlanejamentoTest` | `./mvnw test -Dtest=PlanejamentoTest` |
| Todos, com Docker (só o orquestrador) | `.\mvnw.cmd verify` | `./mvnw verify` |

## Regras permanentes

- Nenhum código de funcionalidade antes de a spec ser aprovada. Regra nova ou alterada entra primeiro na spec.
- Cada critério de aceite vira pelo menos um teste, escrito antes do código e visto falhando. Integração com banco ou API externa tem teste de integração; todo bug vira teste de regressão. Nunca enfraqueça, apague ou pule um teste para ele passar.
- A IA nunca calcula nem salva. Todo número vem do código.
- Dinheiro usa `Dinheiro`, em centavos inteiros. Nunca `double` nem `float`.
- Repetir um pedido não pode duplicar dado.
- O repositório é público: só dados fictícios, e nenhuma chave, segredo ou dado pessoal em código, teste, log ou commit.
- Commits em português, no formato `tipo: resumo`, direto na `main` e sem pull request. Agentes fazem commit só na própria branch.
- `git push` só com autorização a cada vez.
- Código, documentos e respostas em português simples, explicando as decisões.
