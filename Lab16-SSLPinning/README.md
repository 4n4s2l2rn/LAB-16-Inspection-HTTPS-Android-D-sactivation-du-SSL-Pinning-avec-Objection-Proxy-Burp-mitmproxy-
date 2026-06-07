# LAB 16 — Inspection HTTPS Android : SSL Pinning & Bypass

> **Cours :** Sécurité des applications mobiles — ENSA Marrakech
> **Niveau :** 4ème année cycle ingénieur · Cybersécurité

---

## Présentation

Ce laboratoire illustre le mécanisme de **SSL Pinning** dans une application Android et sa désactivation contrôlée avec **Objection** (Frida) dans un environnement d'analyse autorisé.

Le SSL Pinning est une technique défensive qui force une application à n'accepter qu'un certificat TLS spécifique (ou sa clé publique), même si un certificat signé par une CA valide est présenté. L'objectif pédagogique est de comprendre pourquoi cette protection existe, comment elle fonctionne, et pourquoi elle n'est pas absolue face à un outil d'instrumentation dynamique comme Frida/Objection.

---

## Architecture du projet

```
Lab16-SSLPinning/
├── app/src/main/
│   ├── java/com/example/sslpinningdemo/
│   │   └── MainActivity.java         ← Requête HTTPS OkHttp + SSL Pinning
│   ├── res/
│   │   ├── layout/activity_main.xml  ← UI : statut, mode, réponse
│   │   └── xml/
│   │       └── network_security_config.xml  ← ★ Cœur du TP
│   └── AndroidManifest.xml
├── scripts/
│   ├── setup_proxy.sh               ← Config proxy automatique (adb)
│   ├── get_cert_hash.sh             ← Extraction hash SHA-256 d'un vrai serveur
│   ├── objection_commands.txt       ← Référence commandes Objection/Frida
│   └── ssl_bypass.js                ← Script Frida de bypass SSL complet
├── docs/
│   ├── burp_setup.md                ← Guide Burp Suite pas-à-pas
│   └── mitmproxy_setup.md           ← Guide mitmproxy
└── README.md
```

---

## Les deux niveaux de protection illustrés

### Niveau 1 — CertificatePinner OkHttp (programmatique)

```java
CertificatePinner pinner = new CertificatePinner.Builder()
    .add("api.example.com", "sha256/HASH=")
    .build();
OkHttpClient client = new OkHttpClient.Builder()
    .certificatePinner(pinner)
    .build();
```

Vérifie que la clé publique du certificat présenté correspond au hash déclaré.
Bypasse Objection : `android sslpinning disable` (hook sur `CertificatePinner.check()`).

---

### Niveau 2 — `network_security_config.xml` (déclaratif)

```xml
<domain-config>
    <domain includeSubdomains="true">api.example.com</domain>
    <pin-set>
        <pin digest="SHA-256">HASH=</pin>
    </pin-set>
    <trust-anchors>
        <certificates src="system" />
    </trust-anchors>
</domain-config>
```

Appliqué par le système Android (Conscrypt/TrustManagerImpl).
Plus robuste : Objection doit aussi hooker `TrustManagerImpl.verifyChain()`.

---

## Scénarios du laboratoire

| # | Scénario | Proxy | Pinning | Résultat |
|---|---|---|---|---|
| 1 | Lancement normal | Aucun | ACTIF | `IOException` (serveur fictif injoignable) |
| 2 | Lancement avec Burp/mitmproxy | Burp | ACTIF | `SSLHandshakeException` |
| 3 | Toggle Java (bouton app) | Burp | OkHttp OFF / XML ACTIF | Toujours `SSLHandshakeException` |
| 4 | Bypass Objection | Burp | BYPASSÉ | Trafic intercepté dans Burp ✓ |
| 5 | XML modifié (user CA) | Burp | OFF | Trafic intercepté dans Burp ✓ |

---

## Installation et build

### Prérequis

- Android Studio Hedgehog+
- `minSdk 26` (Android 8.0+)
- ADB installé
- Python 3 + pip (pour mitmproxy)
- Node.js + frida-tools (pour Objection)

```bash
pip install frida-tools objection
```

### Ouvrir le projet

```
File → Open → dossier Lab16-SSLPinning
File → Sync Project with Gradle Files
Run → Run 'app'
```

---

## Guide pas-à-pas du TP

### Phase 1 — Observer le pinning actif

1. Builder et installer l'app (`Run → Run 'app'`)
2. Appuyer sur **"Envoyer requête HTTPS"**
3. Observer : `IOException` (serveur fictif) ou `SSLHandshakeException`
4. Filtrer Logcat avec `SSL_PINNING_LAB`

---

### Phase 2 — Configurer le proxy

```bash
# Burp Suite
./scripts/setup_proxy.sh burp 192.168.X.X 8080

# mitmproxy
./scripts/setup_proxy.sh mitmproxy 192.168.X.X 8080
```

Voir `docs/burp_setup.md` ou `docs/mitmproxy_setup.md` pour le guide complet.

Résultat attendu : **SSLHandshakeException** → le proxy est bien bloqué par le pinning.

---

### Phase 3 — Bypass avec Objection

```bash
# 1. Lancer frida-server sur le device (root requis)
adb shell /data/local/tmp/frida-server &

# 2. Attacher Objection
objection -g com.example.sslpinningdemo explore

# 3. Dans le shell Objection
android sslpinning disable
```

Résultat attendu : les requêtes apparaissent maintenant dans Burp/mitmproxy.

---

### Phase 4 — Bypass via script Frida (si Objection insuffisant)

```bash
frida -U -f com.example.sslpinningdemo -l scripts/ssl_bypass.js --no-pause
```

Le script `ssl_bypass.js` bypasse simultanément :
- `OkHttp3.CertificatePinner`
- `X509TrustManager` custom
- `TrustManagerImpl` (Conscrypt / network_security_config)
- `HostnameVerifier`

---

### Phase 5 — Obtenir un vrai hash pour un vrai serveur

```bash
chmod +x scripts/get_cert_hash.sh
./scripts/get_cert_hash.sh httpbin.org
```

Remplacer le hash fictif dans `MainActivity.java` et `network_security_config.xml`.

---

## Points clés à retenir

**Pourquoi le SSL Pinning ne suffit pas seul ?**
Un appareil rooté avec Frida/Objection peut hooker les fonctions de vérification au runtime et retourner systématiquement `true`, indépendamment du certificat présenté.

**Deux couches, deux bypasses différents :**
Le `CertificatePinner` OkHttp est bypassé par un hook sur `check()`.
Le `network_security_config.xml` est bypassé via `TrustManagerImpl.verifyChain()`.
Objection gère les deux automatiquement dans la majorité des cas.

**Bonnes pratiques défensives en production :**
- Combiner pinning OkHttp + network_security_config
- Ajouter un backup pin (rotation de certificat)
- Intégrer des contrôles d'intégrité (root detection, Frida detection)
- Utiliser l'obfuscation du code (R8/ProGuard)
- Mettre une date d'expiration sur le pin-set

---

## Fichiers clés

| Fichier | Rôle |
|---|---|
| `network_security_config.xml` | Politique TLS déclarative — 3 modes commentés |
| `MainActivity.java` | `CertificatePinner` OkHttp + toggle de test |
| `scripts/ssl_bypass.js` | Bypass Frida complet (4 mécanismes) |
| `scripts/objection_commands.txt` | Référence commandes Objection |
| `scripts/get_cert_hash.sh` | Extraction hash SHA-256 depuis un vrai serveur |
| `docs/burp_setup.md` | Guide Burp Suite complet |
| `docs/mitmproxy_setup.md` | Guide mitmproxy complet |

---

## Références

- [Android Network Security Configuration](https://developer.android.com/training/articles/security-config)
- [OkHttp CertificatePinner](https://square.github.io/okhttp/4.x/okhttp/okhttp3/-certificate-pinner/)
- [Frida — Dynamic Instrumentation](https://frida.re/docs/android/)
- [Objection — Runtime Mobile Exploration](https://github.com/sensepost/objection)
- [mitmproxy](https://docs.mitmproxy.org/)
- [OWASP MASTG — Testing Network Communication](https://mas.owasp.org/MASTG/)

---

## Licence

Projet pédagogique — ENSA Marrakech.
Usage strictement éducatif, sur environnement de test autorisé (votre propre device/émulateur, votre propre application).
