import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

public final class TriCoreLexerTest {
    public static void main(String[] args) throws Exception {
        scansKeywordsIdentifiersAndOperators();
        scansFullOperatorSetAndIdentifierBoundaries();
        scansFunctionAndArraySyntaxTokens();
        scansExtendedLiteralsAndSkipsComments();
        scansCharacterLiterals();
        tracksSourcePositionAfterNewline();
        rejectsUnsupportedCharacters();
        rejectsMalformedFloatLiteral();
        rejectsMalformedStringsAndComments();
        rejectsMissingAndEmptySourceFiles();
        escapesJsonStrings();
        System.out.println("TriCore lexer tests passed.");
    }

    private static void scansKeywordsIdentifiersAndOperators() throws Exception {
        List<TriCoreLexer.Token> tokens = TriCoreLexer.tokenize(
                "bool ready = age >= 18 && age != 0;");

        assert types(tokens).equals(List.of(
                TriCoreLexer.TokenType.KEYWORD,
                TriCoreLexer.TokenType.IDENTIFIER,
                TriCoreLexer.TokenType.ASSIGN,
                TriCoreLexer.TokenType.IDENTIFIER,
                TriCoreLexer.TokenType.GREATER_EQUAL,
                TriCoreLexer.TokenType.INTEGER_LITERAL,
                TriCoreLexer.TokenType.AND,
                TriCoreLexer.TokenType.IDENTIFIER,
                TriCoreLexer.TokenType.NOT_EQUAL,
                TriCoreLexer.TokenType.INTEGER_LITERAL,
                TriCoreLexer.TokenType.SEMICOLON,
                TriCoreLexer.TokenType.EOF));
        assert tokens.get(0).lexeme().equals("bool");
        assert tokens.get(5).lexeme().equals("18");
    }

    private static void scansFullOperatorSetAndIdentifierBoundaries() throws Exception {
        List<TriCoreLexer.Token> operators = TriCoreLexer.tokenize(
                "+ - * / % < <= > >= == != && || ! = ; , ( ) { }");
        assert types(operators).equals(List.of(
                TriCoreLexer.TokenType.PLUS,
                TriCoreLexer.TokenType.MINUS,
                TriCoreLexer.TokenType.STAR,
                TriCoreLexer.TokenType.SLASH,
                TriCoreLexer.TokenType.PERCENT,
                TriCoreLexer.TokenType.LESS,
                TriCoreLexer.TokenType.LESS_EQUAL,
                TriCoreLexer.TokenType.GREATER,
                TriCoreLexer.TokenType.GREATER_EQUAL,
                TriCoreLexer.TokenType.EQUAL,
                TriCoreLexer.TokenType.NOT_EQUAL,
                TriCoreLexer.TokenType.AND,
                TriCoreLexer.TokenType.OR,
                TriCoreLexer.TokenType.NOT,
                TriCoreLexer.TokenType.ASSIGN,
                TriCoreLexer.TokenType.SEMICOLON,
                TriCoreLexer.TokenType.COMMA,
                TriCoreLexer.TokenType.LEFT_PAREN,
                TriCoreLexer.TokenType.RIGHT_PAREN,
                TriCoreLexer.TokenType.LEFT_BRACE,
                TriCoreLexer.TokenType.RIGHT_BRACE,
                TriCoreLexer.TokenType.EOF));

        List<TriCoreLexer.Token> identifiersAndNumbers = TriCoreLexer.tokenize(
                "_value2 floatRate9 = 12.5;");
        assert identifiersAndNumbers.get(0).type() == TriCoreLexer.TokenType.IDENTIFIER;
        assert identifiersAndNumbers.get(0).lexeme().equals("_value2");
        assert identifiersAndNumbers.get(1).lexeme().equals("floatRate9");
        assert identifiersAndNumbers.get(3).type() == TriCoreLexer.TokenType.FLOAT_LITERAL;
        assert identifiersAndNumbers.get(3).lexeme().equals("12.5");
    }

    private static void scansFunctionAndArraySyntaxTokens() throws Exception {
        List<TriCoreLexer.Token> tokens = TriCoreLexer.tokenize(
                "string[] labels; void reset(int[] values) {}");
        assert types(tokens).equals(List.of(
                TriCoreLexer.TokenType.KEYWORD,
                TriCoreLexer.TokenType.LEFT_BRACKET,
                TriCoreLexer.TokenType.RIGHT_BRACKET,
                TriCoreLexer.TokenType.IDENTIFIER,
                TriCoreLexer.TokenType.SEMICOLON,
                TriCoreLexer.TokenType.KEYWORD,
                TriCoreLexer.TokenType.IDENTIFIER,
                TriCoreLexer.TokenType.LEFT_PAREN,
                TriCoreLexer.TokenType.KEYWORD,
                TriCoreLexer.TokenType.LEFT_BRACKET,
                TriCoreLexer.TokenType.RIGHT_BRACKET,
                TriCoreLexer.TokenType.IDENTIFIER,
                TriCoreLexer.TokenType.RIGHT_PAREN,
                TriCoreLexer.TokenType.LEFT_BRACE,
                TriCoreLexer.TokenType.RIGHT_BRACE,
                TriCoreLexer.TokenType.EOF));
        assert tokens.get(0).lexeme().equals("string");
        assert tokens.get(5).lexeme().equals("void");
    }

    private static void scansExtendedLiteralsAndSkipsComments() throws Exception {
        String literal = "\"line\\n\\\"quoted\\\"\\\\path\\b\\f\\0\"";
        String source = "for (bool ready = true; ready && false; ready = !ready) {\r\n"
                + "\tprint(" + literal + "); // line comment\r\n"
                + "/* block comment\ncontinues */\r\n}";
        List<TriCoreLexer.Token> tokens = TriCoreLexer.tokenize(source);

        assert tokens.stream().anyMatch(token -> token.type() == TriCoreLexer.TokenType.KEYWORD
                && token.lexeme().equals("for"));
        assert tokens.stream().anyMatch(token ->
                token.type() == TriCoreLexer.TokenType.BOOLEAN_LITERAL
                        && token.lexeme().equals("true"));
        assert tokens.stream().anyMatch(token ->
                token.type() == TriCoreLexer.TokenType.BOOLEAN_LITERAL
                        && token.lexeme().equals("false"));
        TriCoreLexer.Token string = tokens.stream()
                .filter(token -> token.type() == TriCoreLexer.TokenType.STRING_LITERAL)
                .findFirst()
                .orElseThrow();
        assert string.lexeme().equals(literal);
        assert tokens.stream().noneMatch(token -> token.lexeme().contains("comment"));

        TriCoreLexer.Token print = tokens.stream()
                .filter(token -> token.lexeme().equals("print"))
                .findFirst()
                .orElseThrow();
        assert print.line() == 2;
        assert print.column() == 2;
    }

    private static void tracksSourcePositionAfterNewline() throws Exception {
        List<TriCoreLexer.Token> tokens = TriCoreLexer.tokenize("int n;\r\n\tprint(n);");
        TriCoreLexer.Token print = tokens.get(3);

        assert print.type() == TriCoreLexer.TokenType.KEYWORD;
        assert print.line() == 2;
        assert print.column() == 2;
    }

    private static void scansCharacterLiterals() throws Exception {
        List<TriCoreLexer.Token> tokens = TriCoreLexer.tokenize("char letter = 'A'; char newline = '\\n';");
        assert tokens.stream().filter(token ->
                token.type() == TriCoreLexer.TokenType.CHARACTER_LITERAL).count() == 2;
        assert tokens.get(3).lexeme().equals("'A'");
        assert tokens.get(8).lexeme().equals("'\\n'");
    }

    private static void rejectsUnsupportedCharacters() throws Exception {
        expectLexicalError("int n = 1 @ 2;", 1, 11);
    }

    private static void rejectsMalformedFloatLiteral() throws Exception {
        expectLexicalError("float n = 1.;", 1, 12);
    }

    private static void rejectsMalformedStringsAndComments() throws Exception {
        expectLexicalError("print(\"unterminated);", 1, 7);
        expectLexicalError("print(\"bad\\q\");", 1, 11);
        expectLexicalError("int n;\n /* unterminated", 2, 2);
    }

    private static void rejectsMissingAndEmptySourceFiles() throws Exception {
        Path directory = Files.createTempDirectory("tricore-lexer-test");
        Path sourceFile = directory.resolve("source.tri");
        try {
            Files.createFile(sourceFile);
            expectInputError(sourceFile, "empty");

            Files.writeString(sourceFile, " \t\r\n");
            expectInputError(sourceFile, "empty");
            expectInputError(directory.resolve("missing.tri"), "not found");
        } finally {
            Files.deleteIfExists(sourceFile);
            Files.deleteIfExists(directory);
        }
    }

    private static void escapesJsonStrings() {
        assert JsonOutput.quote("quote: \" slash: \\ line:\n")
                .equals("\"quote: \\\" slash: \\\\ line:\\n\"");
    }

    private static List<TriCoreLexer.TokenType> types(List<TriCoreLexer.Token> tokens) {
        return tokens.stream().map(TriCoreLexer.Token::type).toList();
    }

    private static void expectLexicalError(String source, int line, int column)
            throws Exception {
        try {
            TriCoreLexer.tokenize(source);
            throw new AssertionError("Expected lexical error");
        } catch (TriCoreLexer.LexicalException error) {
            assert error.line() == line;
            assert error.column() == column;
        }
    }

    private static void expectInputError(Path sourcePath, String expectedMessage)
            throws Exception {
        try {
            TriCoreLexer.readSource(sourcePath);
            throw new AssertionError("Expected source input error");
        } catch (TriCoreLexer.SourceInputException error) {
            assert error.getMessage().contains(expectedMessage);
        }
    }
}
