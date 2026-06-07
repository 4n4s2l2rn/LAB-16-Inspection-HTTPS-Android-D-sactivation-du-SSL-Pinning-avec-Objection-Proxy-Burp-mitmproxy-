# Configuration mitmproxy — Interception HTTPS Android

## Installation

```bash
pip install mitmproxy
# ou
brew install mitmproxy  # macOS
```

---

## Lancement

```bash
# Interface TUI (terminal)
mitmproxy --listen-host 0.0.0.0 --listen-port 8080

# Interface web (recommandé pour démo)
mitmweb --listen-host 0.0.0.0 --listen-port 8080
# → Ouvrir http://127.0.0.1:8081 dans le navigateur

# Mode silencieux (juste logs console)
mitmdump --listen-host 0.0.0.0 --listen-port 8080
```

---

## Installation du certificat mitmproxy

### Méthode automatique (recommandée)

1. Configurer le proxy sur le device (voir `setup_proxy.sh`)
2. Ouvrir le navigateur du device
3. Naviguer vers **http://mitm.it**
4. Choisir **Android** → télécharger le certificat
5. Installer via Paramètres → Sécurité

### Méthode manuelle

```bash
# Le certificat est généré lors du premier lancement
# Localisation :
#   Linux/macOS : ~/.mitmproxy/mitmproxy-ca-cert.pem
#   Windows     : %USERPROFILE%\.mitmproxy\mitmproxy-ca-cert.pem

# Convertir en DER pour Android
openssl x509 -in ~/.mitmproxy/mitmproxy-ca-cert.pem \
             -out mitmproxy-ca.der \
             -outform DER

# Pousser sur le device
adb push mitmproxy-ca.der /sdcard/Download/mitmproxy-ca.der
```

---

## Filtres utiles dans mitmproxy

```
# Filtrer par host
f ~d api.example.com

# Filtrer les requêtes HTTPS uniquement
f ~s

# Filtrer par méthode
f ~m GET

# Exclure les ressources statiques
f ~d api.example.com & !~t "image"

# Commandes clavier mitmproxy TUI :
#   f → filtre
#   q → quitter / retour
#   i → intercepter
#   a → accepter la requête interceptée
#   z → vider le log
```

---

## Export des captures

```bash
# Sauvegarder toutes les requêtes dans un fichier
mitmdump -w capture.mitm

# Relire et filtrer
mitmdump -r capture.mitm --filter "~d api.example.com"

# Convertir en HAR (HTTP Archive)
mitmdump -r capture.mitm --set hardump=traffic.har
```

---

## Script mitmproxy pour modifier les réponses (optionnel)

Créer `modify_response.py` :

```python
# Modifier la réponse de l'API pour les tests
def response(flow):
    if "api.example.com" in flow.request.host:
        print(f"[INTERCEPTÉ] {flow.request.method} {flow.request.url}")
        print(f"[RÉPONSE]    {flow.response.status_code}")
        # Modifier le body si besoin :
        # flow.response.text = '{"status": "modified_by_mitmproxy"}'
```

Lancement avec script :
```bash
mitmweb -s modify_response.py --listen-port 8080
```
