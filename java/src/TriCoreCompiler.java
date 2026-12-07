import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class TriCoreCompiler {
    private record Failure(String phase, String message,
            Location location, int exitCode) {
    }

    private TriCoreCompiler() {
    }

    public static void main(String[] args) {
        boolean jsonOutput = args.length > 0 && "--json".equals(args[0]);
        if ((!jsonOutput && args.length != 1) || (jsonOutput && args.length != 2)) {
            String usage = "Usage: java TriCoreCompiler [--json] <source-file.tri>";
            if (jsonOutput) {
                printJson("", 0, List.of(), "", new Failure("usage", usage, null, 2));
            } else {
                System.err.println(usage);
            }
            System.exit(2);
            return;
        }

        long startTime = System.nanoTime();
        String sourceArgument = args[jsonOutput ? 1 : 0];
        Path sourcePath;
        try {
            sourcePath = Path.of(sourceArgument).toAbsolutePath().normalize();
        } catch (InvalidPathException error) {
            Failure failure = new Failure("input",
                    "invalid source path: " + error.getMessage(), null, 2);
            report(sourceArgument, jsonOutput, startTime, List.of(), "", failure);
            System.exit(failure.exitCode());
            return;
        }

        List<TriCoreLexer.Token> tokens = List.of();
        String output = "";
        Failure failure = null;
        try {
            String source = TriCoreLexer.readSource(sourcePath);
            tokens = TriCoreLexer.tokenize(source);
            List<Statement> program = new TriCoreParser(tokens).parse();
            new TriCoreSemanticAnalyzer().analyze(program);
            output = new TriCoreInterpreter().execute(program).output();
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
        }

        report(sourcePath.toString(), jsonOutput, startTime, tokens, output, failure);
        if (failure != null) {
            System.exit(failure.exitCode());
        }
    }

    private static void report(String source, boolean jsonOutput, long startTime,
            List<TriCoreLexer.Token> tokens, String output, Failure failure) {
        double durationMs = (System.nanoTime() - startTime) / 1_000_000.0;
        if (jsonOutput) {
            printJson(source, durationMs, failure == null ? tokens : List.of(),
                    output, failure);
            return;
        }
        if (failure == null) {
            System.out.print(output);
        } else if (failure.location() != null) {
            System.err.printf("%s error at %d:%d: %s%n",
                    capitalize(failure.phase()), failure.location().line(),
                    failure.location().column(), failure.message());
        } else {
            System.err.printf("%s error: %s%n", capitalize(failure.phase()), failure.message());
        }
    }

    private static void printJson(String source, double durationMs,
            List<TriCoreLexer.Token> tokens, String output, Failure failure) {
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
