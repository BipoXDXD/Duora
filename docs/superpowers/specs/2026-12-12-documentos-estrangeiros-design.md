# Etapa 2 — Documentos de Identidade Estrangeiros (Design)

- **Data:** 2026-12-12
- **Branch / PR:** `documentos-estrangeiros` (a partir de `main` `68d4be79c`)
- **Escopo:** ampliar a verificação documental na faixa de dúvida (D-B) para documentos de identidade estrangeiros mantendo 100% AWS (`Textract AnalyzeID` + `AnalyzeDocument` fallback + `Rekognition CompareFaces`), sem dados extras persistidos e com LGPD/UX bilíngue (PT/EN).

## 1. Decisões Fechadas

1. **Fornecedor 100% AWS:** `Textract AnalyzeID` como caminho principal (passando `[frente]` para passaporte ou `[frente, verso]` para identidade/CNH). Caso o `AnalyzeID` devolva o documento sem data legível, faz fallback para `AnalyzeDocument(QUERIES)` na frente (e no verso se existir).
2. **Prioridade de extração de data de nascimento:**
   - **(a) MRZ (ICAO 9303):** parse rigoroso com dígito verificador 7-3-1 (TD3 2x44, TD1 3x30, TD2 2x36) lido de `MRZ_CODE` do `AnalyzeID` ou das linhas `BlockType.LINE`. Sempre produz no máximo 1 data inequívoca.
   - **(b) Campo `DATE_OF_BIRTH` do `AnalyzeID` (confiança >= 80):** interpreta o **texto bruto** (`valueDetection().text()`) **antes** do `normalizedValue().value()` via `LeitorDeDataInternacional`, para que a normalização americana da AWS nunca mascare ambiguidade `DD/MM` vs `MM/DD`.
   - **(c) Fallback `AnalyzeDocument(QUERIES)`:** consulta MRZ nas linhas e respostas de query (`>= 80`) via `LeitorDeDataInternacional`.
3. **Datas internacionais e ambiguidade (`LeitorDeDataInternacional`):**
   - Formatos aceitos: ISO (`YYYY-MM-DD`, `YYYY/MM/DD`, `YYYY.MM.DD`, `YYYYMMDD`), meses por extenso/abreviados (PT/EN/ES/FR/DE/IT, incluindo bilíngues como `10 MAI/MAY 1990`), numéricos com ano de 4 dígitos (`DD/MM/YYYY` ou `MM/DD/YYYY`, com `/`, `.`, `-` ou espaço). Datas numéricas com ano de 2 dígitos fora de MRZ são rejeitadas.
   - Se dia e mês `<= 12` e distintos (`04/05/1990`), retorna **todas** as interpretações válidas (`[1990-05-04, 1990-04-05]`).
   - Limites válidos: `[1900-01-01, hoje]` no fuso `America/Sao_Paulo`.
4. **Regra de decisão (`DecisaoDeIdade.peloDocumento`):**
   - `!documentoAceito || datasDeNascimento.isEmpty()` -> `REPETIR`
   - `!rostoConfere` -> `DUVIDA`
   - Todas as datas `< 18` anos -> `RECUSADA`
   - Alguma data `< 18` anos -> `DUVIDA`
   - Todas `>= 18` anos e `datasDeNascimento.contains(declarada)` -> `APROVADA`; caso contrário -> `DUVIDA`.
5. **Comparação facial (`CompareFaces`):** tenta `frente` vs `selfie` (limiar 90). Só faz fallback para `verso` se `verso` existir **e** a frente falhar com `InvalidParameterException` (sem rosto detectável). Se a frente tinha rosto e não bateu, **não** tenta o verso.
6. **UI e Contrato HTTP (`POST /api/conta/verificacao/documento`):**
   - Campo opcional `tipo`: `PASSAPORTE` ou `IDENTIDADE` (omissão assume `IDENTIDADE` por compatibilidade).
   - `PASSAPORTE`: exige `frente` e rejeita `verso` não vazio com `400`.
   - `IDENTIDADE`: exige `frente` e `verso` válidos (`400` se ausente).
   - Frontend: seletor radio acessível com padrão `PASSAPORTE` ("Passaporte (1 foto)" / "Passport (1 photo)") vs `IDENTIDADE` ("RG, CNH ou identidade (frente e verso)" / "National ID or driver's license (front and back)"). Trocar o tipo limpa as fotos e revoga URLs temporárias.
7. **Privacidade e IAM:** `privacidade.md` (PT/EN) atualizada para refletir passaporte ou documento oficial com foto sem menção exclusiva a RG/CNH. Documentar permissão IAM `textract:AnalyzeID` para `duora-java-verificacao`.
