import static java.nio.charset.StandardCharsets.UTF_8;
import static org.junit.jupiter.api.Assertions.*;

import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import org.apache.sshd.certificate.OpenSshCertificateBuilder;
import org.apache.sshd.common.config.keys.*;
import org.apache.sshd.common.file.virtualfs.VirtualFileSystemFactory;
import org.apache.sshd.common.keyprovider.KeyPairProvider;
import org.apache.sshd.server.SshServer;
import org.apache.sshd.sftp.server.SftpSubsystemFactory;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import tools.jackson.databind.json.JsonMapper;

class LoopbackTest {
    static final String HOST = "127.0.0.1";
    @TempDir Path dir;
    final String password = UUID.randomUUID().toString();
    final AtomicInteger attempts = new AtomicInteger();
    final AtomicInteger commands = new AtomicInteger();
    final SshServer server = SshServer.setUpDefaultServer();
    Path home, hosts;
    KeyPair host, ca;

    static KeyPair key() throws Exception {
        var generator = KeyPairGenerator.getInstance("EC");
        generator.initialize(256);
        return generator.generateKeyPair();
    }

    @BeforeEach void start() throws Exception {
        home = Files.createDirectory(dir.resolve("home"));
        hosts = dir.resolve("known_hosts");
        host = key();
        ca = key();
        server.setHost(HOST);
        server.setPort(0);
        // Model servers that send exit-status before EOF. MINA 2.21 defaults to
        // EOF first, which can race the 3.2.1 client opening the next channel.
        // Keep that ordering available for reproducing the interoperability issue.
        if (!Boolean.getBoolean("fixture.minaDefaultOrder")) {
            server.setChannelFactories(List.of(new org.apache.sshd.server.channel.ChannelSessionFactory() {
                @Override public org.apache.sshd.common.channel.Channel createChannel(
                        org.apache.sshd.common.session.Session session) {
                    return new org.apache.sshd.server.channel.ChannelSession() {
                        @Override protected void closeShell(int status, boolean immediate)
                                throws java.io.IOException {
                            // MINA's sendExitStatus guards against duplicate sends.
                            if (!isClosing()) sendExitStatus(status);
                            super.closeShell(status, immediate);
                        }
                    };
                }
            }));
        }
        server.setKeyPairProvider(KeyPairProvider.wrap(host));
        server.setFileSystemFactory(new VirtualFileSystemFactory(home));
        server.setSubsystemFactories(List.of(new SftpSubsystemFactory.Builder().build()));
        server.setPasswordAuthenticator((name, supplied, session) -> {
            attempts.incrementAndGet();
            return name.equals("demo") && password.equals(supplied);
        });
        server.setPublickeyAuthenticator((name, supplied, session) -> {
            long now = Instant.now().getEpochSecond();
            return name.equals("demo") && supplied instanceof OpenSshCertificate cert
                    && KeyUtils.compareKeys(ca.getPublic(), cert.getCaPubKey())
                    && cert.getPrincipals().contains(name)
                    && cert.getValidAfter() <= now && now < cert.getValidBefore();
        });
        server.setCommandFactory((channel, command) -> {
            commands.incrementAndGet();
            return new ExampleCommand(command);
        });
        server.setShellFactory(channel -> new ExampleCommand(null));
        server.start();
        pin(host);
    }

    @AfterEach void stop() throws Exception {
        server.stop(true);
    }

    void pin(KeyPair pair) throws Exception {
        String address = "[" + HOST + "]:" + server.getPort();
        Files.writeString(hosts, address + " " + PublicKeyEntry.toString(pair.getPublic()) + "\n");
    }

    // Run the actual main with only that module's runtime dependencies.
    String run(String module, String name, boolean success, String secret, String... args) throws Exception {
        Path target = Path.of("..", module, "target");
        String cp = target.resolve("classes") + java.io.File.pathSeparator
                + Files.readString(target.resolve("runtime.txt")).strip();
        if (name.equals("LocalCheck")) {
            cp = Path.of("target/test-classes") + java.io.File.pathSeparator + cp;
        }
        var command = new ArrayList<>(List.of(Path.of(System.getProperty("java.home"), "bin", "java")
                .toString(), "-cp", cp, name));
        command.addAll(List.of(args));
        var builder = new ProcessBuilder(command);
        builder.environment().remove("SSH_AUTH_SOCK");
        builder.environment().remove("SSH_PASSWORD");
        if (secret != null) builder.environment().put("SSH_PASSWORD", secret);
        Path out = dir.resolve("stdout"), err = dir.resolve("stderr");
        var child = builder.redirectOutput(out.toFile()).redirectError(err.toFile()).start();
        try {
            assertTrue(child.waitFor(30, TimeUnit.SECONDS), "Example timed out: " + name);
            assertEquals(success, child.exitValue() == 0, () -> {
                try { return Files.readString(err); } catch (Exception ignored) { return name; }
            });
            return Files.readString(out).strip().replace("\r\n", "\n");
        } finally {
            if (child.isAlive()) child.destroyForcibly().waitFor();
        }
    }

    @ParameterizedTest
    @CsvSource({
        "Synergy,trusted", "Synergy,changed", "Synergy,unknown", "Synergy,bad-password",
        "Jsch,trusted", "Jsch,changed", "Jsch,unknown", "Jsch,bad-password",
        "Mina,trusted", "Mina,changed", "Mina,unknown", "Mina,bad-password",
        "Synergy,RunMultipleCommands", "Jsch,RunMultipleCommands",
        "Synergy,KeepShellState", "Jsch,KeepShellState",
        "Synergy,CheckExitStatus", "Synergy,DownloadFile"
    })
    void example(String prefix, String scenario) throws Exception {
        String module = prefix.toLowerCase(Locale.ROOT);
        boolean download = scenario.equals("DownloadFile");
        boolean badPassword = scenario.equals("bad-password");
        boolean untrusted = scenario.equals("changed") || scenario.equals("unknown");
        if (scenario.equals("changed")) pin(key());
        if (scenario.equals("unknown")) Files.writeString(hosts, "");
        boolean success = !badPassword && !untrusted;
        String task = !success || scenario.equals("trusted") ? "RunCommandAndUpload" : scenario;
        byte[] bytes = new byte[65537];
        new SecureRandom().nextBytes(bytes);
        Path input = (download ? home : dir).resolve("input.bin");
        Files.write(input, bytes);
        Path output = (download ? dir : home).resolve("result.bin");
        String text = run(module, prefix + task, success, badPassword ? "wrong" : password,
                HOST, Integer.toString(server.getPort()), "demo", hosts.toString(),
                download ? "input.bin" : input.toString(), download ? output.toString() : "result.bin");
        if (!success) {
            assertEquals("", text);
            assertFalse(Files.exists(output));
            assertEquals(0, commands.get());
            assertEquals(badPassword, attempts.get() > 0);
        } else {
            assertEquals(1, attempts.get());
            switch (task) {
                case "RunMultipleCommands" -> assertEquals("test-host\ndemo", text);
                case "KeepShellState" -> assertEquals("/", text);
                case "CheckExitStatus" -> assertEquals("exit=1", text);
                default -> {
                    assertEquals(download ? "" : "test-host", text);
                    assertArrayEquals(bytes, Files.readAllBytes(output));
                }
            }
        }
        System.out.println(module + " " + scenario + " PASS");
    }

    @ParameterizedTest
    @CsvSource({
        "synergy,valid", "synergy,expired", "synergy,principal", "synergy,host",
        "jsch,valid", "jsch,expired", "jsch,principal", "jsch,host",
        "mina,valid", "mina,expired", "mina,principal", "mina,host",
        "sshj,valid", "sshj,expired", "sshj,principal", "sshj,host"
    })
    void certificate(String adapter, String scenario) throws Exception {
        var pinned = scenario.equals("host") ? key() : host;
        pin(pinned);
        var mapper = new JsonMapper();
        var signed = new AtomicInteger();
        var api = HttpServer.create(new InetSocketAddress(HOST, 0), 0);
        api.createContext("/api/v1/ssh/sign", exchange -> {
            try (exchange) {
                var headers = exchange.getRequestHeaders();
                var body = mapper.readTree(exchange.getRequestBody());
                if (!exchange.getRequestMethod().equals("POST")
                        || !"DPoP fixture".equals(headers.getFirst("Authorization"))
                        || headers.getFirst("DPoP") == null
                        || !"demo".equals(body.get("principal").asString())
                        || !KeyUtils.getFingerPrint(pinned.getPublic()).equals(
                                body.get("server_fingerprint").asString())) {
                    exchange.sendResponseHeaders(403, -1);
                    return;
                }
                var userKey = PublicKeyEntry.parsePublicKeyEntry(body.get("public_key").asString())
                        .resolvePublicKey(null, Map.of(), null);
                Instant now = Instant.now();
                var cert = OpenSshCertificateBuilder.userCertificate()
                        .publicKey(userKey).id("fixture").serial(1L)
                        .principals(List.of(scenario.equals("principal") ? "other" : "demo"))
                        .validAfter(now.minusSeconds(60))
                        .validBefore(now.plusSeconds(scenario.equals("expired") ? -10 : 60))
                        .sign(ca);
                byte[] response = mapper.writeValueAsBytes(Map.of("certificate", PublicKeyEntry.toString(cert)));
                exchange.getResponseHeaders().set("Content-Type", "application/json");
                exchange.sendResponseHeaders(200, response.length);
                exchange.getResponseBody().write(response);
                signed.incrementAndGet();
            } catch (Exception e) {
                throw new java.io.IOException(e);
            }
        });
        api.start();
        try {
            boolean valid = scenario.equals("valid");
            String text = run("ssh-teams", "LocalCheck", valid, null,
                    Integer.toString(api.getAddress().getPort()), dir.toString(), "demo",
                    Integer.toString(server.getPort()), adapter);
            assertEquals(1, signed.get(), "Expected one successful local signing request");
            assertEquals(valid ? 1 : 0, commands.get());
            assertEquals(valid ? "test-host" : "", text);
            System.out.println("certificate " + adapter + " " + scenario + " PASS");
        } finally {
            api.stop(0);
        }
    }
}
