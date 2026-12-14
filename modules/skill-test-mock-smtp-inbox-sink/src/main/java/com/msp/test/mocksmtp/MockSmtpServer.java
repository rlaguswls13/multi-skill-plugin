package com.msp.test.mocksmtp;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.SocketException;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Lightweight RFC 5321 in-memory SMTP inbox sink server on loopback port 0 (Pure Java 21).
 */
public final class MockSmtpServer implements AutoCloseable {

    public record ReceivedEmail(String mailFrom, List<String> rcptTo, String rawData, Instant receivedAt) {
        public ReceivedEmail {
            rcptTo = List.copyOf(rcptTo);
        }

        public String subject() {
            for (String line : rawData.split("\\r?\\n")) {
                if (line.isEmpty()) break;
                if (line.toLowerCase(Locale.ROOT).startsWith("subject:")) {
                    return line.substring("subject:".length()).trim();
                }
            }
            return "";
        }
    }

    private final ServerSocket serverSocket;
    private final ExecutorService executor;
    private final AtomicBoolean running = new AtomicBoolean(true);
    private final List<ReceivedEmail> inbox = new CopyOnWriteArrayList<>();

    private MockSmtpServer(ServerSocket serverSocket) {
        this.serverSocket = serverSocket;
        this.executor = Executors.newVirtualThreadPerTaskExecutor();
        this.executor.submit(this::acceptLoop);
    }

    public static MockSmtpServer start() throws IOException {
        ServerSocket ss = new ServerSocket(0, 50, InetAddress.getByName("127.0.0.1"));
        return new MockSmtpServer(ss);
    }

    public int port() {
        return serverSocket.getLocalPort();
    }

    public List<ReceivedEmail> inbox() {
        return List.copyOf(inbox);
    }

    public void clearInbox() {
        inbox.clear();
    }

    private void acceptLoop() {
        while (running.get() && !serverSocket.isClosed()) {
            try {
                Socket client = serverSocket.accept();
                executor.submit(() -> handleClient(client));
            } catch (SocketException se) {
                if (!running.get()) {
                    return;
                }
            } catch (IOException ignored) {
                if (!running.get()) {
                    return;
                }
            }
        }
    }

    private void handleClient(Socket socket) {
        try (socket;
             BufferedReader in = new BufferedReader(new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));
             BufferedWriter out = new BufferedWriter(new OutputStreamWriter(socket.getOutputStream(), StandardCharsets.UTF_8))) {

            writeLine(out, "220 localhost MockSmtpServer ready");
            String mailFrom = null;
            List<String> rcptTo = new ArrayList<>();
            boolean inData = false;
            StringBuilder dataBuf = new StringBuilder();

            String line;
            while ((line = in.readLine()) != null) {
                if (inData) {
                    if (".".equals(line)) {
                        inData = false;
                        inbox.add(new ReceivedEmail(
                                mailFrom == null ? "" : mailFrom,
                                List.copyOf(rcptTo),
                                dataBuf.toString(),
                                Instant.now()
                        ));
                        mailFrom = null;
                        rcptTo.clear();
                        dataBuf.setLength(0);
                        writeLine(out, "250 2.0.0 OK message accepted");
                    } else {
                        String unstuffed = line.startsWith("..") ? line.substring(1) : line;
                        if (dataBuf.length() > 0) dataBuf.append("\n");
                        dataBuf.append(unstuffed);
                    }
                    continue;
                }

                String upper = line.toUpperCase(Locale.ROOT);
                if (upper.startsWith("EHLO") || upper.startsWith("HELO")) {
                    writeLine(out, "250-localhost Hello");
                    writeLine(out, "250 OK");
                } else if (upper.startsWith("MAIL FROM:")) {
                    mailFrom = extractAddress(line.substring("MAIL FROM:".length()));
                    rcptTo.clear();
                    writeLine(out, "250 2.1.0 Sender OK");
                } else if (upper.startsWith("RCPT TO:")) {
                    rcptTo.add(extractAddress(line.substring("RCPT TO:".length())));
                    writeLine(out, "250 2.1.5 Recipient OK");
                } else if (upper.equals("DATA")) {
                    inData = true;
                    dataBuf.setLength(0);
                    writeLine(out, "354 Start mail input; end with <CRLF>.<CRLF>");
                } else if (upper.equals("RSET")) {
                    mailFrom = null;
                    rcptTo.clear();
                    dataBuf.setLength(0);
                    writeLine(out, "250 OK");
                } else if (upper.equals("NOOP")) {
                    writeLine(out, "250 OK");
                } else if (upper.equals("QUIT")) {
                    writeLine(out, "221 2.0.0 Bye");
                    break;
                } else {
                    writeLine(out, "500 Command not recognized");
                }
            }
        } catch (IOException ignored) {
            // client closed
        }
    }

    private static String extractAddress(String raw) {
        String s = raw.trim();
        int lt = s.indexOf('<');
        int gt = s.indexOf('>');
        if (lt >= 0 && gt > lt) {
            return s.substring(lt + 1, gt).trim();
        }
        return s;
    }

    private static void writeLine(BufferedWriter out, String line) throws IOException {
        out.write(line);
        out.write("\r\n");
        out.flush();
    }

    @Override
    public void close() throws IOException {
        running.set(false);
        serverSocket.close();
        executor.shutdownNow();
    }
}
