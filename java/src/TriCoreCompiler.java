import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.InvalidPathException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import javax.tools.Diagnostic;
import javax.tools.DiagnosticCollector;
import javax.tools.JavaFileObject;
import javax.tools.StandardJavaFileManager;
import javax.tools.ToolProvider;

public final class TriCoreCompiler {
    static final class CodeGenerationException extends Exception {
        CodeGenerationException(String message) {
            super(message);
        }
    }

    private record Failure(String phase, String message,
            Location location, int exitCode) {
    }

    private TriCoreCompiler() {
    }

    public static void main(String[] args) {
        boolean jsonOutput = false;
        String sourceArgument = null;
        String outputArgument = null;
        for (int index = 0; index < args.length; index++) {
            if ("--json".equals(args[index])) {
                jsonOutput = true;
            } else if ("--compile".equals(args[index])) {
                if (outputArgument != null || index + 1 >= args.length
                        || args[index + 1].isBlank() || args[index + 1].startsWith("--")) {
                    reportUsage(jsonOutput);
                    return;
                }
                outputArgument = args[++index];
            } else if (args[index].startsWith("--") || sourceArgument != null) {
                reportUsage(jsonOutput);
                return;
            } else {
                sourceArgument = args[index];
            }
        }
        if (sourceArgument == null) {
            reportUsage(jsonOutput);
            return;
        }

        long startTime = System.nanoTime();
        Path sourcePath;
        Path outputDirectory = null;
        try {
            sourcePath = Path.of(sourceArgument).toAbsolutePath().normalize();
            if (outputArgument != null) {
                outputDirectory = Path.of(outputArgument).toAbsolutePath().normalize();
            }
        } catch (InvalidPathException error) {
            Failure failure = new Failure("input",
                    "invalid source path: " + error.getMessage(), null, 2);
            report(sourceArgument, jsonOutput, startTime, List.of(), "", null, failure);
            System.exit(failure.exitCode());
            return;
        }

        List<TriCoreLexer.Token> tokens = List.of();
        String output = "";
        String artifact = null;
        Failure failure = null;
        try {
            String source = TriCoreLexer.readSource(sourcePath);
            tokens = TriCoreLexer.tokenize(source);
            List<Statement> program = new TriCoreParser(tokens).parse();
            new TriCoreSemanticAnalyzer().analyze(program);
            if (outputDirectory == null) {
                output = new TriCoreInterpreter().execute(program).output();
            } else {
                artifact = compileProgram(
                        new TriCoreOptimizer().optimize(program), outputDirectory).toString();
            }
        } catch (TriCoreLexer.SourceInputException error) {
            failure = new Failure("input", error.getMessage(), null, 2);
        } catch (TriCoreLexer.LexicalException error) {
            failure = new Failure("lexical", error.getMessage(),
                    new Location(error.line(), error.column()), 1);
        } catch (TriCoreParser.ParseException error) {
            failure = new Failure("parse", error.getMessage(), error.location(), 1);
        } catch (TriCoreSemanticAnalyzer.SemanticException error) {
            failure = new Failure("semantic", error.getMessage(), error.location(), 1);
        } catch (TriCoreInterpreter.RuntimeExceptionWithLocation error) {
            failure = new Failure("runtime", error.getMessage(), error.location(), 1);
        } catch (CodeGenerationException | IOException error) {
            failure = new Failure("codegen", error.getMessage(), null, 1);
        }

        report(sourcePath.toString(), jsonOutput, startTime, tokens, output, artifact, failure);
        if (failure != null) {
            System.exit(failure.exitCode());
        }
    }

    static Path compileProgram(List<Statement> program, Path outputDirectory)
            throws IOException, CodeGenerationException {
        javax.tools.JavaCompiler javaCompiler = ToolProvider.getSystemJavaCompiler();
        if (javaCompiler == null) {
            throw new CodeGenerationException(
                    "JDK compiler is unavailable; install a full JDK to generate JVM bytecode");
        }

        Files.createDirectories(outputDirectory);
        Path javaSource = outputDirectory.resolve("TriCoreGenerated.java");
        String generatedSource = new TriCoreCodeGenerator().generate(program);
        Files.writeString(javaSource, generatedSource, StandardCharsets.UTF_8);
        String[] sourceLines = generatedSource.split("\\R", -1);
        DiagnosticCollector<JavaFileObject> diagnostics = new DiagnosticCollector<>();
        try (StandardJavaFileManager fileManager = javaCompiler.getStandardFileManager(
                diagnostics, Locale.ROOT, StandardCharsets.UTF_8)) {
            Iterable<? extends JavaFileObject> compilationUnits =
                    fileManager.getJavaFileObjects(javaSource.toFile());
            boolean compiled = Boolean.TRUE.equals(javaCompiler.getTask(null, fileManager,
                    diagnostics, List.of("-encoding", "UTF-8", "-d",
                            outputDirectory.toString()), null, compilationUnits).call());
            if (!compiled) {
                StringBuilder message = new StringBuilder("generated Java source did not compile");
                for (Diagnostic<? extends JavaFileObject> diagnostic : diagnostics.getDiagnostics()) {
                    if (diagnostic.getKind() == Diagnostic.Kind.ERROR) {
                        message.append(System.lineSeparator())
                                .append("generated Java line ").append(diagnostic.getLineNumber())
                                .append(": ");
                        long lineNumber = diagnostic.getLineNumber();
                        if (lineNumber > 0 && lineNumber <= sourceLines.length) {
                            message.append(sourceLines[(int) lineNumber - 1]).append(" - ");
                        }
                        message
                                .append(diagnostic.getMessage(Locale.ROOT));
                    }
                }
                throw new CodeGenerationException(message.toString());
            }
        }
        return outputDirectory.resolve("TriCoreGenerated.class");
    }

    private static void reportUsage(boolean jsonOutput) {
        String usage = "Usage: java TriCoreCompiler [--json] [--compile <output-directory>] "
                + "<source-file.tri>";
        if (jsonOutput) {
            printJson("", 0, List.of(), "", null,
                    new Failure("usage", usage, null, 2));
        } else {
            System.err.println(usage);
        }
        System.exit(2);
    }

    private static void report(String source, boolean jsonOutput, long startTime,
            List<TriCoreLexer.Token> tokens, String output, String artifact, Failure failure) {
        double durationMs = (System.nanoTime() - startTime) / 1_000_000.0;
        if (jsonOutput) {
            printJson(source, durationMs, failure == null ? tokens : List.of(),
                    output, artifact, failure);
            return;
        }
        if (failure == null) {
            if (artifact == null) {
                System.out.print(output);
            } else {
                System.out.println("Generated JVM bytecode: " + artifact);
            }
        } else if (failure.location() != null) {
            System.err.printf("%s error at %d:%d: %s%n",
                    capitalize(failure.phase()), failure.location().line(),
                    failure.location().column(), failure.message());
        } else {
            System.err.printf("%s error: %s%n", capitalize(failure.phase()), failure.message());
        }
    }

    private static void printJson(String source, double durationMs,
            List<TriCoreLexer.Token> tokens, String output, String artifact, Failure failure) {
        StringBuilder json = new StringBuilder();
        json.append("{\"ok\":").append(failure == null)
                .append(",\"source\":").append(JsonOutput.quote(source))
                .append(",\"durationMs\":")
                .append(String.format(Locale.ROOT, "%.3f", durationMs))
                .append(",\"tokens\":[");
        for (int index = 0; index < tokens.size(); index++) {
            TriCoreLexer.Token token = tokens.get(index);
            if (index > 0) {
                json.append(',');
            }
            json.append("{\"type\":").append(JsonOutput.quote(token.type().name()))
                    .append(",\"lexeme\":").append(JsonOutput.quote(token.lexeme()))
                    .append(",\"line\":").append(token.line())
                    .append(",\"column\":").append(token.column()).append('}');
        }
        json.append("],\"output\":").append(JsonOutput.quote(failure == null ? output : ""));
        json.append(",\"artifact\":")
                .append(failure == null && artifact != null
                        ? JsonOutput.quote(artifact) : "null");
        if (failure == null) {
            json.append(",\"error\":null}");
        } else {
            json.append(",\"error\":{\"phase\":")
                    .append(JsonOutput.quote(failure.phase()))
                    .append(",\"message\":").append(JsonOutput.quote(failure.message()));
            if (failure.location() != null) {
                json.append(",\"line\":").append(failure.location().line())
                        .append(",\"column\":").append(failure.location().column());
            }
            json.append("}}");
        }
        System.out.println(json);
    }

    private static String capitalize(String value) {
        return value.substring(0, 1).toUpperCase(Locale.ROOT) + value.substring(1);
    }
}
