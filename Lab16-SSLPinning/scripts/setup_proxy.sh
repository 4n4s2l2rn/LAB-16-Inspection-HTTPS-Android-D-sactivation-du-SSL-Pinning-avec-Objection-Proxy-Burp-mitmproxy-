#!/usr/bin/env bash
# =============================================================
# LAB 16 — Script de configuration du proxy de capture
# =============================================================
# Usage :
#   chmod +x setup_proxy.sh
#   ./setup_proxy.sh [burp|mitmproxy] [device_ip] [proxy_port]
#
# Exemples :
#   ./setup_proxy.sh burp 192.168.1.100 8080
#   ./setup_proxy.sh mitmproxy 192.168.1.100 8080
#
# Prérequis :
#   - adb installé et dans le PATH
#   - Device connecté en USB avec débogage USB activé
#   - Burp Suite ou mitmproxy lancé sur la machine hôte

set -e

PROXY_TYPE="${1:-burp}"
HOST_IP="${2:-192.168.1.100}"
PROXY_PORT="${3:-8080}"

echo "=============================================="
echo " LAB 16 — SSL Pinning Setup"
echo " Proxy : ${PROXY_TYPE}"
echo " Hôte  : ${HOST_IP}:${PROXY_PORT}"
echo "=============================================="

# Vérification adb
if ! command -v adb &> /dev/null; then
    echo "[ERREUR] adb non trouvé. Installer Android Platform Tools."
    exit 1
fi

# Vérification device connecté
DEVICES=$(adb devices | grep -v "List" | grep "device$" | wc -l)
if [ "$DEVICES" -eq 0 ]; then
    echo "[ERREUR] Aucun device Android détecté. Vérifier connexion USB."
    exit 1
fi

echo "[INFO] Device détecté : OK"

# Configuration du proxy Wi-Fi sur le device
echo "[INFO] Configuration du proxy sur le device..."
adb shell settings put global http_proxy "${HOST_IP}:${PROXY_PORT}"
echo "[OK] Proxy configuré : ${HOST_IP}:${PROXY_PORT}"

# Vérification
CURRENT_PROXY=$(adb shell settings get global http_proxy)
echo "[INFO] Proxy actuel : ${CURRENT_PROXY}"

# Instructions selon le proxy choisi
echo ""
echo "=============================================="
if [ "$PROXY_TYPE" = "burp" ]; then
    echo " ÉTAPES BURP SUITE :"
    echo "  1. Ouvrir Burp Suite"
    echo "  2. Proxy → Options → ajouter listener ${HOST_IP}:${PROXY_PORT}"
    echo "  3. Cocher 'Support invisible proxying'"
    echo "  4. Exporter le certificat Burp :"
    echo "     Proxy → Options → Export CA Certificate → DER format"
    echo "  5. Pousser le certificat sur le device :"
    echo "     adb push burp.der /sdcard/burp.der"
    echo "  6. Installer via Settings → Security → Install Certificate"
else
    echo " ÉTAPES MITMPROXY :"
    echo "  1. Lancer mitmproxy :"
    echo "     mitmproxy --listen-host 0.0.0.0 --listen-port ${PROXY_PORT}"
    echo "     (ou mitmweb pour l'interface web)"
    echo "  2. Premier lancement : naviguer vers http://mitm.it"
    echo "     depuis le device pour télécharger le certificat"
    echo "  3. Installer le certificat via Settings → Security"
fi

echo "=============================================="
echo ""
echo " BYPASS OBJECTION (après setup proxy) :"
echo "  1. Installer frida-server sur le device"
echo "  2. Lancer : objection -g com.example.sslpinningdemo explore"
echo "  3. Dans le shell Objection :"
echo "     android sslpinning disable"
echo "     android sslpinning disable --quiet"
echo ""
echo " VÉRIFICATION :"
echo "  - Relancer l'app → la requête doit apparaître dans le proxy"
echo "=============================================="
