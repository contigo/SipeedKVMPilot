package io.github.contigo.kvmpilot;

import java.net.URI;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.cert.CertificateException;
import java.security.cert.X509Certificate;
import javax.net.ssl.*;

final class LeafPin implements X509TrustManager {
    private final String profile, origin;
    private final byte[] expected = new byte[32];

    static String normalize(String value) {
        String hex = value.trim();
        if (!hex.matches("(?i)([a-f0-9]{64}|([a-f0-9]{2}:){31}[a-f0-9]{2})"))
            throw new IllegalArgumentException();
        return hex.replace(":", "").toLowerCase(java.util.Locale.ROOT);
    }

    LeafPin(String profile, String origin, String fingerprint) {
        URI uri = URI.create(origin);
        if (profile.isEmpty() || uri.getHost() == null || uri.getPort() < 1 || uri.getPort() > 65535 ||
                !origin.equals("https://" + uri.getHost() + ":" + uri.getPort()))
            throw new IllegalArgumentException();
        this.profile = profile;
        this.origin = origin;
        String hex = normalize(fingerprint);
        for (int i = 0; i < expected.length; i++)
            expected[i] = (byte) Integer.parseInt(hex.substring(i*2, i*2+2), 16);
    }

    void bind(HttpsURLConnection connection, String id, String endpoint) throws GeneralSecurityException {
        if (!profile.equals(id) || !origin.equals(endpoint) ||
                !origin.equals(connection.getURL().getProtocol() + "://" + connection.getURL().getAuthority()))
            throw new CertificateException();
        // Fresh context per request prevents reuse of a previously authenticated TLS session.
        SSLContext context = SSLContext.getInstance("TLS");
        context.init(null, new TrustManager[]{this}, null);
        connection.setSSLSocketFactory(context.getSocketFactory());
        connection.setHostnameVerifier((host, session) -> {
            if (!connection.getURL().getHost().equalsIgnoreCase(host)) return false;
            try {
                verify((X509Certificate) session.getPeerCertificates()[0]);
                return true;
            } catch (GeneralSecurityException | SSLException | RuntimeException rejected) {
                return false;
            }
        });
    }

    private void verify(X509Certificate leaf) throws GeneralSecurityException {
        leaf.checkValidity();
        if (!MessageDigest.isEqual(expected, MessageDigest.getInstance("SHA-256").digest(leaf.getEncoded())))
            throw new CertificateException();
    }

    @Override public void checkServerTrusted(X509Certificate[] chain, String authType) throws CertificateException {
        if (chain == null || chain.length == 0 || chain[0] == null) throw new CertificateException();
        try { verify(chain[0]); }
        catch (GeneralSecurityException e) { throw new CertificateException(e); }
    }

    @Override public void checkClientTrusted(X509Certificate[] chain, String authType) throws CertificateException {
        throw new CertificateException();
    }

    @Override public X509Certificate[] getAcceptedIssuers() { return new X509Certificate[0]; }
}
