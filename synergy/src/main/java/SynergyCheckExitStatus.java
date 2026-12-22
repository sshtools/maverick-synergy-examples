import com.sshtools.client.SshClient.SshClientBuilder;
import java.nio.file.Path;
import java.time.Duration;

public class SynergyCheckExitStatus {
    public static void main(String[] args) throws Exception {
        String host = args[0];
        int port = Integer.parseInt(args[1]);
        String user = args[2];
        String password = java.util.Objects.requireNonNull(System.getenv("SSH_PASSWORD"));
        try (var ssh = SshClientBuilder.create()
                .withHostname(host).withPort(port).withUsername(user)
                .withConnectTimeout(Duration.ofSeconds(10))
                .withKnownHosts(Path.of(args[3]))
                .withPassword(password).build()) {
            if (!ssh.isAuthenticated()) {
                throw new IllegalStateException("Authentication failed");
            }
            int status = ssh.executeCommandWithResult("false");
            System.out.println("exit=" + status);
        }
    }
}
