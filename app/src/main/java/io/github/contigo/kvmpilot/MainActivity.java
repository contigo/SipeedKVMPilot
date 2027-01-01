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
        setContentView(R.layout.main);
        try {
            vault = new Vault(this);
            profiles = vault.read();
            render();
            findViewById(R.id.add).setOnClickListener(v -> form(-1));
        } catch (Exception error) {
            findViewById(R.id.add).setEnabled(false);
            message("저장소 오류", "프로필을 열 수 없습니다. 기존 데이터를 유지합니다.");
        }
    }

    private void message(String title, String body) {
        new AlertDialog.Builder(this).setTitle(title).setMessage(body)
                .setPositiveButton("확인", null).show();
    }

    private void preview(String title, String endpoint) {
        message(title, endpoint + "\n상태 미확인 · 실제 연결 및 인증은 v0.2.0부터 지원합니다.");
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
            connect.setOnClickListener(v -> preview(name + " 접속", url));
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
            vault.write(next);
            profiles = next;
            dialog.dismiss();
            render();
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
        Switch http = f.findViewById(R.id.http);
        CheckBox remember = f.findViewById(R.id.remember), auto = f.findViewById(R.id.auto);
        CheckBox show = f.findViewById(R.id.show);
        name.setText(old.optString("name"));
        host.setText(old.optString("host"));
        user.setText(old.optString("user"));
        if (old.has("secret")) password.setHint("비밀번호 (비우면 기존 값 유지)");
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
            v.setText(on ? "HTTP · 암호화되지 않아 노출 위험" : "HTTPS");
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
            if (v.getId() == R.id.test) {
                preview("연결 테스트", address(http.isChecked(), target, number));
                return;
            }
            try {
                JSONObject p = new JSONObject().put("id", index < 0 ? UUID.randomUUID().toString() : old.getString("id"))
                        .put("name", label).put("host", target).put("port", number)
                        .put("custom", !raw.isEmpty()).put("http", http.isChecked())
                        .put("remember", remember.isChecked()).put("auto", auto.isChecked());
                if (remember.isChecked()) {
                    p.put("user", user.getText().toString());
                    if (password.length() > 0) p.put("secret", password.getText().toString());
                    else if (old.has("secret")) p.put("secret", old.getString("secret"));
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
