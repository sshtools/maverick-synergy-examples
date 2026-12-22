# Java SSH examples with Maverick Synergy, JSch and Apache MINA SSHD

Three standalone Maven projects run the same two operations. Each checks a pinned host key, authenticates, prints the result of a fixed hostname command and uploads a binary file over SFTP. Each module depends only on its own SSH library and its transitive dependencies.

| Example | Dependency |
| --- | --- |
| [Maverick Synergy](synergy/) | com.sshtools:maverick-synergy-client:3.2.1 |
| [JSch (mwiede fork)](jsch/) | com.github.mwiede:jsch:2.28.9 |
| [Apache MINA SSHD](mina/) | org.apache.sshd:sshd-sftp:2.21.0 |

## Reproduce the comparison

Use JDK 17, Maven 3.8.6 or later and Python 3.12 on macOS or Linux. Run these commands from the repository root.

```sh
mvn clean compile org.apache.maven.plugins:maven-dependency-plugin:3.8.1:build-classpath -Dmdep.outputFile=target/cp
python3 -m venv .venv
.venv/bin/python -m pip install asyncssh==2.25.0
.venv/bin/python verify.py
```

Expect 18 PASS lines. Each library runs the four command and upload checks. Synergy and JSch also run multiple commands and keep state across shell commands. Synergy adds an exit-status check and a binary download. The AsyncSSH fixture binds only to 127.0.0.1 on an ephemeral port, uses a temporary ECDSA P-256 host key, and handles fixed commands, a restricted POSIX shell exercise and sandboxed SFTP. No existing SSH account is required. The expected output is test-host and the 65,537-byte upload must match byte for byte. Changed and unknown keys must fail before authentication. A wrong password must fail without executing the command or writing a file. The harness allows 18 seconds for command and upload checks and 24 seconds for the additional tasks.

For the combined command and upload task the fixture supplies SSH_PASSWORD and six arguments in order — host, port, user, trusted known_hosts path, source path and remote filename. Use the fixture first. On a real server the upload can replace an existing file. Keep credentials outside source control, verify trust independently and configure operational deadlines and error handling for your application.

For additional tasks, see the individual module READMEs. They do not compare speed or cover all SSH configurations.

## Ephemeral SSH certificates

Use the separate [SSH Teams examples](ssh-teams/) to authenticate with short-lived OpenSSH user certificates in Maverick Synergy, JSch, Apache MINA SSHD and SSHJ. Includes a local signing fixture and rejection tests.
