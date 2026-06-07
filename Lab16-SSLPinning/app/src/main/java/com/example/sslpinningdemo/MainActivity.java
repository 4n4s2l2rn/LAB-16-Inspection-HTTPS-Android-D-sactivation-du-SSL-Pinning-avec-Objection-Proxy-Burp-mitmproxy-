package com.example.sslpinningdemo;

import androidx.appcompat.app.AppCompatActivity;

import android.graphics.Color;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.view.View;
import android.widget.Button;
import android.widget.TextView;

import java.io.IOException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import okhttp3.Call;
import okhttp3.CertificatePinner;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;

/**
 * LAB 16 — SSL Pinning Demo
 *
 * Cette activité illustre deux approches de SSL Pinning avec OkHttp :
 *
 *  1. CertificatePinner OkHttp  → pinning programmatique (facile à bypasser avec Objection)
 *  2. network_security_config   → pinning déclaratif XML  (plus robuste, même bypass Objection)
 *
 * Scénarios du TP :
 *  A. Lancer sans proxy          → requête OK (si hash correct) ou SSLException (hash fictif TP)
 *  B. Lancer avec Burp/mitmproxy → SSLHandshakeException (pinning actif)
 *  C. Bypass Objection           → objection explore android sslpinning disable
 *  D. Lancer après bypass        → requête interceptée dans Burp
 */
public class MainActivity extends AppCompatActivity {

    private static final String TAG = "SSL_PINNING_LAB";

    // URL cible de démonstration
    private static final String TARGET_URL = "https://api.example.com/v1/status";

    // Hash SHA-256 fictif pour le TP
    // En production : remplacer par le vrai hash du certificat cible
    private static final String CERT_HASH = "sha256/AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA=";

    private TextView tvStatus;
    private TextView tvMode;
    private TextView tvRequest;
    private TextView tvResponse;
    private Button   btnRequest;
    private Button   btnTogglePin;

    private boolean pinningEnabled = true;
    private ExecutorService executor = Executors.newSingleThreadExecutor();
    private Handler mainHandler = new Handler(Looper.getMainLooper());

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        tvStatus   = findViewById(R.id.tvStatus);
        tvMode     = findViewById(R.id.tvMode);
        tvRequest  = findViewById(R.id.tvRequest);
        tvResponse = findViewById(R.id.tvResponse);
        btnRequest = findViewById(R.id.btnRequest);
        btnTogglePin = findViewById(R.id.btnTogglePin);

        updateModeDisplay();

        // Bouton requête
        btnRequest.setOnClickListener(v -> sendRequest());

        // Bouton toggle pinning (simulation désactivation côté Java)
        btnTogglePin.setOnClickListener(v -> {
            pinningEnabled = !pinningEnabled;
            updateModeDisplay();
            tvResponse.setText("Mode changé. Relancer une requête.");
            tvResponse.setTextColor(Color.parseColor("#78909C"));
        });
    }

    /**
     * Construit un OkHttpClient avec ou sans CertificatePinner
     * selon l'état du toggle.
     *
     * NOTE : Le network_security_config.xml agit en PLUS de ce contrôle.
     * Même si on désactive le CertificatePinner ici, le pinning XML reste actif
     * sauf si Objection bypasse également la couche système.
     */
    private OkHttpClient buildClient() {
        OkHttpClient.Builder builder = new OkHttpClient.Builder();

        if (pinningEnabled) {
            // Pinning programmatique OkHttp
            CertificatePinner pinner = new CertificatePinner.Builder()
                    .add("api.example.com", CERT_HASH)
                    .build();
            builder.certificatePinner(pinner);
            Log.i(TAG, "OkHttp CertificatePinner : ACTIF");
        } else {
            Log.w(TAG, "OkHttp CertificatePinner : DÉSACTIVÉ (toggle Java uniquement)");
        }

        return builder.build();
    }

    /**
     * Envoie la requête HTTPS dans un thread séparé
     * (les opérations réseau sont interdites sur le thread principal Android)
     */
    private void sendRequest() {
        btnRequest.setEnabled(false);
        tvResponse.setText("Requête en cours...");
        tvResponse.setTextColor(Color.parseColor("#78909C"));

        tvRequest.setText("GET " + TARGET_URL);

        Log.i(TAG, "Envoi requête vers : " + TARGET_URL);

        executor.execute(() -> {
            String resultText;
            int resultColor;

            try {
                OkHttpClient client = buildClient();
                Request request = new Request.Builder()
                        .url(TARGET_URL)
                        .addHeader("User-Agent", "SSLPinningDemo/1.0")
                        .build();

                try (Response response = client.newCall(request).execute()) {
                    String body = response.body() != null
                            ? response.body().string()
                            : "(body vide)";

                    resultText = "✓ Réponse " + response.code() + "\n\n" + body;
                    resultColor = Color.parseColor("#3FB950");
                    Log.i(TAG, "Requête réussie : " + response.code());
                }

            } catch (javax.net.ssl.SSLHandshakeException e) {
                resultText = "✗ SSLHandshakeException\n\n"
                        + "Le certificat du serveur ne correspond pas au pin déclaré.\n\n"
                        + "→ Proxy détecté ou certificat invalide.\n\n"
                        + "Exception : " + e.getMessage();
                resultColor = Color.parseColor("#FF4444");
                Log.e(TAG, "SSL Handshake échoué : " + e.getMessage());

            } catch (javax.net.ssl.SSLPeerUnverifiedException e) {
                resultText = "✗ SSLPeerUnverifiedException\n\n"
                        + "Identité du serveur non vérifiable.\n\n"
                        + "Exception : " + e.getMessage();
                resultColor = Color.parseColor("#FF4444");
                Log.e(TAG, "Peer non vérifié : " + e.getMessage());

            } catch (IOException e) {
                resultText = "✗ IOException\n\n"
                        + "Erreur réseau (serveur injoignable ou refus de connexion).\n\n"
                        + "Exception : " + e.getMessage();
                resultColor = Color.parseColor("#FFA500");
                Log.w(TAG, "IOException : " + e.getMessage());
            }

            String finalText = resultText;
            int finalColor = resultColor;

            mainHandler.post(() -> {
                tvResponse.setText(finalText);
                tvResponse.setTextColor(finalColor);
                btnRequest.setEnabled(true);
            });
        });
    }

    private void updateModeDisplay() {
        if (pinningEnabled) {
            tvMode.setText("CertificatePinner OkHttp : ACTIF");
            tvMode.setTextColor(Color.parseColor("#3FB950"));
            tvStatus.setText("SSL Pinning activé");
            tvStatus.setTextColor(Color.parseColor("#3FB950"));
            btnTogglePin.setText("Désactiver CertificatePinner");
        } else {
            tvMode.setText("CertificatePinner OkHttp : DÉSACTIVÉ");
            tvMode.setTextColor(Color.parseColor("#FFA500"));
            tvStatus.setText("Pinning Java désactivé (XML toujours actif)");
            tvStatus.setTextColor(Color.parseColor("#FFA500"));
            btnTogglePin.setText("Réactiver CertificatePinner");
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        executor.shutdown();
    }
}
