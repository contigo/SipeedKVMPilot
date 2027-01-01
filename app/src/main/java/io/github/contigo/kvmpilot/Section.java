package io.github.contigo.kvmpilot;

enum Section {
    HOME("홈"), REMOTE("원격제어"), SCRIPTS("스크립트"), SETTINGS("설정");

    final String label;

    Section(String label) {
        this.label = label;
    }

    enum Back { CLOSE_DRAWER, SHOW_HOME, LEAVE_SESSION }

    Back back(boolean drawerVisible) {
        if (drawerVisible) return Back.CLOSE_DRAWER;
        return this == HOME ? Back.LEAVE_SESSION : Back.SHOW_HOME;
    }
}
