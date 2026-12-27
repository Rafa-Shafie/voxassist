# Spec 002: Simular uma compra

- **Status:** aprovada pelo Rafael em 26/12/2026
- **Data:** 26/12/2026
- **Revisão:** em 27/12/2026, R11 alterada, com os critérios CA23 e CA24, e R1 atualizada pela spec 004. Depois da revisão do Codex, R23 esclarecida e R25 nova, com os critérios CA25 a CA27. Por decisão do Rafael, R26 nova, com o critério CA28

## Objetivo

Responder "o que acontece com o meu dinheiro se eu comprar isto?" antes da compra, com números calculados pelo código e sem decidir pela pessoa.

> Todos os valores deste documento são fictícios.

## Palavras usadas nesta spec

| Palavra | Significado |
|---|---|
| Compromisso | Gasto fixo mensal, com início e, se houver, fim. |
| Gasto variável | Quanto a pessoa espera gastar no mês fora dos compromissos. |
| Aporte | Valor investido todo mês. Não conta como dinheiro livre. |
| Folga | O que sobra no mês: renda − aporte − compromissos − gasto variável − compras confirmadas. |
| Saldo livre | Folga acumulada de um mês para o outro. |
| Reserva | Dinheiro já investido. Só é usado se o saldo livre não bastar. |
| Compra confirmada | Compra simulada que a pessoa disse que vai fazer, mesmo que ainda não tenha feito. |

## Dados de que a simulação precisa

Como a pessoa informa esses dados fica em outra spec. Aqui eles já existem.

| Dado | Detalhes |
|---|---|
| Renda mensal | Valor líquido. |
| Aporte mensal | Valor fixo ou percentual da renda. |
| Compromissos | Valor, mês de início e, se houver: mês de fim, reajuste anual (percentual e mês) e novo valor já anunciado (valor e mês em que passa a valer). |
| Gasto variável | Valor padrão, com valor próprio para meses diferentes, como novembro e dezembro. |
| Saldo livre e reserva | Quanto há de cada um hoje. |
| Compras confirmadas | As que já contam nos próximos meses. |

E, sobre a compra: descrição, preço (ou faixa de preço), mês e forma de pagamento.

## Regras

### Cálculo

- **R1.** Todo número da resposta vem do código. A IA só entende o pedido e escolhe a ferramenta. Quem calcula e explica o resultado é o código (spec 004, R8).
- **R2.** A simulação cobre 12 meses, ou até a última parcela, se ela vier depois.
- **R3.** Um compromisso só conta entre o início e o fim dele, incluindo os dois meses.
- **R4.** O reajuste anual vale a partir do mês indicado e se acumula de um ano para o outro.
- **R5.** O gasto variável sempre entra na conta. Mês sem valor próprio usa o padrão.
- **R6.** Compra à vista pesa no mês da compra. Parcelada, a primeira parcela cai no mês seguinte.
- **R7.** A soma das parcelas é igual ao total. Centavos que sobram da divisão vão para a primeira parcela.
- **R8.** Se faltar saldo livre no mês, a diferença sai da reserva, que não é reposta automaticamente.
- **R20.** Se um compromisso muda de preço, como uma assinatura que sobe em maio, o novo valor vale a partir do mês indicado. Se cair no mesmo mês do reajuste anual, vale o novo valor.
- **R21.** Renda eventual, como bônus, nunca é prevista. Quando recebida, soma-se ao saldo livre. O gasto extra que só existiria por causa dela também não entra no gasto variável.

### Resposta

- **R9.** O resultado é um destes três:

| Resultado | Quando |
|---|---|
| Cabe | O saldo livre cobre todos os meses. |
| Cabe usando a reserva | Falta saldo livre em algum mês, mas a reserva cobre. |
| Não cabe | Nem a reserva cobre algum mês. |

- **R10.** Ao usar a reserva, a resposta diz em quais meses, quanto sai em cada um e quanto resta.
- **R11.** Se não couber só com o saldo livre, a resposta diz o primeiro mês em que a compra à vista não tiraria da reserva nada além do que já sairia sem ela, procurando até 24 meses à frente.
- **R12.** Se algum mês já ficaria sem saldo livre mesmo sem a compra, a resposta avisa.
- **R13.** Com faixa de preço, o menor e o maior valor são simulados.
- **R14.** Com preço à vista e parcelado, a resposta mostra a diferença em reais e em percentual.
- **R22.** Se a compra usar mais do que a reserva de hoje, a resposta traz um ponto de atenção: ela só fecha se os próximos aportes acontecerem. É um aviso, não uma proibição.
- **R23.** Em compra parcelada que não cabe só no saldo livre, a resposta diz quanto seria preciso cortar por mês, do mês atual até a última parcela, para não usar a reserva nesse período. O texto deixa claro que a conta vai só até a última parcela, porque outra compra confirmada pode usar a reserva depois.
- **R15.** A resposta mostra consequências e nunca manda comprar ou não comprar.

### Compras em sequência

- **R16.** Simular não salva nada.
- **R17.** Só a compra confirmada passa a contar nas próximas simulações.
- **R18.** Confirmar a mesma simulação duas vezes gera uma única compra.
- **R24.** Cada simulação recebe um número único, e a confirmação usa esse número. O mesmo número com dados diferentes é recusado.
- **R19.** O preço precisa ser maior que zero, com no máximo duas casas decimais, e o número de parcelas, pelo menos 1.
- **R25.** Não dá para simular uma compra em um mês que já passou, nem parcelada. Confirmar é diferente: a compra parcelada simulada no mês anterior ainda pode ser confirmada, porque a primeira parcela não venceu.
- **R26.** O mês da compra pode ser até 5 anos depois do atual. Além disso, simular e confirmar são recusados, e a mensagem aponta o mês. As parcelas podem ir além desse prazo.

## Cenário dos exemplos

Hoje é janeiro de 2027. Renda de R$ 3.000, aporte de R$ 600, saldo livre zero e reserva de R$ 2.000.

- **Compromissos:** contas de R$ 900, sem fim; consultoria de R$ 300 até junho; academia de R$ 150 a partir de julho.
- **Gasto variável:** R$ 500, exceto novembro (R$ 900) e dezembro (R$ 1.100).
- **Folga resultante:** R$ 700 de janeiro a junho, R$ 850 de julho a outubro, R$ 450 em novembro e R$ 250 em dezembro.

## Critérios de aceite

Cada critério vira pelo menos um teste.

| Nº | Quando a pessoa simula | Então |
|---|---|---|
| CA1 | R$ 700 à vista em janeiro | cabe |
| CA2 | R$ 3.000 à vista em janeiro | cabe usando a reserva: saem R$ 2.300 em janeiro e restam R$ 300; sem a reserva, caberia em maio |
| CA3 | R$ 5.000 à vista em janeiro | não cabe: faltam R$ 1.700 mesmo com a reserva; sem ela, caberia em julho |
| CA4 | entre R$ 5.000 e R$ 7.000 à vista | sem a reserva, o menor preço cabe em julho e o maior, em outubro |
| CA5 | R$ 3.600 em 6 vezes, comprando em janeiro | cabe, com parcelas de R$ 600 de fevereiro a julho |
| CA6 | R$ 12.000 em 10 vezes, comprando em janeiro | cabe usando a reserva: saem R$ 3.950 no total, de março a novembro |
| CA7 | R$ 10.990 à vista ou R$ 12.000 em 10 vezes | o parcelado custa R$ 1.010 a mais, cerca de 9,2% |
| CA8 | R$ 1.200 à vista em março, sem outras compras | cabe |
| CA9 | o mesmo do CA8, depois de confirmar a compra do CA5 | cabe usando a reserva: saem R$ 300 em março; sem ela, caberia em junho |
| CA10 | o mesmo do CA8, depois de simular o CA5 sem confirmar | cabe, igual ao CA8 |
| CA11 | e confirma a mesma simulação duas vezes | existe uma única compra confirmada |
| CA12 | R$ 100,00 em 3 vezes | parcelas de R$ 33,34, R$ 33,33 e R$ 33,33 |
| CA13 | preço zero, negativo ou com três casas decimais | é recusado, e a mensagem aponta o preço |

| CA17 | o mesmo do CA6 | há ponto de atenção: saem R$ 3.950, e a reserva de hoje é de R$ 2.000 |
| CA18 | o mesmo do CA2 | há ponto de atenção: saem R$ 2.300, e a reserva de hoje é de R$ 2.000 |
| CA19 | o mesmo do CA6 | seria preciso cortar R$ 359,10 por mês para não usar a reserva |
| CA20 | R$ 12.000 em 24 vezes, comprando em janeiro | cabe, com parcelas de R$ 500, sem ponto de atenção |
| CA21 | e confirma duas simulações iguais, cada uma com seu número | existem duas compras confirmadas |
| CA22 | e confirma com o número de uma compra já confirmada, mas outro preço | é recusado, e a compra original não muda |
| CA23 | R$ 3.000 à vista em janeiro, com outra compra de R$ 1.000 já confirmada para janeiro | sem tirar mais nada da reserva, caberia em junho |
| CA24 | R$ 700 à vista em janeiro, com outra compra de R$ 5.000 já confirmada para abril | sem tirar mais nada da reserva, caberia em maio: antes disso, usaria o dinheiro separado para abril |
| CA25 | em fevereiro, uma compra de janeiro, à vista ou em 12 vezes | é recusado, e a mensagem aponta o mês |
| CA26 | R$ 3.600 em 6 vezes, em janeiro, e só confirma em fevereiro | a compra é confirmada |
| CA27 | R$ 3.000 em 3 vezes, comprando em janeiro, com outra compra de R$ 4.000 já confirmada para junho | seria preciso cortar R$ 50 por mês para não usar a reserva até a última parcela, em abril; em junho, ainda saem R$ 2.600 |
| CA28 | uma compra em janeiro de 2032 e outra em fevereiro de 2032 | a primeira é aceita; a segunda é recusada, e a mensagem aponta o mês |

Para mudanças de valor e renda eventual:

| Nº | Dado | Então |
|---|---|---|
| CA14 | compromisso de R$ 500 com reajuste de 10% todo janeiro, a partir de 2028 | R$ 500 em dezembro de 2027, R$ 550 em janeiro de 2028 e R$ 605 em janeiro de 2029 |
| CA15 | assinatura de R$ 40 que passa a custar R$ 50 em maio de 2027 | R$ 40 em abril de 2027 e R$ 50 de maio em diante |
| CA16 | cenário dos exemplos, com um bônus de R$ 2.500 já recebido em janeiro | a compra do CA2 cabe, sem usar a reserva |

## Fora desta spec

- Cadastrar renda, compromissos, gastos variáveis e reserva.
- Conversa por texto ou voz.
- Alterar ou desistir de uma compra confirmada.
- Rendimento da reserva, juros mensais do parcelamento e pesquisa de preços.
- Calcular o gasto variável de cada mês a partir do histórico de vários anos. Por enquanto, a pessoa informa os valores.
