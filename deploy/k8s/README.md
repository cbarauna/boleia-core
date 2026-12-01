# Kubernetes

Manifestos do core-api em Kustomize, que já vem no `kubectl` (`kubectl apply -k`).

```
base/                 o que vale em qualquer cluster
  core-api/           Deployment, Service, ServiceAccount e PodDisruptionBudget
overlays/local/       Kubernetes do Docker Desktop, kind ou k3d, usando o Postgres do compose
overlays/producao/    ponto de partida para um cluster real: 2 a 4 réplicas com HPA
```

## O que a base garante

- **Sem root:** roda com o UID 10001 da imagem, sem privilégios, com o sistema de arquivos somente leitura (só `/tmp` é gravável). O namespace exige o perfil `restricted` do Pod Security.
- **Atualização sem queda:** a versão nova sobe e fica pronta antes de a antiga sair (`maxUnavailable: 0`).
- **Desligamento gracioso:** o `preStop` espera 5s para o pod sair do Service; depois o Quarkus tem até 20s para terminar as requisições em andamento (`SHUTDOWN_TIMEOUT`), dentro dos 30s do pod.
- **Probes:**

  | Probe | Endpoint | Para quê |
  |---|---|---|
  | startup | `/q/health/started` | dá até 60s para a JVM e o Flyway subirem |
  | liveness | `/q/health/live` | reinicia o pod se a aplicação travar |
  | readiness | `/q/health/ready` | inclui o banco: sem Postgres, o pod sai do Service, mas não é reiniciado |

- **Configuração por ConfigMap com hash:** mudar um valor troca o nome do ConfigMap e reinicia os pods sozinho.
- **Segredos fora do Git:** o Deployment lê a senha do banco e as chaves do JWT do Secret `core-api-secrets`.

As migrações do Flyway rodam ao subir. Com várias réplicas, o lock do Flyway no banco garante que só uma as aplique.

## Cluster local

Pré-requisito: o compose de `deploy/` no ar (é ele que fornece o Postgres).

```bash
cd deploy/k8s
cp overlays/local/secret.env.example overlays/local/secret.env   # mesma senha de CORE_DB_PASSWORD do deploy/.env
../gen-jwt-keys.sh overlays/local/secret.env                    # chaves do JWT
kubectl apply -k overlays/local
kubectl -n boleia rollout status deploy/core-api
kubectl -n boleia port-forward svc/core-api 8081:80              # http://localhost:8081/q/health
```

No Docker Desktop, a imagem `boleia/core-api:local` construída pelo compose já está disponível. No kind, carregue-a antes com `kind load docker-image boleia/core-api:local`.

## Produção

O overlay `producao` não funciona sem ajustes:

1. Publique a imagem em `ghcr.io/cbarauna/boleia-core/core-api` e ajuste a tag em `overlays/producao/kustomization.yaml`.
2. Aponte `POSTGRES_HOST` para o banco gerenciado.
3. Crie o Secret `core-api-secrets` fora do Git (ou com External Secrets ou Sealed Secrets), com `CORE_DB_PASSWORD`, `JWT_PRIVATE_KEY` e `JWT_PUBLIC_KEY`:
   ```bash
   echo "CORE_DB_PASSWORD=..." > core-api-secrets.env
   ../gen-jwt-keys.sh core-api-secrets.env
   kubectl -n boleia create secret generic core-api-secrets --from-env-file=core-api-secrets.env
   rm core-api-secrets.env
   ```
4. Exponha o Service `core-api` com o Ingress ou o Gateway do provedor, com TLS.
5. Confirme que o cluster tem metrics-server, que o HPA usa para medir a CPU.

O pool do banco é por réplica: com 4 réplicas e `DB_POOL_MAX=16`, são até 64 conexões. O banco precisa aceitar isso.

## Validação

O CI renderiza os dois overlays e valida os recursos contra o schema do Kubernetes com o [kubeconform](https://github.com/yannh/kubeconform). Para rodar o mesmo localmente:

```bash
kubectl kustomize overlays/local | docker run --rm -i ghcr.io/yannh/kubeconform:v0.7.0 -strict -summary -
```
