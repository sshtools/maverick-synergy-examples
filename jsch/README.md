# JSch (mwiede fork) Java SSH and SFTP example

[Read JschRunCommandAndUpload.java](src/main/java/JschRunCommandAndUpload.java) to verify a server with known_hosts, run hostname and transfer a file over SFTP using `com.github.mwiede:jsch:2.28.9`.

Compile from this directory with `mvn clean compile` on JDK 17. Use the [repository test instructions](../README.md) to run the isolated server and all three clients. This project compiles independently.

Compare the same task in [Synergy](../synergy/), [JSch](../jsch/) and [MINA](../mina/).

## More examples

Use the same host, port, user and trusted known_hosts path as the first four arguments, with SSH_PASSWORD in the environment.

- [JschKeepShellState](src/main/java/JschKeepShellState.java) — Send cd / and pwd as a fixed batch to ChannelShell. Read the combined output until the shell exits. The expected directory is /.
- [JschRunMultipleCommands](src/main/java/JschRunMultipleCommands.java) — Run hostname and whoami through independent exec channels on one connection.
