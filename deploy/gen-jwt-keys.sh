#!/usr/bin/env sh
# Gera o par de chaves RSA que o core-api usa para assinar e validar o JWT de login,
# e acrescenta JWT_PRIVATE_KEY e JWT_PUBLIC_KEY ao arquivo indicado (padrão: .env).
# Formato: base64 da chave (PKCS#8 / X.509) em uma linha, sem cabeçalhos PEM.
#
# Uso:  ./gen-jwt-keys.sh                              # deploy/.env
#       ./gen-jwt-keys.sh k8s/overlays/local/secret.env
#
# Não sobrescreve: se o arquivo já tem as chaves, não faz nada. Trocar as chaves
# invalida todos os tokens emitidos (todo mundo precisa fazer login de novo).
set -eu

target="${1:-.env}"
[ -f "$target" ] || { echo "Arquivo $target não existe." >&2; exit 1; }

if grep -q '^JWT_PRIVATE_KEY=.' "$target" && grep -q '^JWT_PUBLIC_KEY=.' "$target"; then
  echo "$target já tem as chaves JWT; nada a fazer."
  exit 0
fi

tmp="$(mktemp -d)"
trap 'rm -rf "$tmp"' EXIT
openssl genpkey -algorithm RSA -pkeyopt rsa_keygen_bits:2048 -out "$tmp/private.pem" 2>/dev/null
# pkcs8 -topk8 força o PKCS#8 que o Java espera. O "pkey -outform DER" do LibreSSL (macOS)
# gera PKCS#1, que o core-api recusa ao assinar.
private="$(openssl pkcs8 -topk8 -nocrypt -in "$tmp/private.pem" -outform DER | base64 | tr -d '\n')"
public="$(openssl pkey -in "$tmp/private.pem" -pubout -outform DER | base64 | tr -d '\n')"

# Remove linhas vazias dessas chaves (como as do .env.example) antes de acrescentar.
sed -i.bak '/^JWT_PRIVATE_KEY=$/d; /^JWT_PUBLIC_KEY=$/d' "$target" && rm -f "$target.bak"
printf 'JWT_PRIVATE_KEY=%s\nJWT_PUBLIC_KEY=%s\n' "$private" "$public" >> "$target"
echo "Chaves JWT adicionadas a $target."
