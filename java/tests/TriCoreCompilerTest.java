import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

public final class TriCoreCompilerTest {
    @FunctionalInterface
    private interface CheckedAction {
        void run() throws Exception;
    }

    public static void main(String[] args) throws Exception {
        executesDeclarationsExpressionsAndLoops();
        executesBranchesWithBlockScopes();
        supportsCharactersAndEscapedStrings();
        executesFunctionsAndArrays();
        rejectsSyntaxAndSemanticErrorsWithLocations();
        rejectsInvalidTypesAndOutOfScopeVariables();
        rejectsInvalidFunctionsAndArrays();
        reportsRuntimeErrorsAndBoundsExecution();
        boundsProgramOutput();
        optimizesLiteralExpressionsWithoutHidingRuntimeErrors();
        verifiesCliJsonAndErrorExitCodes();
        generatesRunnableJvmBytecode();
        System.out.println("TriCore compiler tests passed.");
    }

    private static void executesDeclarationsExpressionsAndLoops() throws Exception {
        String source = """
                int sum = 0;
                for (int i = 1; i <= 5; i = i + 1) {
                    sum = sum + i;
                }
                float fraction = 1 + 2.5;
                bool ready = sum == 15 && fraction > 3.0;
                if (ready) print(sum);
                print(fraction);
                """;
        assert execute(source).equals("15\n3.5\n");
    }

    private static void executesBranchesWithBlockScopes() throws Exception {
        String source = """
                int value = 1;
                if (true) {
                    int value = 2;
                    print(value);
                } else {
                    print(0);
                }
                while (value < 3) value = value + 1;
                print(value);
                """;
        assert execute(source).equals("2\n3\n");
    }

    private static void supportsCharactersAndEscapedStrings() throws Exception {
        String source = """
                char initial = 'A';
                if (initial >= 'A') print(initial);
                print("first\\nsecond");
                """;
        assert execute(source).equals("A\nfirst\nsecond\n");
    }

    private static void executesFunctionsAndArrays() throws Exception {
        String source = """
                int beforeLater = readLater();
                int readLater() { return laterValue; }
                int laterValue = 7;
                int factor = 2;
                print(beforeLater);
                int factorial(int value) {
                    if (value <= 1) return 1;
                    return value * factorial(value - 1);
                }
                int sum(int[] values) {
                    int total = 0;
                    for (int index = 0; index < 3; index = index + 1) {
                        total = total + values[index];
                    }
                    return total;
                }
                void replaceMiddle(int[] values) {
                    values[1] = values[0] + values[2];
                }
                int[] makeValues() {
                    return [1, 2, 3];
                }
                int[] values = makeValues();
                replaceMiddle(values);
                print(factorial(5));
                print(sum(values));
                print(values);
                float[] fractions = [1, 2.5];
                fractions[0] = 3;
                print(fractions[0]);
                """;
        String output = execute(source);
        assert output.equals("0\n120\n8\n[1, 4, 3]\n3.0\n") : output;
    }

    private static void rejectsSyntaxAndSemanticErrorsWithLocations() throws Exception {
        TriCoreParser.ParseException parseError = expect(
                TriCoreParser.ParseException.class,
                () -> compile("int value = 1"));
        assert parseError.location().line() == 1;

        TriCoreSemanticAnalyzer.SemanticException semanticError = expect(
                TriCoreSemanticAnalyzer.SemanticException.class,
                () -> compile("int value = true;"));
        assert semanticError.getMessage().contains("cannot assign bool to int");
        assert semanticError.location().line() == 1;

        TriCoreSemanticAnalyzer.SemanticException duplicate = expect(
                TriCoreSemanticAnalyzer.SemanticException.class,
                () -> compile("int value; int value;"));
        assert duplicate.getMessage().contains("already declared");
    }

    private static void rejectsInvalidTypesAndOutOfScopeVariables() throws Exception {
        TriCoreSemanticAnalyzer.SemanticException condition = expect(
                TriCoreSemanticAnalyzer.SemanticException.class,
                () -> compile("if (1) print(1);"));
        assert condition.getMessage().contains("if condition must be bool");

        TriCoreSemanticAnalyzer.SemanticException undefined = expect(
                TriCoreSemanticAnalyzer.SemanticException.class,
                () -> compile("{ int local = 1; } print(local);"));
        assert undefined.getMessage().contains("is not declared");
    }

    private static void rejectsInvalidFunctionsAndArrays() throws Exception {
        TriCoreSemanticAnalyzer.SemanticException argument = expect(
                TriCoreSemanticAnalyzer.SemanticException.class,
                () -> compile("int one(int value) { return value; } print(one(true));"));
        assert argument.getMessage().contains("cannot assign bool to int");

        TriCoreSemanticAnalyzer.SemanticException missingReturn = expect(
                TriCoreSemanticAnalyzer.SemanticException.class,
                () -> compile("int maybe(bool flag) { if (flag) return 1; }"));
        assert missingReturn.getMessage().contains("must return a value");

        TriCoreInterpreter.RuntimeExceptionWithLocation bounds = expect(
                TriCoreInterpreter.RuntimeExceptionWithLocation.class,
                () -> execute("int[] values = [1]; print(values[1]);"));
        assert bounds.getMessage().contains("out of bounds");
    }

    private static void reportsRuntimeErrorsAndBoundsExecution() throws Exception {
        TriCoreInterpreter.RuntimeExceptionWithLocation division = expect(
                TriCoreInterpreter.RuntimeExceptionWithLocation.class,
                () -> execute("print(1 / 0);"));
        assert division.getMessage().contains("division by zero");

        TriCoreInterpreter.RuntimeExceptionWithLocation steps = expect(
                TriCoreInterpreter.RuntimeExceptionWithLocation.class,
                () -> execute("while (true) {}"));
        assert steps.getMessage().contains("step limit");

        TriCoreInterpreter.RuntimeExceptionWithLocation recursion = expect(
                TriCoreInterpreter.RuntimeExceptionWithLocation.class,
                () -> execute("int recurse(int value) { return recurse(value + 1); } "
                        + "print(recurse(0));"));
        assert recursion.getMessage().contains("call depth");
    }

    private static void boundsProgramOutput() throws Exception {
        TriCoreInterpreter.Result result = compileAndExecute(
                "while (true) print(\"1234567890\");");
        assert result.outputTruncated();
        assert result.output().endsWith("[output truncated]");
        assert result.output().getBytes(java.nio.charset.StandardCharsets.UTF_8).length
                <= TriCoreInterpreter.MAX_OUTPUT_BYTES;
    }

    private static void optimizesLiteralExpressionsWithoutHidingRuntimeErrors()
            throws Exception {
        List<Statement> optimized = new TriCoreOptimizer().optimize(parseAndAnalyze(
                "int value = 2 + 3 * 4; bool ready = 1 < 2 && !false;"));
        VariableDeclaration value = (VariableDeclaration) optimized.get(0);
        assert value.initializer() instanceof Literal literal
                && literal.value().equals(14);
        VariableDeclaration ready = (VariableDeclaration) optimized.get(1);
        assert ready.initializer() instanceof Literal literal
                && literal.value().equals(true);

        List<Statement> divisionByZero = new TriCoreOptimizer().optimize(
                parseAndAnalyze("print(1 / 0);"));
        assert ((PrintStatement) divisionByZero.get(0)).expression() instanceof Binary;
        TriCoreInterpreter.RuntimeExceptionWithLocation error = expect(
                TriCoreInterpreter.RuntimeExceptionWithLocation.class,
                () -> new TriCoreInterpreter().execute(divisionByZero));
        assert error.getMessage().contains("division by zero");
    }

    private static void verifiesCliJsonAndErrorExitCodes() throws Exception {
        Path temporaryDirectory = Files.createTempDirectory("tricore-cli-test-");
        try {
            String[] success = runCli("--json", "java/valid/basic.tri");
            assert success[0].equals("0") : success[1];
            assert success[1].contains("\"ok\":true") : success[1];
            assert success[1].contains("\"output\":") : success[1];

            Path source = temporaryDirectory.resolve("case.tri");
            Files.writeString(source, "int value = ;", StandardCharsets.UTF_8);
            String[] parseFailure = runCli("--json", source.toString());
            assert parseFailure[0].equals("1") : parseFailure[1];
            assert parseFailure[1].contains("\"phase\":\"parse\"") : parseFailure[1];

            Files.writeString(source, "int value = true;", StandardCharsets.UTF_8);
            String[] semanticFailure = runCli("--json", source.toString());
            assert semanticFailure[0].equals("1") : semanticFailure[1];
            assert semanticFailure[1].contains("\"phase\":\"semantic\"")
                    : semanticFailure[1];

            Files.writeString(source, "print(1 / 0);", StandardCharsets.UTF_8);
            String[] runtimeFailure = runCli("--json", source.toString());
            assert runtimeFailure[0].equals("1") : runtimeFailure[1];
            assert runtimeFailure[1].contains("\"phase\":\"runtime\"")
                    : runtimeFailure[1];

            String[] lexicalFailure = runCli("--json", "java/invalid/lexical_error.tri");
            assert lexicalFailure[0].equals("1") : lexicalFailure[1];
            assert lexicalFailure[1].contains("\"phase\":\"lexical\"")
                    : lexicalFailure[1];

            String[] inputFailure = runCli("--json",
                    temporaryDirectory.resolve("missing.tri").toString());
            assert inputFailure[0].equals("2") : inputFailure[1];
            assert inputFailure[1].contains("\"phase\":\"input\"") : inputFailure[1];

            String[] usageFailure = runCli("--json");
            assert usageFailure[0].equals("2") : usageFailure[1];
            assert usageFailure[1].contains("\"phase\":\"usage\"") : usageFailure[1];

            Files.writeString(source, "print(2 + 3 * 4);", StandardCharsets.UTF_8);
            Path outputDirectory = temporaryDirectory.resolve("generated");
            String[] compileSuccess = runCli("--json", "--compile",
                    outputDirectory.toString(), source.toString());
            assert compileSuccess[0].equals("0") : compileSuccess[1];
            assert compileSuccess[1].contains("\"ok\":true") : compileSuccess[1];
            assert Files.isRegularFile(outputDirectory.resolve("TriCoreGenerated.class"));
            assert Files.readString(outputDirectory.resolve("TriCoreGenerated.java"))
                    .contains("System.out.println(14);");
        } finally {
            try (var paths = Files.walk(temporaryDirectory)) {
                for (Path path : paths.sorted(java.util.Comparator.reverseOrder()).toList()) {
                    Files.deleteIfExists(path);
                }
            }
        }
    }

    private static String[] runCli(String... arguments) throws Exception {
        String javaExecutableName = System.getProperty("os.name").toLowerCase().contains("win")
                ? "java.exe" : "java";
        Path javaExecutable = Path.of(System.getProperty("java.home"), "bin",
                javaExecutableName);
        List<String> command = new ArrayList<>(List.of(javaExecutable.toString(), "-Xmx192m",
                "-XX:MaxMetaspaceSize=128m", "-cp", System.getProperty("java.class.path"),
                "TriCoreCompiler"));
        command.addAll(List.of(arguments));
        ProcessBuilder processBuilder = new ProcessBuilder(command)
                .directory(Path.of("").toAbsolutePath().toFile())
                .redirectErrorStream(true);
        processBuilder.environment().remove("JAVA_TOOL_OPTIONS");
        processBuilder.environment().remove("_JAVA_OPTIONS");
        processBuilder.environment().remove("JDK_JAVA_OPTIONS");
        Process process = processBuilder.start();
        String output = new String(process.getInputStream().readAllBytes(),
                StandardCharsets.UTF_8);
        int exitCode = process.waitFor();
        return new String[] { Integer.toString(exitCode), output };
    }

    private static void generatesRunnableJvmBytecode() throws Exception {
        String source = """
                print(2 + 3 * 4);
                int factor = 2;
                int scaled(int value) { return value * factor; }
                int factorial(int value) {
                    if (value <= 1) return 1;
                    return value * factorial(value - 1);
                }
                int sum(int[] values) {
                    int total = 0;
                    for (int index = 0; index < 2; index = index + 1) {
                        total = total + values[index];
                    }
                    return total;
                }
                void replace(int[] values) { values[1] = values[0] + 4; }
                int[] values = [scaled(3), 4];
                replace(values);
                if ("same" == "same") print(sum(values));
                print(values);
                float[] fractions = [1, 2.5];
                fractions[0] = 3;
                print(fractions[0]);
                print(factorial(4));
                """;
        List<Statement> program = new TriCoreOptimizer().optimize(parseAndAnalyze(source));
        Path outputDirectory = Files.createTempDirectory("tricore-codegen-test-");
        try {
            Path classFile = TriCoreCompiler.compileProgram(program, outputDirectory);
            assert Files.isRegularFile(classFile);
            assert Files.isRegularFile(outputDirectory.resolve("TriCoreGenerated.java"));
            Path javaExecutable = Path.of(System.getProperty("java.home"), "bin",
                    System.getProperty("os.name").toLowerCase().contains("win")
                            ? "java.exe" : "java");
            ProcessBuilder generatedBuilder = new ProcessBuilder(javaExecutable.toString(),
                    "-Xmx64m", "-cp", outputDirectory.toString(), "TriCoreGenerated")
                    .redirectErrorStream(true);
            generatedBuilder.environment().remove("JAVA_TOOL_OPTIONS");
            generatedBuilder.environment().remove("_JAVA_OPTIONS");
            generatedBuilder.environment().remove("JDK_JAVA_OPTIONS");
            Process process = generatedBuilder.start();
            String output = new String(process.getInputStream().readAllBytes(),
                    StandardCharsets.UTF_8).replace("\r\n", "\n");
            assert process.waitFor() == 0 : output;
            assert output.equals("14\n16\n[6, 10]\n3.0\n24\n") : output;
        } finally {
            try (var paths = Files.walk(outputDirectory)) {
                for (Path path : paths.sorted(java.util.Comparator.reverseOrder()).toList()) {
                    Files.deleteIfExists(path);
                }
            }
        }
    }

    private static String execute(String source) throws Exception {
        return compileAndExecute(source).output();
    }

    private static TriCoreInterpreter.Result compileAndExecute(String source) throws Exception {
        return new TriCoreInterpreter().execute(parseAndAnalyze(source));
    }

    private static List<Statement> parseAndAnalyze(String source) throws Exception {
        List<TriCoreLexer.Token> tokens = TriCoreLexer.tokenize(source);
        List<Statement> statements = new TriCoreParser(tokens).parse();
        new TriCoreSemanticAnalyzer().analyze(statements);
        return statements;
    }

    private static void compile(String source) throws Exception {
        parseAndAnalyze(source);
    }

    private static <T extends Exception> T expect(Class<T> expected,
            CheckedAction action) throws Exception {
        try {
            action.run();
        } catch (Exception error) {
            if (expected.isInstance(error)) {
                return expected.cast(error);
            }
            throw error;
        }
        throw new AssertionError("Expected " + expected.getSimpleName());
    }
}
