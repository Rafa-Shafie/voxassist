# Spec 006: Página com microfone

- **Status:** aprovada pelo Rafael em 27/12/2026, com a R23 acrescentada em 28/12/2026
- **Data:** 27/12/2026

## Objetivo

Abrir uma página, tocar no microfone, falar "e se eu comprar um tablet de 3 mil reais?" e ver, ouvir e confirmar o resultado sem usar o terminal nem o Swagger. A página deve ser bonita e agradável de usar, e não só funcionar.

> Todos os valores deste documento são fictícios.

## Como funciona

1. A pessoa abre `http://localhost:8080`.
2. Ela fala ou escreve a frase.
3. A página envia para os endereços que já existem: `/comandos/audio` ou `/comandos`.
4. O resultado aparece na tela e, se a pessoa quiser, é lido em voz alta.
5. Para guardar a compra, ela toca em "Confirmar esta compra".

A API não ganha regra nem campo novo.

## Regras

### Falar e escrever

- **R1.** O microfone grava com um toque e para com outro. Também para sozinho aos 30 segundos.
- **R2.** A tela mostra sempre em que etapa está: pronto, ouvindo, pensando ou resultado. Enquanto pensa, não aceita outro pedido.
- **R3.** Se o navegador não puder gravar ou a pessoa negar o microfone, a página explica isso, e escrever continua funcionando.
- **R4.** A frase escrita tem até 500 caracteres. A tecla Enter envia.
- **R5.** A opção de ouvir a resposta vale só para pedidos por voz e começa ligada. Se o navegador bloquear o som automático, a pessoa ouve pelo botão.

### Mostrar o resultado

- **R6.** A página não faz contas com dinheiro. Todo valor vem da API, e ela só escolhe onde mostrar e escreve no formato brasileiro.
- **R7.** Nos pedidos por voz, a frase entendida aparece junto do resultado e também junto do erro, se a API a devolver.
- **R8.** O título diz a consequência, sem mandar comprar ou não: "Cabe no seu saldo livre", "Cabe, mas usando a reserva" ou "Não cabe". No último caso, mostra quanto falta.
- **R9.** Quando a compra usa a reserva, um gráfico mostra quanto sai em cada mês. Os valores também aparecem escritos.
- **R10.** Corte por mês, diferença para o preço à vista, primeiro mês sem a reserva e ponto de atenção só aparecem quando a API os devolve e fazem sentido para a compra. O texto completo da API fica sempre disponível.
- **R23.** Se algum mês já ficaria apertado mesmo sem a compra, a página diz isso logo abaixo do resumo, com os meses que a API devolve. Meses seguidos aparecem juntos, como "de março a maio de 2027". Sem mês apertado, o aviso não aparece.
- **R11.** Se a API fizer uma pergunta, como "qual é o preço?", a página mostra o texto no lugar do resultado, sem botão de confirmar.
- **R12.** Pedido recusado, dados faltando no cadastro, IA indisponível e servidor fora do ar mostram uma explicação simples, e a pessoa pode tentar de novo.

### Confirmar

- **R13.** Nada é salvo sem o toque em "Confirmar esta compra". A página usa o número da simulação, então tocar duas vezes não duplica.
- **R14.** Depois de confirmar, o botão muda para "Compra confirmada", e a lista de compras confirmadas é atualizada. A lista também aparece ao abrir a página.

### Aparência e acesso

- **R15.** O visual segue a proposta clara escolhida pelo Rafael em 27/12/2026, descrita em "Visual" e na imagem [006-visual.png](006-visual.png). A imagem é uma referência de aparência: se ela divergir das regras, valem as regras.
- **R16.** Funciona do celular (390 pixels de largura) ao computador, sem rolagem para os lados.
- **R17.** Tudo pode ser usado pelo teclado e por leitor de tela, com contraste mínimo de 4,5 para 1 nos textos. As animações param se a pessoa pediu menos movimento no sistema.

### Segurança

- **R18.** O áudio fica só na memória da página e some depois do envio. Nada é guardado no navegador.
- **R19.** A página avisa que o áudio e a frase vão para o Google e pede só valores de teste.
- **R20.** A chave da IA nunca chega ao navegador.
- **R21.** Frase, descrição e texto da API são mostrados como texto comum, nunca como código da página.
- **R22.** A página não carrega nada de outros sites. A fonte fica no projeto, com a licença dela.

## Critérios de aceite

Usam o cenário da spec 002, em janeiro de 2027.

| Nº | Quando | Então |
|---|---|---|
| CA1 | a pessoa fala a frase do tablet de R$ 3.000 | vê a frase, "Cabe, mas usando a reserva", R$ 2.300 em janeiro e maio de 2027 como primeiro mês sem a reserva |
| CA2 | escreve a mesma frase e tecla Enter | vê o mesmo resultado, sem botão de ouvir |
| CA3 | simula o computador de R$ 12.000 em 10 vezes, ou R$ 10.990 à vista | vê R$ 3.950, o gráfico de março a novembro, o corte de R$ 359,10, R$ 1.010 a mais e o ponto de atenção |
| CA4 | simula uma compra de R$ 5.000 à vista | vê "Não cabe" e que faltam R$ 1.700 |
| CA5 | simula o tablet de R$ 3.600 em 6 vezes | vê "Cabe no seu saldo livre", sem gráfico nem ponto de atenção |
| CA6 | escreve "Quero comprar uma bicicleta" | vê a pergunta do preço, sem botão de confirmar |
| CA7 | nega o microfone | vê a explicação e consegue escrever |
| CA8 | grava por 30 segundos | a gravação para e é enviada |
| CA9 | toca duas vezes em confirmar | há uma compra só na lista |
| CA10 | faz um pedido com a IA fora do ar | vê a explicação e pode tentar de novo |
| CA11 | faz um pedido sem dados cadastrados | vê o que falta cadastrar |
| CA12 | a descrição da compra contém `<b>teste</b>` | esses caracteres aparecem escritos, sem virar negrito |
| CA13 | abre a página em 390 pixels de largura | nada fica cortado nem rola para os lados |
| CA14 | usa só o teclado | consegue escrever, simular e confirmar |
| CA15 | a voz falha, mas o resultado chega | vê o resultado e o aviso, sem botão de ouvir |
| CA16 | abre a página | nenhum pedido sai para outro site |
| CA17 | confirma o tablet de R$ 3.000 e simula uma TV de R$ 3.600 em 6 vezes | vê que, mesmo sem a TV, o saldo livre não bastaria em janeiro de 2027 |

Os testes da tela usam respostas de IA falsas. Antes da entrega, o Rafael também faz à mão um pedido por voz com a IA de verdade, no Chrome.

## Visual

- **Disposição:** duas áreas lado a lado. À esquerda, com 40% da largura, o pedido; à direita, o resultado. No celular, o pedido fica em cima e o resultado embaixo.
- **Microfone:** é o maior elemento, um círculo de 168 pixels. Enquanto ouve, um anel pulsa em volta e uma linha de pontos vira ondas.
- **Resultado, de cima para baixo:** frase entendida e botão de ouvir, título, resumo, meses já apertados, gráfico, três números, ponto de atenção, confirmar e compras confirmadas.
- **Letra:** Figtree, com licença OFL. Texto de 16 pixels ou mais; rótulos e avisos, 14 ou mais.
- **Botões:** altura mínima de 44 pixels.

| Onde | Cor |
|---|---|
| Fundo do pedido | `#cfe3ff` |
| Fundo do resultado | `#ffffff` |
| Texto principal | `#10204a` |
| Texto secundário | `#3b4a73` |
| Microfone e botão principal | `#1f4be0` |
| Barras da reserva | `#f0694c` |
| Barras vazias | `#d5ddee` |
| Fundo e texto do ponto de atenção | `#ffe1d8` e `#5a1a0b` |

## Decisões

O Rafael aprovou as três propostas em 27/12/2026.

| Nº | Pergunta | Decisão | Alternativa descartada |
|---|---|---|---|
| D1 | Com que tecnologia? | HTML, CSS e JavaScript puros, servidos pelo próprio Spring Boot. É uma tela só, e quem avaliar roda tudo com um comando | React: mais comum em projetos grandes, mas traz outro programa para instalar e montar |
| D2 | Como testar a tela? | Playwright para Java, que abre um navegador de verdade. Roda à parte dos testes rápidos | testar à mão com uma lista: um erro pode voltar sem ninguém ver |
| D3 | A página cadastra renda e compromissos? | não. Ela mostra o que falta e leva ao Swagger | criar também a tela de cadastro, que é quase outra spec |

## Fora desta spec

- Cadastro da situação financeira pela tela.
- Login e acesso por outro aparelho: a aplicação continua atendendo só o próprio computador.
- Confirmar compra por voz.
- Tema escuro.
