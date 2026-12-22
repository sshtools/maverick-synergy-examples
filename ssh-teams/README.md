# Ephemeral OpenSSH user certificates in Java

Four client adapters use SSH Teams through [sshteam-lib](https://github.com/sshtools/sshteam-lib). A separate test runs entirely on loopback. No SSH Teams account, local SSH daemon or changes to authorized_keys are needed for the test.

| Client | Example | User key in this example |
| --- | --- | --- |
| Maverick Synergy 3.2.1 | [SynergyCertificate](src/main/java/SynergyCertificate.java) | Ed25519 |
| JSch (mwiede) 2.28.9 | [JschCertificate](src/main/java/JschCertificate.java) | Ed25519 |
| Apache MINA SSHD 2.21.0 | [MinaCertificate](src/main/java/MinaCertificate.java) | RSA 3072 |
| SSHJ 0.50.0 | [SshjCertificate](src/main/java/SshjCertificate.java) | Ed25519 |

## Reproduce on macOS or Linux

Use JDK 17, Maven 3.8.6 or later, Git and Python 3.12. From the repository root run

```sh
sh ssh-teams/build.sh
python3 -m venv .venv
.venv/bin/python -m pip install asyncssh==2.25.0
.venv/bin/python ssh-teams/verify.py
```

The script builds a pinned sshteam-lib source revision with Maverick Synergy 3.2.1 into an isolated Maven repository under target. The 0.0.1 release does not contain SshteamClient. The parent comparison build is independent.

The fixture runs the actual SshteamClient signing request against a local HTTP stub, with a synthetic device, test token and disposable CA. It checks the requested principal and host fingerprint, then signs only test keys. It does not validate device enrolment, token signatures, production policy or passkey approval. The SSH peer is an isolated AsyncSSH server. Expect sixteen PASS lines, four per client. Each valid certificate must return local-example. Expired certificates, incorrect principals and a changed host key must fail.

## Integrate with a registered device

Supply [RegisteredDevice.hostname](src/main/java/RegisteredDevice.java) with your application's registered, encrypted DeviceStore, the trusted HTTPS service URL, adapter enum, permitted SSH user, hostname, port and a dedicated known_hosts file. Use one independently verified plain host key line for this exact target. Use host for port 22 or [host]:port for another port. The server must already trust the issuing CA for the selected principal. The client machine should never hold the CA private key.

[TeamsIdentity](src/main/java/TeamsIdentity.java) creates a fresh key pair, derives the server fingerprint from that pin and sends the public key to SSH Teams. Each adapter keeps host verification enabled. Keep credentials, device keys and private key material out of logs and repositories. Temporary key data may remain in JVM memory. The SSHJ loader accepts an immutable String. Handle approval, expiry, cancellation, connection deadlines and errors in your application. The hostname operation is a demonstration, not a session lifetime policy.
