# Spec 003: Cadastrar a situação financeira

- **Status:** proposta (aprovada quando o Rafael integrar o pull request)
- **Data:** 26/12/2026

## Objetivo

Guardar os dados de que a simulação precisa e mantê-los corretos com o tempo, sem perder o histórico.

> Todos os valores deste documento são fictícios.

## Regras

### Renda, aporte, gasto variável e saldos

- **R1.** A pessoa informa renda, aporte (fixo ou percentual), gasto variável (padrão e meses diferentes), saldo livre e reserva.
- **R2.** Informar de novo substitui o valor atual.
- **R3.** Nenhum desses valores pode ser negativo, e o aporte não pode ser maior que a renda.
- **R4.** O sistema guarda quando os saldos foram informados. Se foi em um mês anterior, a simulação avisa que eles podem estar desatualizados.
- **R5.** Sem renda, gasto variável ou saldos, não há simulação: a resposta diz o que falta.

### Compromissos

- **R6.** Um compromisso tem descrição, valor, início e, se houver, fim previsto, reajuste anual e novos valores já anunciados.
- **R7.** Se ele já está em andamento, a pessoa informa o valor atual. Reajustes que já aconteceram não são aplicados de novo.
- **R8.** Compromisso não é apagado quando termina: é encerrado, com o último mês pago.
- **R9.** O fim previsto e o fim real ficam guardados. Se houver fim real, ele é o que vale.
- **R10.** O fim real pode ser antes ou depois do previsto, mas nunca antes do início.
- **R11.** Encerrar não muda os meses anteriores. Os seguintes ficam livres e entram na folga.
- **R12.** Apagar só serve para corrigir um cadastro feito por engano.

## Critérios de aceite

Nos exemplos, hoje é janeiro de 2027.

| Nº | Dado | Quando | Então |
|---|---|---|---|
| CA1 | nenhum dado cadastrado | a pessoa simula uma compra | a resposta lista o que falta informar |
| CA2 | renda de R$ 3.000 | informa renda de R$ 3.500 | a renda passa a ser R$ 3.500 |
| CA3 | renda de R$ 3.000 | informa aporte de R$ 3.200 | é recusado, e a mensagem aponta o aporte |
| CA4 | saldos informados em janeiro | simula em março | a simulação responde e avisa que os saldos são de janeiro |
| CA5 | assinatura de R$ 50 com fim previsto em dezembro de 2027 | encerra com último pagamento em abril | conta até abril, e a folga aumenta R$ 50 por mês a partir de maio |
| CA6 | o mesmo do CA5 | consulta a assinatura | aparecem o fim previsto (dezembro) e o real (abril) |
| CA7 | assinatura sem fim previsto | encerra com último pagamento em abril | conta até abril |
| CA8 | curso com fim previsto em junho | encerra com último pagamento em agosto | conta até agosto |
| CA9 | compromisso que começa em março | tenta encerrar em fevereiro | é recusado, e a mensagem aponta a data |
| CA10 | curso iniciado em 2025, com reajuste todo janeiro e valor atual de R$ 500 | consulta o valor de janeiro de 2027 | é R$ 500, sem reaplicar reajustes antigos |

## Fora desta spec

- **Mais de uma pessoa e login.** Nesta versão, a aplicação guarda os dados de uma só pessoa e roda apenas no computador dela.
- Confirmar uma compra (spec 002, R17 e R18) e desistir dela.
- Cadastrar por voz.
