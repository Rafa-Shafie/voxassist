# Spec 001: Registrar gasto

- **Status:** pausada em 26/12/2026 (tinha sido aprovada no mesmo dia)
- **Motivo da pausa:** o projeto passou a simular compras futuras em vez de registrar gastos passados. A confirmação antes de salvar, a idempotência e a validação do valor seguem nas próximas specs.
- **Data:** 26/12/2026

## Objetivo

Guardar um gasto informado pela pessoa, com os dados corretos e só depois que ela confirmar.

## Palavras usadas nesta spec

| Palavra | Significado |
|---|---|
| Rascunho | Gasto entendido pelo sistema, mas ainda não confirmado. |
| Gasto realizado | Gasto confirmado que já aconteceu. |
| Gasto previsto | Gasto confirmado com data futura. |

## Dados de um gasto

| Dado | Obrigatório? | Observação |
|---|---|---|
| Valor | sim | Em reais, com no máximo duas casas decimais. |
| Descrição | sim | De 1 a 200 caracteres. |
| Categoria | sim | Uma da lista abaixo. |
| Data do gasto | não | Dia em que o gasto aconteceu ou vai acontecer. |
| Momento do registro | automático | Preenchido pelo sistema, nunca pela pessoa. |

## Categorias

| Categoria | O que entra |
|---|---|
| Mercado | Compras de supermercado, feira, padaria |
| Alimentação | Restaurante, lanche, delivery |
| Transporte | Ônibus, metrô, aplicativo, combustível |
| Moradia | Só aluguel, condomínio, IPTU, luz, água e internet |
| Saúde | Consulta, exame, plano de saúde |
| Farmácia | Compras em farmácia |
| Educação | Mensalidade, curso, livro |
| Lazer | Passeio, cinema, assinaturas |
| Cuidados pessoais | Cabelo, higiene, academia |
| Impostos | Impostos e taxas, exceto IPTU |
| Outros | O que não couber nas anteriores |

## Regras

- **R1.** O valor precisa ser maior que zero.
- **R2.** Valor com mais de duas casas decimais é recusado, nunca arredondado.
- **R3.** A descrição não pode ser vazia nem ter só espaços.
- **R4.** Todo gasto tem exatamente uma categoria. Sem categoria clara, usa-se "Outros".
- **R5.** Sem data informada, o gasto é aceito e fica sem data. O sistema não inventa uma.
- **R6.** Data de hoje, data passada ou nenhuma data: gasto realizado.
- **R7.** Data futura: gasto previsto. Ele mantém a categoria e não entra no total gasto.
- **R8.** Nada vira gasto sem confirmação. Até lá, é um rascunho.
- **R9.** Confirmar o mesmo rascunho duas vezes gera um único gasto.
- **R10.** "Hoje" segue o fuso America/Sao_Paulo.

## Critérios de aceite

Nos exemplos, hoje é 10/01/2027. Cada critério vira pelo menos um teste.

| Nº | Dado | Quando | Então |
|---|---|---|---|
| CA1 | um rascunho de R$ 32,50, "compras", Mercado | a pessoa confirma | o gasto é salvo com exatamente R$ 32,50 |
| CA2 | o mesmo rascunho | a pessoa não confirma | nenhum gasto é salvo |
| CA3 | o mesmo rascunho | a pessoa confirma duas vezes | existe um único gasto |
| CA4 | valor de R$ 0,00 ou negativo | tenta criar o rascunho | é recusado, e a mensagem aponta o valor |
| CA5 | valor de 10,999 | tenta criar o rascunho | é recusado, sem arredondar |
| CA6 | descrição só com espaços | tenta criar o rascunho | é recusado, e a mensagem aponta a descrição |
| CA7 | nenhuma data | a pessoa confirma | é salvo sem data, como realizado, com o momento do registro |
| CA8 | data de 09/01/2027 | a pessoa confirma | é salvo com essa data, como realizado |
| CA9 | data de 15/01/2027, Farmácia | a pessoa confirma | é salvo como previsto, ainda em Farmácia |
| CA10 | nenhuma categoria clara | cria o rascunho | a categoria do rascunho é "Outros" |

## Fora desta spec

- **Conversa por texto ou voz:** se faltar o valor, o assistente pergunta em vez de desistir. Isso fica na spec do assistente. Aqui vale só que nenhum rascunho nasce sem valor.
- **Gasto previsto que se concretiza:** como ele passa a realizado.
- **Transferência, saque, investimento e pagamento de fatura do cartão:** movem dinheiro, mas não são necessariamente um gasto novo. Terão uma spec própria. Se cada compra no cartão já é registrada, registrar a fatura contaria o mesmo dinheiro duas vezes.
- **Editar, apagar, listar e somar gastos.**
