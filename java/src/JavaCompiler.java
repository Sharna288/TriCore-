import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class JavaCompiler {
    public static void main(String[] args) {
        if (args.length != 1) {
            System.err.println("Usage: java JavaCompiler <source-file.java>");
            System.exit(2);
        }

        Path source;
        try {
            source = Paths.get(args[0]).toAbsolutePath().normalize();
            if (!Files.isRegularFile(source)) {
                System.err.println("Error: Java source file not found: " + source);
                System.exit(2);
            }
            if (!source.toString().toLowerCase(Locale.ROOT).endsWith(".java")) {
                System.err.println("Error: source file must use the .java extension");
                System.exit(2);
            }
        } catch (RuntimeException error) {
            System.err.println("Error: " + error.getMessage());
            System.exit(2);
            return;
        }

        String className = extractPublicClassName(source);
        if (className.isEmpty()) {
            className = removeJavaExtension(source.getFileName().toString());
        }
        String packageName = extractPackageName(source);

        Path workingDirectory;
        try {
            workingDirectory = Files.createTempDirectory("tricore-java-");
            Path sourceDirectory = workingDirectory;
            if (!packageName.isEmpty()) {
                for (String segment : packageName.split("\\.")) {
                    sourceDirectory = sourceDirectory.resolve(segment);
                }
            }
            Files.createDirectories(sourceDirectory);
            Path normalizedSource = sourceDirectory.resolve(className + ".java");
            Files.copy(source, normalizedSource,
                    java.nio.file.StandardCopyOption.REPLACE_EXISTING);
            source = normalizedSource;
        } catch (IOException error) {
            System.err.println("Error: could not prepare Java source: " + error.getMessage());
            System.exit(127);
            return;
        }

        int compileStatus = runCommand(workingDirectory,
                resolveTool("javac"), "-encoding", "UTF-8", "-d", ".", source.toString());
        if (compileStatus != 0) {
            System.exit(compileStatus == 0 ? 1 : compileStatus);
        }

        String executableClass = packageName.isEmpty()
                ? className
                : packageName + "." + className;
        int runStatus = runCommand(workingDirectory,
                resolveTool("java"), "-cp", ".", executableClass);
        if (runStatus != 0) {
            System.exit(runStatus);
        }
    }

    private static String resolveTool(String toolName) {
        String javaHome = System.getenv("JAVA_HOME");
        if (javaHome != null && !javaHome.isBlank()) {
            Path tool = Paths.get(javaHome, "bin",
                    toolName + (isWindows() ? ".exe" : ""));
            if (Files.isRegularFile(tool)) {
                return tool.toString();
            }
        }
        return toolName;
    }

    private static boolean isWindows() {
        return System.getProperty("os.name").toLowerCase(Locale.ROOT).contains("win");
    }

    private static String removeJavaExtension(String fileName) {
        return fileName.endsWith(".java")
                ? fileName.substring(0, fileName.length() - 5)
                : fileName;
    }

    private static String extractPackageName(Path source) {
        try {
            String sourceText = Files.readString(source, StandardCharsets.UTF_8);
            java.util.regex.Matcher matcher =
                    java.util.regex.Pattern
                            .compile("\\bpackage\\s+([A-Za-z_$][\\w$]*(?:\\.[A-Za-z_$][\\w$]*)*)\\s*;")
                            .matcher(sourceText);
            if (matcher.find()) {
                return matcher.group(1);
            }
        } catch (IOException ignored) {
            // Compilation will report unreadable-source errors.
        }
        return "";
    }

    private static String extractPublicClassName(Path source) {
        try {
            String sourceText = Files.readString(source, StandardCharsets.UTF_8);
            java.util.regex.Matcher matcher =
                    java.util.regex.Pattern
                            .compile("(?:^|\\s)public\\s+(?:final\\s+|abstract\\s+)?(?:class|interface|enum|record)\\s+(\\w+)")
                            .matcher(sourceText);
            if (matcher.find()) {
                return matcher.group(1);
            }
        } catch (IOException ignored) {
            // Compilation will report unreadable-source errors.
        }
        return "";
    }

    private static int runCommand(Path workingDirectory, String... command) {
        ProcessBuilder builder = new ProcessBuilder(command);
        builder.directory(workingDirectory.toFile());
        builder.redirectErrorStream(true);

        try {
            Process process = builder.start();
            consumeOutput(process.getInputStream());
            int status = process.waitFor();
            if (status == 127) {
                System.err.println("Error: Java compiler or runtime was not found.");
            }
            return status;
        } catch (IOException error) {
            System.err.println("Error: could not run Java tool: " + error.getMessage());
            return 127;
        } catch (InterruptedException error) {
            Thread.currentThread().interrupt();
            System.err.println("Error: Java process was interrupted.");
            return 130;
        }
    }

    private static void consumeOutput(InputStream input) throws IOException {
        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(input, StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                System.out.println(line);
            }
        }
    }
}
