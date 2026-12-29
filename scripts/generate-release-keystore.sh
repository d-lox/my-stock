#!/usr/bin/env bash
# Generate an upgrade-safe Android release signing keystore for com.mystock.app
# and produce the exact GitHub Actions Secrets needed by .github/workflows/android.yml.
#
# Safety guarantees:
#   - Refuses to write a keystore or secret file inside ANY git repository work tree.
#   - Refuses to overwrite an existing keystore unless --force is explicitly passed.
#   - Generates cryptographically random passwords (never hardcodes any password).
#   - Sets restrictive file permissions (umask 077 -> files only readable by you).
#   - Optional --set-secrets uploads directly to GitHub via `gh secret set` (stdin,
#     so secrets never appear in process command-line arguments).
#
# Usage:
#   scripts/generate-release-keystore.sh [options]
#
# Options:
#   --dir <dir>           Output directory (default: ~/.keystores, outside repo)
#   --name <filename>     Keystore filename (default: mystock-release.p12 or .jks)
#   --alias <alias>       Key alias (default: mystock, or env RELEASE_KEY_ALIAS)
#   --validity-days <n>   Certificate validity in days (default: 10000, ~27 years)
#   --store-pass <pass>   Store password (default: random 24 chars, or env RELEASE_STORE_PASSWORD)
#   --key-pass <pass>     Key password for JKS (default: random 24 chars, or env RELEASE_KEY_PASSWORD)
#                         For PKCS12 (.p12), store and key password are always identical.
#   --set-secrets         Also upload the 4 secrets to GitHub using `gh` CLI
#   --repo <owner/repo>   GitHub repo for --set-secrets (default: d-lox/my-stock)
#   --force               Overwrite existing files (DANGEROUS: breaks upgrades if published!)
#   -h, --help            Show this help

set -euo pipefail
umask 077

OUT_DIR="${HOME}/.keystores"
KEYSTORE_NAME=""
KEY_ALIAS="${RELEASE_KEY_ALIAS:-mystock}"
VALIDITY_DAYS="10000"
STORE_PASS="${RELEASE_STORE_PASSWORD:-}"
KEY_PASS="${RELEASE_KEY_PASSWORD:-}"
SET_SECRETS=0
GH_REPO="d-lox/my-stock"
FORCE=0

print_help() {
  sed -n '2,27p' "$0" | sed 's/^# \{0,1\}//'
  exit 0
}

while [[ $# -gt 0 ]]; do
  case "$1" in
    --dir) OUT_DIR="$2"; shift 2 ;;
    --name) KEYSTORE_NAME="$2"; shift 2 ;;
    --alias) KEY_ALIAS="$2"; shift 2 ;;
    --validity-days) VALIDITY_DAYS="$2"; shift 2 ;;
    --store-pass) STORE_PASS="$2"; shift 2 ;;
    --key-pass) KEY_PASS="$2"; shift 2 ;;
    --set-secrets) SET_SECRETS=1; shift ;;
    --repo) GH_REPO="$2"; shift 2 ;;
    --force) FORCE=1; shift ;;
    -h|--help) print_help ;;
    *) echo "Unknown option: $1" >&2; exit 1 ;;
  esac
done

gen_pass() {
  local pass
  pass="$({ LC_ALL=C tr -dc 'A-Za-z0-9' < /dev/urandom 2>/dev/null || true; } | head -c 24)"
  if [[ ${#pass} -lt 24 ]]; then
    echo "ERROR: Failed to read enough random bytes from /dev/urandom." >&2
    exit 1
  fi
  printf '%s' "$pass"
}

# Create output directory only after verifying its parent is outside any git repo.
check_dir_not_in_git() {
  local candidate="$1" existing
  existing="$candidate"
  while [[ ! -e "$existing" && "$existing" != "/" && "$existing" != "." ]]; do
    existing="$(dirname "$existing")"
  done
  if [[ -e "$existing" ]]; then
    local abs_existing
    abs_existing="$(cd "$existing" && pwd -P)"
    if git -C "$abs_existing" rev-parse --show-toplevel >/dev/null 2>&1; then
      local git_root
      git_root="$(git -C "$abs_existing" rev-parse --show-toplevel)"
      echo "ERROR: Output directory '$candidate' is inside a git repository ($git_root)." >&2
      echo "Keystores and passwords must NEVER be placed inside a git repo." >&2
      echo "Choose a directory outside the repo, e.g. ~/.keystores" >&2
      exit 1
    fi
  fi
}

check_dir_not_in_git "$OUT_DIR"
mkdir -p "$OUT_DIR"
chmod 700 "$OUT_DIR"
OUT_DIR="$(cd "$OUT_DIR" && pwd -P)"

# Choose backend: prefer keytool (JKS) when functional, otherwise openssl (PKCS12).
BACKEND="openssl"
# Probe via child bash so an aborted keytool on some Android devices fails quietly (exit 134).
if command -v keytool >/dev/null 2>&1 && bash -c 'keytool -help >/dev/null 2>&1' >/dev/null 2>&1; then
  BACKEND="keytool"
fi

if [[ "$BACKEND" == "keytool" ]]; then
  EXT="jks"
  STORE_PASS="${STORE_PASS:-$(gen_pass)}"
  KEY_PASS="${KEY_PASS:-$(gen_pass)}"
else
  EXT="p12"
  if ! command -v openssl >/dev/null 2>&1; then
    echo "ERROR: Neither working 'keytool' nor 'openssl' is available." >&2
    echo "Install one first (e.g. 'pkg install openssl-tool' on Termux, or a JDK)." >&2
    exit 1
  fi
  STORE_PASS="${STORE_PASS:-$(gen_pass)}"
  # PKCS12 keystores require store and key passwords to match.
  KEY_PASS="$STORE_PASS"
fi

KEYSTORE_NAME="${KEYSTORE_NAME:-mystock-release.$EXT}"
KEYSTORE_PATH="$OUT_DIR/$KEYSTORE_NAME"
BASE64_PATH="${KEYSTORE_PATH}.base64"
SECRETS_TXT_PATH="$OUT_DIR/mystock-github-secrets.txt"

for f in "$KEYSTORE_PATH" "$BASE64_PATH" "$SECRETS_TXT_PATH"; do
  if [[ -e "$f" && "$FORCE" -ne 1 ]]; then
    echo "ERROR: File already exists: $f" >&2
    echo "Refusing to overwrite a release keystore! Generating a new key makes future" >&2
    echo "updates uninstallable for existing users of com.mystock.app." >&2
    echo "Use your existing keystore, or pass --force ONLY if the app has never been published." >&2
    exit 1
  fi
done

if [[ ${#STORE_PASS} -lt 6 || ${#KEY_PASS} -lt 6 ]]; then
  echo "ERROR: Passwords must be at least 6 characters long (keystore requirement)." >&2
  exit 1
fi

DNAME="CN=My Stock, OU=Mobile, O=My Stock, C=US"
OPENSSL_SUBJ="/CN=My Stock/OU=Mobile/O=My Stock/C=US"

if [[ "$BACKEND" == "keytool" ]]; then
  keytool -genkeypair -v \
    -keystore "$KEYSTORE_PATH" \
    -storetype JKS \
    -keyalg RSA -keysize 4096 -sigalg SHA256withRSA \
    -validity "$VALIDITY_DAYS" \
    -alias "$KEY_ALIAS" \
    -dname "$DNAME" \
    -storepass "$STORE_PASS" \
    -keypass "$KEY_PASS"

  # Verify both passwords before trusting the keystore.
  keytool -list -keystore "$KEYSTORE_PATH" -storepass "$STORE_PASS" >/dev/null 2>&1
  keytool -list -keystore "$KEYSTORE_PATH" -alias "$KEY_ALIAS" -storepass "$STORE_PASS" -keypass "$KEY_PASS" >/dev/null 2>&1
  CERT_INFO="$(keytool -list -v -keystore "$KEYSTORE_PATH" -alias "$KEY_ALIAS" -storepass "$STORE_PASS" | grep -E 'Alias name:|Valid from:|SHA256:' || true)"
else
  TMP_DIR="$(mktemp -d)"
  trap 'rm -rf "$TMP_DIR"' EXIT
  chmod 700 "$TMP_DIR"

  openssl req -x509 -newkey rsa:4096 -sha256 -nodes \
    -keyout "$TMP_DIR/key.pem" \
    -out "$TMP_DIR/cert.pem" \
    -days "$VALIDITY_DAYS" \
    -subj "$OPENSSL_SUBJ" >/dev/null 2>&1

  openssl pkcs12 -export \
    -name "$KEY_ALIAS" \
    -inkey "$TMP_DIR/key.pem" \
    -in "$TMP_DIR/cert.pem" \
    -out "$KEYSTORE_PATH" \
    -passout "pass:$STORE_PASS"

  # Round-trip verification ensures password, MAC, key bag, and cert all read back cleanly.
  openssl pkcs12 -in "$KEYSTORE_PATH" \
    -passin "pass:$STORE_PASS" \
    -passout "pass:$STORE_PASS" \
    -out "$TMP_DIR/roundtrip.pem" >/dev/null 2>&1
  [[ -s "$TMP_DIR/roundtrip.pem" ]]

  chmod 600 "$KEYSTORE_PATH"
  CERT_INFO="Alias: $KEY_ALIAS (PKCS12 format)
$(openssl x509 -in "$TMP_DIR/cert.pem" -noout -subject -dates -fingerprint -sha256)"
fi

chmod 600 "$KEYSTORE_PATH"

# Single-line Base64 (no wrapping, no trailing newline) for RELEASE_KEYSTORE_BASE64.
base64 < "$KEYSTORE_PATH" | tr -d '\n' > "$BASE64_PATH"
chmod 600 "$BASE64_PATH"

# Write exact secret values locally OUTSIDE the repo (never commit this file).
cat > "$SECRETS_TXT_PATH" <<EOF
# GitHub Actions Secrets for release signing (applicationId: com.mystock.app)
# Target repository: $GH_REPO
# Settings -> Secrets and variables -> Actions -> New repository secret
# WARNING: Keep this file private. Never commit it to git.

RELEASE_STORE_PASSWORD:
$STORE_PASS

RELEASE_KEY_ALIAS:
$KEY_ALIAS

RELEASE_KEY_PASSWORD:
$KEY_PASS

RELEASE_KEYSTORE_BASE64 (single line, full value also in $BASE64_PATH):
$(cat "$BASE64_PATH")

# Keystore location on this machine (back this file up safely, never into git):
#   $KEYSTORE_PATH

# CLI alternative to paste manually (uploads all 4 directly via gh):
#   printf '%s' "\$(cat '$BASE64_PATH')" | gh secret set RELEASE_KEYSTORE_BASE64 -R $GH_REPO
#   printf '%s' "$STORE_PASS" | gh secret set RELEASE_STORE_PASSWORD -R $GH_REPO
#   printf '%s' "$KEY_ALIAS" | gh secret set RELEASE_KEY_ALIAS -R $GH_REPO
#   printf '%s' "$KEY_PASS" | gh secret set RELEASE_KEY_PASSWORD -R $GH_REPO
EOF
chmod 600 "$SECRETS_TXT_PATH"

# Convenience env file for local release builds: source ~/.keystores/release-env.sh
ENV_SH_PATH="$OUT_DIR/release-env.sh"
cat > "$ENV_SH_PATH" <<EOF
# Source this file for local signed release builds: source "$ENV_SH_PATH"
export RELEASE_STORE_FILE="$KEYSTORE_PATH"
export RELEASE_STORE_PASSWORD="$STORE_PASS"
export RELEASE_KEY_ALIAS="$KEY_ALIAS"
export RELEASE_KEY_PASSWORD="$KEY_PASS"
EOF
chmod 600 "$ENV_SH_PATH"

if [[ "$SET_SECRETS" -eq 1 ]]; then
  if ! command -v gh >/dev/null 2>&1; then
    echo "ERROR: --set-secrets requested, but 'gh' CLI is not installed." >&2
    exit 1
  fi
  printf '%s' "$(cat "$BASE64_PATH")" | gh secret set RELEASE_KEYSTORE_BASE64 -R "$GH_REPO"
  printf '%s' "$STORE_PASS" | gh secret set RELEASE_STORE_PASSWORD -R "$GH_REPO"
  printf '%s' "$KEY_ALIAS" | gh secret set RELEASE_KEY_ALIAS -R "$GH_REPO"
  printf '%s' "$KEY_PASS" | gh secret set RELEASE_KEY_PASSWORD -R "$GH_REPO"
  echo "Uploaded all 4 secrets to GitHub repository: $GH_REPO"
fi

echo "============================================================"
echo "Release keystore created ($BACKEND, RSA 4096, validity $VALIDITY_DAYS days)"
echo "============================================================"
echo "Keystore file : $KEYSTORE_PATH"
echo "Base64 file   : $BASE64_PATH"
echo "Secrets file  : $SECRETS_TXT_PATH (contains ALL exact values)"
echo ""
echo "$CERT_INFO"
echo ""
echo "IMPORTANT: Back up '$KEYSTORE_PATH' and the passwords to a secure offline"
echo "location. Every future update to com.mystock.app MUST use this exact key."
