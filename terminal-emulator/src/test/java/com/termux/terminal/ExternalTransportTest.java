package com.termux.terminal;

import org.junit.Test;

import java.lang.reflect.Proxy;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.junit.Assert.assertEquals;

public class ExternalTransportTest {
    @Test
    public void externalSessionForwardsResizeInputAndCloseWithoutLocalShell() {
        List<String> events = new ArrayList<>();
        TerminalSessionTransport transport = new TerminalSessionTransport() {
            public void resize(int columns, int rows, int width, int height) {
                events.add(columns + "x" + rows + "@" + width + "x" + height);
            }

            public void write(byte[] data, int offset, int count) {
                events.add(new String(data, offset, count, StandardCharsets.UTF_8));
            }

            public void close() {
                events.add("close");
            }
        };
        TerminalSessionClient client = (TerminalSessionClient) Proxy.newProxyInstance(
            TerminalSessionClient.class.getClassLoader(), new Class<?>[]{TerminalSessionClient.class},
            (proxy, method, args) -> {
                if (method.getName().equals("onSessionFinished")) events.add("finished");
                if (method.getName().equals("setTerminalShellPid")) throw new AssertionError("local shell");
                if (method.getReturnType() == boolean.class) return false;
                return null;
            });

        TerminalSession session = new TerminalSession(transport, 1000, client);
        session.updateSize(80, 24, 8, 16);
        session.updateSize(90, 30, 10, 20);
        byte[] bytes = "_中文_".getBytes(StandardCharsets.UTF_8);
        session.append(bytes, 1, bytes.length - 2);
        assertEquals("中文", session.getEmulator().getScreen().getTranscriptText().trim());
        session.write(bytes, 1, bytes.length - 2);
        session.finishIfRunning();
        session.finishIfRunning();
        session.write(bytes, 0, bytes.length);
        assertEquals(Arrays.asList("80x24@8x16", "90x30@10x20", "中文", "close", "finished"), events);
    }
}
