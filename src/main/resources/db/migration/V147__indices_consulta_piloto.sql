-- V147: indices para consultas diarias do piloto comprovados por EXPLAIN em PostgreSQL 18.
-- As tabelas metrica_diaria (V142) e feedback_encontro (V141) ja sao integralmente cobertas pelos indices existentes.

create index if not exists denuncia_criada_em_idx
    on denuncia (criada_em)
    include (motivo, denunciante, denunciado);

create index if not exists denuncia_resolvida_piloto_idx
    on denuncia (resolvida_em)
    include (motivo, origem, criada_em, denunciante, denunciado)
    where situacao <> 'PENDENTE' and resolvida_em is not null;

create index if not exists conta_ativada_em_idx
    on conta (ativada_em)
    include (id)
    where ativada_em is not null;
