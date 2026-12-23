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

    // Interpret only the fixed demo verbs. Keep quoted strings opaque.
    private void runShell(PrintWriter out) throws Exception {
        var input = new BufferedReader(new InputStreamReader(getInputStream(), StandardCharsets.UTF_8));
        var statements = Pattern.compile("(?:[^;\"']|\"[^\"]*\"|'[^']*')+");
        String directory = "/home/demo";
        for (String line; (line = input.readLine()) != null;) {
            var matcher = statements.matcher(line);
            while (matcher.find()) {
                String statement = matcher.group().strip();
                if (statement.startsWith("trap ")) continue; // No signals in this fixture.
                switch (statement) {
                    case "", "export SUDO_PROMPT=Password:" -> {}
                    case "exit" -> { return; }
                    case "cd /", "cd / || exit 1" -> directory = "/";
                    case "pwd" -> out.println(directory);
                    default -> {
                        if (!statement.startsWith("echo \"") || !statement.endsWith("\"")) {
                            throw new IllegalArgumentException("Unsupported fixture command");
                        }
                        String value = statement.substring(6, statement.length() - 1);
                        out.println(value.replace("$?", "0"));
                    }
                }
            }
        }
    }
}
