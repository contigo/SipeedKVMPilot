package io.github.contigo.kvmpilot;

import java.io.*;
import java.net.*;
import java.nio.file.*;
import java.security.KeyStore;
import javax.net.ssl.*;
import org.junit.*;
import static org.junit.Assert.*;
import static java.nio.charset.StandardCharsets.UTF_8;
import static io.github.contigo.kvmpilot.Login.State.*;

public class LoginTest {
    private static SSLServerSocket server;
    private static SSLSocketFactory original;
    private static String url, fingerprint;
    private static java.security.cert.X509Certificate leaf;
    private static volatile String authorization, route;
    private static volatile String reply, request, method, cookie;
    private static volatile int status, drops;
    private static final java.util.concurrent.atomic.AtomicInteger attempts =
            new java.util.concurrent.atomic.AtomicInteger();

    @BeforeClass public static void start() throws Exception {
        original = HttpsURLConnection.getDefaultSSLSocketFactory();
        Path dir = Files.createTempDirectory("mock-kvm");
        Path file = dir.resolve("mock.p12");
        String pass = "fixture";
        try {
            Process tool = new ProcessBuilder(Path.of(System.getProperty("java.home"), "bin", "keytool").toString(),
                    "-genkeypair", "-storetype", "PKCS12", "-alias", "mock", "-keystore", file.toString(),
                    "-storepass", pass, "-keyalg", "EC", "-dname", "CN=localhost",
                    "-ext", "SAN=ip:127.0.0.1", "-validity", "1").inheritIO().start();
            assertEquals(0, tool.waitFor());
            KeyStore store = KeyStore.getInstance(file.toFile(), pass.toCharArray());
            leaf = (java.security.cert.X509Certificate) store.getCertificate("mock");
            fingerprint = digest(leaf);
            KeyManagerFactory km = KeyManagerFactory.getInstance(KeyManagerFactory.getDefaultAlgorithm());
            km.init(store, pass.toCharArray());
            TrustManagerFactory tm = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm());
            tm.init(store);
            SSLContext tls = SSLContext.getInstance("TLS");
            tls.init(km.getKeyManagers(), tm.getTrustManagers(), null);
            server = (SSLServerSocket) tls.getServerSocketFactory().createServerSocket(
                    0, 8, InetAddress.getByName("127.0.0.1"));
            Thread listener = new Thread(LoginTest::serve);
            listener.setDaemon(true);
            listener.start();
            url = "https://127.0.0.1:" + server.getLocalPort();
            HttpsURLConnection.setDefaultSSLSocketFactory(tls.getSocketFactory());
        } finally {
            Files.deleteIfExists(file);
            Files.deleteIfExists(dir);
        }
    }

    private static void serve() {
        while (!server.isClosed()) {
            try (Socket socket = server.accept()) {
                socket.setSoTimeout(3000);
                BufferedReader reader = new BufferedReader(new InputStreamReader(socket.getInputStream(), UTF_8));
                String line = reader.readLine();
                if (line == null) continue;
                method = line.split(" ")[0];
                route = line.split(" ")[1];
                authorization = null;
                if (!route.equals("/api/auth/login") && !route.equals("/api/auth/logout")) status = 404;
                cookie = null;
                int length = 0;
                while (!(line = reader.readLine()).isEmpty()) {
                    String header = line.toLowerCase(java.util.Locale.ROOT);
                    if (header.startsWith("authorization:")) authorization = line.substring(15).trim();
                    if (header.startsWith("cookie:")) cookie = line;
                    if (header.startsWith("content-length:")) length = Integer.parseInt(line.substring(15).trim());
                }
                char[] data = new char[length];
                int offset = 0;
                while (offset < length) {
                    int count = reader.read(data, offset, length - offset);
                    if (count < 0) throw new EOFException();
                    offset += count;
                }
                request = new String(data);
                attempts.incrementAndGet();
                if (drops > 0) {
                    drops--;
                    continue;
                }
                String response = "HTTP/1.1 " + status + " Mock\r\nConnection: close\r\n"
                        + "Set-Cookie: nano-kvm-token=mock; Path=/\r\nLocation: /other\r\n"
                        + "Content-Length: " + reply.length() + "\r\n\r\n" + reply;
                socket.getOutputStream().write(response.getBytes(UTF_8));
            } catch (IOException expected) {
                // Untrusted handshakes and fixture shutdown close the socket.
            }
        }
    }

    @AfterClass public static void stop() throws IOException {
        HttpsURLConnection.setDefaultSSLSocketFactory(original);
        if (server != null) server.close();
    }

    private Login login(int http, String json) {
        status = http;
        reply = json;
        return Login.request("A", url, "demo", "mock", null, null);
    }

    @Test public void autoRequiresConsentAndCredentials() {
        assertTrue(Login.autoLogin(true, true, "demo", "mock"));
        assertFalse(Login.autoLogin(false, true, "demo", "mock"));
        assertFalse(Login.autoLogin(true, false, "demo", "mock"));
        assertFalse(Login.autoLogin(true, true, "demo", ""));
    }

    @Test public void boundedReconnect() {
        status = 200;
        reply = "{\"code\":0,\"data\":{\"token\":\"one\"}}";
        attempts.set(0);
        try {
            drops = 1;
            assertEquals(OK, Login.connect("A", url, "demo", "mock", null, null, false).state);
            assertEquals(2, attempts.get());
            drops = 5;
            assertEquals(NETWORK, Login.connect("A", url, "demo", "mock", null, null, false).state);
            assertEquals(4, attempts.get());
            assertEquals(NETWORK, Login.connect("A", url, null, null, "abc", "000000", false).state);
            assertEquals(5, attempts.get());
            assertEquals(NETWORK, Login.connect("A", url, "demo", "mock", null, null, true).state);
            assertEquals(6, attempts.get());
        } finally {
            drops = 0;
        }
    }

    @Test public void selectedProfile() {
        Login first = login(200, """
                {"code":0,"data":{"token":"one"}}
                """);
        assertEquals(OK, first.state);
        assertEquals("one", first.token);
        assertEquals("A", first.profile);
        assertEquals("POST", method);
        assertEquals("{\"username\":\"demo\",\"password\":\"mock\"}", request);
        reply = "{\"code\":0,\"data\":{\"token\":\"two\"}}";
        Login second = Login.request("B", url, "other", "mock", null, null);
        assertEquals("B", second.profile);
        assertEquals("two", second.token);
        assertNull(cookie);
    }

    @Test public void challengeIsNotSuccess() {
        Login step = login(200, """
                {"code":0,"data":{"requires2FA":true,"challenge":"abc","token":"ignore"}}
                """);
        assertEquals(OTP, step.state);
        assertNull(step.token);
        reply = "{\"code\":0,\"data\":{\"token\":\"verified\"}}";
        assertEquals(OK, Login.request("A", url, null, null, step.challenge, "012345").state);
        assertEquals("{\"challenge\":\"abc\",\"code\":\"012345\"}", request);
    }

    @Test public void rejectInvalidResponses() {
        assertEquals(DENIED, login(401, "{}").state);
        assertEquals(DENIED, login(200, "{\"code\":1}").state);
        assertEquals(INVALID, login(302, "{}").state);
        assertEquals(INVALID, login(200, "broken").state);
        assertEquals(INVALID, login(200, "{\"code\":0,\"data\":{}}").state);
        assertEquals(INVALID, login(200, "{\"code\":0,\"data\":{\"authDisabled\":true,\"token\":\"x\"}}").state);
        assertEquals(INVALID, login(200, "x".repeat(65537)).state);
    }

    @Test public void rejectInsecureTransport() {
        assertEquals(HTTP, Login.request("A", "http://127.0.0.1", "", "", null, null).state);
        SSLSocketFactory trusted = HttpsURLConnection.getDefaultSSLSocketFactory();
        try {
            HttpsURLConnection.setDefaultSSLSocketFactory(original);
            assertEquals(TLS, login(200, "{}").state);
        } finally {
            HttpsURLConnection.setDefaultSSLSocketFactory(trusted);
        }
    }

    private static String digest(java.security.cert.X509Certificate cert) throws Exception {
        return java.util.HexFormat.ofDelimiter(":").withUpperCase().formatHex(
                java.security.MessageDigest.getInstance("SHA-256").digest(cert.getEncoded()));
    }

    private Login pinned(String profile, String target, LeafPin pin) {
        return Login.connect(profile, target, "demo", "mock", null, null, false, pin);
    }

    @Test public void mismatchedHostnameRequiresIndependentPin() {
        String target = url.replace("127.0.0.1", "localhost");
        SSLSocketFactory trusted = HttpsURLConnection.getDefaultSSLSocketFactory();
        try {
            HttpsURLConnection.setDefaultSSLSocketFactory(original);
            status = 200;
            reply = "{\"code\":0,\"data\":{\"token\":\"one\"}}";
            attempts.set(0);
            assertThrows(IllegalArgumentException.class, () -> new LeafPin("A", target, ""));
            assertEquals(TLS, pinned("A", target, null).state);
            assertEquals(TLS, pinned("A", target, new LeafPin("A", target, "00".repeat(32))).state);
            assertEquals(0, attempts.get());
            assertEquals(OK, pinned("A", target, new LeafPin("A", target, fingerprint)).state);
            assertEquals(1, attempts.get());
        } finally {
            HttpsURLConnection.setDefaultSSLSocketFactory(trusted);
        }
    }

    @Test public void pinCannotMoveOrFallBackToTrustedChain() {
        attempts.set(0);
        LeafPin pin = new LeafPin("A", url, fingerprint);
        assertEquals(TLS, pinned("B", url, pin).state);
        assertEquals(TLS, pinned("A", url.replace("127.0.0.1", "localhost"), pin).state);
        assertEquals(TLS, pinned("A", "https://127.0.0.1:1", pin).state);
        assertEquals(HTTP, pinned("A", url.replace("https:", "http:"), pin).state);
        assertEquals(TLS, pinned("A", url, new LeafPin("A", url, "ff".repeat(32))).state);
        assertEquals(0, attempts.get());
    }

    @Test public void changedLeafAndExpiredLeaf() throws Exception {
        Path dir = Files.createTempDirectory("rotation");
        Path file = dir.resolve("other.p12");
        try {
            for (String start : new String[]{"-1H", "-3d"}) {
                Process tool = new ProcessBuilder(Path.of(System.getProperty("java.home"), "bin", "keytool").toString(),
                        "-genkeypair", "-storetype", "PKCS12", "-alias", "other", "-keystore", file.toString(),
                        "-storepass", "fixture", "-keyalg", "EC", "-dname", "CN=localhost",
                        "-startdate", start, "-validity", "1").inheritIO().start();
                assertEquals(0, tool.waitFor());
                var other = (java.security.cert.X509Certificate) KeyStore.getInstance(
                        file.toFile(), "fixture".toCharArray()).getCertificate("other");
                var chain = new java.security.cert.X509Certificate[]{other, leaf};
                LeafPin old = new LeafPin("A", url, fingerprint);
                old.checkServerTrusted(new java.security.cert.X509Certificate[]{leaf}, "EC");
                assertThrows(java.security.cert.CertificateException.class, () -> old.checkServerTrusted(chain, "EC"));
                LeafPin updated = new LeafPin("A", url, digest(other));
                if (start.equals("-3d"))
                    assertThrows(java.security.cert.CertificateException.class, () -> updated.checkServerTrusted(chain, "EC"));
                else updated.checkServerTrusted(chain, "EC");
                Files.delete(file);
            }
        } finally {
            Files.deleteIfExists(file);
            Files.deleteIfExists(dir);
        }
    }

    @Test public void logoutExpiryAndFreshReconnect() {
        LeafPin pin = new LeafPin("A", url, fingerprint);
        status = 200;
        reply = "{\"code\":0,\"data\":{\"token\":\"one\"}}";
        Login first = pinned("A", url, pin);
        reply = "{\"code\":0}";
        Login signedOut = first.logout();
        assertEquals(LOGGED_OUT, signedOut.state);
        assertNull(signedOut.token);
        assertEquals("/api/auth/logout", route);
        assertEquals("POST", method);
        assertEquals("Bearer one", authorization);
        reply = "{\"code\":0,\"data\":{\"token\":\"two\"}}";
        Login second = pinned("A", url, pin);
        assertNull(authorization);
        assertEquals("two", second.token);
        status = 401;
        Login expired = second.logout();
        assertEquals(EXPIRED, expired.state);
        assertNull(expired.token);
    }
}
