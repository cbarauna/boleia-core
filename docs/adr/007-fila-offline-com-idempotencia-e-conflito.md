# ADR-007: Fila offline com idempotência, regra de conflito e limites do iOS

- **Status:** Aceita
- **Data:** 2026-11-27

## Contexto

Motoristas rodam em rodovias e áreas rurais sem sinal. A PWA precisa registrar baixas, fotos do canhoto e posições GPS localmente e sincronizar quando a conexão retornar, sem duplicar baixas nem perder evidências. Além disso, o Safari no iOS não suporta Background Sync e pode limpar dados de sites não instalados.

## Decisão

1. **Fila local em `IndexedDB`:** ações e mídias (comprimidas no aparelho para ~1600 px, JPEG ~70%) ficam salvas como `Blob` até a sincronização.
2. **Idempotência:** cada ação gera um `UUID` no aparelho enviado como `Idempotency-Key` e registrado em `core.driver_actions`. Reenvios devolvem o mesmo resultado.
3. **Regra de conflito:** `entregue` e `ocorrência` são estados finais para o motorista. Se o operador alterou o estado antes da sincronização, o `core-api` responde `409 Conflict` e a PWA exibe o motivo para resolução do operador.
4. **GPS offline:** posições ficam no aparelho por até 24 h e são enviadas em lote com o timestamp original; mais antigas são descartadas.
5. **Mitigação iOS:** solicitar instalação na tela inicial na primeira abertura, sincronizar ao abrir o app e a cada ação, e exibir contador visível de itens pendentes.

## Consequências

- **Positivas:** operação resiliente a quedas de sinal e sem baixas duplicadas.
- **Negativas:** upload para S3 após `409` pode gerar arquivo órfão, mitigado por política de expiração no bucket.
