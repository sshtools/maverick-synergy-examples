import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import net.schmizz.sshj.SSHClient;

public class SshjCertificate {
    public static String hostname(TeamsIdentity id) throws Exception {
        try (var client = new SSHClient()) {
            client.loadKnownHosts(id.knownHosts.toFile());
            client.setConnectTimeout(10000);
            client.setTimeout(10000);
            client.connect(id.host, id.port);
            byte[] key = id.privateBytes();
            try {
                var provider = client.loadKeys(
                        new String(key, StandardCharsets.US_ASCII), id.certificate, null);
                client.authPublickey(id.user, provider);
            } finally {
                Arrays.fill(key, (byte) 0);
            }
            try (var session = client.startSession();
                 var command = session.exec("hostname")) {
                return new String(command.getInputStream().readAllBytes(),
                        StandardCharsets.UTF_8).strip();
            }
        }
    }
}
