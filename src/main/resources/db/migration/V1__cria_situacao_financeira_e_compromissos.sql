-- Dinheiro é guardado em centavos. Meses são guardados como o dia 1º.

create table situacao_financeira (
    id                              smallint primary key check (id = 1),
    renda_centavos                  bigint check (renda_centavos >= 0),
    aporte_fixo_centavos            bigint check (aporte_fixo_centavos >= 0),
    aporte_percentual               numeric(5, 2) check (aporte_percentual between 0 and 100),
    gasto_variavel_padrao_centavos  bigint check (gasto_variavel_padrao_centavos >= 0),
    saldo_livre_centavos            bigint check (saldo_livre_centavos >= 0),
    reserva_centavos                bigint check (reserva_centavos >= 0),
    saldos_informados_em            date
);

create table gasto_variavel_mes (
    situacao_id     smallint not null references situacao_financeira (id) on delete cascade,
    mes             integer  not null check (mes between 1 and 12),
    valor_centavos  bigint   not null check (valor_centavos >= 0),
    primary key (situacao_id, mes)
);

create table compromisso (
    id                   uuid primary key,
    descricao            varchar(200) not null,
    valor_centavos       bigint       not null check (valor_centavos > 0),
    valor_desde          date         not null,
    inicio               date         not null,
    fim_previsto         date check (fim_previsto >= inicio),
    fim_real             date check (fim_real >= inicio),
    reajuste_percentual  numeric(5, 2),
    reajuste_mes         integer check (reajuste_mes between 1 and 12),
    check ((reajuste_percentual is null) = (reajuste_mes is null))
);

create table compromisso_novo_valor (
    compromisso_id  uuid   not null references compromisso (id) on delete cascade,
    a_partir_de     date   not null,
    valor_centavos  bigint not null check (valor_centavos > 0),
    primary key (compromisso_id, a_partir_de)
);
