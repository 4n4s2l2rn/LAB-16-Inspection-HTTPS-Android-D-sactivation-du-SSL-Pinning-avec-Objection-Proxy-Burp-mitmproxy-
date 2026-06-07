#!/usr/bin/env bash
# =============================================================
# LAB 16 — Extraction du hash SHA-256 pour CertificatePinner
# =============================================================
# Usage :
#   chmod +x get_cert_hash.sh
#   ./get_cert_hash.sh api.example.com
#   ./get_cert_hash.sh api.example.com 443
#
# Le hash obtenu est à coller dans :
#   - network_security_config.xml  → <pin digest="SHA-256">HASH=</pin>
#   - MainActivity.java            → CERT_HASH = "sha256/HASH="

HOST="${1}"
PORT="${2:-443}"

if [ -z "$HOST" ]; then
    echo "Usage : $0 <hostname> [port]"
    echo "Exemple : $0 api.example.com 443"
    exit 1
fi

echo "[INFO] Extraction du hash pour : ${HOST}:${PORT}"
echo ""

# Méthode 1 : hash de la clé publique (recommandé pour CertificatePinner OkHttp)
echo "=== Hash clé publique (pour CertificatePinner) ==="
HASH=$(echo | openssl s_client -connect "${HOST}:${PORT}" -servername "${HOST}" 2>/dev/null \
    | openssl x509 -pubkey -noout \
    | openssl pkey -pubin -outform der \
    | openssl dgst -sha256 -binary \
    | base64)

echo "sha256/${HASH}"
echo ""
echo "→ Coller dans MainActivity.java :"
echo "  private static final String CERT_HASH = \"sha256/${HASH}\";"
echo ""
echo "→ Coller dans network_security_config.xml :"
echo "  <pin digest=\"SHA-256\">${HASH}</pin>"
echo ""

# Méthode 2 : hash du certificat complet (pour network_security_config)
echo "=== Hash certificat complet ==="
CERT_HASH=$(echo | openssl s_client -connect "${HOST}:${PORT}" -servername "${HOST}" 2>/dev/null \
    | openssl x509 -outform der \
    | openssl dgst -sha256 -binary \
    | base64)
echo "${CERT_HASH}"
echo ""

# Afficher le sujet du certificat
echo "=== Infos certificat ==="
echo | openssl s_client -connect "${HOST}:${PORT}" -servername "${HOST}" 2>/dev/null \
    | openssl x509 -noout -subject -issuer -dates
