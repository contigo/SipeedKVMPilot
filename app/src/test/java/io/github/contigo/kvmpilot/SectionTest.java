package io.github.contigo.kvmpilot;

import org.junit.Test;
import static org.junit.Assert.assertEquals;

public class SectionTest {
    @Test public void drawerAlwaysClosesFirst() {
        for (Section tab : Section.values())
            assertEquals(Section.Back.CLOSE_DRAWER, tab.back(true));
    }

    @Test public void onlyHomeLeavesSession() {
        assertEquals(Section.Back.LEAVE_SESSION, Section.HOME.back(false));
        for (Section tab : new Section[]{Section.REMOTE, Section.SCRIPTS, Section.SETTINGS})
            assertEquals(Section.Back.SHOW_HOME, tab.back(false));
    }
}
