package io.github.contigo.kvmpilot;

import android.app.*;
import android.os.Bundle;
import android.view.*;
import android.widget.*;
import android.text.method.PasswordTransformationMethod;
import org.json.*;
import java.util.UUID;

public class MainActivity extends Activity {
    private Vault vault;
    private JSONArray profiles;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);

        try {
            vault = new Vault(this);
            profiles = vault.read();
            showProfiles();

        } catch (Exception error) {
            setContentView(R.layout.main);
            findViewById(R.id.add).setEnabled(false);
            message("저장소 오류", "프로필을 열 수 없습니다. 기존 데이터를 유지합니다.");
        }
    }

    private void message(String title, String body) {
        new AlertDialog.Builder(this).setTitle(title).setMessage(body)
                .setPositiveButton("확인", null).show();
    }

    private final java.util.concurrent.ExecutorService worker =
            java.util.concurrent.Executors.newSingleThreadExecutor();
    private Login session;
    private int generation;
    private AlertDialog active;
    private java.util.concurrent.Future<?> pending;

    private Dashboard dashboard;
    private Runnable unregisterBack;

    private void showProfiles() {
        setContentView(R.layout.main);
        render();
        findViewById(R.id.add).setOnClickListener(v -> form(-1));
    }

    @android.annotation.TargetApi(33)
    private void registerBack() {
        android.window.OnBackInvokedCallback callback = dashboard::back;
        getOnBackInvokedDispatcher().registerOnBackInvokedCallback(
                android.window.OnBackInvokedDispatcher.PRIORITY_DEFAULT, callback);
        unregisterBack = () -> getOnBackInvokedDispatcher().unregisterOnBackInvokedCallback(callback);
    }

    @Override public void onBackPressed() {
        if (dashboard != null) dashboard.back();
        else super.onBackPressed();
    }

    private void clearLogin() {
        if (dashboard != null) {
            if (unregisterBack != null) unregisterBack.run();
            unregisterBack = null;
            dashboard = null;
            showProfiles();
        }
        generation++;
        session = null;
        if (pending != null) pending.cancel(true);
        pending = null;
        if (active != null) active.dismiss();
        active = null;
    }

    @Override protected void onStop() {
        clearLogin();
        super.onStop();
    }

    @Override protected void onDestroy() {
        worker.shutdownNow();
        super.onDestroy();
    }

    private EditText field(String hint, boolean secret) {
        EditText input = new EditText(this);
        input.setHint(hint);
        input.setSingleLine(true);
        input.setSaveEnabled(false);
        input.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO);
        input.setInputType(secret ? android.text.InputType.TYPE_CLASS_TEXT |
                android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD : android.text.InputType.TYPE_CLASS_TEXT);
        return input;
    }

    private void connect(JSONObject p, String url, boolean test, String user, String password) {
        clearLogin();
        if (p.optBoolean("http")) {
            message("접속", Login.State.HTTP.message);
            return;
        }
        if (Login.autoLogin(p.optBoolean("remember"), p.optBoolean("auto"), user, password)
                || (test && !user.isEmpty() && !password.isEmpty())) {
            submitLogin(p, url, test, user, password, null, null);
            return;
        }
        LinearLayout fields = new LinearLayout(this);
        fields.setOrientation(LinearLayout.VERTICAL);
        EditText account = field("사용자 이름", false);
        account.setText(user);
        EditText secret = field(password.isEmpty() ? "비밀번호" : "비우면 저장된 비밀번호 사용", true);
        fields.addView(account);
        fields.addView(secret);
        active = new AlertDialog.Builder(this).setTitle(p.optString("name")).setMessage(url)
                .setView(fields).setNegativeButton("취소", null).setPositiveButton("로그인", null).create();
        active.getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        active.setOnDismissListener(d -> { if (active == d) active = null; });
        active.show();
        active.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String name = account.getText().toString().trim();
            String pass = secret.getText().toString();
            if (pass.isEmpty() && name.equals(user)) pass = password;
            if (name.isEmpty()) { account.setError("사용자 이름 필요"); return; }
            if (pass.isEmpty()) { secret.setError("비밀번호 필요"); return; }
            submitLogin(p, url, test, name, pass, null, null);
        });
    }

    private void submitLogin(JSONObject p, String url, boolean test, String user, String password,
                             String challenge, String code) {
        clearLogin();
        int ticket = generation;
        String title = (test ? "연결 테스트 · " : "") + p.optString("name");
        active = new AlertDialog.Builder(this).setTitle(title)
                .setMessage(url + "\n인증 중…")
                .setNegativeButton("취소", (d,w) -> clearLogin()).setOnCancelListener(d -> clearLogin()).show();
        String id = p.optString("id");
        LeafPin pin;
        try {
            pin = p.has("pin") ? new LeafPin(id, p.getString("pinOrigin"), p.getString("pin")) : null;
        } catch (JSONException | IllegalArgumentException invalid) {
            clearLogin();
            message(title, Login.State.TLS.message);
            return;
        }
        pending = worker.submit(() -> {
            Login result = Login.connect(id, url, user, password, challenge, code, test, pin);
            runOnUiThread(() -> {
                if (ticket != generation || isFinishing() || isDestroyed()) return;
                active.dismiss();
                if (result.state == Login.State.OTP && challenge == null) {
                    EditText otp = field("인증 코드", true);
                    active = new AlertDialog.Builder(this).setTitle(title).setMessage("2단계 인증")
                            .setView(otp).setNegativeButton("취소", null)
                            .setPositiveButton("확인", (d,w) -> submitLogin(p, url, test, null, null,
                                    result.challenge, otp.getText().toString().trim())).create();
                    active.getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
                    active.show();
                } else if (result.state == Login.State.OK && !test) {
                    session = result;
                    dashboard = new Dashboard(this, p.optString("name"), this::clearLogin,
                            () -> connect(p, url, false, p.optString("user"), p.optString("secret")),
                            this::logout, () -> { clearLogin(); form(-1); });
                    if (android.os.Build.VERSION.SDK_INT >= 33) registerBack();
                } else {
                    active = new AlertDialog.Builder(this).setTitle(title)
                            .setMessage(url + "\n" + result.state.message).setPositiveButton("확인", null).show();
                }
            });
        });
    }

    private void logout() {
        Login current = session;
        clearLogin();
        if (current == null) return;
        int ticket = generation;
        pending = worker.submit(() -> {
            Login result = current.logout();
            runOnUiThread(() -> {
                if (ticket == generation && !isFinishing() && !isDestroyed())
                    message("로그아웃", result.state.message +
                            (result.state == Login.State.LOGGED_OUT || result.state == Login.State.EXPIRED
                                    ? "" : "\n로컬 세션만 삭제됨"));
            });
        });
    }

    private String address(boolean http, String host, int port) {
        return (http ? "http://" : "https://") +
                (host.contains(":") ? "[" + host + "]" : host) + ":" + port;
    }

    private void render() {
        LinearLayout list = findViewById(R.id.list);
        list.removeAllViews();
        if (profiles.length() == 0) {
            TextView empty = new TextView(this);
            empty.setText("등록된 KVM이 없습니다.\n아래 버튼으로 첫 기기를 등록하세요.");
            empty.setTextSize(17);
            list.addView(empty);
        }
        for (int i = 0; i < profiles.length(); i++) {
            int index = i;
            JSONObject p = profiles.optJSONObject(i);
            View row = getLayoutInflater().inflate(R.layout.row, list, false);
            String name = p.optString("name");
            String url = address(p.optBoolean("http"), p.optString("host"), p.optInt("port"));
            Button connect = row.findViewById(R.id.connect);
            connect.setText(name + "\n" + url + "\n미확인");
            connect.setOnClickListener(v -> connect(p, url, false, p.optString("user"), p.optString("secret")));
            View edit = row.findViewById(R.id.edit);
            edit.setContentDescription(name + " 편집");
            edit.setOnClickListener(v -> form(index));
            list.addView(row);
        }
    }

    private void persist(int index, JSONObject value, AlertDialog dialog) {
        try {
            JSONArray next = new JSONArray(profiles.toString());
            if (value == null) next.remove(index);
            else if (index < 0) next.put(value);
            else next.put(index, value);
            clearLogin();
            vault.write(next);
            profiles = next;
            dialog.dismiss();
            showProfiles();
        } catch (Exception error) {
            message("저장 실패", "보안 저장소를 확인하세요.");
        }
    }

    private void form(int index) {
        JSONObject old = index < 0 ? new JSONObject() : profiles.optJSONObject(index);
        View f = getLayoutInflater().inflate(R.layout.form, null);
        EditText name = f.findViewById(R.id.name), host = f.findViewById(R.id.host),
                port = f.findViewById(R.id.port), user = f.findViewById(R.id.user),
                password = f.findViewById(R.id.password);
        EditText fingerprint = f.findViewById(R.id.fingerprint);
        fingerprint.setText(old.optString("pin"));
        Switch http = f.findViewById(R.id.http);
        CheckBox remember = f.findViewById(R.id.remember), auto = f.findViewById(R.id.auto);
        CheckBox show = f.findViewById(R.id.show);
        name.setText(old.optString("name"));
        host.setText(old.optString("host"));
        user.setText(old.optString("user"));
        if (old.has("secret")) password.setHint("주소·계정이 같으면 빈칸으로 기존 값 유지");
        show.setOnCheckedChangeListener((v, on) -> password.setTransformationMethod(
                on ? null : PasswordTransformationMethod.getInstance()));
        remember.setChecked(old.optBoolean("remember"));
        auto.setEnabled(remember.isChecked());
        auto.setChecked(old.optBoolean("auto"));
        remember.setOnCheckedChangeListener((v, on) -> {
            auto.setEnabled(on);
            if (!on) auto.setChecked(false);
        });
        http.setOnCheckedChangeListener((v, on) -> {
            v.setText(on ? "HTTP · 암호화되지 않아 로그인 불가" : "HTTPS");
            port.setHint(on ? "포트 (기본 80)" : "포트 (기본 443)");
        });
        port.setHint("포트 (기본 443)");
        http.setChecked(old.optBoolean("http"));
        if (old.optBoolean("custom")) port.setText(old.optString("port"));
        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle(index < 0 ? "KVM 등록" : "KVM 편집").setView(f)
                .setNegativeButton("취소", null).setPositiveButton("저장", null).create();
        dialog.getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        dialog.show();
        View remove = f.findViewById(R.id.remove);
        remove.setVisibility(index < 0 ? View.GONE : View.VISIBLE);
        remove.setOnClickListener(v -> new AlertDialog.Builder(this)
                .setMessage(old.optString("name") + " 기기와 저장한 로그인 정보를 삭제할까요?")
                .setNegativeButton("취소", null)
                .setPositiveButton("삭제", (d, which) -> persist(index, null, dialog)).show());
        View.OnClickListener submit = v -> {
            String label = name.getText().toString().trim();
            String target = host.getText().toString().trim();
            String raw = port.getText().toString();
            int number = Endpoint.port(raw, http.isChecked());
            if (label.isEmpty()) { name.setError("이름을 입력하세요"); name.requestFocus(); return; }
            if (!Endpoint.valid(target)) { host.setError("IP 또는 호스트명을 확인하세요"); host.requestFocus(); return; }
            if (number < 0) { port.setError("1~65535"); port.requestFocus(); return; }
            String origin = address(http.isChecked(), target, number);
            String hex = fingerprint.getText().toString().trim();
            try {
                if (!hex.isEmpty()) hex = LeafPin.normalize(hex);
                if (old.has("pin") && (hex.isEmpty() ||
                        (!origin.equals(old.optString("pinOrigin")) && hex.equals(old.optString("pin"))))) {
                    fingerprint.setError("새 주소는 별도 프로필로 등록하세요. 기존 지문을 제거할 수 없습니다.");
                    fingerprint.requestFocus();
                    return;
                }
                if (!hex.isEmpty() && http.isChecked()) throw new IllegalArgumentException();
            } catch (IllegalArgumentException invalid) {
                fingerprint.setError("HTTPS와 SHA-256 지문 64자리를 확인하세요");
                fingerprint.requestFocus();
                return;
            }
            String account = user.getText().toString().trim();
            String pass = password.getText().toString();
            boolean same = target.equals(old.optString("host")) && number == old.optInt("port")
                    && http.isChecked() == old.optBoolean("http") && account.equals(old.optString("user"));
            same &= hex.equals(old.optString("pin"));
            if (pass.isEmpty() && same) pass = old.optString("secret");
            try {
                JSONObject p = new JSONObject().put("id", index < 0 ? UUID.randomUUID().toString() : old.getString("id"))
                        .put("name", label).put("host", target).put("port", number)
                        .put("custom", !raw.isEmpty()).put("http", http.isChecked())
                        .put("remember", remember.isChecked()).put("auto", auto.isChecked());
                if (!hex.isEmpty()) p.put("pin", hex).put("pinOrigin", origin);
                if (v.getId() == R.id.test) {
                    connect(p, address(http.isChecked(), target, number), true, account, pass);
                    return;
                }
                if (remember.isChecked()) {
                    if (auto.isChecked() && (account.isEmpty() || pass.isEmpty())) {
                        password.setError("자동 로그인에는 사용자 이름과 비밀번호가 필요합니다");
                        return;
                    }
                    p.put("user", account);
                    if (!pass.isEmpty()) p.put("secret", pass);
                }
                persist(index, p, dialog);
            } catch (JSONException error) {
                message("저장 실패", "프로필을 확인하세요.");
            }
        };
        f.findViewById(R.id.test).setOnClickListener(submit);
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(submit);
    }
}
