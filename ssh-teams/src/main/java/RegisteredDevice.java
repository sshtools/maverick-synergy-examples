import com.sshteam.lib.DeviceStore;
import com.sshteam.lib.SshteamClient;
import java.nio.file.Path;

public final class RegisteredDevice {
    public enum Adapter { SYNERGY, JSCH, MINA, SSHJ }

    // The application supplies a trusted HTTPS service URL and an existing
    // registration. Never accept a signing endpoint from an SSH peer.
    public static String hostname(DeviceStore store, String serviceUrl,
            Adapter adapter, String user, String host, int port, Path knownHosts)
            throws Exception {
        if (!"https".equalsIgnoreCase(java.net.URI.create(serviceUrl).getScheme())) {
            throw new IllegalArgumentException("SSH Teams requires HTTPS");
        }
        var teams = new SshteamClient(store, serviceUrl);
        if (!teams.isRegistered()) {
            throw new IllegalStateException("Register this device with SSH Teams first");
        }
        return run(teams, adapter, user, host, port, knownHosts);
    }

    static String run(SshteamClient teams, Adapter adapter, String user,
                      String host, int port, Path knownHosts) throws Exception {
        var identity = new TeamsIdentity(teams, user, host, port, knownHosts,
                adapter == Adapter.MINA);
        return switch (adapter) {
            case SYNERGY -> SynergyCertificate.hostname(identity);
            case JSCH -> JschCertificate.hostname(identity);
            case MINA -> MinaCertificate.hostname(identity);
            case SSHJ -> SshjCertificate.hostname(identity);
        };
    }
}
