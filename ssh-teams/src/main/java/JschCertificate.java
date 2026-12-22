import com.jcraft.jsch.ChannelExec;
import com.jcraft.jsch.JSch;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;

public class JschCertificate {
    public static String hostname(TeamsIdentity id) throws Exception {
        var client = new JSch();
        client.setKnownHosts(id.knownHosts.toString());
        byte[] key = id.privateBytes();
        try {
            client.addIdentity("ephemeral", key,
                    id.certificate.getBytes(StandardCharsets.UTF_8), null);
        } finally {
            Arrays.fill(key, (byte) 0);
        }
        var session = client.getSession(id.user, id.host, id.port);
        session.setConfig("StrictHostKeyChecking", "yes");
        session.setConfig("PreferredAuthentications", "publickey");
        try {
            session.connect(10000);
            var exec = (ChannelExec) session.openChannel("exec");
            try {
                exec.setCommand("hostname");
                var out = exec.getInputStream();
                exec.connect(10000);
                return new String(out.readAllBytes(), StandardCharsets.UTF_8).strip();
            } finally {
                exec.disconnect();
            }
        } finally {
            session.disconnect();
            client.removeAllIdentity();
        }
    }
}
