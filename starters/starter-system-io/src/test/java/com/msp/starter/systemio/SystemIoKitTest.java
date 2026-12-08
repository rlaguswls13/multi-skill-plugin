package com.msp.starter.systemio;

import com.msp.sys.atomicfile.AtomicWriteResult;
import com.msp.sys.cliargs.CliParseResult;
import com.msp.sys.cliargs.PosixCliParser;
import com.msp.sys.dotenv.DotenvDocument;
import com.msp.sys.pathjail.PathJailGuard;
import com.msp.sys.pathjail.PathTraversalException;
import com.msp.sys.wal.WalRecord;
import com.msp.sys.wal.WriteAheadLog;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SystemIoKitTest {

    @Test
    void atomicFileWriteViaFacade(@TempDir Path tempDir) throws IOException {
        Path config = tempDir.resolve("etc/service.conf");
        AtomicWriteResult result = SystemIoKit.writeAtomically(config, "mode=production\n");

        assertEquals(16, result.bytesWritten());
        assertEquals("mode=production\n", Files.readString(config, StandardCharsets.UTF_8));
    }

    @Test
    void walAppendRecoveryAndReplayViaFacade(@TempDir Path tempDir) throws IOException {
        Path walFile = tempDir.resolve("storage/events.wal");

        try (WriteAheadLog wal = SystemIoKit.openWal(walFile)) {
            assertEquals(1, wal.appendUtf8("CREATE user=1"));
            assertEquals(2, wal.appendUtf8("GRANT user=1 role=admin"));
        }

        // Append corrupted partial tail bytes
        Files.write(walFile, new byte[]{0x01, 0x02, 0x03, 0x04}, StandardOpenOption.APPEND);

        try (WriteAheadLog recovered = SystemIoKit.openWal(walFile)) {
            assertTrue(recovered.recoveryReport().corruptionDetected());
            assertEquals(4, recovered.recoveryReport().truncatedBytes());
            List<WalRecord> records = recovered.readAll();
            assertEquals(2, records.size());
            assertEquals("GRANT user=1 role=admin", records.get(1).payloadAsUtf8());
        }
    }

    @Test
    void pathJailGuardViaFacade(@TempDir Path tempDir) throws IOException {
        PathJailGuard jail = SystemIoKit.createPathJail(tempDir);

        Path safe = SystemIoKit.resolveSafePath(tempDir, "uploads/report.csv");
        assertEquals(jail.root().resolve("uploads").resolve("report.csv"), safe);
        assertThrows(PathTraversalException.class, () -> jail.resolve("../../etc/shadow"));
        assertThrows(PathTraversalException.class, () -> jail.resolve("file\0.txt"));
    }

    @Test
    void dotenvParsingAndFileLoadingViaFacade(@TempDir Path tempDir) throws IOException {
        Path envFile = tempDir.resolve(".env");
        SystemIoKit.writeAtomically(envFile, """
                export SERVICE_HOST=127.0.0.1
                SERVICE_PORT=8080
                BASE_URL="http://${SERVICE_HOST}:${SERVICE_PORT}/${API_VER:-v1}"
                """);

        DotenvDocument doc = SystemIoKit.loadDotenvFile(envFile, Map.of("API_VER", "v2"));

        assertEquals("127.0.0.1", doc.get("SERVICE_HOST"));
        assertEquals(8080, doc.getInt("SERVICE_PORT", 0));
        assertEquals("http://127.0.0.1:8080/v2", doc.get("BASE_URL"));
    }

    @Test
    void posixCliParsingViaFacade() {
        CliParseResult quick = SystemIoKit.parseCliArgs("--config=.env", "-vf", "--", "--raw-arg");
        assertEquals(Optional.of(".env"), quick.option("config"));
        assertTrue(quick.hasFlag("v"));
        assertTrue(quick.hasFlag("f"));
        assertEquals(List.of("--raw-arg"), quick.positionals());
    }

    @Test
    void endToEndCliConfigJailAtomicSaveAndWalAuditPipeline(@TempDir Path tempDir) throws IOException {
        // 1. Parse CLI arguments for a server bootstrap subcommand
        PosixCliParser parser = SystemIoKit.cliParserBuilder()
                .subcommands("init", "serve")
                .option("env-file", 'e', ".env", "Relative .env file inside workspace")
                .option("wal-file", 'w', "data/audit.wal", "Relative WAL path")
                .flag("strict", 's', "Strict mode")
                .allowUnknownOptions(false)
                .build();

        CliParseResult cli = parser.parseArgs("serve", "-s", "--env-file", "config/prod.env");
        assertEquals(Optional.of("serve"), cli.subcommand());
        assertTrue(cli.hasFlag("strict"));

        // 2. Confine all paths inside workspace jail
        PathJailGuard jail = SystemIoKit.createPathJail(tempDir);
        Path envPath = jail.resolve(cli.optionOrDefault("env-file", ".env"));
        Path walPath = jail.resolve(cli.optionOrDefault("wal-file", "data/audit.wal"));

        // 3. Atomically write .env file and load it back
        SystemIoKit.writeAtomically(envPath, """
                # Production config
                APP_ENV=prod
                DB_POOL=${POOL_SIZE:-16}
                """);
        DotenvDocument env = SystemIoKit.loadDotenvFile(envPath);
        assertEquals("prod", env.get("APP_ENV"));
        assertEquals(16, env.getInt("DB_POOL", 4));

        // 4. Record startup event in WAL and verify replay
        try (WriteAheadLog wal = SystemIoKit.openWal(walPath)) {
            long seq = wal.appendUtf8("BOOT subcommand=" + cli.subcommand().orElse("") + " env=" + env.get("APP_ENV"));
            assertEquals(1, seq);
            assertEquals("BOOT subcommand=serve env=prod", wal.readAll().get(0).payloadAsUtf8());
        }
    }
}
