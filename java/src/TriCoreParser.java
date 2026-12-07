import java.util.ArrayList;
import java.util.List;

final class TriCoreParser {
    static final class ParseException extends Exception {
        private final Location location;

        ParseException(String message, Location location) {
            super(message);
            this.location = location;
        }

        Location location() {
            return location;
        }
    }

    private final List<TriCoreLexer.Token> tokens;
    private int current;

    TriCoreParser(List<TriCoreLexer.Token> tokens) {
        this.tokens = tokens;
    }

    List<Statement> parse() throws ParseException {
        List<Statement> statements = new ArrayList<>();
        while (!isAtEnd()) {
            statements.add(isFunctionDeclaration() ? functionDeclaration() : declaration());
        }
        return List.copyOf(statements);
    }

    private boolean isFunctionDeclaration() {
        int offset = 1;
        if (peek().lexeme().equals("void")) {
            return lookAhead(offset).type() == TriCoreLexer.TokenType.IDENTIFIER
                    && lookAhead(offset + 1).type() == TriCoreLexer.TokenType.LEFT_PAREN;
        }
        if (!isType(peek())) {
            return false;
        }
        if (lookAhead(offset).type() == TriCoreLexer.TokenType.LEFT_BRACKET
                && lookAhead(offset + 1).type() == TriCoreLexer.TokenType.RIGHT_BRACKET) {
            offset += 2;
        }
        return lookAhead(offset).type() == TriCoreLexer.TokenType.IDENTIFIER
                && lookAhead(offset + 1).type() == TriCoreLexer.TokenType.LEFT_PAREN;
    }

    private FunctionDeclaration functionDeclaration() throws ParseException {
        TriCoreLexer.Token typeToken = advance();
        Type returnType = parseType(typeToken, true);
        TriCoreLexer.Token name = consume(TriCoreLexer.TokenType.IDENTIFIER,
                "expected function name after return type");
        consume(TriCoreLexer.TokenType.LEFT_PAREN, "expected '(' after function name");
        List<Parameter> parameters = new ArrayList<>();
        if (!check(TriCoreLexer.TokenType.RIGHT_PAREN)) {
            do {
                TriCoreLexer.Token parameterType = peek();
                if (!isType(parameterType)) {
                    throw error(parameterType, "expected parameter type");
                }
                Type type = parseType(advance(), false);
                TriCoreLexer.Token parameterName = consume(
                        TriCoreLexer.TokenType.IDENTIFIER, "expected parameter name");
                parameters.add(new Parameter(type, parameterName.lexeme(),
                        location(parameterName)));
            } while (match(TriCoreLexer.TokenType.COMMA));
        }
        consume(TriCoreLexer.TokenType.RIGHT_PAREN, "expected ')' after parameters");
        TriCoreLexer.Token openingBrace = consume(
                TriCoreLexer.TokenType.LEFT_BRACE, "expected '{' before function body");
        return new FunctionDeclaration(returnType, name.lexeme(), parameters,
                block(openingBrace), location(typeToken));
    }

    private Statement declaration() throws ParseException {
        if (isType(peek())) {
            return variableDeclaration(true);
        }
        return statement();
    }

    private VariableDeclaration variableDeclaration(boolean consumeSemicolon)
            throws ParseException {
        TriCoreLexer.Token typeToken = advance();
        Type type = parseType(typeToken, false);
        TriCoreLexer.Token name = consume(TriCoreLexer.TokenType.IDENTIFIER,
                "expected variable name after type");
        Expression initializer = null;
        if (match(TriCoreLexer.TokenType.ASSIGN)) {
            initializer = expression();
        }
        if (consumeSemicolon) {
            consume(TriCoreLexer.TokenType.SEMICOLON, "expected ';' after variable declaration");
        }
        return new VariableDeclaration(type, name.lexeme(), initializer, location(typeToken));
    }

    private Statement statement() throws ParseException {
        if (matchKeyword("if")) {
            return ifStatement(previous());
        }
        if (matchKeyword("while")) {
            return whileStatement(previous());
        }
        if (matchKeyword("for")) {
            return forStatement(previous());
        }
        if (matchKeyword("print")) {
            return printStatement(previous());
        }
        if (matchKeyword("return")) {
            return returnStatement(previous());
        }
        if (match(TriCoreLexer.TokenType.LEFT_BRACE)) {
            return block(previous());
        }
        if (match(TriCoreLexer.TokenType.SEMICOLON)) {
            return new EmptyStatement(location(previous()));
        }
        return expressionStatement();
    }

    private Statement ifStatement(TriCoreLexer.Token keyword) throws ParseException {
        consume(TriCoreLexer.TokenType.LEFT_PAREN, "expected '(' after 'if'");
        Expression condition = expression();
        consume(TriCoreLexer.TokenType.RIGHT_PAREN, "expected ')' after if condition");
        Statement thenBranch = statement();
        Statement elseBranch = matchKeyword("else") ? statement() : null;
        return new IfStatement(condition, thenBranch, elseBranch, location(keyword));
    }

    private Statement whileStatement(TriCoreLexer.Token keyword) throws ParseException {
        consume(TriCoreLexer.TokenType.LEFT_PAREN, "expected '(' after 'while'");
        Expression condition = expression();
        consume(TriCoreLexer.TokenType.RIGHT_PAREN, "expected ')' after while condition");
        return new WhileStatement(condition, statement(), location(keyword));
    }

    private Statement forStatement(TriCoreLexer.Token keyword) throws ParseException {
        consume(TriCoreLexer.TokenType.LEFT_PAREN, "expected '(' after 'for'");

        Statement initializer;
        if (match(TriCoreLexer.TokenType.SEMICOLON)) {
            initializer = null;
        } else if (isType(peek())) {
            initializer = variableDeclaration(true);
        } else {
            initializer = expressionStatement();
        }

        Expression condition = check(TriCoreLexer.TokenType.SEMICOLON) ? null : expression();
        consume(TriCoreLexer.TokenType.SEMICOLON,
                "expected ';' after for-loop condition");

        Expression increment = check(TriCoreLexer.TokenType.RIGHT_PAREN)
                ? null : expression();
        consume(TriCoreLexer.TokenType.RIGHT_PAREN, "expected ')' after for clauses");
        return new ForStatement(initializer, condition, increment, statement(), location(keyword));
    }

    private Statement printStatement(TriCoreLexer.Token keyword) throws ParseException {
        consume(TriCoreLexer.TokenType.LEFT_PAREN, "expected '(' after 'print'");
        Expression value = expression();
        consume(TriCoreLexer.TokenType.RIGHT_PAREN, "expected ')' after print value");
        consume(TriCoreLexer.TokenType.SEMICOLON, "expected ';' after print statement");
        return new PrintStatement(value, location(keyword));
    }

    private Statement returnStatement(TriCoreLexer.Token keyword) throws ParseException {
        Expression value = check(TriCoreLexer.TokenType.SEMICOLON) ? null : expression();
        consume(TriCoreLexer.TokenType.SEMICOLON, "expected ';' after return");
        return new ReturnStatement(value, location(keyword));
    }

    private Block block(TriCoreLexer.Token openingBrace) throws ParseException {
        List<Statement> statements = new ArrayList<>();
        while (!check(TriCoreLexer.TokenType.RIGHT_BRACE) && !isAtEnd()) {
            statements.add(declaration());
        }
        consume(TriCoreLexer.TokenType.RIGHT_BRACE, "expected '}' after block");
        return new Block(statements, location(openingBrace));
    }

    private Statement expressionStatement() throws ParseException {
        TriCoreLexer.Token start = peek();
        Expression expression = expression();
        consume(TriCoreLexer.TokenType.SEMICOLON, "expected ';' after expression");
        return new ExpressionStatement(expression, location(start));
    }

    private Expression expression() throws ParseException {
        return assignment();
    }

    private Expression assignment() throws ParseException {
        Expression expression = or();
        if (match(TriCoreLexer.TokenType.ASSIGN)) {
            TriCoreLexer.Token equals = previous();
            Expression value = assignment();
            if (expression instanceof Variable || expression instanceof ArrayAccess) {
                return new Assignment(expression, value, location(equals));
            }
            throw error(equals, "invalid assignment target");
        }
        return expression;
    }

    private Expression or() throws ParseException {
        Expression expression = and();
        while (match(TriCoreLexer.TokenType.OR)) {
            TriCoreLexer.Token operator = previous();
            expression = new Binary(expression, operator.lexeme(), and(), location(operator));
        }
        return expression;
    }

    private Expression and() throws ParseException {
        Expression expression = equality();
        while (match(TriCoreLexer.TokenType.AND)) {
            TriCoreLexer.Token operator = previous();
            expression = new Binary(expression, operator.lexeme(), equality(), location(operator));
        }
        return expression;
    }

    private Expression equality() throws ParseException {
        Expression expression = comparison();
        while (match(TriCoreLexer.TokenType.EQUAL, TriCoreLexer.TokenType.NOT_EQUAL)) {
            TriCoreLexer.Token operator = previous();
            expression = new Binary(expression, operator.lexeme(),
                    comparison(), location(operator));
        }
        return expression;
    }

    private Expression comparison() throws ParseException {
        Expression expression = term();
        while (match(TriCoreLexer.TokenType.LESS, TriCoreLexer.TokenType.LESS_EQUAL,
                TriCoreLexer.TokenType.GREATER, TriCoreLexer.TokenType.GREATER_EQUAL)) {
            TriCoreLexer.Token operator = previous();
            expression = new Binary(expression, operator.lexeme(), term(), location(operator));
        }
        return expression;
    }

    private Expression term() throws ParseException {
        Expression expression = factor();
        while (match(TriCoreLexer.TokenType.PLUS, TriCoreLexer.TokenType.MINUS)) {
            TriCoreLexer.Token operator = previous();
            expression = new Binary(expression, operator.lexeme(), factor(), location(operator));
        }
        return expression;
    }

    private Expression factor() throws ParseException {
        Expression expression = unary();
        while (match(TriCoreLexer.TokenType.STAR, TriCoreLexer.TokenType.SLASH,
                TriCoreLexer.TokenType.PERCENT)) {
            TriCoreLexer.Token operator = previous();
            expression = new Binary(expression, operator.lexeme(), unary(), location(operator));
        }
        return expression;
    }

    private Expression unary() throws ParseException {
        if (match(TriCoreLexer.TokenType.NOT, TriCoreLexer.TokenType.MINUS)) {
            TriCoreLexer.Token operator = previous();
            return new Unary(operator.lexeme(), unary(), location(operator));
        }
        return primary();
    }

    private Expression primary() throws ParseException {
        if (match(TriCoreLexer.TokenType.BOOLEAN_LITERAL)) {
            TriCoreLexer.Token token = previous();
            return new Literal(Boolean.parseBoolean(token.lexeme()), Type.BOOL, location(token));
        }
        if (match(TriCoreLexer.TokenType.INTEGER_LITERAL)) {
            TriCoreLexer.Token token = previous();
            try {
                return new Literal(Integer.parseInt(token.lexeme()), Type.INT, location(token));
            } catch (NumberFormatException parsingError) {
                throw error(token, "integer literal is out of range");
            }
        }
        if (match(TriCoreLexer.TokenType.FLOAT_LITERAL)) {
            TriCoreLexer.Token token = previous();
            double value = Double.parseDouble(token.lexeme());
            if (!Double.isFinite(value)) {
                throw error(token, "floating-point literal is out of range");
            }
            return new Literal(value, Type.FLOAT, location(token));
        }
        if (match(TriCoreLexer.TokenType.STRING_LITERAL)) {
            TriCoreLexer.Token token = previous();
            return new Literal(decodeString(token), Type.STRING, location(token));
        }
        if (match(TriCoreLexer.TokenType.CHARACTER_LITERAL)) {
            TriCoreLexer.Token token = previous();
            return new Literal(decodeCharacter(token), Type.CHAR, location(token));
        }
        if (match(TriCoreLexer.TokenType.IDENTIFIER)) {
            TriCoreLexer.Token token = previous();
            Expression expression = new Variable(token.lexeme(), location(token));
            if (match(TriCoreLexer.TokenType.LEFT_PAREN)) {
                List<Expression> arguments = new ArrayList<>();
                if (!check(TriCoreLexer.TokenType.RIGHT_PAREN)) {
                    do {
                        arguments.add(expression());
                    } while (match(TriCoreLexer.TokenType.COMMA));
                }
                consume(TriCoreLexer.TokenType.RIGHT_PAREN,
                        "expected ')' after function arguments");
                expression = new Call(token.lexeme(), arguments, location(token));
            }
            while (match(TriCoreLexer.TokenType.LEFT_BRACKET)) {
                Expression index = expression();
                consume(TriCoreLexer.TokenType.RIGHT_BRACKET,
                        "expected ']' after array index");
                expression = new ArrayAccess(expression, index, location(token));
            }
            return expression;
        }
        if (match(TriCoreLexer.TokenType.LEFT_BRACKET)) {
            TriCoreLexer.Token opening = previous();
            List<Expression> elements = new ArrayList<>();
            if (!check(TriCoreLexer.TokenType.RIGHT_BRACKET)) {
                do {
                    elements.add(expression());
                } while (match(TriCoreLexer.TokenType.COMMA));
            }
            consume(TriCoreLexer.TokenType.RIGHT_BRACKET,
                    "expected ']' after array literal");
            return new ArrayLiteral(elements, location(opening));
        }
        if (match(TriCoreLexer.TokenType.LEFT_PAREN)) {
            Expression expression = expression();
            consume(TriCoreLexer.TokenType.RIGHT_PAREN, "expected ')' after expression");
            return expression;
        }
        throw error(peek(), "expected an expression");
    }

    private String decodeString(TriCoreLexer.Token token) {
        StringBuilder value = new StringBuilder();
        String content = token.lexeme().substring(1, token.lexeme().length() - 1);
        for (int index = 0; index < content.length(); index++) {
            char character = content.charAt(index);
            if (character != '\\') {
                value.append(character);
                continue;
            }
            value.append(decodeEscape(content.charAt(++index)));
        }
        return value.toString();
    }

    private char decodeCharacter(TriCoreLexer.Token token) {
        String content = token.lexeme().substring(1, token.lexeme().length() - 1);
        return content.charAt(0) == '\\'
                ? decodeEscape(content.charAt(1))
                : content.charAt(0);
    }

    private char decodeEscape(char escaped) {
        return switch (escaped) {
            case '"' -> '"';
            case '\'' -> '\'';
            case '\\' -> '\\';
            case 'b' -> '\b';
            case 'f' -> '\f';
            case 'n' -> '\n';
            case 'r' -> '\r';
            case 't' -> '\t';
            case '0' -> '\0';
            default -> throw new IllegalStateException("lexer accepted an invalid escape");
        };
    }

    private Type parseType(TriCoreLexer.Token token, boolean allowVoid) throws ParseException {
        Type type = switch (token.lexeme()) {
            case "int" -> Type.INT;
            case "float" -> Type.FLOAT;
            case "bool" -> Type.BOOL;
            case "char" -> Type.CHAR;
            case "string" -> Type.STRING;
            case "void" -> {
                if (!allowVoid) {
                    throw error(token, "void is only valid as a function return type");
                }
                yield Type.VOID;
            }
            default -> throw error(token, "expected a variable type");
        };
        if (match(TriCoreLexer.TokenType.LEFT_BRACKET)) {
            consume(TriCoreLexer.TokenType.RIGHT_BRACKET, "expected ']' in array type");
            if (type == Type.VOID) {
                throw error(token, "void arrays are not supported");
            }
            return Type.arrayOf(type);
        }
        return type;
    }

    private boolean isType(TriCoreLexer.Token token) {
        return token.type() == TriCoreLexer.TokenType.KEYWORD
                && (token.lexeme().equals("int") || token.lexeme().equals("float")
                        || token.lexeme().equals("bool") || token.lexeme().equals("char")
                        || token.lexeme().equals("string"));
    }

    private TriCoreLexer.Token lookAhead(int offset) {
        return tokens.get(Math.min(current + offset, tokens.size() - 1));
    }

    private boolean matchKeyword(String keyword) {
        if (peek().type() == TriCoreLexer.TokenType.KEYWORD
                && peek().lexeme().equals(keyword)) {
            advance();
            return true;
        }
        return false;
    }

    private boolean match(TriCoreLexer.TokenType... types) {
        for (TriCoreLexer.TokenType type : types) {
            if (check(type)) {
                advance();
                return true;
            }
        }
        return false;
    }

    private TriCoreLexer.Token consume(TriCoreLexer.TokenType type, String message)
            throws ParseException {
        if (check(type)) {
            return advance();
        }
        throw error(peek(), message);
    }

    private boolean check(TriCoreLexer.TokenType type) {
        return peek().type() == type;
    }

    private TriCoreLexer.Token advance() {
        if (!isAtEnd()) {
            current++;
        }
        return previous();
    }

    private boolean isAtEnd() {
        return peek().type() == TriCoreLexer.TokenType.EOF;
    }

    private TriCoreLexer.Token peek() {
        return tokens.get(current);
    }

    private TriCoreLexer.Token previous() {
        return tokens.get(current - 1);
    }

    private ParseException error(TriCoreLexer.Token token, String message) {
        return new ParseException(message, location(token));
    }

    private Location location(TriCoreLexer.Token token) {
        return new Location(token.line(), token.column());
    }
}
