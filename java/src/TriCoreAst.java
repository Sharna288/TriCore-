import java.util.List;

enum Type {
    INT,
    FLOAT,
    BOOL,
    CHAR,
    STRING
}

record Location(int line, int column) {
}

sealed interface Statement permits Block, VariableDeclaration, ExpressionStatement,
        PrintStatement, IfStatement, WhileStatement, ForStatement, ReturnStatement,
        EmptyStatement {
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

sealed interface Expression permits Literal, Variable, Assignment, Unary, Binary {
    Location location();
}

record Literal(Object value, Type type, Location location) implements Expression {
}

record Variable(String name, Location location) implements Expression {
}

record Assignment(String name, Expression value, Location location) implements Expression {
}

record Unary(String operator, Expression operand, Location location) implements Expression {
}

record Binary(Expression left, String operator, Expression right, Location location)
        implements Expression {
}
