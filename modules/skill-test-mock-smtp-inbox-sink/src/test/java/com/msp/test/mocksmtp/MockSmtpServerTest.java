package com.msp.test.mocksmtp;

import org.junit.jupiter.api.Test;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class MockSmtpServerTest {

    private static List<String> sendSmtpTranscript(int port, List<String> commands) throws Exception {
        try (Socket socket = new Socket("127.0.0.1", port);
             BufferedReader in = new BufferedReader(new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));
             BufferedWriter out = new BufferedWriter(new OutputStreamWriter(socket.getOutputStream(), StandardCharsets.UTF_8))) {
            java.util.ArrayList<String> responses = new java.util.ArrayList<>();
            responses.add(in.readLine()); // 220 banner
            boolean inData = false;
            for (String cmd : commands) {
                out.write(cmd + "\r\n");
                out.flush();
                if (inData) {
                    if (".".equals(cmd)) {
                        inData = false;
                        responses.add(in.readLine());
                    }
                    continue;
                }
                String resp = in.readLine();
                responses.add(resp);
                while (resp != null && resp.length() >= 4 && resp.charAt(3) == '-') {
                    resp = in.readLine();
                    responses.add(resp);
                }
                if ("DATA".equalsIgnoreCase(cmd)) {
                    inData = true;
                }
            }
            return responses;
        }
    }

    @Test
    void receivesSingleEmailAndExtractsSubject() throws Exception {
        try (MockSmtpServer smtp = MockSmtpServer.start()) {
            List<String> res = sendSmtpTranscript(smtp.port(), List.of(
                    "EHLO client.local",
                    "MAIL FROM:<sender@example.com>",
                    "RCPT TO:<user@example.com>",
                    "DATA",
                    "Subject: Welcome Alert",
                    "",
                    "Hello from test!",
                    ".",
                    "QUIT"
            ));

            assertTrue(res.get(0).startsWith("220"));
            assertEquals(1, smtp.inbox().size());
            MockSmtpServer.ReceivedEmail email = smtp.inbox().get(0);
            assertEquals("sender@example.com", email.mailFrom());
            assertEquals(List.of("user@example.com"), email.rcptTo());
            assertEquals("Welcome Alert", email.subject());
            assertTrue(email.rawData().contains("Hello from test!"));
        }
    }

    @Test
    void supportsMultipleRecipientsAndDotUnstuffing() throws Exception {
        try (MockSmtpServer smtp = MockSmtpServer.start()) {
            sendSmtpTranscript(smtp.port(), List.of(
                    "HELO test",
                    "MAIL FROM:<noreply@app.io>",
                    "RCPT TO:<a@app.io>",
                    "RCPT TO:<b@app.io>",
                    "DATA",
                    "Subject: Multi",
                    "",
                    "..leading dot line",
                    ".",
                    "QUIT"
            ));

            MockSmtpServer.ReceivedEmail email = smtp.inbox().get(0);
            assertEquals(List.of("a@app.io", "b@app.io"), email.rcptTo());
            assertTrue(email.rawData().contains("\n.leading dot line"));
        }
    }

    @Test
    void supportsRsetAndNoopCommands() throws Exception {
        try (MockSmtpServer smtp = MockSmtpServer.start()) {
            List<String> res = sendSmtpTranscript(smtp.port(), List.of(
                    "EHLO client",
                    "MAIL FROM:<aborted@example.com>",
                    "RSET",
                    "NOOP",
                    "MAIL FROM:<final@example.com>",
                    "RCPT TO:<ok@example.com>",
                    "DATA",
                    "Subject: After Reset",
                    "",
                    "Body",
                    ".",
                    "QUIT"
            ));

            assertTrue(res.stream().anyMatch(r -> r.startsWith("250")));
            assertEquals(1, smtp.inbox().size());
            assertEquals("final@example.com", smtp.inbox().get(0).mailFrom());
        }
    }

    @Test
    void returns500ForUnknownCommand() throws Exception {
        try (MockSmtpServer smtp = MockSmtpServer.start()) {
            List<String> res = sendSmtpTranscript(smtp.port(), List.of("FOOBAR", "QUIT"));
            assertTrue(res.stream().anyMatch(r -> r.startsWith("500")));
        }
    }

    @Test
    void clearInboxEmptiesCapturedMessages() throws Exception {
        try (MockSmtpServer smtp = MockSmtpServer.start()) {
            sendSmtpTranscript(smtp.port(), List.of(
                    "HELO c", "MAIL FROM:<a@b.c>", "RCPT TO:<d@e.f>",
                    "DATA", "Subject: S", "", "B", ".", "QUIT"
            ));
            assertEquals(1, smtp.inbox().size());
            smtp.clearInbox();
            assertTrue(smtp.inbox().isEmpty());
        }
    }
}
