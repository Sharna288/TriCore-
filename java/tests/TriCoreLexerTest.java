import java.util.List;

public final class TriCoreLexerTest {
    public static void main(String[] args) throws Exception {
        scansKeywordsIdentifiersAndOperators();
        tracksSourcePositionAfterNewline();
        rejectsUnsupportedCharacters();
        rejectsMalformedFloatLiteral();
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

    private static void tracksSourcePositionAfterNewline() throws Exception {
        List<TriCoreLexer.Token> tokens = TriCoreLexer.tokenize("int n;\nprint(n);");
        TriCoreLexer.Token print = tokens.get(3);

        assert print.type() == TriCoreLexer.TokenType.KEYWORD;
        assert print.line() == 2;
        assert print.column() == 1;
    }

    private static void rejectsUnsupportedCharacters() throws Exception {
        expectLexicalError("int n = 1 @ 2;", 1, 11);
    }

    private static void rejectsMalformedFloatLiteral() throws Exception {
        expectLexicalError("float n = 1.;", 1, 12);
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
}
