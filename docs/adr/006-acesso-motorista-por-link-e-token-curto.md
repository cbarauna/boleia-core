# ADR-006: Acesso do motorista por link com código opaco e token curto

- **Status:** Aceita
- **Data:** 2026-11-27

## Contexto

Motoristas agregados resistem a criar conta, lembrar senha ou instalar aplicativos pesados. Ao mesmo tempo, o link da viagem não pode expor credenciais permanentes nem vazar via histórico do navegador ou cabeçalho `Referer`.

## Decisão

Autenticar o motorista em duas etapas sem criação de conta:
1. O operador gera um **link com código opaco** por viagem (validade até o fim do dia seguinte). O `core-api` persiste apenas o **hash** em `core.driver_access_links`.
2. Ao abrir a PWA, o código é trocado por um **JWT curto (15 minutos)** restrito àquela viagem, removido da URL com `history.replaceState` e protegido por `Referrer-Policy: no-referrer`.
3. A PWA renova o token curto junto ao `core-api` enquanto o link estiver ativo e não revogado. O `tracking-service` valida o JWT apenas com a chave pública.

## Consequências

- **Positivas:** zero atrito para o motorista agregado; revogação centralizada no `core-api` (recusa da renovação limita o acesso no `tracking-service` a no máximo 15 minutos sem exigir estado compartilhado).
- **Negativas:** exige que a PWA renove o token antes de sincronizar ações após ficar *offline*.
