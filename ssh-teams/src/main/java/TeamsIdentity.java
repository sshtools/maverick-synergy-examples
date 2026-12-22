import com.sshteam.lib.SshteamClient;
import com.sshtools.common.publickey.SshKeyPairGenerator;
import com.sshtools.common.publickey.SshKeyUtils;
import com.sshtools.common.publickey.SshPrivateKeyFileFactory;
import com.sshtools.common.ssh.SshKeyFingerprint;
import com.sshtools.common.ssh.components.SshKeyPair;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.ZoneId;

public final class TeamsIdentity {
    final SshKeyPair keys;
    final String certificate;
    final String user;
    final String host;
    final int port;
    final Path knownHosts;

    // Supply a registered SSH Teams client and a dedicated, independently
    // verified known_hosts file with a single plain host key for this target.
    public TeamsIdentity(SshteamClient teams, String user, String host, int port,
                         Path knownHosts, boolean rsa) throws Exception {
        this.user = user;
        this.host = host;
        this.port = port;
        this.knownHosts = knownHosts;
        var lines = Files.readAllLines(knownHosts);
        String target = port == 22 ? host : "[" + host + "]:" + port;
        if (lines.size() != 1 || !lines.get(0).startsWith(target + " ")) {
            throw new IllegalArgumentException("Expected one pinned key for " + target);
        }
        var serverKey = SshKeyUtils.getPublicKey(lines.get(0).substring(target.length() + 1));
        String fingerprint = SshKeyFingerprint.getFingerprint(serverKey);
        keys = rsa
                ? SshKeyPairGenerator.generateKeyPair(SshKeyPairGenerator.SSH2_RSA, 3072)
                : SshKeyPairGenerator.generateKeyPair(SshKeyPairGenerator.ED25519);
        String publicKey = SshKeyUtils.getOpenSSHFormattedKey(keys.getPublicKey()).trim();
        certificate = teams.requestCertificate(user, fingerprint, publicKey,
                rsa ? "RSA" : "ED25519", ZoneId.systemDefault().getId(),
                (id, expiry) -> System.err.println("Waiting for approval until " + expiry));
    }

    byte[] privateBytes() throws Exception {
        return SshPrivateKeyFileFactory.create(keys, null, "",
                SshPrivateKeyFileFactory.OPENSSH_FORMAT).getFormattedKey();
    }
}
