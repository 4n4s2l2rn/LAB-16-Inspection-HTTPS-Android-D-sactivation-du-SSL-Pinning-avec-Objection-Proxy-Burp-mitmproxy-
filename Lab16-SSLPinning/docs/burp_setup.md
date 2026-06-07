# Configuration Burp Suite — Interception HTTPS Android

## Prérequis

- Burp Suite Community ou Pro installé
- Device Android et machine hôte sur le même réseau Wi-Fi
- ADB installé

---

## Étape 1 — Configurer le listener Burp

1. Ouvrir **Burp Suite**
2. Aller dans **Proxy → Options**
3. Cliquer sur **Add** pour ajouter un nouveau listener
4. Configurer :
   - **Bind to port** : `8080`
   - **Bind to address** : `All interfaces`
5. Valider

---

## Étape 2 — Exporter le certificat CA Burp

1. **Proxy → Options → Import / export CA certificate**
2. Choisir **Certificate in DER format**
3. Enregistrer sous `burp-ca.der`

---

## Étape 3 — Installer le certificat sur le device

```bash
# Pousser le certificat
adb push burp-ca.der /sdcard/Download/burp-ca.der

# Vérifier
adb shell ls /sdcard/Download/burp-ca.der
```

Sur le device Android :

1. **Paramètres → Sécurité → Chiffrement et identifiants**
2. **Installer depuis la mémoire**
3. Sélectionner `burp-ca.der`
4. Type : **CA Certificate**
5. Nommer : `Burp Suite Lab`

> **Note :** Sur Android 7+, les CA utilisateur ne sont plus approuvées
> par défaut pour les apps. C'est pourquoi le SSL Pinning + network_security_config
> bloque Burp même avec le cert installé.

---

## Étape 4 — Configurer le proxy Wi-Fi sur le device

### Via script
```bash
./scripts/setup_proxy.sh burp 192.168.X.X 8080
```

### Manuellement
1. Paramètres → Wi-Fi → Appui long sur le réseau → Modifier
2. **Paramètres avancés → Proxy : Manuel**
3. Hôte : `192.168.X.X` (IP de votre machine)
4. Port : `8080`

---

## Étape 5 — Vérifier l'interception

1. Activer **Intercept is ON** dans Burp → Proxy → Intercept
2. Ouvrir le navigateur du device → naviguer vers `http://burpsuite/`
3. Une requête doit apparaître dans Burp → l'interception fonctionne

---

## Résultats attendus selon le scénario

| Scénario | Cert installé | Pinning actif | Résultat |
|---|---|---|---|
| Sans proxy | — | OUI | Requête OK (si hash correct) |
| Burp sans cert | NON | OUI | SSLHandshakeException |
| Burp avec cert user | OUI (user CA) | OUI | SSLHandshakeException (pinning bloque) |
| Burp + Objection bypass | OUI (user CA) | BYPASSÉ | Requête interceptée dans Burp ✓ |
| Burp + no pinning (XML modifié) | OUI (user CA) | NON | Requête interceptée dans Burp ✓ |

---

## Nettoyage après le TP

```bash
# Retirer le proxy
adb shell settings put global http_proxy :0

# Désinstaller le cert Burp via Paramètres → Sécurité → Certificats de confiance
```
