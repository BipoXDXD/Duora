-- V145: idiomas que a pessoa fala e fuso do navegador inscrito nos avisos.
-- Os defaults sao constantes: nenhuma linha e reescrita, as contas que ja existem ficam com portugues
-- e a versao anterior segue inserindo sem estas colunas durante o deploy. push_inscricao vem antes de
-- perfil, a mesma ordem da rodada de avisos, para a migracao nao cruzar travas com ela.
alter table push_inscricao
    add column fuso text;

comment on column push_inscricao.fuso is
    'Fuso IANA do navegador, ja conferido pelo servidor. Nulo vale America/Sao_Paulo.';

alter table perfil
    add column fala_ingles boolean not null default false,
    add column fala_portugues boolean not null default true,
    add constraint perfil_fala_algum_idioma check (fala_ingles or fala_portugues);

comment on column perfil.fala_ingles is
    'A pessoa fala ingles. Nao e o idioma do site (conta.idioma).';
comment on column perfil.fala_portugues is
    'A pessoa fala portugues. Nao e o idioma do site (conta.idioma).';
