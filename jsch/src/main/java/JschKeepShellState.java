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
                var reader = new java.io.BufferedReader(new java.io.InputStreamReader(
                        shell.getInputStream(), StandardCharsets.UTF_8));
                var input = shell.getOutputStream();
                shell.connect(10000);
                // Delimit each response on the shared stream for these fixed commands.
                for (String command : new String[] {"cd /", "pwd"}) {
                    String marker = java.util.UUID.randomUUID().toString();
                    String line = command + "; echo " + marker + ":$?\n";
                    input.write(line.getBytes(StandardCharsets.UTF_8));
                    input.flush();
                    String result;
                    while ((result = reader.readLine()) != null
                            && !result.startsWith(marker + ":")) {
                        System.out.println(result);
                    }
                    if (result == null) throw new java.io.EOFException();
                    int status = Integer.parseInt(result.substring(marker.length() + 1));
                    if (status != 0) {
                        throw new IllegalStateException("Command failed");
                    }
                }
            } finally {
                shell.disconnect();
            }
        } finally {
            session.disconnect();
        }
    }
}
