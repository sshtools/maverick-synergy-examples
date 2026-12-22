import com.jcraft.jsch.ChannelExec;
import com.jcraft.jsch.JSch;
import java.nio.charset.StandardCharsets;

public class JschRunMultipleCommands {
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
            for (String command : new String[] {"hostname", "whoami"}) {
                var exec = (ChannelExec) session.openChannel("exec");
                try {
                    exec.setCommand(command);
                    var output = exec.getInputStream();
                    exec.connect(10000);
                    System.out.println(new String(output.readAllBytes(),
                            StandardCharsets.UTF_8).strip());
                } finally {
                    exec.disconnect();
                }
            }
        } finally {
            session.disconnect();
        }
    }
}
