import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

final class TriCoreSemanticAnalyzer {
    static final class SemanticException extends Exception {
        private final Location location;

        SemanticException(String message, Location location) {
            super(message);
            this.location = location;
        }

        Location location() {
            return location;
        }
    }

    private final Deque<Map<String, Type>> scopes = new ArrayDeque<>();

    void analyze(List<Statement> statements) throws SemanticException {
        beginScope();
        try {
            for (Statement statement : statements) {
                analyzeStatement(statement);
            }
        } finally {
            endScope();
        }
    }

    private void analyzeStatement(Statement statement) throws SemanticException {
        if (statement instanceof VariableDeclaration declaration) {
            Map<String, Type> scope = scopes.peek();
            if (scope.containsKey(declaration.name())) {
                throw error("variable '" + declaration.name() + "' is already declared",
                        declaration.location());
            }
            if (declaration.initializer() != null) {
                Type initializerType = analyzeExpression(declaration.initializer());
                requireAssignable(declaration.type(), initializerType,
                        declaration.initializer().location());
            }
            scope.put(declaration.name(), declaration.type());
            return;
        }
        if (statement instanceof Block block) {
            beginScope();
            try {
                for (Statement nested : block.statements()) {
                    analyzeStatement(nested);
                }
            } finally {
                endScope();
            }
            return;
        }
        if (statement instanceof ExpressionStatement expressionStatement) {
            analyzeExpression(expressionStatement.expression());
            return;
        }
        if (statement instanceof PrintStatement print) {
            analyzeExpression(print.expression());
            return;
        }
        if (statement instanceof IfStatement conditional) {
            requireBoolean(analyzeExpression(conditional.condition()),
                    conditional.condition().location(), "if condition");
            analyzeBranch(conditional.thenBranch());
            if (conditional.elseBranch() != null) {
                analyzeBranch(conditional.elseBranch());
            }
            return;
        }
        if (statement instanceof WhileStatement loop) {
            requireBoolean(analyzeExpression(loop.condition()), loop.condition().location(),
                    "while condition");
            analyzeBranch(loop.body());
            return;
        }
        if (statement instanceof ForStatement loop) {
            beginScope();
            try {
                if (loop.initializer() != null) {
                    analyzeStatement(loop.initializer());
                }
                if (loop.condition() != null) {
                    requireBoolean(analyzeExpression(loop.condition()), loop.condition().location(),
                            "for-loop condition");
                }
                if (loop.increment() != null) {
                    analyzeExpression(loop.increment());
                }
                analyzeBranch(loop.body());
            } finally {
                endScope();
            }
            return;
        }
        if (statement instanceof ReturnStatement returned) {
            if (returned.value() != null) {
                analyzeExpression(returned.value());
            }
        }
    }

    private void analyzeBranch(Statement statement) throws SemanticException {
        beginScope();
        try {
            analyzeStatement(statement);
        } finally {
            endScope();
        }
    }

    private Type analyzeExpression(Expression expression) throws SemanticException {
        if (expression instanceof Literal literal) {
            return literal.type();
        }
        if (expression instanceof Variable variable) {
            Type type = findVariable(variable.name());
            if (type == null) {
                throw error("variable '" + variable.name() + "' is not declared",
                        variable.location());
            }
            return type;
        }
        if (expression instanceof Assignment assignment) {
            Type variableType = findVariable(assignment.name());
            if (variableType == null) {
                throw error("variable '" + assignment.name() + "' is not declared",
                        assignment.location());
            }
            Type valueType = analyzeExpression(assignment.value());
            requireAssignable(variableType, valueType, assignment.value().location());
            return variableType;
        }
        if (expression instanceof Unary unary) {
            Type operandType = analyzeExpression(unary.operand());
            if (unary.operator().equals("!")) {
                requireType(Type.BOOL, operandType, unary.operand().location(),
                        "operator '!' requires a bool operand");
                return Type.BOOL;
            }
            if (!isNumeric(operandType)) {
                throw error("unary '-' requires a numeric operand", unary.location());
            }
            return operandType;
        }
        return analyzeBinary((Binary) expression);
    }

    private Type analyzeBinary(Binary binary) throws SemanticException {
        Type left = analyzeExpression(binary.left());
        Type right = analyzeExpression(binary.right());
        String operator = binary.operator();

        if (operator.equals("&&") || operator.equals("||")) {
            requireType(Type.BOOL, left, binary.left().location(),
                    "logical operators require bool operands");
            requireType(Type.BOOL, right, binary.right().location(),
                    "logical operators require bool operands");
            return Type.BOOL;
        }

        if (operator.equals("==") || operator.equals("!=")) {
            if (!(left == right || isNumeric(left) && isNumeric(right))) {
                throw error("equality operands must have compatible types", binary.location());
            }
            return Type.BOOL;
        }

        if (operator.equals("<") || operator.equals("<=")
                || operator.equals(">") || operator.equals(">=")) {
            if (!(isNumeric(left) && isNumeric(right) || left == Type.CHAR && right == Type.CHAR)) {
                throw error("comparison operands must be numeric or char", binary.location());
            }
            return Type.BOOL;
        }

        if (operator.equals("+") || operator.equals("-")
                || operator.equals("*") || operator.equals("/")
                || operator.equals("%")) {
            if (!isNumeric(left) || !isNumeric(right)) {
                throw error("arithmetic operators require numeric operands", binary.location());
            }
            return left == Type.FLOAT || right == Type.FLOAT ? Type.FLOAT : Type.INT;
        }
        throw error("unsupported operator '" + operator + "'", binary.location());
    }

    private void requireAssignable(Type destination, Type source, Location location)
            throws SemanticException {
        if (destination != source && !(destination == Type.FLOAT && source == Type.INT)) {
            throw error("cannot assign " + source.name().toLowerCase()
                    + " to " + destination.name().toLowerCase(), location);
        }
    }

    private void requireBoolean(Type type, Location location, String context)
            throws SemanticException {
        requireType(Type.BOOL, type, location, context + " must be bool");
    }

    private void requireType(Type expected, Type actual, Location location, String message)
            throws SemanticException {
        if (expected != actual) {
            throw error(message, location);
        }
    }

    private Type findVariable(String name) {
        for (Map<String, Type> scope : scopes) {
            Type type = scope.get(name);
            if (type != null) {
                return type;
            }
        }
        return null;
    }

    private static boolean isNumeric(Type type) {
        return type == Type.INT || type == Type.FLOAT;
    }

    private void beginScope() {
        scopes.push(new HashMap<>());
    }

    private void endScope() {
        scopes.pop();
    }

    private SemanticException error(String message, Location location) {
        return new SemanticException(message, location);
    }
}
