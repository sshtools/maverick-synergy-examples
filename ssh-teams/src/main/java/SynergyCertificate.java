import com.sshtools.client.SshClient.SshClientBuilder;
import com.sshtools.common.publickey.SshKeyUtils;
import com.sshtools.common.ssh.components.SshKeyPair;
import java.time.Duration;

public class SynergyCertificate {
    public static String hostname(TeamsIdentity id) throws Exception {
        var certificate = SshKeyUtils.getPublicKey(id.certificate);
        var identity = SshKeyPair.getKeyPair(id.keys.getPrivateKey(), certificate);
        try (var ssh = SshClientBuilder.create()
                .withHostname(id.host).withPort(id.port).withUsername(id.user)
                .withConnectTimeout(Duration.ofSeconds(10))
                .withKnownHosts(id.knownHosts).withIdentities(identity).build()) {
            if (!ssh.isAuthenticated()) {
                throw new IllegalStateException("Certificate authentication failed");
            }
            return ssh.executeCommand("hostname").strip();
        }
    }
}
