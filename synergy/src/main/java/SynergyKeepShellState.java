import com.sshtools.client.shell.ExpectShell;
import com.sshtools.client.SshClient.SshClientBuilder;
import java.nio.file.Path;
import java.time.Duration;

public class SynergyKeepShellState {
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
            var channel = ssh.openSessionChannel();
            try {
                if (!channel.allocatePseudoTerminal("xterm").waitFor(Duration.ofSeconds(10)).isSuccess()) {
                    throw new IllegalStateException("Terminal request failed");
                }
                if (!channel.startShell().waitFor(Duration.ofSeconds(10)).isSuccess()) {
                    throw new IllegalStateException("Shell request failed");
                }
                var shell = new ExpectShell(channel, null, 10000, ExpectShell.OS.UNIX);
                shell.execute("cd /");
                String directory = shell.executeWithOutput("pwd").strip();
                if (!directory.equals("/")) throw new IllegalStateException(directory);
                System.out.println(directory);
            } finally {
                channel.close();
            }
        }
    }
}
