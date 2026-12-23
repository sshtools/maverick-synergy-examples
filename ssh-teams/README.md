# Ephemeral OpenSSH user certificates in Java

Four client adapters use SSH Teams through [sshteam-lib](https://github.com/sshtools/sshteam-lib). A separate test runs entirely on loopback. No SSH Teams account, local SSH daemon or changes to authorized_keys are needed for the test.

| Client | Example | User key in this example |
| --- | --- | --- |
| Maverick Synergy 3.2.1 | [SynergyCertificate](src/main/java/SynergyCertificate.java) | Ed25519 |
| JSch (mwiede) 2.28.9 | [JschCertificate](src/main/java/JschCertificate.java) | Ed25519 |
| Apache MINA SSHD 2.21.0 | [MinaCertificate](src/main/java/MinaCertificate.java) | RSA 3072 |
| SSHJ 0.50.0 | [SshjCertificate](src/main/java/SshjCertificate.java) | Ed25519 |

## Run the Java tests

From the repository root use JDK 17 and Maven 3.8.6 or later.

```
mvn clean verify
```

The POM downloads a pinned [sshteam-lib source revision](https://github.com/sshtools/sshteam-lib/tree/c0c30f0d349776c196327cdacb9f65feea803e1b), verifies its SHA-256 checksum and compiles it against Synergy 3.2.1. The public 0.0.1 artefact lacks SshteamClient.

The Java fixture runs SshteamClient against a loopback signing endpoint with test credentials and a temporary CA. It checks the requested principal and host fingerprint. Each adapter must return test-host with a valid certificate and fail on expiry, a wrong principal or an untrusted host key. Live device enrolment, token validation, production policy and approval are outside this test.

## Integrate with a registered device

Supply [RegisteredDevice.hostname](src/main/java/RegisteredDevice.java) with your application's registered, encrypted DeviceStore, the trusted HTTPS service URL, adapter enum, permitted SSH user, hostname, port and a dedicated known_hosts file. Use one independently verified plain host key line for this exact target. Use host for port 22 or [host]:port for another port. The server must already trust the issuing CA for the selected principal. The client machine should never hold the CA private key.

[TeamsIdentity](src/main/java/TeamsIdentity.java) creates a fresh key pair, derives the server fingerprint from that pin and sends the public key to SSH Teams. Each adapter keeps host verification enabled. Keep credentials, device keys and private key material out of logs and repositories. Temporary key data may remain in JVM memory. The SSHJ loader accepts an immutable String. Handle approval, expiry, cancellation, connection deadlines and errors in your application. The hostname operation is a demonstration, not a session lifetime policy.
