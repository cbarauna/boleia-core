# ADR-010: Licença AGPL-3.0 no core público

- **Status:** Aceita
- **Data:** 2026-11-28

## Contexto

O Boleia adota o modelo *open core*: o núcleo operacional é aberto e os módulos avançados/fiscais ficam em repositório privado. Uma licença permissiva (MIT/Apache) permitiria que terceiros pegassem o core, adicionassem pequenas mudanças e vendessem como SaaS fechado concorrente sem devolver contribuições.

O objetivo é manter o uso livre (inclusive comercial, em servidor próprio) e ainda assim ter receita com módulos pagos, a versão hospedada e licenças comerciais.

## Decisão

1. Licenciar o `boleia-core` sob **AGPL-3.0**. Quem disponibilizar uma versão modificada pela rede precisa publicar as modificações sob a mesma licença.
2. Os **módulos pagos** ficam em repositório privado, sob licença comercial própria, e operam como **serviços separados** que consomem a API e os eventos públicos ([ADR-012](012-contrato-e-versionamento-de-eventos.md)).
3. **Licença dupla:** como único autor e detentor dos direitos autorais, o mantenedor pode oferecer uma **licença comercial** do core para quem quiser usá-lo sem as obrigações da AGPL (por exemplo, embutido em um produto fechado).
4. **Contribuições externas não são aceitas por enquanto** ([CONTRIBUTING.md](../../CONTRIBUTING.md)). Isso mantém 100% dos direitos com o mantenedor e preserva a licença dupla sem precisar de CLA.

## Alternativas consideradas

- **MIT / Apache 2.0:** maior facilidade de adoção por empresas avessas a copyleft, porém sem proteção contra clones SaaS fechados.
- **FSL (Functional Source License) / BSL 1.1:** proíbem o uso em serviço concorrente e convertem para licença permissiva após 2 a 4 anos. Protegem mais, mas o código deixa de ser *open source* no sentido da OSI ("código disponível"), o que reduz a credibilidade com a comunidade e no portfólio.

## Consequências

- **Positivas:** protege o modelo *open core* mantendo transparência e uso livre para transportadoras que hospedarem por conta própria. O projeto pode ser apresentado como *open source* (licença aprovada pela OSI).
- **Negativas:**
  - um concorrente pode hospedar o core, desde que publique as modificações;
  - algumas empresas evitam AGPL por política interna, o que a licença comercial resolve;
  - exige disciplina arquitetural para manter os módulos pagos desacoplados como serviços externos (API/eventos).
- **A acompanhar:**
  - se um dia o projeto aceitar contribuições, adotar um **CLA** antes do primeiro pull request aceito;
  - a proteção do nome depende do **registro da marca "Boleia" no INPI**, não da licença;
  - termos de uso do SaaS e contrato dos módulos pagos são documentos separados e devem ser revisados por um advogado.
