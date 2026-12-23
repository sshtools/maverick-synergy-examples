import com.sshteam.lib.*;
import java.nio.file.Path;
import java.security.SecureRandom;
import java.time.Instant;

// Local test only. No registered device or actual account is used.
public class LocalCheck {
    public static void main(String[] args) throws Exception {
        String endpoint = "http://127.0.0.1:" + Integer.parseInt(args[0]);
        Path temp = Path.of(args[1]);
        var signer = DpopSigner.generate();
        byte[] secret = new byte[32];
        new SecureRandom().nextBytes(secret);
        var store = new AbstractFileDeviceStore(temp.resolve("device"),
                new AesGcmDeviceStoreEncryption(url -> secret)) {};
        store.initServer(endpoint);
        store.saveDpopPrivateKey(endpoint, signer.toPrivateKeyJwkJson());
        store.saveCredentials(new DeviceCredentials(endpoint, "fixture", null,
                Instant.now().getEpochSecond() + 120, signer.getKeyId()));
        var teams = new SshteamClient(store, endpoint);
        var adapter = RegisteredDevice.Adapter.valueOf(args[4].toUpperCase(java.util.Locale.ROOT));
        var result = RegisteredDevice.run(teams, adapter, args[2], "127.0.0.1",
                Integer.parseInt(args[3]), temp.resolve("known_hosts"));
        System.out.println(result);
    }
}
