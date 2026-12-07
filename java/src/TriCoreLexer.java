import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public final class TriCoreLexer {
    enum TokenType {
        KEYWORD,
        IDENTIFIER,
        INTEGER_LITERAL,
        FLOAT_LITERAL,
        BOOLEAN_LITERAL,
        CHARACTER_LITERAL,
        STRING_LITERAL,
        ASSIGN,
        PLUS,
        MINUS,
        STAR,
        SLASH,
        PERCENT,
        EQUAL,
        NOT_EQUAL,
        LESS,
        LESS_EQUAL,
        GREATER,
        GREATER_EQUAL,
        AND,
        OR,
        NOT,
        LEFT_PAREN,
        RIGHT_PAREN,
        LEFT_BRACKET,
        RIGHT_BRACKET,
        LEFT_BRACE,
        RIGHT_BRACE,
        SEMICOLON,
        COMMA,
        EOF
    }

    record Token(TokenType type, String lexeme, int line, int column) {
    }

    static final class SourceInputException extends Exception {
        SourceInputException(String message) {
            super(message);
        }
    }

    static final class LexicalException extends Exception {
        private final int line;
        private final int column;

        LexicalException(char character, int line, int column) {
            this("unexpected character '" + character + "'", line, column);
        }

        LexicalException(String message, int line, int column) {
            super(message);
            this.line = line;
            this.column = column;
        }

        int line() {
            return line;
        }

        int column() {
            return column;
        }
    }

    private static final Map<String, TokenType> KEYWORDS = Map.ofEntries(
            Map.entry("int", TokenType.KEYWORD),
            Map.entry("float", TokenType.KEYWORD),
            Map.entry("bool", TokenType.KEYWORD),
            Map.entry("char", TokenType.KEYWORD),
            Map.entry("string", TokenType.KEYWORD),
            Map.entry("void", TokenType.KEYWORD),
            Map.entry("if", TokenType.KEYWORD),
            Map.entry("else", TokenType.KEYWORD),
            Map.entry("while", TokenType.KEYWORD),
            Map.entry("for", TokenType.KEYWORD),
            Map.entry("return", TokenType.KEYWORD),
            Map.entry("print", TokenType.KEYWORD));

    private TriCoreLexer() {
    }

    public static void main(String[] args) {
        boolean jsonOutput = args.length > 0 && "--json".equals(args[0]);
        if ((!jsonOutput && args.length != 1) || (jsonOutput && args.length != 2)) {
            String usage = "Usage: java TriCoreLexer [--json] <source-file.tri>";
            if (jsonOutput) {
                printJsonError("", "usage", usage, null, 0);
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
            String message = "invalid source path: " + error.getMessage();
            if (jsonOutput) {
                printJsonError(sourceArgument, "input", message, null, elapsedMillis(startTime));
            } else {
                System.err.println("Error: " + message);
            }
            System.exit(2);
            return;
        }

        try {
            String source = readSource(sourcePath);
            List<Token> tokens = tokenize(source);
            if (jsonOutput) {
                printJsonTokens(sourcePath.toString(), tokens, elapsedMillis(startTime));
            } else {
                System.out.printf("%-18s %-16s %s%n", "TOKEN", "LEXEME", "POSITION");
                for (Token token : tokens) {
                    System.out.printf("%-18s %-16s %d:%d%n",
                            token.type(), token.lexeme(), token.line(), token.column());
                }
            }
        } catch (SourceInputException error) {
            if (jsonOutput) {
                printJsonError(sourcePath.toString(), "input", error.getMessage(),
                        null, elapsedMillis(startTime));
            } else {
                System.err.println("Input error: " + error.getMessage());
            }
            System.exit(2);
        } catch (LexicalException error) {
            if (jsonOutput) {
                printJsonError(sourcePath.toString(), "lexical", error.getMessage(),
                        error, elapsedMillis(startTime));
            } else {
                System.err.printf("Lexical error at %d:%d: %s%n",
                        error.line(), error.column(), error.getMessage());
            }
            System.exit(1);
        }
    }

    static String readSource(Path sourcePath) throws SourceInputException {
        String source;
        try {
            source = Files.readString(sourcePath, StandardCharsets.UTF_8);
        } catch (NoSuchFileException error) {
            throw new SourceInputException("source file not found: " + sourcePath);
        } catch (IOException | SecurityException error) {
            throw new SourceInputException(
                    "could not read source file: " + error.getMessage());
        }

        if (source.isBlank()) {
            throw new SourceInputException("source file is empty");
        }
        return source;
    }

    private static void printJsonTokens(String source, List<Token> tokens, double durationMs) {
        StringBuilder json = new StringBuilder();
        json.append("{\"ok\":true,\"source\":").append(JsonOutput.quote(source))
                .append(",\"durationMs\":").append(formatDuration(durationMs))
                .append(",\"tokens\":[");
        for (int index = 0; index < tokens.size(); index++) {
            Token token = tokens.get(index);
            if (index > 0) {
                json.append(',');
            }
            json.append("{\"type\":").append(JsonOutput.quote(token.type().name()))
                    .append(",\"lexeme\":").append(JsonOutput.quote(token.lexeme()))
                    .append(",\"line\":").append(token.line())
                    .append(",\"column\":").append(token.column()).append('}');
        }
        System.out.println(json.append("],\"error\":null}"));
    }

    private static void printJsonError(String source, String phase, String message,
            LexicalException lexicalError, double durationMs) {
        StringBuilder json = new StringBuilder();
        json.append("{\"ok\":false,\"source\":").append(JsonOutput.quote(source))
                .append(",\"durationMs\":").append(formatDuration(durationMs))
                .append(",\"tokens\":[],\"error\":{\"phase\":")
                .append(JsonOutput.quote(phase))
                .append(",\"message\":").append(JsonOutput.quote(message));
        if (lexicalError != null) {
            json.append(",\"line\":").append(lexicalError.line())
                    .append(",\"column\":").append(lexicalError.column());
        }
        System.out.println(json.append("}}"));
    }

    private static String formatDuration(double durationMs) {
        return String.format(Locale.ROOT, "%.3f", durationMs);
    }

    private static double elapsedMillis(long startTime) {
        return (System.nanoTime() - startTime) / 1_000_000.0;
    }

    static List<Token> tokenize(String source) throws LexicalException {
        return new Scanner(source).scanTokens();
    }

    private static final class Scanner {
        private final String source;
        private final List<Token> tokens = new ArrayList<>();
        private int tokenStart;
        private int current;
        private int line = 1;
        private int column = 1;
        private int tokenLine;
        private int tokenColumn;

        private Scanner(String source) {
            this.source = source;
        }

        private List<Token> scanTokens() throws LexicalException {
            while (!isAtEnd()) {
                tokenStart = current;
                tokenLine = line;
                tokenColumn = column;
                scanToken();
            }
            tokens.add(new Token(TokenType.EOF, "", line, column));
            return List.copyOf(tokens);
        }

        private void scanToken() throws LexicalException {
            char character = advance();
            if (isWhitespace(character)) {
                return;
            }
            if (isAlpha(character)) {
                scanIdentifier();
                return;
            }
            if (isDigit(character)) {
                scanNumber();
                return;
            }
            if (character == '"') {
                scanString();
                return;
            }
            if (character == '\'') {
                scanCharacter();
                return;
            }

            switch (character) {
                case '=' -> addToken(match('=') ? TokenType.EQUAL : TokenType.ASSIGN);
                case '!' -> addToken(match('=') ? TokenType.NOT_EQUAL : TokenType.NOT);
                case '<' -> addToken(match('=') ? TokenType.LESS_EQUAL : TokenType.LESS);
                case '>' -> addToken(match('=') ? TokenType.GREATER_EQUAL : TokenType.GREATER);
                case '&' -> {
                    if (match('&')) {
                        addToken(TokenType.AND);
                    } else {
                        throw lexicalError(character);
                    }
                }
                case '|' -> {
                    if (match('|')) {
                        addToken(TokenType.OR);
                    } else {
                        throw lexicalError(character);
                    }
                }
                case '+' -> addToken(TokenType.PLUS);
                case '-' -> addToken(TokenType.MINUS);
                case '*' -> addToken(TokenType.STAR);
                case '/' -> {
                    if (match('/')) {
                        skipLineComment();
                    } else if (match('*')) {
                        skipBlockComment();
                    } else {
                        addToken(TokenType.SLASH);
                    }
                }
                case '%' -> addToken(TokenType.PERCENT);
                case '(' -> addToken(TokenType.LEFT_PAREN);
                case ')' -> addToken(TokenType.RIGHT_PAREN);
                case '[' -> addToken(TokenType.LEFT_BRACKET);
                case ']' -> addToken(TokenType.RIGHT_BRACKET);
                case '{' -> addToken(TokenType.LEFT_BRACE);
                case '}' -> addToken(TokenType.RIGHT_BRACE);
                case ';' -> addToken(TokenType.SEMICOLON);
                case ',' -> addToken(TokenType.COMMA);
                default -> throw lexicalError(character);
            }
        }

        private void scanIdentifier() {
            while (isAlphaNumeric(peek())) {
                advance();
            }
            String lexeme = source.substring(tokenStart(), current);
            if ("true".equals(lexeme) || "false".equals(lexeme)) {
                addToken(TokenType.BOOLEAN_LITERAL);
            } else {
                addToken(KEYWORDS.getOrDefault(lexeme, TokenType.IDENTIFIER));
            }
        }

        private void scanNumber() throws LexicalException {
            while (isDigit(peek())) {
                advance();
            }

            TokenType type = TokenType.INTEGER_LITERAL;
            if (peek() == '.') {
                if (!isDigit(peekNext())) {
                    throw new LexicalException(peek(), line, column);
                }
                type = TokenType.FLOAT_LITERAL;
                advance();
                while (isDigit(peek())) {
                    advance();
                }
            }
            addToken(type);
        }

        private void scanString() throws LexicalException {
            while (!isAtEnd()) {
                char character = peek();
                if (character == '"') {
                    advance();
                    addToken(TokenType.STRING_LITERAL);
                    return;
                }
                if (character == '\r' || character == '\n') {
                    throw new LexicalException(
                            "unterminated string literal", tokenLine, tokenColumn);
                }
                if (character == '\\') {
                    int escapeLine = line;
                    int escapeColumn = column;
                    advance();
                    if (isAtEnd() || !isValidEscape(peek())) {
                        throw new LexicalException(
                                "invalid string escape", escapeLine, escapeColumn);
                    }
                }
                advance();
            }
            throw new LexicalException("unterminated string literal", tokenLine, tokenColumn);
        }

        private void scanCharacter() throws LexicalException {
            if (isAtEnd() || peek() == '\r' || peek() == '\n' || peek() == '\'') {
                throw new LexicalException(
                        "character literal must contain exactly one character",
                        tokenLine, tokenColumn);
            }

            if (peek() == '\\') {
                advance();
                if (isAtEnd() || !isValidEscape(peek()) && peek() != '\'') {
                    throw new LexicalException("invalid character escape", line, column);
                }
            }
            advance();

            if (isAtEnd() || peek() != '\'') {
                throw new LexicalException(
                        "character literal must contain exactly one character",
                        tokenLine, tokenColumn);
            }
            advance();
            addToken(TokenType.CHARACTER_LITERAL);
        }

        private void skipLineComment() {
            while (!isAtEnd() && peek() != '\r' && peek() != '\n') {
                advance();
            }
        }

        private void skipBlockComment() throws LexicalException {
            while (!isAtEnd()) {
                if (peek() == '*' && peekNext() == '/') {
                    advance();
                    advance();
                    return;
                }
                advance();
            }
            throw new LexicalException(
                    "unterminated block comment", tokenLine, tokenColumn);
        }

        private void addToken(TokenType type) {
            tokens.add(new Token(type, source.substring(tokenStart(), current),
                    tokenLine, tokenColumn));
        }

        private int tokenStart() {
            return tokenStart;
        }

        private LexicalException lexicalError(char character) {
            return new LexicalException(character, tokenLine, tokenColumn);
        }

        private char advance() {
            char character = source.charAt(current++);
            if (character == '\r') {
                if (peek() == '\n') {
                    current++;
                }
                line++;
                column = 1;
            } else if (character == '\n') {
                line++;
                column = 1;
            } else {
                column++;
            }
            return character;
        }

        private boolean match(char expected) {
            if (isAtEnd() || source.charAt(current) != expected) {
                return false;
            }
            advance();
            return true;
        }

        private char peek() {
            return isAtEnd() ? '\0' : source.charAt(current);
        }

        private char peekNext() {
            return current + 1 >= source.length() ? '\0' : source.charAt(current + 1);
        }

        private boolean isAtEnd() {
            return current >= source.length();
        }

        private static boolean isWhitespace(char character) {
            return character == ' ' || character == '\t' || character == '\r'
                    || character == '\n' || character == '\f';
        }

        private static boolean isValidEscape(char character) {
            return character == '"' || character == '\'' || character == '\\' || character == 'b'
                    || character == 'f' || character == 'n' || character == 'r'
                    || character == 't' || character == '0';
        }

        private static boolean isAlpha(char character) {
            return (character >= 'a' && character <= 'z')
                    || (character >= 'A' && character <= 'Z')
                    || character == '_';
        }

        private static boolean isAlphaNumeric(char character) {
            return isAlpha(character) || isDigit(character);
        }

        private static boolean isDigit(char character) {
            return character >= '0' && character <= '9';
        }
    }
}
