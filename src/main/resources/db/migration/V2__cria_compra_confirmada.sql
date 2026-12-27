-- O id é o número da simulação confirmada. A chave primária impede a mesma compra duas vezes.
create table compra_confirmada (
    id                  uuid primary key,
    descricao           varchar(200) not null,
    total_centavos      bigint       not null check (total_centavos > 0),
    primeiro_pagamento  date         not null,
    pagamentos          integer      not null check (pagamentos >= 1),
    confirmada_em       timestamptz  not null
);
