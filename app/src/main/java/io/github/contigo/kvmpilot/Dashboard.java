package io.github.contigo.kvmpilot;

import android.app.Activity;
import android.content.res.ColorStateList;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.*;
import androidx.drawerlayout.widget.DrawerLayout;

final class Dashboard {
    private final Activity activity;
    private final DrawerLayout drawer;
    private final LinearLayout page, tabs;
    private final Runnable leave, reconnect, logout, register;
    private final String name;
    private Section current;
    private static final int MINT = 0xff88e3d5, MUTED = 0xffbacbd7;

    Dashboard(Activity activity, String name, Runnable leave, Runnable reconnect,
              Runnable logout, Runnable register) {
        this.activity = activity;
        this.name = name;
        this.leave = leave;
        this.reconnect = reconnect;
        this.logout = logout;
        this.register = register;
        activity.setContentView(R.layout.dashboard);
        drawer = activity.findViewById(R.id.drawer);
        page = activity.findViewById(R.id.page);
        tabs = activity.findViewById(R.id.tabs);
        ((TextView) activity.findViewById(R.id.deviceTitle)).setText(name);
        activity.findViewById(R.id.menuButton).setOnClickListener(v -> drawer.openDrawer(Gravity.LEFT));
        // Reserve a short middle strip for the drawer. System Back remains available above and below.
        if (android.os.Build.VERSION.SDK_INT >= 29) {
            drawer.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> {
                int center = v.getHeight() / 2;
                int half = Math.min(dp(90), center);
                v.setSystemGestureExclusionRects(java.util.Collections.singletonList(
                        new android.graphics.Rect(0, center - half, dp(32), center + half)));
            });
        }
        drawer.setDrawerTitle(Gravity.LEFT, "기기 메뉴");
        LinearLayout menu = activity.findViewById(R.id.deviceActions);
        label(menu, name, 21, MINT);
        label(menu, "KVM 인증됨   ·   PC 상태 미확인\nPC 사양   알 수 없음", 15, MUTED);
        action(menu, "기기 선택", leave);
        action(menu, "재연결", reconnect);
        action(menu, "로그아웃", logout);
        label(menu, "PC 전원   ·   준비 중", 16, MINT);
        for (String command : new String[]{"켜기", "절전", "재부팅", "종료"})
            action(menu, command, null);

        for (Section tab : Section.values()) {
            Button button = new Button(activity);
            button.setText(tab.label);
            button.setTextSize(14);
            button.setPadding(0, dp(12), 0, dp(12));
            button.setMinHeight(dp(56));
            button.setOnClickListener(v -> select(tab));
            tabs.addView(button, new LinearLayout.LayoutParams(0, -2, 1));
        }
        select(Section.HOME);
    }

    void back() {
        switch (current.back(drawer.isDrawerVisible(Gravity.LEFT))) {
            case CLOSE_DRAWER -> drawer.closeDrawer(Gravity.LEFT);
            case SHOW_HOME -> select(Section.HOME);
            case LEAVE_SESSION -> leave.run();
        }
    }

    private void select(Section section) {
        current = section;
        for (int i = 0; i < tabs.getChildCount(); i++) {
            Button button = (Button) tabs.getChildAt(i);
            boolean selected = i == section.ordinal();
            button.setSelected(selected);
            button.setTextColor(selected ? MINT : MUTED);
            button.setBackgroundColor(selected ? 0xff20483f : 0xff172532);
        }
        page.removeAllViews();
        activity.findViewById(R.id.pageScroll).scrollTo(0, 0);
        switch (section) {
            case HOME -> {
                metrics();
                preview();
                label(page, "예약 작업", 18, MINT);
                label(page, "예약 기능 준비 중", 15, MUTED);
            }
            case REMOTE -> {
                preview();
                label(page, "원격 입력 및 화면 도구   ·   준비 중", 16, MINT);
                for (String tool : new String[]{"전체 화면", "키보드", "마우스", "캡처", "음소거"})
                    action(page, tool, null);
            }
            case SCRIPTS -> {
                label(page, "스크립트 목록", 20, MINT);
                label(page, "실행 대상   ·   KVM / PC\n목록 및 실행 기능 준비 중", 16, MUTED);
                for (String tool : new String[]{"등록", "편집", "삭제", "실행", "로그", "즐겨찾기"})
                    action(page, tool, null);
            }
            case SETTINGS -> {
                label(page, name, 20, MINT);
                label(page, "목록에서 연필을 눌러 주소, 포트, 인증을 변경하거나 연결을 테스트하세요.", 15, MUTED);
                action(page, "KVM 목록 및 편집", leave);
                action(page, "KVM 등록", register);
                action(page, "재연결", reconnect);
                action(page, "로그아웃", logout);
                label(page, "영상 품질 · MCP · PC 에이전트   준비 중", 15, MUTED);
                label(page, "앱 정보", 18, MINT);
                label(page, "Sipeed KVM Pilot  v0.3.0\n비공식 앱  ·  업데이트 확인 준비 중", 15, MUTED);
            }
        }
    }

    private void metrics() {
        LinearLayout strip = new LinearLayout(activity);
        strip.setGravity(Gravity.CENTER_VERTICAL);
        page.addView(strip, -1, dp(40));
        for (String key : new String[]{"CPU", "GPU", "RAM"}) {
            LinearLayout cell = new LinearLayout(activity);
            cell.setOrientation(LinearLayout.VERTICAL);
            cell.setPadding(dp(4), 0, dp(4), 0);
            strip.addView(cell, new LinearLayout.LayoutParams(0, -2, 1));
            TextView value = new TextView(activity);
            value.setText(key + "   N/A");
            value.setTextSize(13);
            value.setTextColor(MUTED);
            cell.addView(value);
            ProgressBar bar = new ProgressBar(activity, null, android.R.attr.progressBarStyleHorizontal);
            bar.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            bar.setProgressBackgroundTintList(ColorStateList.valueOf(0xff476075));
            cell.addView(bar, -1, dp(5));
        }
    }

    private void preview() {
        TextView screen = label(page, "영상 미리보기 준비 중", 16, MUTED);
        screen.setGravity(Gravity.CENTER);
        screen.setMinHeight(dp(176));
        GradientDrawable panel = new GradientDrawable();
        panel.setCornerRadius(dp(12));
        panel.setColor(0xff080e15);
        panel.setStroke(dp(1), 0xff304556);
        screen.setBackground(panel);
        label(page, "해상도   ·   알 수 없음", 14, MUTED);
    }

    private TextView label(LinearLayout parent, String text, int size, int color) {
        TextView view = new TextView(activity);
        view.setText(text);
        view.setTextSize(size);
        view.setTextColor(color);
        view.setPadding(0, dp(12), 0, dp(8));
        parent.addView(view, -1, -2);
        return view;
    }

    private void action(LinearLayout parent, String title, Runnable task) {
        Button button = new Button(activity);
        button.setText(title);
        button.setEnabled(task != null);
        button.setBackgroundTintList(ColorStateList.valueOf(task == null ? 0xff263847 : 0xff176658));
        button.setTextColor(task == null ? MUTED : 0xffffffff);
        if (task != null) button.setOnClickListener(v -> {
            // Release the drawer back callback before replacing the activity content.
            drawer.closeDrawer(Gravity.LEFT, false);
            task.run();
        });
        parent.addView(button, -1, -2);
    }

    private int dp(int value) {
        return Math.round(value * activity.getResources().getDisplayMetrics().density);
    }
}
