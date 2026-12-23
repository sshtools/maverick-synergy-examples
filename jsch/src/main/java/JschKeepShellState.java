import com.jcraft.jsch.ChannelShell;
import com.jcraft.jsch.JSch;
import java.nio.charset.StandardCharsets;

public class JschKeepShellState {
    public static void main(String[] args) throws Exception {
        String host = args[0];
        int port = Integer.parseInt(args[1]);
        String user = args[2];
        String password = java.util.Objects.requireNonNull(System.getenv("SSH_PASSWORD"));
        var jsch = new JSch();
        jsch.setKnownHosts(args[3]);
        var session = jsch.getSession(user, host, port);
        session.setConfig("StrictHostKeyChecking", "yes");
        session.setPassword(password);
        try {
            session.connect(10000);
            var shell = (ChannelShell) session.openChannel("shell");
            shell.setPty(false);
            try {
                var output = shell.getInputStream();
                var input = shell.getOutputStream();
                shell.connect(10000);
                // Send the whole batch and read one stream until the shell exits.
                input.write("cd / || exit 1\npwd\nexit\n".getBytes(StandardCharsets.UTF_8));
                input.flush();
                output.transferTo(System.out);
            } finally {
                shell.disconnect();
            }
        } finally {
            session.disconnect();
        }
    }
}
