# Maverick Synergy Java SSH and SFTP example

[Read SynergyExample.java](src/main/java/SynergyExample.java) to verify a server with known_hosts, run hostname and transfer a file over SFTP using `com.sshtools:maverick-synergy-client:3.2.1`.

Compile from this directory with `mvn clean compile` on JDK 17. Use the [repository test instructions](../README.md) to run the isolated server and all three clients. This project compiles independently.

Compare the same task in [Synergy](../synergy/), [JSch](../jsch/) and [MINA](../mina/).
