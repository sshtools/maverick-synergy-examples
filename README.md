# Java SSH examples with Maverick Synergy, JSch, Apache MINA SSHD and SSHJ

Use **JDK 17 and Maven 3.8.6 or later**. Download this project and run one command from the directory containing the top-level pom.xml.

```
mvn clean verify
```

Maven compiles the examples and runs 34 loopback tests. No SSH account, external SSH server or SSH Teams registration is needed. The first build needs access to Maven Central and GitHub for the pinned SSH Teams library source.

| Project | Examples |
| --- | --- |
| [Maverick Synergy](synergy/) | Execute commands, keep shell state, read exit status, upload and download |
| [JSch (mwiede)](jsch/) | Execute commands, retain state with ChannelShell, upload |
| [Apache MINA SSHD](mina/) | Execute a command and upload a file |
| [SSH Teams](ssh-teams/) | Use short-lived certificates with all three libraries and SSHJ |
| [Verification](verification/src/test/java/) | Java SSH and SFTP server, local certificate issuer and JUnit tests |

## Run a single example

The client projects are standalone. For a real server, set SSH_PASSWORD in your process environment and supply the host, port, username and path to a trusted known_hosts file. For example, run this from the repository root after replacing the placeholder arguments.

```
mvn -f synergy/pom.xml compile exec:java -Dexec.mainClass=SynergyRunMultipleCommands "-Dexec.args=host.example 22 demo /path/to/known_hosts"
```

Use a trusted server key obtained independently. Keep passwords out of command lines and source control. An upload or download may replace an existing file. Use new destinations.

## What verification covers

The test module starts an embedded Apache MINA SSHD server on 127.0.0.1 with a temporary ECDSA P-256 host key. Each example runs in a separate Java process with its own module’s runtime dependencies and a 30-second deadline.

- Twelve command and SFTP checks cover the hostname result, a 65,537-byte binary upload, changed and unknown host keys and an incorrect password.
- Six further checks cover multiple commands, directory state, direct exec exit status and a binary download. A small Java command handler models the supported shell interactions. It does not execute operating-system commands or test POSIX shell implementations.
- Sixteen [certificate checks](ssh-teams/) cover four clients using a local Java signing service.

To run just one group, add `-Dtest=LoopbackTest#example` or `-Dtest=LoopbackTest#certificate` and `-Dsurefire.failIfNoSpecifiedTests=false` to the Maven command.

### Channel close ordering

The embedded server sends exit status before EOF. With MINA SSHD 2.21.0’s default EOF-first sequence, the 3.2.1 Synergy client can disconnect when moving from exec to SFTP on the same connection. To investigate that behaviour separately run `mvn clean verify -Dfixture.minaDefaultOrder=true`. The combined upload check may fail or time out in this mode.
