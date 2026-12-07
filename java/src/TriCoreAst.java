import java.util.List;

enum Type {
    INT,
    FLOAT,
    BOOL,
    CHAR,
    STRING,
    VOID,
    INT_ARRAY,
    FLOAT_ARRAY,
    BOOL_ARRAY,
    CHAR_ARRAY,
    STRING_ARRAY;

    boolean isArray() {
        return switch (this) {
            case INT_ARRAY, FLOAT_ARRAY, BOOL_ARRAY, CHAR_ARRAY, STRING_ARRAY -> true;
            default -> false;
        };
    }

    Type elementType() {
        return switch (this) {
            case INT_ARRAY -> INT;
            case FLOAT_ARRAY -> FLOAT;
            case BOOL_ARRAY -> BOOL;
            case CHAR_ARRAY -> CHAR;
            case STRING_ARRAY -> STRING;
            default -> throw new IllegalStateException("type is not an array");
        };
    }

    static Type arrayOf(Type elementType) {
        return switch (elementType) {
            case INT -> INT_ARRAY;
            case FLOAT -> FLOAT_ARRAY;
            case BOOL -> BOOL_ARRAY;
            case CHAR -> CHAR_ARRAY;
            case STRING -> STRING_ARRAY;
            default -> throw new IllegalArgumentException("invalid array element type");
        };
    }
}

record Location(int line, int column) {
}

sealed interface Statement permits Block, VariableDeclaration, ExpressionStatement,
        PrintStatement, IfStatement, WhileStatement, ForStatement, ReturnStatement,
        EmptyStatement, FunctionDeclaration {
    Location location();
}

record Block(List<Statement> statements, Location location) implements Statement {
    Block {
        statements = List.copyOf(statements);
    }
}

record VariableDeclaration(Type type, String name, Expression initializer,
        Location location) implements Statement {
}

record Parameter(Type type, String name, Location location) {
}

record FunctionDeclaration(Type returnType, String name, List<Parameter> parameters,
        Block body, Location location) implements Statement {
    FunctionDeclaration {
        parameters = List.copyOf(parameters);
    }
}

record ExpressionStatement(Expression expression, Location location) implements Statement {
}

record PrintStatement(Expression expression, Location location) implements Statement {
}

record IfStatement(Expression condition, Statement thenBranch, Statement elseBranch,
        Location location) implements Statement {
}

record WhileStatement(Expression condition, Statement body, Location location)
        implements Statement {
}

record ForStatement(Statement initializer, Expression condition, Expression increment,
        Statement body, Location location) implements Statement {
}

record ReturnStatement(Expression value, Location location) implements Statement {
}

record EmptyStatement(Location location) implements Statement {
}

sealed interface Expression permits Literal, Variable, Assignment, Unary, Binary,
        Call, ArrayLiteral, ArrayAccess {
    Location location();
}

record Literal(Object value, Type type, Location location) implements Expression {
}

record Variable(String name, Location location) implements Expression {
}

record Assignment(Expression target, Expression value, Location location) implements Expression {
}

record Unary(String operator, Expression operand, Location location) implements Expression {
}

record Binary(Expression left, String operator, Expression right, Location location)
        implements Expression {
}

record Call(String name, List<Expression> arguments, Location location) implements Expression {
    Call {
        arguments = List.copyOf(arguments);
    }
}

record ArrayLiteral(List<Expression> elements, Location location) implements Expression {
    ArrayLiteral {
        elements = List.copyOf(elements);
    }
}

record ArrayAccess(Expression array, Expression index, Location location) implements Expression {
}
