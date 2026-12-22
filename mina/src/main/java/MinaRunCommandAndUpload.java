import org.apache.sshd.client.SshClient;
import org.apache.sshd.client.keyverifier.KnownHostsServerKeyVerifier;
import org.apache.sshd.client.keyverifier.RejectAllServerKeyVerifier;
import org.apache.sshd.sftp.client.SftpClientFactory;
import java.nio.file.Path;
import java.time.Duration;

public class MinaRunCommandAndUpload {
    public static void main(String[] args) throws Exception {
        String host = args[0];
        int port = Integer.parseInt(args[1]);
        String user = args[2];
        String password = java.util.Objects.requireNonNull(System.getenv("SSH_PASSWORD"));
        var timeout = Duration.ofSeconds(10);
        try (var client = SshClient.setUpDefaultClient()) {
            client.setServerKeyVerifier(new KnownHostsServerKeyVerifier(
                    RejectAllServerKeyVerifier.INSTANCE, Path.of(args[3])));
            client.start();
            try (var session = client.connect(user, host, port).verify(timeout).getSession()) {
                session.addPasswordIdentity(password);
                session.auth().verify(timeout);
                System.out.println(session.executeRemoteCommand("hostname", timeout).strip());
                try (var sftp = SftpClientFactory.instance().createSftpClient(session)) {
                    sftp.put(Path.of(args[4]), args[5]);
                }
            }
        }
    }
}
