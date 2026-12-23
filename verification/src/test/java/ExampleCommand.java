import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.nio.charset.StandardCharsets;
import java.util.regex.Pattern;
import org.apache.sshd.server.command.AbstractCommandSupport;

/** Only the demonstration verbs. No input is ever handed to an OS shell. */
final class ExampleCommand extends AbstractCommandSupport {
    private final boolean shell;

    ExampleCommand(String command) {
        super(command == null ? "shell" : command, null);
        shell = command == null;
    }

    @Override public void run() {
        int status = 0;
        try {
            var out = new PrintWriter(getOutputStream(), true, StandardCharsets.UTF_8);
            if (shell) {
                runShell(out);
            } else {
                switch (getCommand()) {
                    case "hostname" -> out.println("test-host");
                    case "whoami" -> out.println("demo");
                    case "false" -> status = 1;
                    default -> status = 127;
                }
            }
        } catch (Exception e) {
            status = 1;
        } finally {
            onExit(status);
        }
    }

    // Model the small POSIX subset used by the two stateful examples.
    // ExpectShell frames a result. The JSch example supplies a UUID delimiter.
    private void runShell(PrintWriter out) throws Exception {
        var input = new BufferedReader(new InputStreamReader(getInputStream(), StandardCharsets.UTF_8));
        var synergy = Pattern.compile("echo \"---BEGIN---\"; (cd /|pwd|export SUDO_PROMPT=Password:); "
                + "(?:trap - INT; )?echo \"(---END---;PROCESS=[0-9a-f]+;EXITCODE=)\\$\\?\"");
        var jsch = Pattern.compile("(cd /|pwd); echo ([0-9a-f-]{36}:)\\$\\?");
        String directory = "/home/demo";
        for (String line; (line = input.readLine()) != null;) {
            if (line.isBlank()) continue;
            if (line.equals("exit")) return;
            if (line.equals("echo \"---BEGIN---\"; echo \"$?\"")) {
                out.println("---BEGIN---");
                out.println("0");
                continue;
            }
            var response = synergy.matcher(line);
            if (response.find()) {
                out.println("---BEGIN---");
            } else {
                response = jsch.matcher(line);
                if (!response.matches()) throw new IllegalArgumentException("Unsupported fixture command");
            }
            if (response.group(1).equals("cd /")) directory = "/";
            if (response.group(1).equals("pwd")) out.println(directory);
            out.println(response.group(2) + "0");
        }
    }
}
