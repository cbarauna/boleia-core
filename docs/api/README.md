# Contrato da API

`openapi.yaml` é o contrato do core-api, gerado pelo Quarkus a partir do código a cada build (ADR-017). Com o core-api no ar, o mesmo contrato fica em `/q/openapi` e navegável em `/q/swagger-ui`. Para usar uma rota protegida no Swagger UI, clique em **Authorize** e cole o `accessToken` do login.

O arquivo é versionado para que mudanças de rota ou de payload apareçam no diff do pull request. O CI falha se ele estiver desatualizado. Para atualizar depois de mudar a API:

```bash
cd apps/core-api
mvn package -DskipTests
cp target/openapi/openapi.yaml ../../docs/api/openapi.yaml
```

Sem Maven instalado, use o container:

```bash
cd apps/core-api
docker run --rm -v "$PWD":/w -w /w maven:3.9.11-eclipse-temurin-21-alpine mvn -B -q package -DskipTests
cp target/openapi/openapi.yaml ../../docs/api/openapi.yaml
```
