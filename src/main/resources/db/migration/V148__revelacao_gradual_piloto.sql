-- V148: experimento de revelacao gradual da foto no encontro e sua auditoria administrativa.
alter table configuracao_piloto
    add column revelacao_gradual_ativa boolean not null default false;

alter table acao_admin
    drop constraint if exists acao_admin_tipo_check,
    add constraint acao_admin_tipo_check check (tipo in (
        'DENUNCIA_CONFIRMADA',
        'DENUNCIA_DESCARTADA',
        'FOTO_APROVADA',
        'FOTO_RECUSADA',
        'FOTO_RECUSADA_E_BANIDA',
        'CONTA_BANIDA',
        'CONTA_REATIVADA',
        'RECURSO_MANTIDO',
        'RECURSO_REVERTIDO',
        'DENUNCIA_PUBLICA_RESOLVIDA',
        'CASO_ABERTO',
        'REPORTE_REGISTRADO',
        'MATERIAL_APAGADO',
        'MATERIAL_VISTO',
        'AVISO_LEGAL_ENVIADO',
        'CADASTRO_ALTERADO',
        'CAPACIDADE_ALTERADA',
        'REVELACAO_GRADUAL_ALTERADA'
    ));
