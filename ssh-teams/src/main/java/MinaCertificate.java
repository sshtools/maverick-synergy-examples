import java.security.KeyPair;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import org.apache.sshd.client.SshClient;
import org.apache.sshd.client.auth.pubkey.UserAuthPublicKeyFactory;
import org.apache.sshd.client.keyverifier.KnownHostsServerKeyVerifier;
import org.apache.sshd.client.keyverifier.RejectAllServerKeyVerifier;
import org.apache.sshd.common.config.keys.PublicKeyEntry;
import org.apache.sshd.common.config.keys.OpenSshCertificate;
import org.apache.sshd.common.keyprovider.KeyIdentityProvider;

public class MinaCertificate {
    public static String hostname(TeamsIdentity id) throws Exception {
        var entry = PublicKeyEntry.parsePublicKeyEntry(id.certificate);
        var cert = entry.resolvePublicKey(null, Map.of(), null);
        if (!(cert instanceof OpenSshCertificate)) {
            throw new IllegalArgumentException("Expected an OpenSSH certificate");
        }
        var identity = new KeyPair(cert, id.keys.getPrivateKey().getJCEPrivateKey());
        var timeout = Duration.ofSeconds(10);
        try (var client = SshClient.setUpDefaultClient()) {
            client.setServerKeyVerifier(new KnownHostsServerKeyVerifier(
                    RejectAllServerKeyVerifier.INSTANCE, id.knownHosts));
            client.setUserAuthFactories(List.of(UserAuthPublicKeyFactory.INSTANCE));
            client.setKeyIdentityProvider(KeyIdentityProvider.EMPTY_KEYS_PROVIDER);
            client.start();
            try (var session = client.connect(id.user, id.host, id.port)
                    .verify(timeout).getSession()) {
                session.addPublicKeyIdentity(identity);
                session.auth().verify(timeout);
                return session.executeRemoteCommand("hostname", timeout).strip();
            }
        }
    }
}
