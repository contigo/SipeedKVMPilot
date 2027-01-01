package io.github.contigo.kvmpilot;

import com.google.gson.*;
import java.io.*;
import java.net.*;
import javax.net.ssl.*;
import static java.nio.charset.StandardCharsets.UTF_8;

final class Login {
    enum State {
        OK("인증 성공"), OTP("2단계 인증 필요"), DENIED("서버 응답 · 인증 거부"),
        INVALID("서버 응답 · 인증을 확인할 수 없습니다"),
        TLS("보안 연결 실패 · 기기 또는 관리자에게 인증서 지문을 다시 확인하세요"), NETWORK("연결 실패 또는 시간 초과"),
        LOGGED_OUT("로그아웃 완료"), EXPIRED("세션 만료 또는 무효"),
        HTTP("로그인에는 HTTPS가 필요합니다");

        final String message;
        State(String message) { this.message = message; }
    }

    final String profile, origin;
    final State state;
    final String token, challenge;

    private final LeafPin pin;

    private Login(String profile, String origin, State state, String value) {
        this(profile, origin, state, value, null);
    }

    private Login(String profile, String origin, State state, String value, LeafPin pin) {
        this.pin = pin;
        this.profile = profile;
        this.origin = origin;
        this.state = state;
        token = state == State.OK ? value : null;
        challenge = state == State.OTP ? value : null;
    }

    static boolean autoLogin(boolean remember, boolean auto, String user, String password) {
        return remember && auto && !user.trim().isEmpty() && !password.isEmpty();
    }

    static Login connect(String profile, String origin, String user, String password,
                         String challenge, String code, boolean test) {
        return connect(profile, origin, user, password, challenge, code, test, null);
    }

    static Login connect(String profile, String origin, String user, String password,
                         String challenge, String code, boolean test, LeafPin pin) {
        Login first = exchange(profile, origin, user, password, challenge, code, pin, null);
        if (first.state != State.NETWORK || test || challenge != null ||
                Thread.currentThread().isInterrupted()) return first;
        return exchange(profile, origin, user, password, null, null, pin, null);
    }

    static Login request(String profile, String origin, String user, String password,
                         String challenge, String code) {
        return exchange(profile, origin, user, password, challenge, code, null, null);
    }

    Login logout() {
        if (token == null || !token.matches("[A-Za-z0-9._~-]+"))
            return new Login(profile, origin, State.INVALID, null);
        return exchange(profile, origin, null, null, null, null, pin, token);
    }

    private static Login exchange(String profile, String origin, String user, String password,
                                  String challenge, String code, LeafPin pin, String bearer) {
        if (!origin.startsWith("https://")) return new Login(profile, origin, State.HTTP, null);
        JsonObject body = new JsonObject();
        if (bearer == null && challenge == null) {
            body.addProperty("username", user);
            body.addProperty("password", password);
        } else if (bearer == null) {
            body.addProperty("challenge", challenge);
            body.addProperty("code", code);
        }
        HttpsURLConnection connection = null;
        try {
            connection = (HttpsURLConnection) new URL(origin + (bearer == null ? "/api/auth/login" : "/api/auth/logout")).openConnection();
            if (pin != null) pin.bind(connection, profile, origin);
            if (bearer != null) connection.setRequestProperty("Authorization", "Bearer " + bearer);
            connection.setConnectTimeout(5000);
            connection.setReadTimeout(7000);
            connection.setInstanceFollowRedirects(false);
            connection.setUseCaches(false);
            connection.setRequestMethod("POST");
            connection.setRequestProperty("Content-Type", "application/json");
            connection.setDoOutput(true);
            byte[] bytes = body.toString().getBytes(UTF_8);
            connection.setFixedLengthStreamingMode(bytes.length);
            try (OutputStream out = connection.getOutputStream()) { out.write(bytes); }
            int status = connection.getResponseCode();
            if (status == 401 && bearer != null) return new Login(profile, origin, State.EXPIRED, null);
            if (status == 401 || status == 403) return new Login(profile, origin, State.DENIED, null);
            if (status != 200) return new Login(profile, origin, State.INVALID, null);
            try (InputStream in = connection.getInputStream()) {
                ByteArrayOutputStream buffer = new ByteArrayOutputStream();
                byte[] chunk = new byte[4096];
                for (int n; (n = in.read(chunk)) != -1;) {
                    if (buffer.size() + n > 65536) return new Login(profile, origin, State.INVALID, null);
                    buffer.write(chunk, 0, n);
                }
                return parse(profile, origin, new String(buffer.toByteArray(), UTF_8), bearer != null, pin);
            }
        } catch (SSLException | java.security.GeneralSecurityException e) {
            return new Login(profile, origin, State.TLS, null);
        } catch (IOException e) {
            return new Login(profile, origin, State.NETWORK, null);
        } finally {
            if (connection != null) connection.disconnect();
        }
    }

    private static Login parse(String profile, String origin, String json, boolean logout, LeafPin pin) {
        Login invalid = new Login(profile, origin, State.INVALID, null);
        try {
            JsonObject root = new GsonBuilder().setStrictness(Strictness.STRICT).create()
                    .fromJson(json, JsonObject.class);
            if (root == null || !root.has("code")) return invalid;
            if (!"0".equals(root.get("code").toString())) return new Login(profile, origin, State.DENIED, null);
            if (logout) return new Login(profile, origin, State.LOGGED_OUT, null);
            JsonObject data = root.getAsJsonObject("data");
            if (data == null || data.has("authDisabled") && !"false".equals(data.get("authDisabled").toString()))
                return invalid;
            boolean otp = data.has("requires2FA") && !"false".equals(data.get("requires2FA").toString());
            JsonPrimitive field = data.getAsJsonPrimitive(otp ? "challenge" : "token");
            if (field == null || !field.isString() || field.getAsString().trim().isEmpty()) return invalid;
            return new Login(profile, origin, otp ? State.OTP : State.OK, field.getAsString(), pin);
        } catch (RuntimeException malformed) {
            return invalid;
        }
    }
}
