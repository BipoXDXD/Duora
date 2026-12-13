-- V146: casos automaticos de abuso infantil abertos por correspondencia de hash CSAM.
alter table caso_abuso_infantil alter column criado_por drop not null;

alter table caso_abuso_infantil drop constraint if exists caso_abuso_infantil_origem_check;
alter table caso_abuso_infantil
    add constraint caso_abuso_infantil_origem_check
        check (origem in ('CLOUDFLARE', 'ADMIN', 'DENUNCIA', 'HASH_CSAM'));

alter table caso_abuso_infantil
    add column classificacao text check (char_length(classificacao) between 1 and 60);

alter table caso_abuso_infantil
    add constraint caso_abuso_infantil_origem_integridade_check
        check (
            (origem = 'HASH_CSAM'
                and criado_por is null
                and conta_suspeita is not null
                and classificacao is not null)
            or (origem <> 'HASH_CSAM' and criado_por is not null)
        );
