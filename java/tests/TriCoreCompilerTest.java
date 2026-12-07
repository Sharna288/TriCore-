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
        rejectsSyntaxAndSemanticErrorsWithLocations();
        rejectsInvalidTypesAndOutOfScopeVariables();
        reportsRuntimeErrorsAndBoundsExecution();
        boundsProgramOutput();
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

    private static void reportsRuntimeErrorsAndBoundsExecution() throws Exception {
        TriCoreInterpreter.RuntimeExceptionWithLocation division = expect(
                TriCoreInterpreter.RuntimeExceptionWithLocation.class,
                () -> execute("print(1 / 0);"));
        assert division.getMessage().contains("division by zero");

        TriCoreInterpreter.RuntimeExceptionWithLocation steps = expect(
                TriCoreInterpreter.RuntimeExceptionWithLocation.class,
                () -> execute("while (true) {}"));
        assert steps.getMessage().contains("step limit");
    }

    private static void boundsProgramOutput() throws Exception {
        TriCoreInterpreter.Result result = compileAndExecute(
                "while (true) print(\"1234567890\");");
        assert result.outputTruncated();
        assert result.output().endsWith("[output truncated]");
        assert result.output().getBytes(java.nio.charset.StandardCharsets.UTF_8).length
                <= TriCoreInterpreter.MAX_OUTPUT_BYTES;
    }

    private static String execute(String source) throws Exception {
        return compileAndExecute(source).output();
    }

    private static TriCoreInterpreter.Result compileAndExecute(String source) throws Exception {
        List<TriCoreLexer.Token> tokens = TriCoreLexer.tokenize(source);
        List<Statement> statements = new TriCoreParser(tokens).parse();
        new TriCoreSemanticAnalyzer().analyze(statements);
        return new TriCoreInterpreter().execute(statements);
    }

    private static void compile(String source) throws Exception {
        List<TriCoreLexer.Token> tokens = TriCoreLexer.tokenize(source);
        List<Statement> statements = new TriCoreParser(tokens).parse();
        new TriCoreSemanticAnalyzer().analyze(statements);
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
