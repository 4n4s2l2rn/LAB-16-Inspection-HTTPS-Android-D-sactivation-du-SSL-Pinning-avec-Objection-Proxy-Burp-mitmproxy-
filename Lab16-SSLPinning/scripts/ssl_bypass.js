/**
 * LAB 16 — Frida SSL Pinning Bypass Script
 * ==========================================
 * Ce script Frida bypasse les mécanismes de SSL Pinning courants sur Android :
 *
 *  1. OkHttp3 CertificatePinner
 *  2. TrustManager custom (X509TrustManager)
 *  3. SSLContext avec TrustManager strict
 *  4. network_security_config (via TrustManagerImpl)
 *
 * Usage :
 *   frida -U -f com.example.sslpinningdemo -l ssl_bypass.js --no-pause
 *
 * Source : adapté de pcipolloni/universal-android-ssl-pinning-bypass
 */

setTimeout(function () {
    Java.perform(function () {

        console.log("[*] LAB 16 — SSL Pinning Bypass démarré");

        // ============================================================
        // BYPASS 1 : OkHttp3 CertificatePinner
        // ============================================================
        try {
            var CertificatePinner = Java.use("okhttp3.CertificatePinner");

            // check(String, List) — OkHttp >= 3.x
            CertificatePinner.check.overload("java.lang.String", "java.util.List")
                .implementation = function (hostname, peerCertificates) {
                    console.log("[BYPASS] OkHttp CertificatePinner.check() → hostname: " + hostname);
                    return; // Ne rien vérifier
                };

            // check(String, Certificate[]) — ancienne signature
            CertificatePinner.check.overload("java.lang.String", "[Ljava.security.cert.Certificate;")
                .implementation = function (hostname, certs) {
                    console.log("[BYPASS] OkHttp CertificatePinner.check() (legacy) → hostname: " + hostname);
                    return;
                };

            console.log("[OK] OkHttp3 CertificatePinner : hookée");
        } catch (e) {
            console.log("[SKIP] OkHttp3 CertificatePinner non trouvée : " + e.message);
        }

        // ============================================================
        // BYPASS 2 : TrustManager custom — checkServerTrusted
        // ============================================================
        try {
            var X509TrustManager = Java.use("javax.net.ssl.X509TrustManager");
            var SSLContext       = Java.use("javax.net.ssl.SSLContext");

            // TrustManager qui accepte tout
            var TrustAll = Java.registerClass({
                name: "com.lab16.TrustAllManager",
                implements: [X509TrustManager],
                methods: {
                    checkClientTrusted: function (chain, authType) {},
                    checkServerTrusted: function (chain, authType) {
                        console.log("[BYPASS] checkServerTrusted() → accepté sans vérification");
                    },
                    getAcceptedIssuers: function () { return []; }
                }
            });

            // Réinitialiser le SSLContext avec notre TrustManager permissif
            var sslContext = SSLContext.getInstance("TLS");
            sslContext.init(null, [TrustAll.$new()], null);
            var defaultSSLContext = SSLContext.getDefault;
            SSLContext.getDefault.implementation = function () {
                console.log("[BYPASS] SSLContext.getDefault() intercepté");
                return sslContext;
            };

            console.log("[OK] TrustManager custom : hookée");
        } catch (e) {
            console.log("[SKIP] TrustManager hook : " + e.message);
        }

        // ============================================================
        // BYPASS 3 : TrustManagerImpl (Android network_security_config)
        // ============================================================
        try {
            var TrustManagerImpl = Java.use("com.android.org.conscrypt.TrustManagerImpl");

            TrustManagerImpl.verifyChain.implementation = function (
                untrustedChain, trustAnchorChain, host, clientAuth, ocspData, tlsSctData
            ) {
                console.log("[BYPASS] TrustManagerImpl.verifyChain() → host: " + host);
                return untrustedChain;
            };

            console.log("[OK] TrustManagerImpl (network_security_config) : hookée");
        } catch (e) {
            console.log("[SKIP] TrustManagerImpl non trouvée : " + e.message);
        }

        // ============================================================
        // BYPASS 4 : HttpsURLConnection HostnameVerifier
        // ============================================================
        try {
            var HostnameVerifier = Java.use("javax.net.ssl.HttpsURLConnection");
            HostnameVerifier.setDefaultHostnameVerifier.implementation = function (verifier) {
                console.log("[BYPASS] setDefaultHostnameVerifier() → remplacé par accept-all");
                var AllowAllVerifier = Java.registerClass({
                    name: "com.lab16.AllowAllVerifier",
                    implements: [Java.use("javax.net.ssl.HostnameVerifier")],
                    methods: {
                        verify: function (hostname, session) {
                            console.log("[BYPASS] HostnameVerifier.verify() → " + hostname + " accepté");
                            return true;
                        }
                    }
                });
                this.setDefaultHostnameVerifier(AllowAllVerifier.$new());
            };
            console.log("[OK] HostnameVerifier : hookée");
        } catch (e) {
            console.log("[SKIP] HostnameVerifier : " + e.message);
        }

        console.log("[*] Bypass SSL Pinning terminé. Toutes les vérifications TLS désactivées.");
        console.log("[*] Le proxy peut maintenant intercepter le trafic HTTPS.");
    });
}, 0);
