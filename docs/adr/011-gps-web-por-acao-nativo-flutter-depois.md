# ADR-011: GPS pela web por ação; rastreio contínuo apenas em app nativo

- **Status:** Aceita
- **Data:** 2026-11-27

## Contexto

Navegadores móveis (especialmente Safari/iOS) suspendem a API de geolocalização quando a tela bloqueia ou a aba vai para segundo plano. Prometer rastreio contínuo em uma PWA geraria frustração e dados incompletos para o operador.

## Decisão

No MVP (PWA), o envio de posição GPS ocorre **nas ações do motorista** (abertura da página, início de parada, baixa, ocorrência) e enquanto a página permanecer aberta em primeiro plano. Rastreio contínuo em segundo plano fica reservado para uma futura versão com **app nativo em Flutter** (v2 / plano pago), consumindo a mesma API do `tracking-service`.

## Consequências

- **Positivas:** alinha expectativa de produto com a capacidade real dos navegadores, evita gastar esforço em *workarounds* frágeis na PWA e preserva a estratégia de baixa fricção para agregados no MVP.
- **Negativas:** intervalos entre pontos no mapa podem ser maiores quando o motorista bloqueia o celular durante o trajeto.
