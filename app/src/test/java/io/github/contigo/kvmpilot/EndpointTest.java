package io.github.contigo.kvmpilot;

import org.junit.Test;
import static org.junit.Assert.*;

public class EndpointTest {
    @Test public void ports() {
        assertEquals(443, Endpoint.port("", false));
        assertEquals(80, Endpoint.port("", true));
        for (int n : new int[]{1,8443,65535})
            assertEquals(n, Endpoint.port(String.valueOf(n), true));
        for (String s : new String[]{"0","65536","-1","9999999999","abc"})
            assertEquals(-1, Endpoint.port(s, false));
    }
    @Test public void addresses() {
        for (String s : new String[]{"192.0.2.1","100.64.0.1","kvm","kvm-1.example.ts.net","2001:db8::1"})
            assertTrue(Endpoint.valid(s));
        for (String s : new String[]{"","a..b","-bad","1.2.3.256","01.2.3.4","https://example.org","a:80","a/b"})
            assertFalse(Endpoint.valid(s));
    }
}
