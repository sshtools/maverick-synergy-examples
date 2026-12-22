# Maverick Synergy Java SSH and SFTP example

[Read SynergyRunCommandAndUpload.java](src/main/java/SynergyRunCommandAndUpload.java) to verify a server with known_hosts, run hostname and transfer a file over SFTP using `com.sshtools:maverick-synergy-client:3.2.1`.

Compile from this directory with `mvn clean compile` on JDK 17. Use the [repository test instructions](../README.md) to run the isolated server and all three clients. This project compiles independently.

Compare the same task in [Synergy](../synergy/), [JSch](../jsch/) and [MINA](../mina/).

## More examples

Use the same host, port, user and trusted known_hosts path as the first four arguments, with SSH_PASSWORD in the environment.

- [SynergyCheckExitStatus](src/main/java/SynergyCheckExitStatus.java) — Read the exit status of false. Expect exit=1.
- [SynergyDownloadFile](src/main/java/SynergyDownloadFile.java) — Download a binary file. Supply a remote source and a fresh local destination as arguments five and six.
- [SynergyKeepShellState](src/main/java/SynergyKeepShellState.java) — Run cd / and pwd in one POSIX shell. Expect / even though the shell starts in a temporary directory.
- [SynergyRunMultipleCommands](src/main/java/SynergyRunMultipleCommands.java) — Run hostname and whoami through independent exec channels on one connection.
